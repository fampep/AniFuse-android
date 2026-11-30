// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * AniFuse subtitle catalog (Forgejo: anifuse/anifuse-subs).
 * HTTPS only — SRT bodies stay on sub.anikitty.moe, sealed server-side.
 */
internal const val SUBTITLE_LIBRARY_ORIGIN = "https://sub.anikitty.moe"

/** A listing stays warm for half an hour; the player usually opens far sooner. */
internal const val CAPTION_TTL_MS = 30 * 60 * 1000L

/** "No captions here" is remembered briefly so a dead library is not re-asked on every open. */
internal const val CAPTION_MISS_TTL_MS = 2 * 60 * 1000L

private val LIBRARY_FILE = Regex("^/api/file\\?id=([a-f0-9]{64})$")

private val ISO_LANGUAGE = mapOf(
    "english" to "en",
    "japanese" to "ja",
    "spanish" to "es",
    "french" to "fr",
    "german" to "de",
    "portuguese" to "pt",
    "italian" to "it",
    "russian" to "ru",
    "arabic" to "ar",
    "chinese" to "zh",
    "korean" to "ko",
    "hindi" to "hi",
    "dutch" to "nl",
    "polish" to "pl",
    "turkish" to "tr",
    "vietnamese" to "vi",
    "thai" to "th",
    "romanian" to "ro",
    "czech" to "cs",
    "ukrainian" to "uk",
    "albanian" to "sq",
    "swedish" to "sv",
    "danish" to "da",
    "norwegian" to "no",
    "finnish" to "fi",
    "greek" to "el",
    "hebrew" to "he",
    "indonesian" to "id",
    "malay" to "ms",
    "hungarian" to "hu",
    "bulgarian" to "bg",
    "croatian" to "hr",
    "serbian" to "sr",
    "slovak" to "sk",
)

internal fun captionKey(anilistId: Int, episode: Int): String = "$anilistId/$episode"

/**
 * Thread-safe, TTL-bounded memory for caption listings. A success stays warm
 * for [ttlMs]; an "empty" answer (no captions) is remembered only for [missTtlMs]
 * so a temporarily broken library recovers quickly.
 */
internal class CaptionMemoryCache(
    private val ttlMs: Long = CAPTION_TTL_MS,
    private val missTtlMs: Long = CAPTION_MISS_TTL_MS,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private data class Entry(val tracks: List<SubtitleTrack>, val atMs: Long)

    private val entries = ConcurrentHashMap<String, Entry>()

    fun get(key: String): List<SubtitleTrack>? {
        val entry = entries[key] ?: return null
        val age = clock() - entry.atMs
        val ttl = if (entry.tracks.isEmpty()) missTtlMs else ttlMs
        if (age <= ttl) return entry.tracks
        entries.remove(key)
        return null
    }

    fun put(key: String, tracks: List<SubtitleTrack>) {
        entries[key] = Entry(tracks, clock())
    }

    fun clear() = entries.clear()
}

/** A stored listing body plus the moment the app saved it (and optional weak ETag). */
internal data class StoredCaptionBody(
    val body: String,
    val savedAtMs: Long,
    val etag: String? = null,
)

internal interface CaptionBodyStore {
    fun read(key: String): StoredCaptionBody?
    fun write(key: String, body: String, etag: String? = null)
}

/**
 * Best-effort copy of the listing under the app cache dir. A re-opened episode
 * then shows its subtitle menu before (or without) the network answering.
 * Sidecar `.etag` lets the next hit send If-None-Match against sub.anikitty.moe.
 */
internal class CaptionFileStore(private val dir: File) : CaptionBodyStore {
    override fun read(key: String): StoredCaptionBody? {
        return runCatching {
            val file = fileFor(key)
            if (!file.isFile) return@runCatching null
            val body = file.readText()
            if (body.isBlank()) return@runCatching null
            val etag = etagFileFor(key).takeIf { it.isFile }?.readText()?.trim()?.ifBlank { null }
            StoredCaptionBody(body, file.lastModified(), etag)
        }.getOrNull()
    }

