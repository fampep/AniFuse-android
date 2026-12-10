// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.UUID
import site.anikitty.app.data.net.runCatchingCancellable

/** One claim waiting to be sent. The server decides what it is worth. */
data class XpClaim(
    val clientId: String,
    val kind: String,
    val mediaId: Long,
    val episode: Int = 0,
    val durationSec: Int = 0,
    val watchedSec: Int = 0,
    val totalEpisodes: Int = 0,
    val score: Int = 0,
    val atMs: Long,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("client_id", clientId).put("kind", kind).put("media_id", mediaId)
        .put("episode", episode).put("duration_s", durationSec).put("watched_s", watchedSec)
        .put("total_episodes", totalEpisodes).put("score", score)
        .put("at", Instant.ofEpochMilli(atMs).toString())

    companion object {
        fun fromJson(o: JSONObject): XpClaim? {
            val kind = o.optString("kind")
            if (kind !in setOf("episode", "complete", "rating")) return null
            return XpClaim(
                clientId = o.optString("client_id").ifBlank { UUID.randomUUID().toString() },
                kind = kind,
                mediaId = o.optLong("media_id"),
                episode = o.optInt("episode"),
                durationSec = o.optInt("duration_s"),
                watchedSec = o.optInt("watched_s"),
                totalEpisodes = o.optInt("total_episodes"),
                score = o.optInt("score"),
                atMs = o.optLong("at_ms"),
            )
        }
    }
}

/** A level-up or badge worth a moment on screen. */
data class LevelMoment(val level: Int, val title: String, val leveledUp: Boolean, val badges: List<EarnedBadgeDto>)

/** Claims older than this would be refused by the server; drop them. */
internal const val XP_CLAIM_MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

/** Keep claims that are young enough, newest last, at most [cap]. */
internal fun pruneClaims(claims: List<XpClaim>, nowMs: Long, cap: Int = 400): List<XpClaim> =
    claims.filter { nowMs - it.atMs < XP_CLAIM_MAX_AGE_MS && it.atMs <= nowMs + 5 * 60_000L }
        .distinctBy { it.clientId }
        .takeLast(cap)

/** An episode counts when a duration is known and at least 60% of it actually played. */
internal fun episodeQualifies(watchedMs: Long, durationMs: Long): Boolean =
    durationMs in 60_000L..(4L * 3600_000L) && watchedMs * 10 >= durationMs * 6

/**
 * Levels for AniFuse-account users: an offline queue of claims
 * (finished episode, completed series, rating), sent in batches; the last
 * server answer is cached so the profile and chips draw instantly.
 * AniList is not involved.
 */
object AccountLevels {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private var prefs: SharedPreferences? = null
    private var api: AccountApi? = null
    private var store: AccountStore? = null
    private var flushJob: Job? = null
    private val meters = LinkedHashMap<String, Long>()

    private val _level = MutableStateFlow<LevelDto?>(null)
    val level: StateFlow<LevelDto?> = _level.asStateFlow()

    private val _moments = MutableSharedFlow<LevelMoment>(extraBufferCapacity = 4)
    val moments: SharedFlow<LevelMoment> = _moments.asSharedFlow()

    /** XP just gained, for a quiet "+50 XP" toast. */
    private val _gains = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val gains: SharedFlow<Int> = _gains.asSharedFlow()

    fun install(context: Context, api: AccountApi, store: AccountStore) {
        this.api = api
        this.store = store
        val p = context.applicationContext.getSharedPreferences("anifuse_levels", Context.MODE_PRIVATE)
        prefs = p
        val owner = p.getLong(KEY_OWNER, 0L)
        // A cache written under an older XP curve would show the wrong level
        // until the next sync; skip it and let syncNow() fetch the real one.
        val sameCurve = p.getInt(KEY_CURVE, 0) == LevelRules.CURVE
        if (owner != 0L && owner == store.userId && sameCurve) {
            _level.value = runCatching { parseLevel(JSONObject(p.getString(KEY_CACHE, "{}") ?: "{}")) }
                .getOrNull()?.takeIf { p.contains(KEY_CACHE) }
        }
    }

    private val signedIn: Boolean get() = store?.signedIn == true

    /** Signed out or another account: forget the cache and the queue. */
    fun reset() {
        _level.value = null
        meters.clear()
        prefs?.edit()?.remove(KEY_CACHE)?.remove(KEY_OWNER)?.remove(KEY_QUEUE)?.remove(KEY_METERS)?.remove(KEY_CURVE)?.apply()
    }

    // ——— watch meter (persisted so a resumed episode keeps what already played) ———

    private fun meterKey(mediaId: Long, episode: Int) = "$mediaId:$episode"

    private fun loadMeters() {
        if (meters.isNotEmpty()) return
        val o = runCatching { JSONObject(prefs?.getString(KEY_METERS, "{}") ?: "{}") }.getOrNull() ?: return
        o.keys().forEach { k -> meters[k] = o.optLong(k) }
    }

    private fun saveMeters() {
        val keep = meters.entries.toList().takeLast(40)
        val o = JSONObject()
        keep.forEach { o.put(it.key, it.value) }
        prefs?.edit()?.putString(KEY_METERS, o.toString())?.apply()
    }

