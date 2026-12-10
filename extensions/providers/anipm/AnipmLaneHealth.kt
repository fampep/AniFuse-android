// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * A media segment plus the byte range its playlist advertises for it.
 *
 * Papa / ani.pm objects are one PNG whose trailer carries the XOR'd MPEG-TS, so
 * a playlist asks for `length@offset` **inside** one object. When the object was
 * uploaded short, the range starts past the end of the file and every Range
 * request at that offset answers 416 — Media3 fails the chunk, then the source.
 */
internal data class AnipmSegmentRange(
    val url: String,
    val offset: Long,
    val length: Long,
) {
    /** Last byte the playlist promises exists. */
    val end: Long get() = offset + length - 1
}

/** Playlists one lane check follows — a wide master must not become a crawl. */
internal const val ANIPM_LANE_PLAYLIST_LIMIT = 3

/** Absolute URL for a playlist-relative reference, or null when unresolvable. */
internal fun anipmResolveRef(base: String, ref: String): String? {
    val trimmed = ref.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("https://", true) || trimmed.startsWith("http://", true)) {
        return trimmed
    }
    val baseUrl = base.toHttpUrlOrNull() ?: return null
    return baseUrl.resolve(trimmed)?.toString()
}

/** `length[@offset]` from `#EXT-X-BYTERANGE`, or null when it is not usable. */
internal fun anipmParseByteRange(spec: String): Pair<Long, Long>? {
    val head = spec.substringBefore(',').trim()
    val length = head.substringBefore('@').trim().toLongOrNull() ?: return null
    val offset = head.substringAfter('@', "0").trim().toLongOrNull() ?: 0L
    if (length <= 0L || offset < 0L) return null
    return length to offset
}

/** `URI="…"` out of an `#EXT-X-MEDIA` tag line. */
private fun anipmAttribute(line: String, name: String): String? {
    val key = "$name=\""
    val at = line.indexOf(key, ignoreCase = true)
    if (at < 0) return null
    val start = at + key.length
    val close = line.indexOf('"', start)
    if (close <= start) return null
    return line.substring(start, close)
}

/**
 * The first media segment of [playlist] that carries an `#EXT-X-BYTERANGE`.
 *
 * Null means "nothing to prove here": a multivariant playlist, a media playlist
 * whose first segment is not ranged, or a URI that cannot be resolved. Every one
 * of those is treated as healthy so a lane that plays today keeps playing.
 */
internal fun anipmFirstRangedSegment(
    playlist: String,
    playlistUrl: String,
): AnipmSegmentRange? {
    var sawSegmentTag = false
    var pending: Pair<Long, Long>? = null
    for (raw in playlist.lineSequence()) {
        val line = raw.trim()
        if (line.isEmpty()) continue
        if (line.startsWith("#")) {
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    // A range belongs to the segment that follows it — never
                    // inherit the previous segment's.
                    sawSegmentTag = true
                    pending = null
                }
                // Only a range that follows an #EXTINF. An #EXT-X-MAP carries
                // its own BYTERANGE attribute and must not leak onto a segment.
                sawSegmentTag &&
                    line.startsWith("#EXT-X-BYTERANGE:", ignoreCase = true) -> {
                    pending = anipmParseByteRange(line.substringAfter(':'))
                }
            }
            continue
        }
        // First URI line is the lane's first segment — a missing range there
        // means Media3 fetches the whole object and there is nothing to prove.
        val range = pending ?: return null
        val url = anipmResolveRef(playlistUrl, line) ?: return null
        return AnipmSegmentRange(url = url, offset = range.second, length = range.first)
    }
    return null
}

/**
 * Playlists a multivariant playlist points at — variants first, then `#EXT-X-MEDIA`
 * renditions — capped at [limit]. Empty for a media playlist.
 */
internal fun anipmReferencedPlaylists(
    playlist: String,
    playlistUrl: String,
    limit: Int = ANIPM_LANE_PLAYLIST_LIMIT,
): List<String> {
    val variants = ArrayList<String>()
    val renditions = ArrayList<String>()
    var nextIsVariant = false
    for (raw in playlist.lineSequence()) {
        val line = raw.trim()
        if (line.isEmpty()) continue
        if (line.startsWith("#")) {
            when {
                line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true) -> nextIsVariant = true
                line.startsWith("#EXT-X-MEDIA", ignoreCase = true) -> {
                    val uri = anipmAttribute(line, "URI")
                    if (uri != null) anipmResolveRef(playlistUrl, uri)?.let { renditions += it }
                }
            }
            continue
        }
        if (nextIsVariant) {
            nextIsVariant = false
            anipmResolveRef(playlistUrl, line)?.let { variants += it }
        }
    }
    return (variants + renditions).distinct().take(limit)
}