    override fun write(key: String, body: String, etag: String?) {
        runCatching {
            dir.mkdirs()
            val target = fileFor(key)
            val tmp = File(dir, "${target.name}.tmp")
            tmp.writeText(body)
            if (!tmp.renameTo(target)) {
                target.delete()
                tmp.renameTo(target)
            }
            val etagTarget = etagFileFor(key)
            if (etag.isNullOrBlank()) {
                etagTarget.delete()
            } else {
                etagTarget.writeText(etag.trim())
            }
        }
    }

    private fun fileFor(key: String) = File(dir, key.replace('/', '_') + ".json")
    private fun etagFileFor(key: String) = File(dir, key.replace('/', '_') + ".etag")
}

internal object SubtitleLibrary {
    private const val TAG = "AniKittySubs"

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val cache = CaptionMemoryCache()
    private val inflight = HashMap<String, Deferred<List<SubtitleTrack>>>()
    private val inflightLock = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var store: CaptionBodyStore? = null

    /** Called once from the Application. The object still works without it. */
    fun install(context: Context) {
        store = CaptionFileStore(File(context.applicationContext.cacheDir, "captions"))
    }

    /** Captions already known, without touching the network. Safe on any thread. */
    fun peek(anilistId: Int, episode: Int): List<SubtitleTrack>? {
        if (anilistId <= 0 || episode <= 0) return null
        return promoteCaptionPeek(
            key = captionKey(anilistId, episode),
            memory = cache,
            store = store,
        )
    }

    /** Fetch now and keep the result warm for the player that is about to open. */
    suspend fun prefetch(anilistId: Int, episode: Int) {
        if (anilistId <= 0 || episode <= 0) return
        try {
            tracks(anilistId, episode)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Caption prefetch failed for $anilistId/$episode", error)
        }
    }

    suspend fun tracks(anilistId: Int, episode: Int): List<SubtitleTrack> {
        if (anilistId <= 0 || episode <= 0) return emptyList()
        val key = captionKey(anilistId, episode)
        cache.get(key)?.let { return it }
        // One request per episode even when the player, the cast relay, and a
        // prefetch all ask at once.
        val work = inflightLock.withLock {
            inflight[key] ?: scope.async { load(key, anilistId, episode) }.also { inflight[key] = it }
        }
        return try {
            work.await()
        } finally {
            withContext(NonCancellable) {
                inflightLock.withLock {
                    if (inflight[key] === work) inflight.remove(key)
                }
            }
        }
    }

    private suspend fun load(key: String, anilistId: Int, episode: Int): List<SubtitleTrack> {
        val stored = store?.read(key)
        if (stored != null && System.currentTimeMillis() - stored.savedAtMs <= CAPTION_TTL_MS) {
            val fresh = withContext(Dispatchers.Default) { subtitleTracksFromCatalogBody(stored.body) }
            if (fresh.isNotEmpty()) {
                cache.put(key, fresh)
                return fresh
            }
        }
        val fetched = try {
            fetchCatalog(anilistId, episode, stored)
        } catch (error: Exception) {
            // Host unreachable — SoftReplace / offline disk listing still paints a menu.
            val fallback = stored?.let { subtitleTracksFromCatalogBody(it.body) }.orEmpty()
            if (fallback.isNotEmpty()) {
                cache.put(key, fallback)
                return fallback
            }
            throw error
        }
        val body = when (fetched) {
            is CatalogFetch.NotModified -> stored?.body.orEmpty()
            is CatalogFetch.Body -> fetched.body
        }
        val parsed = withContext(Dispatchers.Default) {
            if (body.isEmpty()) emptyList() else subtitleTracksFromCatalogBody(body)
        }
        cache.put(key, parsed)
        if (fetched is CatalogFetch.Body && body.isNotEmpty() && parsed.isNotEmpty()) {
            store?.write(key, body, fetched.etag)
        } else if (fetched is CatalogFetch.NotModified && stored != null && !fetched.etag.isNullOrBlank()) {
            store?.write(key, stored.body, fetched.etag)
        }
        return parsed
    }

    private sealed class CatalogFetch {
        data class Body(val body: String, val etag: String?) : CatalogFetch()
        data class NotModified(val etag: String?) : CatalogFetch()
    }

