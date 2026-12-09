// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.ui.player.gesture.PreviewFrameGeometry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Grabs a still at an arbitrary position through the same data-source chain the
 * live player uses, so providers whose bytes are transformed before playback
 * (PNG strip, XOR, Gotaku, Flix mask, Nexus tokens) can still show a scrub
 * preview. The platform demuxer cannot open those streams; ExoPlayer can.
 *
 * One muted, video-only player renders into an [ImageReader] surface. It is
 * created lazily by the caller (only when no storyboard exists), never plays
 * audio, and is released with the episode.
 */
@UnstableApi
internal class PreviewFrameEngine(context: Context) {

    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val pipeline = PlaybackPipeline(ownsVault = false)
    private val trackSelector = DefaultTrackSelector(appContext).apply {
        parameters = buildUponParameters()
            .setMaxVideoSize(PREVIEW_MAX_WIDTH, PREVIEW_MAX_HEIGHT)
            .setForceHighestSupportedBitrate(false)
            .build()
    }
    private val reader = ImageReader.newInstance(
        PREVIEW_MAX_WIDTH,
        PREVIEW_MAX_HEIGHT,
        PixelFormat.RGBA_8888,
        2,
    )
    private val player: ExoPlayer = ExoPlayer.Builder(appContext)
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(pipeline.strip)
                .setLoadErrorHandlingPolicy(FastFailLoadPolicy()),
        )
        .setTrackSelector(trackSelector)
        .setHandleAudioBecomingNoisy(false)
        .setWakeMode(C.WAKE_MODE_NONE)
        .build()
        .apply {
            volume = 0f
            playWhenReady = false
            setVideoSurface(reader.surface)
        }

    @Volatile private var released = false
    @Volatile private var armedUrl: String? = null
    @Volatile private var frameLatch: CountDownLatch? = null
    private val frameGate = Mutex()

    private val listener = object : Player.Listener {
        override fun onRenderedFirstFrame() {
            frameLatch?.countDown()
        }

        override fun onPlayerError(error: PlaybackException) {
            frameLatch?.countDown()
        }
    }

    init {
        player.addListener(listener)
    }

    /** Point the engine at [source]. Re-arming the same URL is a no-op. */
    fun arm(source: PlayableSource) {
        if (released) return
        val url = source.url.trim()
        if (url.isEmpty() || url == armedUrl) return
        runOnMain {
            if (released) return@runOnMain
            armedUrl = url
            pipeline.apply(source)
            val item = MediaItem.Builder()
                .setUri(url)
                .setMediaId("preview:${url.hashCode()}")
                .apply {
                    if (
                        source.hls ||
                        url.contains(".m3u8", ignoreCase = true) ||
                        source.gotakuObf != null
                    ) {
                        setMimeType(MimeTypes.APPLICATION_M3U8)
                    }
                }
                .build()
            player.setMediaItem(item, 0L)
            player.prepare()
            player.playWhenReady = false
        }
    }

    /**
     * Decode one still at [positionMs]. Returns null on timeout or when the
     * source cannot be rendered, so callers keep the time bubble.
     *
     * Decodes are serialised: a fast scrub fires several requests at once, and
     * they used to overwrite the single [frameLatch], so every one but the last
     * waited out the full timeout and showed an empty bubble.
     */
    suspend fun frame(positionMs: Long): Bitmap? = frameGate.withLock {
        kotlinx.coroutines.withContext(
            kotlinx.coroutines.Dispatchers.IO,
        ) {
            if (released) return@withContext null
            val latch = CountDownLatch(1)
            frameLatch = latch
            val target = positionMs.coerceAtLeast(0L)
            main.post {
                if (released) {
                    latch.countDown()
                    return@post
                }
                runCatching {
                    if (player.playbackState == Player.STATE_IDLE) player.prepare()
                    player.seekTo(target)
                    player.playWhenReady = true
                }.onFailure { latch.countDown() }
            }
            val rendered = runCatching {
                latch.await(FRAME_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            }.getOrDefault(false)
            main.post { runCatching { player.playWhenReady = false } }
            frameLatch = null
            if (!rendered) return@withContext null
            readLatestImage()
        }
    }

    /**
     * Buffer the first frame before the user scrubs, so the very first preview
     * does not pay playlist + segment + decoder start-up.
     */
    fun warm(positionMs: Long) {
        if (released) return
        runOnMain {
            if (released) return@runOnMain
            runCatching {
                if (player.playbackState == Player.STATE_IDLE) player.prepare()
                player.seekTo(positionMs.coerceAtLeast(0L))
                player.playWhenReady = true
            }
        }
    }

    private fun readLatestImage(): Bitmap? {
        var image = runCatching { reader.acquireLatestImage() }.getOrNull()
        var attempts = 0
        while (image == null && attempts < 8 && !released) {
            Thread.sleep(40L)
            image = runCatching { reader.acquireLatestImage() }.getOrNull()
            attempts++
        }
        val decoded = image ?: return null
        return try {
            imageToBitmap(decoded)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { decoded.close() }
        }
    }

    /**
     * Copy the plane into a bitmap.
     *
     * Never hand the plane buffer straight to [Bitmap.copyPixelsFromBuffer]:
     * it is a memory-mapped buffer and the copy is a native `memcpy` that
     * checks nothing. A short plane, or one the reader invalidated mid-copy,
     * reads past the mapping and the process dies with SIGSEGV inside
     * `Bitmap_copyPixelsFromBuffer` — which is exactly what a scrub used to
     * trigger. Validate the geometry, copy into a buffer we own, then let the
     * bitmap read that.
     */
    private fun imageToBitmap(image: Image): Bitmap? = synchronized(imageLock) {
        val plane = image.planes.firstOrNull() ?: return null
        val source = plane.buffer
        // Tight planes only: the reader can report a capacity larger than the
        // region it mapped, and the copy is a native memmove that faults past
        // the mapping instead of throwing. A skipped preview beats a crash.
        val needed = PreviewFrameGeometry.tightFrameBytes(
            image.width,
            image.height,
            plane.rowStride,
            plane.pixelStride,
        ) ?: return null
        if (!PreviewFrameGeometry.fits(source.capacity(), source.remaining(), needed)) return null
        val owned = java.nio.ByteBuffer.allocateDirect(needed)
        runCatching {
            val copy = source.duplicate()
            copy.rewind()
            copy.limit(needed)
            owned.put(copy)
        }.onFailure { return null }
        owned.rewind()
        val raw = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888)
        raw.copyPixelsFromBuffer(owned)
        return raw
    }

    private val imageLock = Any()

    fun release() {
        if (released) return
        released = true
        frameLatch?.countDown()
        runOnMain {
            runCatching { player.release() }
            // The copy holds the image lock, so a released episode cannot free
            // the mapped buffer under a running decode.
            synchronized(imageLock) { runCatching { reader.close() } }
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }

    private companion object {
        const val PREVIEW_MAX_WIDTH = 480
        const val PREVIEW_MAX_HEIGHT = 270
        const val FRAME_TIMEOUT_MS = 4_000L
    }
}
