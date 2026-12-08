// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import site.anikitty.app.data.servers.ThumbnailTrack
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Loads a thumbnail VTT and its sprite sheets off the playback thread.
 * A missing track, a failed fetch, or a local file with no cheap frame
 * leaves the caller with a time bubble only.
 */
internal class ThumbnailLoader(
    context: Context,
    private val track: ThumbnailTrack?,
    private val mediaUrl: String?,
    private val mediaHeaders: Map<String, String> = emptyMap(),
    private val previewEngine: PreviewFrameEngine? = null,
) {
    private val app = context.applicationContext
    private val gate = Mutex()
    private val warmJob = SupervisorJob()
    private val warmScope = CoroutineScope(warmJob + Dispatchers.IO)
    private var cues: List<ThumbnailCue> = emptyList()
    private var indexed = false
    private var retryAtMs = 0L
    private var retryDelayMs = 2_000L
    private val sprites = object : android.util.LruCache<String, Sprite>(8) {}
    private val crops = object : android.util.LruCache<String, Bitmap>(24) {}
    private val localFrames = object : android.util.LruCache<Long, Bitmap>(6) {}
    /** Last-resort frames for providers that ship no storyboard. */
    private var remoteRetriever: MediaMetadataRetriever? = null
    /**
     * One failed getFrameAtTime used to disable this path for the rest of the
     * session — on every provider, because a scrub before the stream buffered
     * enough to seek killed it for good. Cool down and retry instead.
     */
    private var remoteMissUntilMs = 0L
    private var remoteMissDelayMs = 2_000L
    private val remoteFrames = object : android.util.LruCache<Long, Bitmap>(12) {}
    private val remoteGates = java.util.concurrent.ConcurrentHashMap<Long, Any>()
    /** Per-URL locks so warmAround + frame never double-fetch the same sheet. */
    private val spriteGates = java.util.concurrent.ConcurrentHashMap<String, Any>()
    /**
     * 404 / expired signed sheets must not be refetched every 200ms playhead
     * poll after [warmAround] returns false. Mirror VTT [retryAtMs] per URL.
     */
    private val spriteMissUntilMs = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val spriteMissDelayMs = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val ledgerGen = AtomicLong(0L)

    /**
     * Decode the plate under [positionMs]. Neighbor sprite prefetch runs only
     * after a crop hit — a miss must not fire-and-forget [warmNeighborsAsync],
     * or the 48ms SeekPreview decode-retry loop stampedes [spriteGates] while
     * the sheet is still in backoff.
     */
    suspend fun frame(positionMs: Long): Bitmap? = withContext(Dispatchers.IO) {
        ensureIndex()
        val cue = cueAt(cues, positionMs)
        if (cue != null) {
            val bitmap = crop(cue)
            // Same contract as warmAround: neighbors only after a real plate.
            if (thumbnailShouldPrefetchNeighbors(bitmap != null)) {
                warmNeighborsAsync(positionMs)
            }
            // A dead sprite sheet must not leave the bubble empty: fall through.
            bitmap?.let { return@withContext it }
        }
        localFrame(positionMs) ?: remoteFrame(positionMs)
    }

    /** Prefetch the VTT index and the first still so scrub starts warm. */
    suspend fun warm() = withContext(Dispatchers.IO) {
        ensureIndex()
        val first = cues.firstOrNull() ?: return@withContext
        crop(first)
        warmNeighborsAsync(first.startMs)
    }

    /**
     * Prefetch the cue under [positionMs] (or the first cue) so a mid-episode
     * scrub does not wait on a cold sprite when the finger lands.
     *
     * @return true only when a cue plate was cropped after a settled index.
     * VTT backoff / empty cues / sprite miss return false so callers keep the
     * playhead/drag warm stamp pending and retry.
     */
    suspend fun warmAround(positionMs: Long): Boolean = withContext(Dispatchers.IO) {
        ensureIndex()
        val cue = cueAt(cues, positionMs.coerceAtLeast(0L))
            ?: cues.firstOrNull()
            ?: return@withContext false
        if (crop(cue) == null) return@withContext false
        warmNeighborsAsync(positionMs.coerceAtLeast(cue.startMs))
        true
    }

    /** Live cue span for adaptive scrub buckets, or null when cold. */
    fun activeCueSpanMs(positionMs: Long): Long? = cueSpanMs(cues, positionMs)

    /** Cue start under the finger — SeekPreview keys plates on this, not a grid snap. */
    fun activeCueStartMs(positionMs: Long): Long? = cueAt(cues, positionMs)?.startMs

    fun hasIndex(): Boolean = indexed && cues.isNotEmpty()

    /** Bumps when the VTT index finishes parsing (including empty/miss settle). */
    fun indexGeneration(): Long = ledgerGen.get()

    /**
     * True once [ensureIndex] has settled — even when there is no track or
     * zero cues — so Compose poll loops do not spin forever.
     */
    fun isIndexed(): Boolean = indexed

    fun release() {
        warmScope.cancel()
        runCatching { remoteRetriever?.release() }
        remoteRetriever = null
    }

    /**
     * Frame straight from the media when the provider shipped no storyboard.
     *
     * Works for ordinary progressive and HLS sources (the retriever uses the
     * platform demuxer). Obfuscated pipelines — PNG strip, XOR, Gotaku, Flix
     * mask — cannot be opened by the platform, so the first failure disables
     * the path for this source instead of retrying on every scrub tick.
     */
    private suspend fun remoteFrame(positionMs: Long): Bitmap? {
        val url = mediaUrl ?: return engineFrame(positionMs)
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return engineFrame(positionMs)
        }
        if (remoteCoolingDown()) return engineFrame(positionMs)
        val bucket = positionMs.coerceAtLeast(0L) / 10_000L
        remoteFrames.get(bucket)?.let { return it }
        val direct = withContext(Dispatchers.IO) {
            val gate = remoteGates.getOrPut(bucket) { Any() }
            synchronized(gate) {
                remoteFrames.get(bucket)?.let { return@synchronized it }
                if (remoteCoolingDown()) return@synchronized null
                val retriever = remoteRetriever ?: buildRemoteRetriever(url)?.also {
                    remoteRetriever = it
                } ?: run {
                    noteRemoteMiss()
                    return@synchronized null
                }
                val frame = runCatching {
                    retriever.getFrameAtTime(
                        positionMs.coerceAtLeast(0L) * 1_000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    )
                }.getOrNull()
                if (frame == null) {
                    // The retriever may be pinned to a stream that was not ready
                    // yet; drop it so the next attempt starts clean.
                    runCatching { retriever.release() }
                    remoteRetriever = null
                    noteRemoteMiss()
                    return@synchronized null
                }
                remoteMissDelayMs = 2_000L
                remoteMissUntilMs = 0L
                val scaled = scaleFrame(frame)
                remoteFrames.put(bucket, scaled)
                scaled
            }
        }
        return direct ?: engineFrame(positionMs)
    }

    private fun remoteCoolingDown(): Boolean =
        android.os.SystemClock.elapsedRealtime() < remoteMissUntilMs

    /** Back off per miss instead of turning the preview off for the session. */
    private fun noteRemoteMiss() {
        val delay = remoteMissDelayMs
        remoteMissUntilMs = android.os.SystemClock.elapsedRealtime() + delay
        remoteMissDelayMs = (delay * 2L).coerceAtMost(30_000L)
    }

    /**
     * Providers that transform their bytes cannot be opened by the platform
     * demuxer. [PreviewFrameEngine] renders through the app's own pipeline, so
     * the scrub still gets a real frame instead of an empty bubble.
     */
    private suspend fun engineFrame(positionMs: Long): Bitmap? {
        val engine = previewEngine ?: return null
        val bucket = positionMs.coerceAtLeast(0L) / 10_000L
        remoteFrames.get(bucket)?.let { return it }
        val bitmap = runCatching { engine.frame(positionMs) }.getOrNull() ?: return null
        val scaled = scaleFrame(bitmap)
        remoteFrames.put(bucket, scaled)
        return scaled
    }

    private fun buildRemoteRetriever(url: String): MediaMetadataRetriever? = runCatching {
        MediaMetadataRetriever().apply {
            if (mediaHeaders.isEmpty()) {
                setDataSource(url)
            } else {
                setDataSource(url, mediaHeaders)
            }
        }
    }.getOrNull()

    private fun scaleFrame(frame: Bitmap): Bitmap = if (frame.width > 320) {
        val height = (320f / frame.width * frame.height).toInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(frame, 320, height, true)
    } else {
        frame
    }

    /** Soft-prefetch adjacent sprite sheets after the current frame is already returned. */
    private fun warmNeighborsAsync(positionMs: Long) {
        val urls = thumbnailNeighborSpriteUrls(cues, positionMs)
        if (urls.isEmpty()) return
        warmScope.launch {
            for (url in urls) {
                if (sprites.get(url) != null) continue
                if (spriteMissCooling(url)) continue
                loadSprite(url)
            }
        }
    }

    private fun spriteMissCooling(url: String): Boolean {
        val until = spriteMissUntilMs[url] ?: return false
        return thumbnailSpriteMissStillCooling(
            nowMs = android.os.SystemClock.elapsedRealtime(),
            retryAtMs = until,
        )
    }

    private fun markSpriteMiss(url: String) {
        val previous = spriteMissDelayMs[url] ?: 2_000L
        val delay = thumbnailSpriteMissBackoffMs(previous)
        spriteMissUntilMs[url] = android.os.SystemClock.elapsedRealtime() + previous
        spriteMissDelayMs[url] = delay
    }

    private fun clearSpriteMiss(url: String) {
        spriteMissUntilMs.remove(url)
        spriteMissDelayMs.remove(url)
    }

    private suspend fun ensureIndex() {
        if (indexed) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now < retryAtMs) return
        gate.withLock {
            if (indexed) return
            if (android.os.SystemClock.elapsedRealtime() < retryAtMs) return
            val source = track ?: run {
                indexed = true
                ledgerGen.incrementAndGet()
                return
            }
            val text = fetchText(source.url, source.headers)
            if (text == null) {
                val delay = retryDelayMs
                retryAtMs = android.os.SystemClock.elapsedRealtime() + delay
                retryDelayMs = (delay * 2L).coerceAtMost(8_000L)
                return
            }
            cues = parseThumbnailVtt(text, source.url)
            indexed = true
            retryDelayMs = 2_000L
            ledgerGen.incrementAndGet()
        }
    }

    private fun crop(cue: ThumbnailCue): Bitmap? {
        val sprite = sprites.get(cue.spriteUrl) ?: loadSprite(cue.spriteUrl) ?: return null
        if (cue.w <= 0 || cue.h <= 0) return sprite.bitmap
        val sample = sprite.sample.coerceAtLeast(1)
        val x = (cue.x / sample).coerceIn(0, (sprite.bitmap.width - 1).coerceAtLeast(0))
        val y = (cue.y / sample).coerceIn(0, (sprite.bitmap.height - 1).coerceAtLeast(0))
        val w = (cue.w / sample).coerceAtMost(sprite.bitmap.width - x).coerceAtLeast(1)
        val h = (cue.h / sample).coerceAtMost(sprite.bitmap.height - y).coerceAtLeast(1)
        val key = thumbnailCropCacheKey(cue.spriteUrl, x, y, w, h, sample)
        crops.get(key)?.let { return it }
        val cropped = runCatching { Bitmap.createBitmap(sprite.bitmap, x, y, w, h) }.getOrNull()
            ?: return null
        crops.put(key, cropped)
        return cropped
    }

    private fun loadSprite(url: String): Sprite? {
        sprites.get(url)?.let { return it }
        if (spriteMissCooling(url)) return null
        val lock = spriteGates.getOrPut(url) { Any() }
        synchronized(lock) {
            sprites.get(url)?.let { return it }
            if (spriteMissCooling(url)) return null
            val bytes = fetchBytes(url, track?.headers.orEmpty())
            if (bytes == null) {
                markSpriteMiss(url)
                return null
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                markSpriteMiss(url)
                return null
            }
            var sample = 1
            while (bounds.outWidth / sample > 1280 || bounds.outHeight / sample > 1280) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            if (bitmap == null) {
                markSpriteMiss(url)
                return null
            }
            clearSpriteMiss(url)
            val sprite = Sprite(bitmap, sample)
            sprites.put(url, sprite)
            return sprite
        }
    }

    /** One nearby keyframe for a local file. Network streams are left alone. */
    private fun localFrame(positionMs: Long): Bitmap? {
        val url = mediaUrl ?: return null
        if (!url.startsWith("file:") && !url.startsWith("content:")) return null
        val bucket = positionMs.coerceAtLeast(0L) / 5_000L
        localFrames.get(bucket)?.let { return it }
        val retriever = MediaMetadataRetriever()
        val frame = try {
            if (url.startsWith("content:")) {
                retriever.setDataSource(app, Uri.parse(url))
            } else {
                retriever.setDataSource(url.removePrefix("file://"))
            }
            retriever.getFrameAtTime(
                positionMs.coerceAtLeast(0L) * 1_000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            )
        } catch (_: RuntimeException) {
            null
        } finally {
            runCatching { retriever.release() }
        } ?: return null
        val scaled = if (frame.width > 320) {
            val height = (320f / frame.width * frame.height).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(frame, 320, height, true)
        } else {
            frame
        }
        localFrames.put(bucket, scaled)
        return scaled
    }

    private fun fetchText(url: String, headers: Map<String, String>): String? {
        val bytes = fetchBytes(url, headers, limit = 1_000_000) ?: return null
        return runCatching { bytes.toString(Charsets.UTF_8) }.getOrNull()
    }

    private fun fetchBytes(url: String, headers: Map<String, String>, limit: Int = 8_000_000): ByteArray? {
        val request = Request.Builder().url(url).apply {
            headers.forEach { (name, value) ->
                if (name.isNotBlank() && value.isNotBlank()) header(name, value)
            }
        }.build()
        return try {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body ?: return null
                val stream = body.byteStream()
                val buffer = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = stream.read(chunk)
                    if (read < 0) break
                    total += read
                    if (total > limit) return null
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            }
        } catch (_: Exception) {
            null
        }
    }

    private data class Sprite(val bitmap: Bitmap, val sample: Int)

    private companion object {
        val http: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}

/**
 * Neighbor sprite prefetch after [ThumbnailLoader.frame] / warmAround.
 * Misses (and the 48ms SeekPreview decode-retry loop) must not enqueue
 * warmNeighborsAsync — that stampedes [spriteGates] during backoff.
 */
internal fun thumbnailShouldPrefetchNeighbors(cropHit: Boolean): Boolean = cropHit

/** True while a sprite miss is still inside its backoff window. */
internal fun thumbnailSpriteMissStillCooling(nowMs: Long, retryAtMs: Long): Boolean =
    nowMs < retryAtMs

/**
 * Next sprite-miss delay after [previousDelayMs]. Caps at 8s so a dead sheet
 * is not hammered by the 200ms playhead / 48ms drag warm loops.
 */
internal fun thumbnailSpriteMissBackoffMs(
    previousDelayMs: Long,
    maxDelayMs: Long = 8_000L,
): Long = (previousDelayMs.coerceAtLeast(1L) * 2L).coerceAtMost(maxDelayMs.coerceAtLeast(1L))