    private fun fetchCatalog(
        anilistId: Int,
        episode: Int,
        stored: StoredCaptionBody?,
    ): CatalogFetch {
        // Prefer /v1/subs (ages + source ids + ETag). Legacy /api/subs is SoftReplace fallback.
        val urls = listOf(
            "$SUBTITLE_LIBRARY_ORIGIN/v1/subs?anilistId=$anilistId&episode=$episode",
            "$SUBTITLE_LIBRARY_ORIGIN/api/subs/$anilistId/$episode",
        )
        var last: Exception? = null
        for (url in urls) {
            val builder = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "AniFuse-Captions/1")
            val priorEtag = stored?.etag?.trim().orEmpty()
            if (priorEtag.isNotEmpty() && url.contains("/v1/subs")) {
                builder.header("If-None-Match", priorEtag)
            }
            val request = builder.build()
            repeat(2) { attempt ->
                try {
                    http.newCall(request).execute().use { response ->
                        val etag = response.header("ETag")?.trim()?.ifBlank { null }
                        val cachedHdr = response.header("X-AniFuse-Cached")
                        if (response.code == 304 && !stored?.body.isNullOrBlank()) {
                            Log.d(TAG, "Caption 304 for $anilistId/$episode (cached=$cachedHdr)")
                            return CatalogFetch.NotModified(etag ?: priorEtag.ifBlank { null })
                        }
                        if (!response.isSuccessful) return@use
                        val body = response.body?.string().orEmpty()
                        if (body.isNotEmpty()) {
                            Log.d(
                                TAG,
                                "Caption listing $anilistId/$episode tracks=" +
                                    (response.header("X-AniFuse-Track-Count") ?: "?") +
                                    " cached=$cachedHdr",
                            )
                            return CatalogFetch.Body(body, etag)
                        }
                    }
                } catch (error: Exception) {
                    last = error
                    Log.w(TAG, "Caption listing failed for $url (try ${attempt + 1})", error)
                }
            }
        }
        throw last ?: IOException("Caption listing failed")
    }
}

/**
 * Captions for a player that has already started. A cancelled load aborts.
 * Any other failure leaves playback with no sidecar files.
 */
internal suspend fun libraryCaptionsOrEmpty(anilistId: Int, episode: Int): List<SubtitleTrack> {
    val loaded = try {
        SubtitleLibrary.tracks(anilistId, episode)
    } catch (error: Exception) {
        valueOrEmptyUnlessCancelled(Result.failure(error))
    }
    return loaded ?: emptyList()
}

/** Same policy as [libraryCaptionsOrEmpty], for callers that already have the result. */
internal fun <T> valueOrEmptyUnlessCancelled(result: Result<T>): T? {
    val error = result.exceptionOrNull() ?: return result.getOrNull()
    if (error is CancellationException) throw error
    return null
}

/**
 * Memory first, then a still-fresh disk listing. Empty disk bodies are ignored
 * so a stale miss does not pretend there are no captions on cold reopen.
 */
internal fun promoteCaptionPeek(
    key: String,
    memory: CaptionMemoryCache,
    store: CaptionBodyStore?,
    nowMs: Long = System.currentTimeMillis(),
    ttlMs: Long = CAPTION_TTL_MS,
): List<SubtitleTrack>? {
    memory.get(key)?.let { return it }
    val stored = store?.read(key) ?: return null
    if (nowMs - stored.savedAtMs > ttlMs) return null
    val tracks = subtitleTracksFromCatalogBody(stored.body)
    if (tracks.isEmpty()) return null
    memory.put(key, tracks)
    return tracks
}

/** Parse `/v1/subs` or legacy `/api/subs` bodies into playable tracks. */
internal fun subtitleTracksFromCatalogBody(
    body: String,
    origin: String = SUBTITLE_LIBRARY_ORIGIN,
): List<SubtitleTrack> {
    val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
    val rows = root.optJSONArray("tracks") ?: return emptyList()
    // v1 rows expose url/sourceId; legacy rows expose download/site.
    val looksV1 = (0 until rows.length()).any { i ->
        rows.optJSONObject(i)?.has("url") == true || rows.optJSONObject(i)?.has("sourceId") == true
    }
    return if (looksV1) {
        subtitleTracksFromV1(rows, origin)
    } else {
        subtitleTracksFromLibrary(body, origin)
    }
}