/** Total object size from `bytes a-b/total`, or null when the server left it open. */
internal fun anipmContentRangeTotal(header: String?): Long? {
    val raw = header?.trim().orEmpty()
    if (raw.isEmpty()) return null
    val total = raw.substringAfterLast('/', "").trim()
    if (total.isEmpty() || total == "*") return null
    return total.toLongOrNull()
}

/** Status + the two headers that prove whether an object covers its range. */
private data class AnipmRangeProbe(
    val code: Int,
    val contentLength: Long?,
    val contentRange: String?,
)

/**
 * One ranged request, headers only. The body is never read — a healthy segment
 * is megabytes and the resolve race must not download it. Closing the response
 * cancels the stream, so the CDN stops sending.
 */
private suspend fun anipmFetchRange(
    client: OkHttpClient,
    request: Request,
    timeoutMs: Long,
): AnipmRangeProbe? = withTimeoutOrNull(timeoutMs) {
    suspendCancellableCoroutine<AnipmRangeProbe> { cont ->
        val call = client.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        try {
            val probe = call.execute().use { response ->
                AnipmRangeProbe(
                    code = response.code,
                    contentLength = response.header("Content-Length")?.trim()?.toLongOrNull(),
                    contentRange = response.header("Content-Range"),
                )
            }
            if (cont.isActive) {
                cont.resume(probe)
            } else {
                cont.resumeWithException(CancellationException())
            }
        } catch (err: IOException) {
            if (cont.isCancelled || call.isCanceled()) {
                cont.resumeWithException(CancellationException())
            } else {
                cont.resumeWithException(err)
            }
        }
    }
}

/**
 * True when the object behind [segment] is shorter than the range its playlist
 * advertises — the exact request Media3 makes on chunk one.
 *
 * Only **positive proof** of a short object counts: a 416, a `Content-Range`
 * total below `offset + length`, or a whole-object `Content-Length` below it.
 * A timeout, a challenge, a 5xx or any other status reads as healthy so a lane
 * that plays today never starts failing because of this probe.
 */
internal suspend fun anipmSegmentObjectShort(
    client: OkHttpClient,
    segment: AnipmSegmentRange,
    headers: Map<String, String>,
    timeoutMs: Long,
): Boolean {
    AnipmSegmentProbeCache.get(segment)?.let { return it }
    val probe = try {
        val builder = Request.Builder().url(segment.url).get()
        headers.forEach { (name, value) -> builder.header(name, value) }
        // Same range Media3 asks for — a 416 here is the failure it would hit.
        builder.header("Range", "bytes=${segment.offset}-${segment.end}")
        anipmFetchRange(client, builder.build(), timeoutMs)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (err: Throwable) {
        // A socket miss / malformed URL is not proof of a short object.
        null
    } ?: return false
    val wanted = segment.offset + segment.length
    val short = when {
        probe.code == 416 -> true
        probe.code == 206 -> {
            val total = anipmContentRangeTotal(probe.contentRange)
            total != null && total < wanted
        }
        // Range ignored — the whole object came back, so its length is the truth.
        probe.code == 200 -> {
            val size = probe.contentLength
            size != null && size < wanted
        }
        else -> false
    }
    AnipmSegmentProbeCache.put(segment, short)
    return short
}

/**
 * Short-lived answer per first segment, so a failover, a Sub↔Dub flip or a warm
 * next episode does not probe the same object twice. A broken object stays
 * broken for the TTL only — the host may re-upload it.
 */
internal object AnipmSegmentProbeCache {
    private const val TTL_MS = 3 * 60_000L
    private val store = ConcurrentHashMap<String, Pair<Long, Boolean>>()

    fun get(segment: AnipmSegmentRange, nowMs: Long = System.currentTimeMillis()): Boolean? {
        val key = key(segment)
        val row = store[key] ?: return null
        if (nowMs - row.first > TTL_MS) {
            store.remove(key, row)
            return null
        }
        return row.second
    }

    fun put(segment: AnipmSegmentRange, short: Boolean) {
        if (store.size > 64) store.clear()
        store[key(segment)] = System.currentTimeMillis() to short
    }

    fun clear() {
        store.clear()
    }

    private fun key(segment: AnipmSegmentRange): String =
        "${segment.url}|${segment.offset}|${segment.length}"
}