    /** Add real playback time for an episode (from a [WatchMeter] step). */
    @Synchronized
    fun addWatched(mediaId: Long, episode: Int, addMs: Long) {
        if (addMs <= 0L || !signedIn) return
        loadMeters()
        val k = meterKey(mediaId, episode)
        val before = meters[k] ?: 0L
        meters.remove(k)
        meters[k] = before + addMs
        if ((before + addMs) / 30_000L != before / 30_000L) saveMeters()
    }

    @Synchronized
    private fun takeWatched(mediaId: Long, episode: Int): Long {
        loadMeters()
        val v = meters.remove(meterKey(mediaId, episode)) ?: 0L
        saveMeters()
        return v
    }

    // ——— claims ———

    /**
     * The player finished [episode]. Sends a claim only when enough of it
     * really played; manual "mark watched" taps never call this.
     */
    fun episodeFinished(mediaId: Long, episode: Int, durationMs: Long, totalEpisodes: Int?) {
        if (!signedIn || mediaId <= 0L || episode <= 0) return
        val watched = takeWatched(mediaId, episode)
        if (!episodeQualifies(watched, durationMs)) return
        val now = System.currentTimeMillis()
        val claims = mutableListOf(
            XpClaim(
                clientId = UUID.randomUUID().toString(), kind = "episode", mediaId = mediaId, episode = episode,
                durationSec = (durationMs / 1000L).toInt(), watchedSec = (watched / 1000L).toInt(), atMs = now,
            ),
        )
        if (totalEpisodes != null && totalEpisodes > 0 && episode >= totalEpisodes) {
            claims += XpClaim(UUID.randomUUID().toString(), "complete", mediaId, totalEpisodes = totalEpisodes, atMs = now + 1)
        }
        enqueue(claims)
    }

    fun rated(mediaId: Long, score: Int) {
        if (!signedIn || mediaId <= 0L || score !in 1..100) return
        enqueue(listOf(XpClaim(UUID.randomUUID().toString(), "rating", mediaId, score = score, atMs = System.currentTimeMillis())))
    }

    /** A comment was stored; the server already counted it, so just refresh. */
    fun commented() {
        if (!signedIn) return
        scope.launch { delay(800L); refresh() }
    }

    private fun readQueue(): List<XpClaim> {
        val arr = runCatching { JSONArray(prefs?.getString(KEY_QUEUE, "[]") ?: "[]") }.getOrElse { JSONArray() }
        return buildList { for (i in 0 until arr.length()) arr.optJSONObject(i)?.let(XpClaim::fromJson)?.let(::add) }
    }

    private fun writeQueue(claims: List<XpClaim>) {
        val arr = JSONArray()
        claims.forEach { arr.put(it.toJson().put("at_ms", it.atMs)) }
        prefs?.edit()?.putString(KEY_QUEUE, arr.toString())?.apply()
    }

    private fun enqueue(claims: List<XpClaim>) {
        scope.launch {
            mutex.withLock { writeQueue(pruneClaims(readQueue() + claims, System.currentTimeMillis())) }
            scheduleFlush(1_500L)
        }
    }

    fun scheduleFlush(delayMs: Long = 0L) {
        if (!signedIn) return
        flushJob?.cancel()
        flushJob = scope.launch {
            if (delayMs > 0L) delay(delayMs)
            runCatching { flush() }
        }
    }

    /** Send what is queued (50 at a time). A failed send keeps the claims for later. */
    suspend fun flush() {
        val api = api ?: return
        val token = store?.sessionToken?.takeIf { it.isNotBlank() } ?: return
        mutex.withLock {
            var queue = pruneClaims(readQueue(), System.currentTimeMillis())
            writeQueue(queue)
            var gained = 0
            var first: XpSyncDto? = null
            var last: XpSyncDto? = null
            val badges = mutableListOf<EarnedBadgeDto>()
            while (queue.isNotEmpty()) {
                val batch = queue.take(50)
                val out = api.postXpEvents(token, batch.map { it.toJson() })
                if (first == null) first = out
                last = out
                gained += out.gainedXp
                badges += out.newBadges
                queue = queue.drop(batch.size)
                writeQueue(queue)
            }
            val end = last ?: return@withLock
            remember(end.level)
            if (gained > 0) _gains.tryEmit(gained)
            val startLevel = first?.previousLevel ?: end.previousLevel
            if (end.level.level > startLevel || badges.isNotEmpty()) {
                _moments.tryEmit(LevelMoment(end.level.level, end.level.title, end.level.level > startLevel, badges))
            }
        }
    }

    /** Re-read the level from the server (on start, after a comment). */
    suspend fun refresh() {
        val api = api ?: return
        val token = store?.sessionToken?.takeIf { it.isNotBlank() } ?: return
        runCatchingCancellable { api.myLevel(token) }.onSuccess { remember(it) }
    }

    /** On app start / foreground: send the queue, then refresh. */
    fun syncNow() {
        if (!signedIn) return
        scope.launch {
            runCatching { flush() }
            refresh()
        }
    }

    private fun remember(l: LevelDto) {
        _level.value = l
        prefs?.edit()
            ?.putString(KEY_CACHE, levelToJson(l).toString())
            ?.putLong(KEY_OWNER, store?.userId ?: 0L)
            ?.putInt(KEY_CURVE, LevelRules.CURVE)
            ?.apply()
    }

    private const val KEY_CACHE = "level"
    private const val KEY_OWNER = "owner"
    private const val KEY_QUEUE = "queue"
    private const val KEY_METERS = "meters"
    private const val KEY_CURVE = "curve"
}