/** `/v1/subs` catalog rows — absolute file URLs preferred. */
internal fun subtitleTracksFromV1(
    rows: org.json.JSONArray,
    origin: String = SUBTITLE_LIBRARY_ORIGIN,
): List<SubtitleTrack> {
    val out = ArrayList<SubtitleTrack>()
    for (index in 0 until rows.length()) {
        val row = rows.optJSONObject(index) ?: continue
        val url = resolveCatalogFileUrl(row.optString("url").trim(), origin) ?: continue
        val language = row.optString("language").trim().ifBlank { "und" }
        val source = row.optString("source").trim().ifBlank { null }
        val sourceId = row.optString("sourceId").trim().ifBlank { null }
        val label = row.optString("label").trim().ifBlank {
            if (!source.isNullOrEmpty()) "$language · $source" else language
        }
        val mime = row.optString("mimeType").trim().ifBlank { "application/x-subrip" }
        val ageLabel = row.optString("ageLabel").trim().ifBlank { null }
        val resolvedAtMs = row.optLong("resolvedAtMs", 0L).coerceAtLeast(0L)
        val contentHash = row.optString("contentHash").trim().ifBlank { null }
        out += SubtitleTrack(
            url = url,
            label = label,
            language = ISO_LANGUAGE[language.lowercase()] ?: language.lowercase().take(3).ifBlank { "und" },
            mimeType = mime,
            sourceId = sourceId,
            source = source,
            ageLabel = ageLabel,
            resolvedAtMs = resolvedAtMs,
            contentHash = contentHash,
        )
    }
    return out
}

internal fun resolveCatalogFileUrl(raw: String, origin: String = SUBTITLE_LIBRARY_ORIGIN): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
        // Only accept files on the catalog host.
        if (!trimmed.startsWith(origin, ignoreCase = true)) return null
        return trimmed
    }
    val fileId = LIBRARY_FILE.matchEntire(trimmed)?.groupValues?.get(1)
        ?: LIBRARY_FILE.matchEntire(
            trimmed.replace("/v1/file?", "/api/file?").let { path ->
                if (path.startsWith("/api/file?")) path else trimmed
            },
        )?.groupValues?.get(1)
        ?: Regex("""^/v1/file\?id=([a-fA-F0-9]{64})$""").matchEntire(trimmed)?.groupValues?.get(1)
    if (fileId != null) return "$origin/v1/file?id=$fileId"
    return null
}

/** Accept only library file ids. A track that points anywhere else is dropped. */
internal fun subtitleTracksFromLibrary(
    body: String,
    origin: String = SUBTITLE_LIBRARY_ORIGIN,
): List<SubtitleTrack> {
    val rows = runCatching { JSONObject(body).optJSONArray("tracks") }.getOrNull() ?: return emptyList()
    val parsed = ArrayList<Pair<SubtitleTrack, String>>()
    for (index in 0 until rows.length()) {
        val row = rows.optJSONObject(index) ?: continue
        val download = row.optString("download").trim()
        val fileId = LIBRARY_FILE.matchEntire(download)?.groupValues?.get(1)
            ?: Regex("""[?&]id=([a-fA-F0-9]{64})""").find(download)?.groupValues?.get(1)
            ?: continue
        val language = row.optString("language").trim().ifBlank { "Unknown" }
        val flag = row.optString("flag").trim()
        val site = row.optString("site").trim()
        val sdh = row.optBoolean("sdh")
        val label = buildString {
            if (flag.isNotEmpty()) {
                append(flag)
                append(' ')
            }
            append(language)
            if (sdh) append(" SDH")
        }
        parsed += SubtitleTrack(
            url = "$origin/v1/file?id=$fileId",
            label = label,
            language = ISO_LANGUAGE[language.lowercase()] ?: "und",
            mimeType = "application/x-subrip",
            sourceId = site.lowercase().ifBlank { null },
            source = site.ifBlank { null },
        ) to site
    }
    val counts = parsed.groupingBy { it.first.label }.eachCount()
    return parsed.map { (track, site) ->
        if (site.isNotEmpty() && (counts[track.label] ?: 0) > 1) {
            track.copy(label = "${track.label} · $site")
        } else {
            track
        }
    }
}
