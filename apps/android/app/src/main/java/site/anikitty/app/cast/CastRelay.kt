// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.PowerManager
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.okhttp.OkHttpDataSource
import site.anikitty.app.data.servers.AnipmXorDataSource
import site.anikitty.app.data.servers.FlixUnwrap
import site.anikitty.app.data.servers.FlixUnwrapDataSource
import site.anikitty.app.data.servers.GotakuObfDataSource
import site.anikitty.app.data.servers.NexusTokenVault
import site.anikitty.app.data.servers.NexusVaultLane
import site.anikitty.app.data.servers.PlaybackHttp
import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.data.servers.SubtitleTrack
import site.anikitty.app.data.servers.SegmentStripDataSource
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.net.URLDecoder
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

data class RelaySubtitle(
    val url: String,
    val label: String,
    val language: String?,
)

data class RelayPlayback(
    val url: String,
    val mimeType: String,
    val subtitles: List<RelaySubtitle>,
    /** Playlist bytes to serve on `/play` once the receiver is actually loaded. */
    val playlist: ByteArray?,
    /** Upstream URLs this playback may fetch. Kept off the live allowlist until publish. */
    val allowed: Set<String>,
)

/** Upstream HLS body cached during Connecting warm — before LAN rewrite. */
internal data class WarmPlaylistCache(
    val sourceUrl: String,
    val heightKey: Int,
    val text: String,
    val baseUrl: String,
    val pack: String?,
)

private data class RawPlaylist(
    val text: String,
    val baseUrl: String,
    val pack: String?,
)

/**
 * The Chromecast fetches the stream itself and cannot send Referer headers or
 * unwrap Gotaku / disguised segments. This serves a clean copy from the phone
 * on the same Wi-Fi, using the same request path as local playback.
 *
 * Child playlists and segments are addressed in the path. The Cast receiver
 * drops a `?u=` query on playlist URIs, so a query-shaped proxy never reaches
 * the CDN the phone scraped.
 */
@OptIn(UnstableApi::class)
class CastRelay(context: Context) {
    private val appContext = context.applicationContext
    private val stripBytes = AtomicInteger(SegmentStripDataSource.DEFAULT_STRIP_BYTES)
    private val pngXor = AtomicBoolean(false)
    private val obf = AtomicReference(null as site.anikitty.app.data.servers.GotakuObf?)
    private val httpFactory: OkHttpDataSource.Factory =
        PlaybackHttp.castFactory(emptyMap(), DEFAULT_UA)
    private val flix = AtomicReference(null as FlixUnwrap?)
    private val gotakuFactory = GotakuObfDataSource.Factory(httpFactory, obf)
    private val flixFactory = FlixUnwrapDataSource.Factory(gotakuFactory, flix)
    private val anipmXorFactory = AnipmXorDataSource.Factory(flixFactory, pngXor)
    private val factory = SegmentStripDataSource.Factory(anipmXorFactory, stripBytes = stripBytes)

    private val allowLock = Any()
    /** URLs the receiver is playing now, plus the previous load so a switch does not 403. */
    private var liveAllowed = emptySet<String>()
    private var priorAllowed = emptySet<String>()
    private val collecting = ThreadLocal<MutableSet<String>>()
    private var pool = newPool()
    @Volatile private var source: PlayableSource? = null
    /** Picture height ceiling from the glass Quality chip. Null / 0 = Auto. */
    @Volatile private var maxVideoHeight: Int? = null
    @Volatile private var cachedPlaylist: ByteArray? = null
    /**
     * Upstream masters cached for Connecting warm, mid-cast Sources/Quality
     * switch, and Race STANDBY — MRU list capped at [CAST_WARM_SLOT_CAP] so
     * standby prefetch cannot evict a pending switch (or the reverse).
     */
    private val warmLock = Any()
    private var warmSlots: List<WarmPlaylistCache> = emptyList()
    /**
     * Unwrapped lead segment / MAP bodies for SoftReplace — TV paints from
     * RAM (or ShadowStandbyPrefetch disk) instead of cold CDN segment TTFB.
     */
    private val segmentWarmLock = Any()
    private var segmentWarmSlots: List<WarmSegmentBody> = emptyList()
    /**
     * Armed muted-window / path-height hot-lead URLs. When non-empty,
     * [putSegmentWarm] / [serveBuffered] must not absorb CDN bodies outside
     * this fence, [serveCachedSegment] must not rehydrate ShadowStandby disk
     * outside it, and [presentPlaylist] clips the media m3u8 so only this
     * hot-lead set reaches Cast. SoftReplace only exposes the keep fence.
     */
    private var segmentWarmKeepFence: List<String> = emptyList()
    /**
     * Trailing / taller segment identities SoftReplace already dropped.
     * [allow] / [publish] must not re-admit these onto the TV or phone CDN
     * path — belt-and-suspenders under [presentPlaylist] keep-fence clip.
     * Cleared for URLs that re-enter the hot-lead keep set.
     */
    private var segmentWarmDenyFence: List<String> = emptyList()
    /** "ts" or "fmp4" only when the playlist proves it. Null lets the receiver sniff. */
    @Volatile var segmentPack: String? = null
        private set
    @Volatile private var running = false
    private var server: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var port = 0
    private var wifiLock: WifiManager.WifiLock? = null
    private var multicast: WifiManager.MulticastLock? = null
    private var wakeLock: PowerManager.WakeLock? = null

    /**
     * Bind UA / headers / unwrap factories before Cast session is Ready so
     * [prepare] does not pay that setup on the critical handoff path.
     * Safe to call repeatedly; does not open the LAN relay socket.
     */
    fun bindTransport(next: PlayableSource, maxHeight: Int? = null) {
        source = next
        maxVideoHeight = maxHeight?.takeIf { it > 0 }
        httpFactory.setUserAgent(
            next.headers.entries.firstOrNull { it.key.equals("User-Agent", true) }?.value
                ?: DEFAULT_UA,
        )
        httpFactory.setDefaultRequestProperties(
            site.anikitty.app.data.servers.playbackHeaders(next.headers),
        )
        gotakuFactory.updateObf(next.gotakuObf)
        obf.set(next.gotakuObf)
        flixFactory.update(next.flix)
        flix.set(next.flix)
        anipmXorFactory.setEnabled(next.pngXor)
        pngXor.set(next.pngXor)
        // CAST-lane vault — isolated from phone PlaybackPipeline.apply.
        if (next.nexus != null ||
            next.url.contains("anime.nexus", ignoreCase = true) ||
            next.url.contains("cdn.nexus", ignoreCase = true) ||
            next.url.contains("anime.delivery", ignoreCase = true)
        ) {
            NexusTokenVault.applyFromSource(next, NexusVaultLane.CAST)
        } else {
            NexusTokenVault.clear(NexusVaultLane.CAST)
        }
        val strip = when {
            next.pngXor -> 0
            next.gotakuObf != null || next.flix != null -> next.stripBytes.coerceAtLeast(0)
            next.stripBytes > 0 -> next.stripBytes
            else -> SegmentStripDataSource.DEFAULT_STRIP_BYTES
        }
        stripBytes.set(strip)
    }

    /**
     * Download the upstream HLS master while Cast is still Connecting —
     * primes DNS/TLS/CDN auth and caches the Quality-capped playlist body so
     * [prepare] skips a second CDN round-trip. Does not start the LAN relay
     * (rewrite needs a live port).
     */
    fun warmUpstream(next: PlayableSource, maxHeight: Int? = null): Boolean {
        bindTransport(next, maxHeight)
        return cacheUpstreamPlaylist(next, maxHeight)
    }

    /**
     * Mid-cast Sources / Quality switch: download [next]'s master into the warm
     * cache with an ephemeral OkHttp stack. Never touches live unwrap factories,
     * [source], [maxVideoHeight], or [segmentPack] — the settled TV stream keeps
     * playing with its own transport until [prepare] binds the next item.
     */
    fun prefetchUpstream(next: PlayableSource, maxHeight: Int? = null): Boolean {
        // Gotaku / Flix unwrap the playlist itself — need live factories.
        // pngXor only mutates segment bodies (Papa / ani.pm BYTERANGE); the
        // master text is clear HLS, so ephemeral prefetch is safe.
        if (next.gotakuObf != null || next.flix != null) return false
        val heightKey = castWarmHeightKey(maxHeight)
        val existing = findWarm(next.url)
        if (existing != null) {
            if (existing.heightKey != heightKey) {
                putWarm(existing.copy(heightKey = heightKey))
            } else {
                // Touch MRU so a later STANDBY insert cannot age out a hot switch.
                putWarm(existing)
            }
            return true
        }
        val fetched = fetchPlaylistRawEphemeral(next) ?: return false
        putWarm(
            WarmPlaylistCache(
                sourceUrl = next.url,
                heightKey = heightKey,
                text = fetched.text,
                baseUrl = fetched.baseUrl,
                pack = fetched.pack,
            ),
        )
        return true
    }

    /**
     * Confirm the warm HLS body is still in a slot and MRU-touch it.
     * Returns false when helper [warmKeys] outlived the relay body — callers
     * must drop the stale key and fall through to prefetch/warm.
     *
     * SoftReplace path-ceiling drop: when [heightKey] is tighter than the
     * stamped slot key, retag in place — raw master stays uncapped;
     * [presentPlaylist] applies the new ceiling. Callers must also
     * [retargetLeadSegmentsOnPathHeightDrop] so lead TS/fMP4 match the clamp.
     */
    fun touchWarm(url: String, heightKey: Int): Boolean {
        val existing = findWarm(url) ?: return false
        if (existing.text.isBlank()) return false
        if (existing.heightKey != heightKey) {
            putWarm(existing.copy(heightKey = heightKey))
        } else {
            putWarm(existing)
        }
        return true
    }

    /**
     * Prefetch MAP + playhead-aligned media segments for a warm playlist URL so
     * SoftReplace prepare-hit paints without CDN segment TTFB. Prefers
     * ShadowStandbyPrefetch disk bytes when present, else CDN via the cast unwrap
     * stack. [playheadMs]/[spanMs] stream the muted shadow window by sequence.
     */
    fun warmLeadSegmentsFor(
        url: String,
        maxHeight: Int? = null,
        playheadMs: Long = 0L,
        spanMs: Long = 0L,
    ): Int {
        val warm = findWarm(url) ?: return 0
        return warmLeadSegments(warm.text, warm.baseUrl, maxHeight, playheadMs, spanMs)
    }

    /**
     * SoftReplace path-height drop: after warm-key retag 1080→480, drop
     * taller-variant lead bodies (RAM + allowlist + ShadowStandby disk), arm
     * the keep fence so CDN/[serveBuffered] cannot re-absorb taller leftovers,
     * and re-warm MAP + playhead span under the tighter preferred variant.
     * [spanMs] is the muted ShadowStandby buffered window — stream that
     * media-sequence range (not just the thin playhead lead). Media-only
     * playlists share segment URLs — warm-touch only.
     */
    fun retargetLeadSegmentsOnPathHeightDrop(
        url: String,
        fromHeightKey: Int,
        maxHeight: Int? = null,
        playheadMs: Long = 0L,
        spanMs: Long = 0L,
    ): Int {
        val toKey = castWarmHeightKey(maxHeight)
        if (!castSegmentWarmShouldRetargetOnPathHeightDrop(fromHeightKey, toKey)) return 0
        val warm = findWarm(url) ?: return 0
        if (!castSegmentWarmNeedsVariantRetarget(warm.text)) {
            return warmLeadSegments(warm.text, warm.baseUrl, maxHeight, playheadMs, spanMs)
        }
        val leads = resolvePlayheadLeadUrls(
            text = warm.text,
            baseUrl = warm.baseUrl,
            maxHeight = maxHeight,
            playheadMs = playheadMs,
            spanMs = spanMs,
        )
        if (leads.isEmpty()) return 0
        // Same keep fence as muted-window roll: drop taller leftovers from RAM /
        // allowlist / ShadowStandby disk and refuse later CDN absorb outside leads.
        fenceTrailingSegmentWarm(leads)
        return warmLeadSegmentBodies(leads)
    }

    /** True when [url] already has unwrapped lead bytes in a segment warm slot. */
    fun touchSegmentWarm(url: String): Boolean {
        val hit = findSegmentWarm(url) ?: return false
        putSegmentWarm(hit)
        return true
    }

    fun segmentWarmCount(): Int = synchronized(segmentWarmLock) { segmentWarmSlots.size }

    private fun findWarm(url: String): WarmPlaylistCache? =
        synchronized(warmLock) {
            castWarmSlotFind(
                slots = warmSlots,
                url = url,
                urlOf = { it.sourceUrl },
                usable = { it.text.isNotBlank() },
            )
        }

    private fun putWarm(entry: WarmPlaylistCache) {
        synchronized(warmLock) {
            warmSlots = castWarmSlotPut(
                slots = warmSlots,
                entry = entry,
                urlOf = { it.sourceUrl },
            )
        }
    }

    private fun findSegmentWarm(url: String): WarmSegmentBody? =
        synchronized(segmentWarmLock) {
            segmentWarmSlots.firstOrNull {
                castSegmentWarmMatches(it.sourceUrl, url) && it.body.isNotEmpty()
            }
        }

    private fun putSegmentWarm(entry: WarmSegmentBody) {
        if (entry.sourceUrl.isBlank() || entry.body.isEmpty()) return
        synchronized(segmentWarmLock) {
            // Armed keep fence: SoftReplace must not re-warm trailing URLs into
            // RAM via serveBuffered / CDN (deny fence also blocks allow()).
            if (!castSegmentWarmMayAbsorb(entry.sourceUrl, segmentWarmKeepFence)) return
            val without = segmentWarmSlots.filterNot {
                castSegmentWarmMatches(it.sourceUrl, entry.sourceUrl)
            }
            segmentWarmSlots = (listOf(entry) + without).take(CAST_SEGMENT_WARM_CAP.coerceAtLeast(1))
        }
    }

    /**
     * Resolve media playlist (follow Quality-capped variant when needed), then
     * cache MAP + playhead-aligned media segment bodies into [segmentWarmSlots].
     * Muted-window rolls ([spanMs] > 0) evict trailing obsolete bodies first —
     * RAM, ShadowStandby disk, and allowlist — so SoftReplace cannot paint
     * MAP/TS/fMP4 behind the new playhead via [serveCachedSegment] rehydrate.
     */
    private fun warmLeadSegments(
        text: String,
        baseUrl: String,
        maxHeight: Int?,
        playheadMs: Long,
        spanMs: Long,
    ): Int {
        val leads = resolvePlayheadLeadUrls(text, baseUrl, maxHeight, playheadMs, spanMs)
        if (leads.isEmpty()) return 0
        if (castSegmentWarmShouldEvictTrailingOnSpan(spanMs)) {
            fenceTrailingSegmentWarm(leads)
        }
        return warmLeadSegmentBodies(leads)
    }

    /**
     * Drop warm bodies outside [leads] from RAM, arm the keep fence so
     * [putSegmentWarm] / [serveBuffered] refuse CDN absorb of trailing URLs
     * and [presentPlaylist] omits them from the Cast m3u8, extend the deny
     * fence so [allow] cannot re-admit them, strip them from the live/prior
     * allowlist, and remove ShadowStandby disk resources. Used by muted-window
     * roll-forward and SoftReplace path-height retarget alike.
     */
    private fun fenceTrailingSegmentWarm(leads: List<String>) {
        val dropUrls = synchronized(segmentWarmLock) {
            val trailing = castSegmentWarmSlotsDroppedTrailing(segmentWarmSlots, leads)
            segmentWarmSlots = castSegmentWarmSlotsEvictTrailing(segmentWarmSlots, leads)
            segmentWarmKeepFence = leads
            val urls = trailing.map { it.sourceUrl }
            segmentWarmDenyFence = castAllowlistExtendDenyFence(
                denyFence = segmentWarmDenyFence,
                dropUrls = urls,
                keepUrls = leads,
            )
            urls
        }
        if (dropUrls.isEmpty()) return
        synchronized(allowLock) {
            liveAllowed = castAllowlistDropTrailing(liveAllowed, dropUrls)
            priorAllowed = castAllowlistDropTrailing(priorAllowed, dropUrls)
        }
        shadowStandbyRemoveCached(appContext, dropUrls)
    }

    /** Preferred-variant media playlist → MAP + playhead-aligned segment URLs. */
    private fun resolvePlayheadLeadUrls(
        text: String,
        baseUrl: String,
        maxHeight: Int?,
        playheadMs: Long,
        spanMs: Long,
    ): List<String> {
        var mediaText = text
        var mediaBase = baseUrl
        if (text.contains("#EXT-X-STREAM-INF", ignoreCase = true)) {
            val variant = castRelayPreferredVariantUri(text, baseUrl, maxHeight) ?: return emptyList()
            val nested = fetchText(variant) ?: return emptyList()
            allow(variant)
            mediaText = nested
            mediaBase = variant
        }
        return castRelayPlayheadSegmentUrls(
            playlistText = mediaText,
            baseUrl = mediaBase,
            playheadMs = playheadMs.coerceAtLeast(0L),
            spanMs = spanMs.coerceAtLeast(0L),
        )
    }

    /** Pull / absorb [leads] into segment warm slots (ShadowStandby preferred). */
    private fun warmLeadSegmentBodies(leads: List<String>): Int {
        if (leads.isEmpty()) return 0
        // Intentional hot-lead fill: when a keep fence is already armed (prior
        // muted roll / path-height retarget), retarget keep + clear deny for
        // [leads] so the new playhead span can enter SoftReplace / allowlist
        // without reopening trailing CDN absorb for URLs outside this set.
        synchronized(segmentWarmLock) {
            if (segmentWarmKeepFence.isNotEmpty()) {
                segmentWarmKeepFence = leads
                segmentWarmDenyFence = castAllowlistExtendDenyFence(
                    denyFence = segmentWarmDenyFence,
                    dropUrls = emptyList(),
                    keepUrls = leads,
                )
            }
        }
        var warmed = 0
        for (segUrl in leads) {
            if (findSegmentWarm(segUrl) != null) {
                touchSegmentWarm(segUrl)
                allow(segUrl)
                warmed++
                continue
            }
            val fromShadow = shadowStandbyCachedBytes(appContext, segUrl)
            val raw = fromShadow ?: readBytes(segUrl) ?: continue
            val media = castRelayUnwrapSegment(raw)
            if (media.isEmpty() || media.size > CAST_SEGMENT_WARM_MAX_BYTES) continue
            putSegmentWarm(WarmSegmentBody(sourceUrl = segUrl, body = media))
            allow(segUrl)
            warmed++
        }
        return warmed
    }

    /** Serve a warm / ShadowStandby hit; null means fall through to CDN. */
    private fun serveCachedSegment(
        client: Socket,
        url: String,
        position: Long,
        headOnly: Boolean,
    ): Boolean {
        val warm = findSegmentWarm(url)
        val body = when {
            warm != null -> {
                putSegmentWarm(warm)
                warm.body
            }
            else -> {
                // Muted-window roll fences disk rehydrate to the hot lead so
                // SoftReplace cannot resurrect trailing MAP/TS into warm slots.
                val fence = synchronized(segmentWarmLock) { segmentWarmKeepFence }
                if (!castSegmentWarmMayRehydrateFromDisk(url, fence)) return false
                val shadow = shadowStandbyCachedBytes(appContext, url) ?: return false
                val media = castRelayUnwrapSegment(shadow)
                if (media.isEmpty() || media.size > CAST_SEGMENT_WARM_MAX_BYTES) return false
                putSegmentWarm(WarmSegmentBody(sourceUrl = url, body = media))
                media
            }
        }
        writeSlice(
            client,
            body,
            castRelayUnwrappedType(body, url, segmentPack),
            position.coerceAtLeast(0L),
            headOnly,
        )
        return true
    }

    private fun cacheUpstreamPlaylist(next: PlayableSource, maxHeight: Int?): Boolean {
        val heightKey = castWarmHeightKey(maxHeight)
        val existing = findWarm(next.url)
        // Raw master is uncapped — height only tags which Quality chip this warm
        // is for. Same URL reuses the CDN body; presentPlaylist caps at prepare.
        if (existing != null) {
            if (existing.heightKey != heightKey) {
                putWarm(existing.copy(heightKey = heightKey))
            } else {
                putWarm(existing)
            }
            segmentPack = existing.pack
            return true
        }
        val fetched = fetchPlaylistRaw(next.url) ?: return false
        putWarm(
            WarmPlaylistCache(
                sourceUrl = next.url,
                heightKey = heightKey,
                text = fetched.text,
                baseUrl = fetched.baseUrl,
                pack = fetched.pack,
            ),
        )
        segmentPack = fetched.pack
        return true
    }

    /**
     * Plain-HLS master fetch that never uses the live unwrap factories.
     * Sole-variant follow stays on the ephemeral stack; pack is name-based only.
     */
    private fun fetchPlaylistRawEphemeral(next: PlayableSource): RawPlaylist? {
        val ua = next.headers.entries
            .firstOrNull { it.key.equals("User-Agent", true) }?.value
            ?: DEFAULT_UA
        val ephemeral = PlaybackHttp.factory(
            site.anikitty.app.data.servers.playbackHeaders(next.headers),
            ua,
        )
        val upstream = ephemeral.createDataSource()
        return try {
            upstream.open(DataSpec(Uri.parse(next.url)))
            val hinted = looksLikePlaylist(next.url, upstream.responseHeaders)
            val peek = ByteArray(16)
            val n = readInto(upstream, peek)
            val head = if (n > 0) String(peek, 0, n, Charsets.UTF_8) else ""
            val gzip = n >= 2 && peek[0] == 0x1f.toByte() && peek[1] == 0x8b.toByte()
            if (!hinted && !head.startsWith("#EXTM3U") && !head.startsWith("\uFEFF#EXT") && !gzip) {
                return null
            }
            val rest = readFully(upstream, C.LENGTH_UNSET.toLong())
            val body = ByteArray(n + rest.size)
            if (n > 0) System.arraycopy(peek, 0, body, 0, n)
            System.arraycopy(rest, 0, body, n, rest.size)
            val text = castRelayPlaylistText(body) ?: return null
            var playlist = text
            var base = upstream.uri?.toString() ?: next.url
            val sole = castRelaySoleVariant(playlist)
            if (sole != null) {
                val abs = resolve(runCatching { URI(base) }.getOrNull(), sole)
                val nestedUpstream = ephemeral.createDataSource()
                val nested = try {
                    nestedUpstream.open(DataSpec(Uri.parse(abs)))
                    castRelayPlaylistText(readFully(nestedUpstream, C.LENGTH_UNSET.toLong()))
                } catch (_: Exception) {
                    null
                } finally {
                    runCatching { nestedUpstream.close() }
                }
                if (nested != null && !nested.contains("#EXT-X-STREAM-INF", ignoreCase = true)) {
                    playlist = nested
                    base = abs
                }
            }
            // Name-based pack only — never peek segments on the live factory.
            RawPlaylist(text = playlist, baseUrl = base, pack = certainHlsPack(playlist))
        } catch (_: Exception) {
            null
        } finally {
            runCatching { upstream.close() }
        }
    }

    fun prepare(next: PlayableSource, maxHeight: Int? = null): RelayPlayback {
        val host = lanIpv4() ?: error("Connect the phone and Chromecast to the same Wi-Fi")
        bindTransport(next, maxHeight)
        val fresh = LinkedHashSet<String>()
        collecting.set(fresh)
        allow(next.url)
        start()
        val playlist = readPlaylist(next.url)
        val mime = when {
            playlist != null -> HLS_MIME
            next.gotakuObf != null || next.hls -> HLS_MIME
            next.url.contains(".m3u8", ignoreCase = true) -> HLS_MIME
            next.url.contains("/p/1") -> HLS_MIME
            else -> "video/mp4"
        }
        val subs = try {
            next.subtitles.mapIndexedNotNull { index, track ->
                if (!castRelaySubtitleEligible(track.url, track.mimeType)) return@mapIndexedNotNull null
                allow(track.url)
                RelaySubtitle(
                    url = "http://$host:$port/sub?i=$index",
                    label = track.label.ifBlank { "Subtitles" },
                    language = track.language,
                )
            }
        } finally {
            collecting.remove()
        }
        val file = castRelayPlaybackName(
            hls = mime == HLS_MIME,
            segmentPack = segmentPack,
            audioLanguage = next.audioLanguage,
            maxHeight = maxVideoHeight,
        )
        return RelayPlayback(
            url = "http://$host:$port/$file",
            mimeType = mime,
            subtitles = subs,
            playlist = playlist,
            allowed = fresh,
        )
    }

    /**
     * Point `/sub` at a caption list that arrived after the video was already
     * playing. The relay stays up, so the receiver can keep the same stream.
     */
    fun attachSubtitles(tracks: List<SubtitleTrack>): List<RelaySubtitle>? {
        if (!running || port == 0) return null
        val current = source ?: return null
        val host = lanIpv4() ?: return null
        source = current.copy(subtitles = tracks)
        return tracks.mapIndexedNotNull { index, track ->
            if (!castRelaySubtitleEligible(track.url, track.mimeType)) return@mapIndexedNotNull null
            allow(track.url)
            RelaySubtitle(
                url = "http://$host:$port/sub?i=$index",
                label = track.label.ifBlank { "Subtitles" },
                language = track.language,
            )
        }
    }

    /** Swap the served playlist and allowlist when the receiver is given this load. */
    fun publish(playback: RelayPlayback) {
        // SoftReplace prepare may rewrite the full media playlist into
        // collecting — strip deny-fenced trailing/taller URLs so publish cannot
        // re-admit them onto the TV / phone CDN path.
        val deny = synchronized(segmentWarmLock) { segmentWarmDenyFence }
        val admitted = playback.allowed.filter { castAllowlistMayAdmit(it, deny) }.toSet()
        synchronized(allowLock) {
            priorAllowed = castAllowlistDropTrailing(liveAllowed, deny)
            liveAllowed = admitted
            cachedPlaylist = playback.playlist
        }
    }

    /**
     * Raise or clear the picture ceiling on the settled LAN relay without
     * prepare(). The warm slot holds an uncapped master; [presentPlaylist]
     * reapplies [maxVideoHeight] for the next receiver playlist GET.
     */
    fun republishCeiling(maxHeight: Int?) {
        maxVideoHeight = maxHeight?.takeIf { it > 0 }
        val url = source?.url ?: return
        val warm = findWarm(url)
        val bytes = if (warm != null) {
            presentPlaylist(warm.text, warm.baseUrl).toByteArray(Charsets.UTF_8)
        } else {
            val cached = cachedPlaylist ?: return
            val text = String(cached, Charsets.UTF_8)
            if (!text.contains("#EXTM3U", ignoreCase = true)) return
            presentPlaylist(text, url).toByteArray(Charsets.UTF_8)
        }
        synchronized(allowLock) {
            cachedPlaylist = bytes
        }
    }

    /**
     * Network upgrade during AbrFailover hold — STANDBY / N+1 warm slots keep
     * uncapped CDN bodies; retag height keys so prepare matches the reclamped
     * relay ceiling. SoftReplace path-ceiling drops retag a single URL via
     * [touchWarm] instead (sibling hosts keep their own path keys).
     */
    fun reclampWarmSlots(fromHeightKey: Int, toHeightKey: Int) {
        if (fromHeightKey == toHeightKey) return
        synchronized(warmLock) {
            warmSlots = warmSlots.map { slot ->
                if (slot.heightKey == fromHeightKey) slot.copy(heightKey = toHeightKey) else slot
            }
        }
    }

    fun stop() {
        running = false
        runCatching { server?.close() }
        server = null
        acceptThread = null
        cachedPlaylist = null
        synchronized(warmLock) { warmSlots = emptyList() }
        synchronized(segmentWarmLock) {
            segmentWarmSlots = emptyList()
            segmentWarmKeepFence = emptyList()
            segmentWarmDenyFence = emptyList()
        }
        synchronized(allowLock) {
            liveAllowed = emptySet()
            priorAllowed = emptySet()
        }
        NexusTokenVault.clear(NexusVaultLane.CAST)
        val retiring = pool
        pool = newPool()
        retiring.shutdownNow()
        runCatching { wifiLock?.release() }
        runCatching { multicast?.release() }
        runCatching { wakeLock?.release() }
        wifiLock = null
        multicast = null
        wakeLock = null
    }

    private fun start() {
        if (running && server?.isClosed == false) return
        val socket = ServerSocket()
        socket.reuseAddress = true
        socket.bind(InetSocketAddress("0.0.0.0", 0))
        server = socket
        port = socket.localPort
        running = true
        holdLocks()
        acceptThread = Thread({
            while (running) {
                val client = try {
                    socket.accept()
                } catch (_: Exception) {
                    break
                }
                workers().execute { handle(client) }
            }
        }, "anikitty-cast-accept").apply {
            isDaemon = true
            start()
        }
    }

    private fun holdLocks() {
        val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val wifiMode = if (android.os.Build.VERSION.SDK_INT >= 29) {
            WifiManager.WIFI_MODE_FULL_LOW_LATENCY
        } else {
            @Suppress("DEPRECATION")
            WifiManager.WIFI_MODE_FULL_HIGH_PERF
        }
        wifiLock = wifi?.createWifiLock(wifiMode, "anikitty-cast")?.apply {
            setReferenceCounted(false)
            acquire()
        }
        multicast = wifi?.createMulticastLock("anikitty-cast")?.apply {
            setReferenceCounted(false)
            acquire()
        }
        val power = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = power?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "anikitty:cast")?.apply {
            setReferenceCounted(false)
            acquire(4 * 60 * 60 * 1000L)
        }
    }

    private fun handle(socket: Socket) {
        socket.use { client ->
            client.soTimeout = 20_000
            val header = readHeader(client)
            val request = header.lineSequence().firstOrNull().orEmpty()
            val parts = request.split(' ')
            val method = parts.getOrNull(0).orEmpty()
            if (method.equals("OPTIONS", true)) {
                writeStatus(client, 204, "text/plain", ByteArray(0), headOnly = true)
                return
            }
            if (parts.size < 2 || (!method.equals("GET", true) && !method.equals("HEAD", true))) {
                writeStatus(client, 405, "text/plain", "No".toByteArray())
                return
            }
            val headOnly = method.equals("HEAD", true)
            val target = parts[1]
            val path = target.substringBefore('?')
            val query = target.substringAfter('?', "")
            val range = rangeStart(header)
            val relayed = castRelayTarget(path)
            if (relayed != null) {
                if (!permitted(relayed)) {
                    writeStatus(client, 403, "text/plain", "No".toByteArray(), headOnly = headOnly)
                } else {
                    serveUpstream(client, relayed, range, headOnly)
                }
                return
            }
            when (path) {
                "/index.m3u8" -> servePlay(client, range, playlist = true, headOnly = headOnly)
                "/video.mp4" -> servePlay(client, range, playlist = false, headOnly = headOnly)
                "/play" -> servePlay(client, range, playlist = cachedPlaylist != null, headOnly = headOnly)
                "/u", "/u.m3u8" -> {
                    val raw = queryValue(query, "u")
                    if (raw == null || !permitted(raw)) {
                        writeStatus(client, 403, "text/plain", "No".toByteArray(), headOnly = headOnly)
                    } else {
                        serveUpstream(client, raw, range, headOnly)
                    }
                }
                "/sub" -> {
                    val index = queryValue(query, "i")?.toIntOrNull()
                    val track = index?.let { source?.subtitles?.getOrNull(it) }
                    if (track == null || !permitted(track.url)) {
                        writeStatus(client, 404, "text/plain", "No".toByteArray())
                    } else {
                        val body = readBytes(track.url)?.let { toVtt(it) }
                        if (body == null) {
                            writeStatus(client, 502, "text/plain", "No".toByteArray())
                        } else {
                            writeStatus(client, 200, "text/vtt; charset=utf-8", body)
                        }
                    }
                }
                else -> writeStatus(client, 404, "text/plain", "No".toByteArray())
            }
        }
    }

    private fun servePlay(client: Socket, range: Long?, playlist: Boolean, headOnly: Boolean) {
        val cached = cachedPlaylist
        val url = source?.url
        if (playlist && cached != null) {
            writeStatus(client, 200, HLS_MIME, cached, headOnly = headOnly)
            return
        }
        if (url == null) {
            writeStatus(client, 404, "text/plain", "No".toByteArray(), headOnly = headOnly)
            return
        }
        serveUpstream(client, url, range, headOnly)
    }

    private fun serveUpstream(client: Socket, url: String, range: Long?, headOnly: Boolean = false) {
        val position = range?.coerceAtLeast(0L) ?: 0L
        // SoftReplace first-segment warm / ShadowStandby handoff — paint before CDN.
        if (!castRelayPlaylistUrl(url) && serveCachedSegment(client, url, position, headOnly)) {
            return
        }
        // Extensionless, image, and text-named URLs from scraped CDNs are often
        // a playlist or a decoy-wrapped segment. Read them whole, then rewrite
        // or peel. A Range on the wrapped file is not a range of the media.
        if (castRelayPlaylistUrl(url) || !castRelayRealMediaSuffix(url)) {
            serveBuffered(client, url, position, headOnly)
            return
        }
        val spec = DataSpec.Builder()
            .setUri(Uri.parse(url))
            .setPosition(position)
            .build()
        val upstream = factory.createDataSource()
        try {
            val length = upstream.open(spec)
            if (position == 0L && looksLikePlaylist(url, upstream.responseHeaders)) {
                val body = readFully(upstream, length)
                val text = castRelayPlaylistText(body)
                if (text != null) {
                    val rewritten = presentPlaylist(text, upstream.uri?.toString() ?: url)
                    writeStatus(
                        client,
                        200,
                        HLS_MIME,
                        rewritten.toByteArray(Charsets.UTF_8),
                        headOnly = headOnly,
                    )
                    return
                }
                writeBytes(
                    client,
                    200,
                    contentType(url, upstream.responseHeaders),
                    body,
                    null,
                    body.size.toLong(),
                    headOnly,
                )
                return
            }
            if (headOnly) {
                val total = if (length == C.LENGTH_UNSET.toLong()) null else position + length
                writeHead(client, if (position > 0L) 206 else 200, contentType(url, upstream.responseHeaders), if (length >= 0) length else null, position, total)
                return
            }
            val total = when {
                length == C.LENGTH_UNSET.toLong() -> null
                else -> position + length
            }
            val status = if (position > 0L) 206 else 200
            val type = contentType(url, upstream.responseHeaders)
            writeHead(client, status, type, if (length >= 0) length else null, position, total)
            val out = BufferedOutputStream(client.getOutputStream())
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = upstream.read(buf, 0, buf.size)
                if (n == C.RESULT_END_OF_INPUT || n < 0) break
                out.write(buf, 0, n)
            }
            out.flush()
        } catch (_: Exception) {
            runCatching { writeStatus(client, 502, "text/plain", "No".toByteArray()) }
        } finally {
            runCatching { upstream.close() }
        }
    }

    /**
     * Playlist or disguised segment. The upstream read always starts at byte 0
     * so a PNG/JPEG prefix can be removed before the receiver's Range is applied.
     */
    private fun serveBuffered(client: Socket, url: String, position: Long, headOnly: Boolean) {
        // Disguised segment warm hit (ani.pm .png / decoy) — skip CDN whole-read.
        if (!castRelayPlaylistUrl(url) && serveCachedSegment(client, url, position, headOnly)) {
            return
        }
        val upstream = factory.createDataSource()
        try {
            upstream.open(DataSpec(Uri.parse(url)))
            val body = readFully(upstream, C.LENGTH_UNSET.toLong(), limit = 32_000_000)
            val finalUrl = upstream.uri?.toString() ?: url
            val text = castRelayPlaylistText(body)
            if (text != null) {
                val rewritten = presentPlaylist(text, finalUrl)
                writeStatus(
                    client,
                    200,
                    HLS_MIME,
                    rewritten.toByteArray(Charsets.UTF_8),
                    headOnly = headOnly,
                )
                return
            }
            val media = castRelayUnwrapSegment(body)
            // PNG/XOR unwrap yields clear MPEG-TS at offset 0. The playlist's
            // #EXT-X-BYTERANGE @2963 still addresses the wrapped PNG — reapply
            // that Range into clear TS and every segment loses PAT/PMT/AAC init
            // (video can resync; audio stays silent on Chromecast / DMR).
            val serveAt = castRelayServePositionAfterUnwrap(body, media, position)
            // Keep lead slots hot for the next SoftReplace on this CDN path.
            // Keep-fence clip omits trailing from the Cast m3u8; deny fence
            // blocks allow() re-admit; absorb fence refuses SoftReplace warm.
            if (media.isNotEmpty() && media.size <= CAST_SEGMENT_WARM_MAX_BYTES) {
                putSegmentWarm(WarmSegmentBody(sourceUrl = finalUrl, body = media))
            }
            writeSlice(client, media, castRelayUnwrappedType(media, finalUrl, segmentPack), serveAt, headOnly)
        } catch (_: Exception) {
            runCatching { writeStatus(client, 502, "text/plain", "No".toByteArray()) }
        } finally {
            runCatching { upstream.close() }
        }
    }

    private fun writeSlice(
        client: Socket,
        body: ByteArray,
        type: String,
        position: Long,
        headOnly: Boolean,
    ) {
        if (position > 0L && position >= body.size) {
            writeStatus(client, 416, "text/plain", ByteArray(0), headOnly = true)
            return
        }
        val start = position.toInt().coerceAtLeast(0)
        val slice = if (start == 0) body else body.copyOfRange(start, body.size)
        val status = if (start > 0) 206 else 200
        writeBytes(client, status, type, slice, start.toLong(), body.size.toLong(), headOnly)
    }

    private fun readPlaylist(url: String): ByteArray? {
        val warm = findWarm(url)
        // Reuse Connecting / switch / STANDBY warm by URL — presentPlaylist caps.
        // SoftReplace zero-reprepare: never classifyPack (CDN segment peek) on a
        // warm hit — pack is name-based only so prepare stays a cache hit.
        if (warm != null) {
            // Touch MRU so a concurrent STANDBY prefetch does not age this out
            // before the receiver's next playlist GET.
            putWarm(warm)
            segmentPack = castRelayWarmPack(warm.pack, warm.text)
            return presentPlaylist(warm.text, warm.baseUrl).toByteArray(Charsets.UTF_8)
        }
        val fetched = fetchPlaylistRaw(url) ?: return null
        segmentPack = fetched.pack
        return presentPlaylist(fetched.text, fetched.baseUrl).toByteArray(Charsets.UTF_8)
    }

    /**
     * CDN fetch + sole-variant follow. No LAN rewrite — safe during Connecting
     * warm before the relay socket is up.
     */
    private fun fetchPlaylistRaw(url: String): RawPlaylist? {
        val upstream = factory.createDataSource()
        return try {
            upstream.open(DataSpec(Uri.parse(url)))
            val hinted = looksLikePlaylist(url, upstream.responseHeaders)
            val peek = ByteArray(16)
            val n = readInto(upstream, peek)
            val head = if (n > 0) String(peek, 0, n, Charsets.UTF_8) else ""
            val gzip = n >= 2 && peek[0] == 0x1f.toByte() && peek[1] == 0x8b.toByte()
            if (!hinted && !head.startsWith("#EXTM3U") && !head.startsWith("\uFEFF#EXT") && !gzip) {
                return null
            }
            val rest = readFully(upstream, C.LENGTH_UNSET.toLong())
            val body = ByteArray(n + rest.size)
            if (n > 0) System.arraycopy(peek, 0, body, 0, n)
            System.arraycopy(rest, 0, body, n, rest.size)
            val text = castRelayPlaylistText(body) ?: return null
            var playlist = text
            var base = upstream.uri?.toString() ?: url
            val sole = castRelaySoleVariant(playlist)
            if (sole != null) {
                val abs = resolve(runCatching { URI(base) }.getOrNull(), sole)
                allow(abs)
                val nested = fetchText(abs)
                if (nested != null && !nested.contains("#EXT-X-STREAM-INF", ignoreCase = true)) {
                    playlist = nested
                    base = abs
                }
            }
            val pack = classifyPack(playlist, base)
            RawPlaylist(text = playlist, baseUrl = base, pack = pack)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { upstream.close() }
        }
    }

    private fun presentPlaylist(text: String, baseUrl: String): String {
        // Armed keep fence: omit trailing/taller media URIs from the body before
        // rewrite so Cast never schedules them (deny fence still blocks allow).
        val keep = synchronized(segmentWarmLock) { segmentWarmKeepFence }
        val clipped = castRelayClipMediaPlaylistToKeepFence(text, baseUrl, keep)
        return castRelayCapHeight(
            castRelayPreferAudio(
                castRelayDropByterangeForWrappedSegments(rewritePlaylist(clipped, baseUrl)),
                source?.audioLanguage,
            ),
            maxVideoHeight,
        )
    }

    private fun rewritePlaylist(text: String, baseUrl: String): String =
        castRelayRewritePlaylist(text, baseUrl) { absolute, kind ->
            // Keep-fence clip already dropped trailing URIs; allow() still refuses
            // deny-fenced identities if a master/variant path lists them.
            allow(absolute)
            proxy(absolute, kind)
        }

    private fun proxy(absolute: String, kind: CastRelayLink): String {
        val host = lanIpv4() ?: return absolute
        val payload = castRelayEncodeTarget(absolute)
        val file = castRelayProxyFile(absolute, kind, segmentPack)
        return "http://$host:$port/m/$payload/$file"
    }

    private fun resolve(base: URI?, ref: String): String {
        if (base == null) return ref
        return runCatching { base.resolve(ref).toString() }.getOrDefault(ref)
    }

    private fun allow(url: String) {
        // Deny fence outranks collecting + live allowlist: SoftReplace must not
        // re-admit trailing/taller URLs when presentPlaylist rewrite lists them.
        val deny = synchronized(segmentWarmLock) { segmentWarmDenyFence }
        if (!castAllowlistMayAdmit(url, deny)) return
        val set = collecting.get()
        if (set != null) {
            if (set.size < 8_000) set.add(url)
            return
        }
        // A variant playlist is rewritten when the TV asks for it, after publish.
        synchronized(allowLock) {
            if (url in liveAllowed || url in priorAllowed || liveAllowed.size >= 8_000) return
            liveAllowed = liveAllowed + url
        }
    }

    private fun permitted(url: String): Boolean {
        val deny = synchronized(segmentWarmLock) { segmentWarmDenyFence }
        if (!castAllowlistMayAdmit(url, deny)) return false
        return synchronized(allowLock) {
            url in liveAllowed || url in priorAllowed
        }
    }

    private fun workers(): java.util.concurrent.ExecutorService {
        if (pool.isShutdown) pool = newPool()
        return pool
    }

    private fun newPool() = Executors.newFixedThreadPool(6) { runnable ->
        Thread(runnable, "anikitty-cast").apply { isDaemon = true }
    }

    private fun classifyPack(text: String, baseUrl: String, depth: Int = 0): String? {
        certainHlsPack(text)?.let { return it }
        val base = runCatching { URI(baseUrl) }.getOrNull()
        if (depth == 0 && text.lowercase().contains("#ext-x-stream-inf")) {
            val line = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
            if (line != null) {
                val abs = resolve(base, line)
                val nested = fetchText(abs)
                if (nested != null && nested.trimStart().startsWith("#EXTM3U")) {
                    return classifyPack(nested, abs, depth + 1)
                }
            }
        }
        // Extensionless and disguised segments never name .ts or .mp4. The
        // receiver then treats every provider as MPEG-TS and refuses fMP4.
        if (!text.lowercase().contains("#ext-x-stream-inf")) {
            val line = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
            if (line != null) {
                val head = peekBytes(resolve(base, line), 128 * 1024)
                if (head != null) {
                    castRelayPackFromBytes(castRelayUnwrapSegment(head))?.let { return it }
                }
            }
        }
        return null
    }

    private fun peekBytes(url: String, count: Int): ByteArray? {
        if (count <= 0) return null
        val upstream = factory.createDataSource()
        return try {
            upstream.open(DataSpec(Uri.parse(url)))
            val buf = ByteArray(count)
            val n = readInto(upstream, buf)
            if (n <= 0) null else buf.copyOf(n)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { upstream.close() }
        }
    }

    private fun fetchText(url: String): String? {
        val upstream = factory.createDataSource()
        return try {
            upstream.open(DataSpec(Uri.parse(url)))
            castRelayPlaylistText(readFully(upstream, C.LENGTH_UNSET.toLong()))
        } catch (_: Exception) {
            null
        } finally {
            runCatching { upstream.close() }
        }
    }

    private fun looksLikePlaylist(url: String, headers: Map<String, List<String>>): Boolean =
        castRelayLooksLikePlaylist(url, headers)

    private fun contentType(url: String, headers: Map<String, List<String>>): String =
        castRelaySegmentType(url, castRelayHeader(headers, "Content-Type"), segmentPack)

    private fun readBytes(url: String): ByteArray? {
        val trimmed = url.trim()
        if (trimmed.startsWith("file:", ignoreCase = true)) {
            val path = Uri.parse(trimmed).path ?: return null
            return runCatching { java.io.File(path).readBytes() }.getOrNull()
        }
        if (trimmed.startsWith("content:", ignoreCase = true)) {
            return runCatching {
                appContext.contentResolver.openInputStream(Uri.parse(trimmed))?.use { it.readBytes() }
            }.getOrNull()
        }
        val upstream = factory.createDataSource()
        return try {
            val length = upstream.open(DataSpec(Uri.parse(trimmed)))
            readFully(upstream, length)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { upstream.close() }
        }
    }

    private fun readFully(
        upstream: androidx.media3.datasource.DataSource,
        declared: Long,
        limit: Int = 8_000_000,
    ): ByteArray {
        val out = ByteArrayOutputStream(
            if (declared in 1..(2_000_000)) declared.toInt() else 64 * 1024,
        )
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (total < limit) {
            val n = upstream.read(buf, 0, buf.size)
            if (n == C.RESULT_END_OF_INPUT || n < 0) break
            out.write(buf, 0, n)
            total += n
        }
        return out.toByteArray()
    }

    private fun readInto(upstream: androidx.media3.datasource.DataSource, buf: ByteArray): Int {
        var got = 0
        while (got < buf.size) {
            val n = upstream.read(buf, got, buf.size - got)
            if (n == C.RESULT_END_OF_INPUT || n < 0) break
            got += n
        }
        return got
    }

    private fun toVtt(bytes: ByteArray): ByteArray {
        val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
        if (text.trimStart().startsWith("WEBVTT")) return text.toByteArray(Charsets.UTF_8)
        val converted = "WEBVTT\n\n" + TIME_COMMA.replace(text, "$1.$2")
        return converted.toByteArray(Charsets.UTF_8)
    }

    private fun readHeader(socket: Socket): String {
        val input = socket.getInputStream()
        val out = ByteArrayOutputStream()
        var matched = 0
        val needle = byteArrayOf(13, 10, 13, 10)
        while (out.size() < 8_192) {
            val b = input.read()
            if (b < 0) break
            out.write(b)
            matched = if (b == needle[matched].toInt()) matched + 1 else 0
            if (matched == needle.size) break
        }
        return out.toString(Charsets.ISO_8859_1.name())
    }

    private fun rangeStart(header: String): Long? {
        val line = header.lineSequence().firstOrNull { it.startsWith("Range:", true) } ?: return null
        val value = line.substringAfter(':').trim()
        if (!value.startsWith("bytes=", true)) return null
        return value.substringAfter('=').substringBefore('-').toLongOrNull()
    }

    private fun queryValue(query: String, key: String): String? {
        for (part in query.split('&')) {
            val name = part.substringBefore('=')
            if (name == key) {
                return URLDecoder.decode(part.substringAfter('='), Charsets.UTF_8.name())
            }
        }
        return null
    }

    private fun writeStatus(
        client: Socket,
        status: Int,
        type: String,
        body: ByteArray,
        headOnly: Boolean = false,
    ) {
        writeBytes(client, status, type, body, null, body.size.toLong(), headOnly)
    }

    private fun writeBytes(
        client: Socket,
        status: Int,
        type: String,
        body: ByteArray,
        position: Long?,
        total: Long?,
        headOnly: Boolean = false,
    ) {
        writeHead(client, status, type, body.size.toLong(), position ?: 0L, total)
        if (!headOnly) {
            client.getOutputStream().write(body)
            client.getOutputStream().flush()
        }
    }

    private fun writeHead(
        client: Socket,
        status: Int,
        type: String,
        length: Long?,
        position: Long,
        total: Long?,
    ) {
        val reason = when (status) {
            206 -> "Partial Content"
            204 -> "No Content"
            200 -> "OK"
            else -> "Error"
        }
        val builder = StringBuilder()
        builder.append("HTTP/1.1 ").append(status).append(' ').append(reason).append("\r\n")
        builder.append("Content-Type: ").append(type).append("\r\n")
        for (line in castRelayCorsLines()) {
            builder.append(line).append("\r\n")
        }
        builder.append("Accept-Ranges: bytes\r\n")
        builder.append("Connection: close\r\n")
        if (length != null && length >= 0) {
            builder.append("Content-Length: ").append(length).append("\r\n")
        }
        if (status == 206 && length != null && total != null) {
            val end = position + length - 1
            builder.append("Content-Range: bytes ").append(position).append('-').append(end)
                .append('/').append(total).append("\r\n")
        }
        builder.append("\r\n")
        client.getOutputStream().write(builder.toString().toByteArray(Charsets.ISO_8859_1))
    }

    private fun lanIpv4(): String? = wifiIpv4() ?: interfaceIpv4()

    private fun wifiIpv4(): String? {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return null
        val network = cm.activeNetwork ?: return null
        val caps = cm.getNetworkCapabilities(network) ?: return null
        val onLan = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        if (!onLan) return null
        val props = cm.getLinkProperties(network) ?: return null
        val found = ArrayList<Inet4Address>()
        for (link in props.linkAddresses) {
            val addr = link.address
            if (addr is Inet4Address && isPrivate(addr)) found += addr
        }
        return preferPrivate(found)
    }

    private fun interfaceIpv4(): String? {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
        val found = ArrayList<Inet4Address>()
        for (nic in interfaces) {
            if (!runCatching { nic.isUp && !nic.isLoopback }.getOrDefault(false)) continue
            for (addr in nic.inetAddresses) {
                if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress && isPrivate(addr)) {
                    found += addr
                }
            }
        }
        return preferPrivate(found)
    }

    private fun preferPrivate(found: List<Inet4Address>): String? {
        return found.minByOrNull { address ->
            val first = address.address[0].toInt() and 0xff
            when (first) {
                192 -> 0
                10 -> 1
                else -> 2
            }
        }?.hostAddress
    }

    private fun isPrivate(addr: Inet4Address): Boolean {
        val b = addr.address
        val a = b[0].toInt() and 0xff
        val c = b[1].toInt() and 0xff
        return a == 10 || (a == 192 && c == 168) || (a == 172 && c in 16..31)
    }

    companion object {
        private const val HLS_MIME = "application/vnd.apple.mpegurl"
        private const val DEFAULT_UA =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"
        private val TIME_COMMA = Regex("""(\d{2}:\d{2}:\d{2}),(\d{3})""")
    }
}

/**
 * CORS for a public HTTPS receiver (the Default Media Receiver) fetching this
 * phone on the LAN. Private Network Access and Local Network Access both have
 * to be allowed on every response, including the OPTIONS preflight.
 */
internal fun castRelayCorsLines(): List<String> = listOf(
    "Access-Control-Allow-Origin: *",
    "Access-Control-Allow-Private-Network: true",
    "Access-Control-Allow-Local-Network: true",
    "Access-Control-Allow-Methods: GET, HEAD, OPTIONS",
    "Access-Control-Allow-Headers: Content-Type, Range, Accept, Origin",
    "Access-Control-Expose-Headers: Content-Length, Content-Range, Content-Type, Accept-Ranges",
    "Access-Control-Max-Age: 86400",
)

/**
 * File the receiver opens. Language and height ride the query so a Sub/Dub
 * or Quality chip change is a new URL and Chromecast refetches the master
 * instead of replaying a cached ABR ladder.
 */
internal fun castRelayPlaybackName(
    hls: Boolean,
    segmentPack: String?,
    audioLanguage: String?,
    maxHeight: Int? = null,
): String {
    if (!hls) return "video.mp4"
    return "index.m3u8${castRelayPlaybackQuery(segmentPack, audioLanguage, maxHeight)}"
}

/**
 * Address Chromecast should open. `pack` stays a segment-format hint and is
 * not part of the fetch. `lang` and `h` stay on the URL so Sub/Dub and a
 * Quality ceiling are different media items and the receiver cannot reuse
 * the previous master.
 */
internal fun castRelayContent(raw: String): CastRelayContent {
    val query = raw.substringAfter('?', "")
    val pack = queryValue(query, "pack")?.takeIf { it == "ts" || it == "fmp4" }
    val lang = queryValue(query, "lang")?.takeIf { value ->
        value.length == 2 && value.all { it in 'a'..'z' }
    }
    val height = queryValue(query, "h")?.toIntOrNull()?.takeIf { it in 144..4320 }
    val base = raw.substringBefore('?')
    val parts = ArrayList<String>(2)
    lang?.let { parts += "lang=$it" }
    height?.let { parts += "h=$it" }
    val url = if (parts.isEmpty()) base else parts.joinToString("&", prefix = "$base?")
    return CastRelayContent(url = url, pack = pack)
}

internal data class CastRelayContent(val url: String, val pack: String?)

private fun queryValue(query: String, name: String): String? {
    for (part in query.split('&')) {
        val key = part.substringBefore('=')
        if (key == name) return part.substringAfter('=', "").takeIf { it.isNotEmpty() }
    }
    return null
}

internal fun castRelayPlaybackQuery(
    segmentPack: String?,
    audioLanguage: String?,
    maxHeight: Int? = null,
): String {
    val parts = ArrayList<String>(3)
    segmentPack?.trim()?.takeIf { it.isNotEmpty() }?.let { parts += "pack=$it" }
    audioLanguage
        ?.trim()
        ?.lowercase()
        ?.substringBefore('-')
        ?.takeIf { it.length == 2 && it.all { char -> char in 'a'..'z' } }
        ?.let { parts += "lang=$it" }
    maxHeight?.takeIf { it in 144..4320 }?.let { parts += "h=$it" }
    return if (parts.isEmpty()) "" else parts.joinToString("&", prefix = "?")
}

/**
 * AnimeX names the master `deeznuts.txt` and each variant `nut-1.txt`.
 * xanime.app names each variant `a-index-….ico`.
 * Those are playlists. Media segments stay `.jpg`, `.js`, or `.gif`.
 */
internal fun castRelayPlaylistUrl(url: String): Boolean {
    val path = url.substringBefore('?').lowercase()
    if (path.contains(".m3u8") || path.contains("/p/1")) return true
    val file = path.substringAfterLast('/')
    return file == "deeznuts.txt" ||
        (file.startsWith("nut-") && file.endsWith(".txt")) ||
        (file.startsWith("a-index-") && file.endsWith(".ico"))
}

internal fun castRelayHeader(headers: Map<String, List<String>>, name: String): String {
    val values = headers[name]
        ?: headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
    return values?.joinToString(",")?.substringBefore(';')?.trim().orEmpty()
}

/**
 * Drop `#EXT-X-STREAM-INF` variants taller than the glass Quality ceiling.
 * Chromecast ignores the phone TrackSelector, so the only way to lock 720p
 * on the TV is to rewrite the master before the receiver ABR sees it.
 * Variants with no RESOLUTION stay; when every rung is above the ceiling the
 * lowest available height is kept so the stream still plays.
 */
internal fun castRelayCapHeight(playlist: String, maxHeight: Int?): String {
    val ceiling = maxHeight?.takeIf { it > 0 } ?: return playlist
    if (!playlist.contains("#EXT-X-STREAM-INF", ignoreCase = true)) return playlist
    val lines = playlist.lines()
    data class Variant(val inf: Int, val uri: Int, val height: Int?)
    val variants = ArrayList<Variant>(8)
    var i = 0
    while (i < lines.size) {
        val trimmed = lines[i].trimStart()
        if (!trimmed.startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) {
            i++
            continue
        }
        val height = Regex("""RESOLUTION=\d+x(\d+)""", RegexOption.IGNORE_CASE)
            .find(trimmed)
            ?.groupValues
            ?.get(1)
            ?.toIntOrNull()
        var j = i + 1
        while (j < lines.size) {
            val next = lines[j].trimStart()
            if (next.isNotEmpty() && !next.startsWith("#")) break
            j++
        }
        if (j >= lines.size) break
        variants += Variant(inf = i, uri = j, height = height)
        i = j + 1
    }
    if (variants.isEmpty()) return playlist
    val under = variants.filter { it.height == null || it.height <= ceiling }
    val keep = if (under.isNotEmpty()) {
        under
    } else {
        val floor = variants.mapNotNull { it.height }.minOrNull() ?: return playlist
        variants.filter { it.height == null || it.height == floor }
    }
    if (keep.size == variants.size) return playlist
    val drop = HashSet<Int>(variants.size * 2)
    for (v in variants) {
        if (keep.any { it.inf == v.inf }) continue
        drop += v.inf
        drop += v.uri
    }
    return lines.filterIndexed { index, _ -> index !in drop }.joinToString("\n")
}

/**
 * Move DEFAULT=YES onto the audio rendition the Sub / Dub control asked for.
 * Chromecast plays the default rendition and ignores the phone's track selector.
 * A playlist with no matching language is left as the site sent it.
 */
internal fun castRelayPreferAudio(playlist: String, language: String?): String {
    val want = language
        ?.trim()
        ?.lowercase()
        ?.substringBefore('-')
        ?.takeIf { it.length == 2 }
        ?: return playlist
    if (!playlist.contains("#EXT-X-MEDIA")) return playlist
    val lines = playlist.lines()
    val audio = ArrayList<RelayAudioLine>(4)
    lines.forEachIndexed { index, line ->
        val trimmed = line.trimStart()
        if (!trimmed.startsWith("#EXT-X-MEDIA") || !trimmed.contains("TYPE=AUDIO")) return@forEachIndexed
        audio += RelayAudioLine(
            index = index,
            group = castRelayAttr(line, "GROUP-ID").orEmpty(),
            code = castRelayAudioCode(line),
        )
    }
    if (audio.isEmpty()) return playlist
    val chosen = HashSet<Int>()
    val touched = HashSet<Int>()
    for (group in audio.groupBy { it.group }.values) {
        val matches = group.filter { it.code == want }
        if (matches.isEmpty()) continue
        val pick = matches.firstOrNull { lines[it.index].contains("DEFAULT=YES") } ?: matches.first()
        chosen += pick.index
        group.forEach { touched += it.index }
    }
    if (chosen.isEmpty()) return playlist
    return lines.mapIndexed { index, line ->
        if (index !in touched) line else castRelaySetDefault(line, index in chosen)
    }.joinToString("\n")
}

private data class RelayAudioLine(val index: Int, val group: String, val code: String?)

private val CAST_AUDIO_CODES = mapOf(
    "en" to "en", "eng" to "en",
    "ja" to "ja", "jpn" to "ja",
    "es" to "es", "spa" to "es",
    "fr" to "fr", "fra" to "fr", "fre" to "fr",
    "de" to "de", "deu" to "de", "ger" to "de",
    "pt" to "pt", "por" to "pt",
    "it" to "it", "ita" to "it",
    "ko" to "ko", "kor" to "ko",
    "zh" to "zh", "zho" to "zh", "chi" to "zh",
)

private val CAST_AUDIO_NAMES = listOf(
    "en" to listOf("english"),
    "ja" to listOf("japanese", "native"),
    "es" to listOf("spanish", "español", "espanol"),
)

private fun castRelayAudioCode(line: String): String? {
    val lang = castRelayAttr(line, "LANGUAGE")
    if (lang != null) {
        val key = lang.lowercase().substringBefore('-')
        return CAST_AUDIO_CODES[key] ?: key.takeIf { it.length == 2 }
    }
    val name = castRelayAttr(line, "NAME")?.lowercase() ?: return null
    return CAST_AUDIO_NAMES.firstOrNull { (_, words) -> words.any { name.contains(it) } }?.first
}

private fun castRelayAttr(line: String, name: String): String? {
    val match = Regex("""$name="([^"]*)"""", RegexOption.IGNORE_CASE).find(line) ?: return null
    return match.groupValues[1].trim().ifEmpty { null }
}

private val CAST_DEFAULT_ATTR = Regex("""DEFAULT=(YES|NO)""", RegexOption.IGNORE_CASE)

private fun castRelaySetDefault(line: String, yes: Boolean): String {
    val value = if (yes) "YES" else "NO"
    return if (CAST_DEFAULT_ATTR.containsMatchIn(line)) {
        CAST_DEFAULT_ATTR.replace(line, "DEFAULT=$value")
    } else if (yes) {
        "$line,DEFAULT=YES"
    } else {
        line
    }
}

internal fun castRelayLooksLikePlaylist(url: String, headers: Map<String, List<String>>): Boolean {
    if (castRelayPlaylistUrl(url)) return true
    val type = castRelayHeader(headers, "Content-Type").lowercase()
    return type.contains("mpegurl") || type.contains("m3u")
}

/**
 * Container for a segment the playlist does not name.
 * MPEG-TS starts with the sync byte. fMP4 starts with an `ftyp` box.
 */
internal fun castRelayPackFromBytes(header: ByteArray): String? {
    if (header.isNotEmpty() && header[0] == 0x47.toByte()) return "ts"
    if (header.size >= 8) {
        val box = String(header, 4, 4, Charsets.ISO_8859_1)
        if (box == "ftyp") return "fmp4"
    }
    return null
}

/**
 * Type the receiver should see. A sniffed fMP4 pack wins over a CDN that
 * labels every segment `application/octet-stream` or `video/mp2t`.
 */
internal fun castRelaySegmentType(url: String, contentType: String, pack: String?): String {
    if (castRelayPlaylistUrl(url)) return "application/vnd.apple.mpegurl"
    val path = url.substringBefore('?').lowercase()
    when {
        path.contains(".m4s") || path.contains(".mp4") || path.contains(".m4a") || path.contains(".cmf") ->
            return "video/mp4"
        path.contains(".aac") -> return "audio/aac"
        path.contains(".vtt") -> return "text/vtt"
        path.contains(".ts") || path.contains("/s/1") -> return "video/mp2t"
    }
    val raw = contentType.substringBefore(';').trim()
    val type = raw.lowercase()
    if (type.contains("mpegurl") || type.contains("m3u")) return "application/vnd.apple.mpegurl"
    if (type.startsWith("audio/") || type.startsWith("text/")) return raw
    if (pack == "fmp4") return "video/mp4"
    if (pack == "ts") return "video/mp2t"
    if (type.startsWith("video/")) return raw
    if (type.startsWith("image/") || type.isBlank() || type.contains("octet-stream")) return "video/mp2t"
    return raw.ifBlank { "video/mp2t" }
}

/**
 * A file the receiver can stream with Range intact. Scraped CDNs hide playlists
 * and segments behind other suffixes, and those have to be read whole first.
 */
internal fun castRelayRealMediaSuffix(url: String): Boolean {
    val path = url.substringBefore('?').lowercase()
    return path.endsWith(".ts") ||
        path.endsWith(".m4s") ||
        path.endsWith(".mp4") ||
        path.endsWith(".m4v") ||
        path.endsWith(".aac") ||
        path.endsWith(".m4a") ||
        path.endsWith(".cmfv") ||
        path.endsWith(".cmfa") ||
        path.endsWith(".cmf") ||
        path.endsWith(".vtt") ||
        path.endsWith(".srt")
}

/** Upstream URL carried in `/m/<payload>/<file>`. Query strings are not used. */
internal fun castRelayTarget(path: String): String? {
    if (!path.startsWith("/m/")) return null
    val rest = path.removePrefix("/m/")
    val payload = rest.substringBefore('/', "")
    if (payload.isEmpty() || payload == rest) return null
    return castRelayDecodeTarget(payload)
}

internal fun castRelayEncodeTarget(url: String): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(url.toByteArray(Charsets.UTF_8))

internal fun castRelayDecodeTarget(payload: String): String? {
    if (payload.isEmpty() || payload.length > 12_000) return null
    if (!payload.all { it.isLetterOrDigit() || it == '-' || it == '_' }) return null
    val padded = when (payload.length % 4) {
        0 -> payload
        2 -> "$payload=="
        3 -> "$payload="
        else -> return null
    }
    val url = runCatching {
        String(Base64.getUrlDecoder().decode(padded), Charsets.UTF_8)
    }.getOrNull() ?: return null
    return url.takeIf { it.startsWith("https://") || it.startsWith("http://") }
}

internal enum class CastRelayLink { PLAYLIST, SEGMENT, TEXT }

/** True when the relay can fetch this caption URL for the Chromecast. */
internal fun castRelayCaptionFetchable(url: String): Boolean {
    val trimmed = url.trim()
    return trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("file:", ignoreCase = true) ||
        trimmed.startsWith("content:", ignoreCase = true)
}

/**
 * Library captions often use `application/x-subrip` without a `.srt` path.
 * Accept those plus classic VTT/SRT URLs so Cast does not drop the sidecar.
 */
internal fun castRelaySubtitleEligible(url: String, mimeType: String?): Boolean {
    if (!castRelayCaptionFetchable(url)) return false
    val lower = url.lowercase()
    val mime = mimeType.orEmpty().lowercase()
    return lower.contains(".vtt") ||
        lower.contains(".srt") ||
        "vtt" in mime ||
        "subrip" in mime ||
        "srt" in mime ||
        mime == "text/plain"
}

internal fun castRelayProxyFile(url: String, kind: CastRelayLink, pack: String?): String {
    val path = url.substringBefore('?').lowercase()
    if (kind == CastRelayLink.TEXT || path.endsWith(".vtt") || path.endsWith(".srt")) return "subs.vtt"
    if (kind == CastRelayLink.PLAYLIST || castRelayPlaylistUrl(url)) return "index.m3u8"
    if (
        pack == "fmp4" ||
        path.endsWith(".m4s") ||
        path.endsWith(".mp4") ||
        path.endsWith(".m4v") ||
        path.endsWith(".cmf") ||
        path.endsWith(".cmfv")
    ) {
        return "seg.mp4"
    }
    if (path.endsWith(".aac") || path.endsWith(".m4a") || path.endsWith(".cmfa")) return "seg.aac"
    if (path.endsWith(".key")) return "key.bin"
    return "seg.ts"
}

/**
 * One video rendition and no separate audio group. The receiver then gets the
 * media playlist itself, instead of a master whose only child it fails to follow.
 */
internal fun castRelaySoleVariant(text: String): String? {
    if (text.contains("#EXT-X-MEDIA", ignoreCase = true)) return null
    var count = 0
    var uri: String? = null
    var pending = false
    for (raw in text.lineSequence()) {
        val line = raw.trim()
        if (line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) {
            count += 1
            pending = true
            continue
        }
        if (pending && line.isNotEmpty() && !line.startsWith("#")) {
            if (uri == null) uri = line
            pending = false
        }
    }
    if (count != 1) return null
    return uri
}

internal fun castRelayRewritePlaylist(
    text: String,
    baseUrl: String,
    link: (absolute: String, kind: CastRelayLink) -> String,
): String {
    val base = runCatching { URI(baseUrl) }.getOrNull()
    var expectPlaylist = false
    val rewritten = text.lineSequence().joinToString("\n") { line ->
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return@joinToString line.removeSuffix("\r")
        if (trimmed.startsWith("#")) {
            if (
                trimmed.startsWith("#EXT-X-STREAM-INF", ignoreCase = true) ||
                trimmed.startsWith("#EXT-X-I-FRAME-STREAM-INF", ignoreCase = true)
            ) {
                expectPlaylist = true
            }
            castRelayRewriteUriAttrs(line.removeSuffix("\r"), base, link)
        } else {
            val abs = castRelayResolve(base, trimmed)
            val kind = when {
                expectPlaylist || castRelayPlaylistUrl(abs) -> CastRelayLink.PLAYLIST
                castRelayTextUrl(abs) -> CastRelayLink.TEXT
                else -> CastRelayLink.SEGMENT
            }
            expectPlaylist = false
            link(abs, kind)
        }
    }
    return if (rewritten.endsWith("\n")) rewritten else "$rewritten\n"
}

/**
 * After PNG/XOR (or decoy) unwrap, clear media starts at byte 0. A CDN
 * #EXT-X-BYTERANGE offset into the wrapped object must not be reapplied —
 * that skips the opening TS packets (PAT/PMT + AAC AudioSpecificConfig) and
 * leaves video-only playback on Chromecast.
 */
internal fun castRelayServePositionAfterUnwrap(
    raw: ByteArray,
    unwrapped: ByteArray,
    requestedPosition: Long,
): Long {
    if (requestedPosition <= 0L) return 0L
    if (unwrapped === raw) return requestedPosition
    return 0L
}

/**
 * Proxy playlists for disguised segments (ani.pm `.png`, JPEG decoys, etc.)
 * must not keep #EXT-X-BYTERANGE — the relay already serves whole clear
 * segments, and a Range into clear TS is video-without-audio.
 * Real `.ts` / `.m4s` suffixes keep BYTERANGE for genuine byte-range CDNs.
 */
internal fun castRelayDropByterangeForWrappedSegments(playlist: String): String {
    val lines = playlist.lines()
    if (lines.isEmpty()) return playlist
    val out = ArrayList<String>(lines.size)
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        if (trimmed.startsWith("#EXT-X-BYTERANGE", ignoreCase = true)) {
            var j = i + 1
            while (j < lines.size && lines[j].trim().isEmpty()) j++
            val uri = lines.getOrNull(j)?.trim().orEmpty()
            if (uri.isNotEmpty() && !uri.startsWith("#") && !castRelayRealMediaSuffix(uri)) {
                i++
                continue
            }
        }
        out += line.removeSuffix("\r")
        i++
    }
    val joined = out.joinToString("\n")
    return if (joined.endsWith("\n")) joined else "$joined\n"
}

private val CAST_URI_QUOTED = Regex("""URI="([^"]*)"""")
private val CAST_URI_BARE = Regex("""URI=([^",\s]+)""")

private fun castRelayRewriteUriAttrs(
    line: String,
    base: URI?,
    link: (absolute: String, kind: CastRelayLink) -> String,
): String {
    val kind = castRelayTagKind(line)
    val quoted = CAST_URI_QUOTED.replace(line) { match ->
        val raw = match.groupValues[1]
        if (raw.startsWith("data:") || raw.startsWith("skd:")) {
            match.value
        } else {
            val abs = castRelayResolve(base, raw)
            "URI=\"${link(abs, castRelayUriKind(kind, abs))}\""
        }
    }
    if (quoted.contains("URI=\"")) return quoted
    return CAST_URI_BARE.replace(quoted) { match ->
        val raw = match.groupValues[1]
        if (raw.startsWith("data:") || raw.startsWith("skd:")) {
            match.value
        } else {
            val abs = castRelayResolve(base, raw)
            "URI=\"${link(abs, castRelayUriKind(kind, abs))}\""
        }
    }
}

private fun castRelayTagKind(line: String): CastRelayLink {
    val upper = line.trimStart().uppercase()
    if (upper.contains("TYPE=SUBTITLES") || upper.contains("TYPE=CLOSED-CAPTIONS")) {
        return CastRelayLink.TEXT
    }
    if (
        upper.startsWith("#EXT-X-MEDIA") ||
        upper.startsWith("#EXT-X-I-FRAME-STREAM-INF") ||
        upper.startsWith("#EXT-X-STREAM-INF")
    ) {
        return CastRelayLink.PLAYLIST
    }
    return CastRelayLink.SEGMENT
}

private fun castRelayUriKind(tag: CastRelayLink, url: String): CastRelayLink = when {
    castRelayTextUrl(url) -> CastRelayLink.TEXT
    castRelayPlaylistUrl(url) -> CastRelayLink.PLAYLIST
    else -> tag
}

private fun castRelayTextUrl(url: String): Boolean {
    val path = url.substringBefore('?').lowercase()
    return path.endsWith(".vtt") || path.endsWith(".srt") || path.endsWith(".ass") || path.endsWith(".ssa")
}

private fun castRelayResolve(base: URI?, ref: String): String {
    if (base == null) return ref
    return runCatching { base.resolve(ref).toString() }.getOrDefault(ref)
}

/** Clear HLS text, or null when [bytes] are media. Gzip playlists are inflated first. */
internal fun castRelayPlaylistText(bytes: ByteArray): String? {
    if (bytes.isEmpty() || bytes.size > 8_000_000) return null
    val plain = if (bytes.size >= 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte()) {
        runCatching {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { gzip ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8 * 1024)
                var total = 0
                while (total < 8_000_000) {
                    val n = gzip.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    total += n
                }
                out.toByteArray()
            }
        }.getOrNull() ?: return null
    } else {
        bytes
    }
    if (plain.size > 8_000_000) return null
    val text = plain.toString(Charsets.UTF_8).removePrefix("\uFEFF")
    if (!text.trimStart().startsWith("#EXTM3U")) return null
    return text
}

/**
 * Drop a JPEG, PNG, or ICO prefix scraped CDNs stick in front of a segment.
 * The Cast receiver will not search for the sync byte itself.
 */
internal fun castRelayUnwrapSegment(seg: ByteArray, scanLimit: Int = 128 * 1024): ByteArray {
    if (seg.size < 12) return seg
    if (seg[0] == 0x47.toByte() && castRelayTsSync(seg, 0)) return seg
    if (castRelayIsoBox(seg, 0)) return seg
    // Papa / ani.pm PNG trailer + XOR — try before a blind sync scan.
    val xorClear = site.anikitty.app.data.servers.anipmXorUnwrap(seg)
    if (xorClear !== seg &&
        xorClear.isNotEmpty() &&
        xorClear[0] == 0x47.toByte() &&
        castRelayTsSync(xorClear, 0)
    ) {
        return xorClear
    }
    val limit = minOf(seg.size, scanLimit.coerceAtLeast(12))
    val packet = 188
    val tsEnd = limit - packet * 3
    var i = 1
    while (i <= tsEnd) {
        if (seg[i] == 0x47.toByte() && castRelayTsSync(seg, i)) return seg.copyOfRange(i, seg.size)
        i += 1
    }
    var box = 4
    while (box + 4 <= limit) {
        if (castRelayIsoBox(seg, box - 4)) return seg.copyOfRange(box - 4, seg.size)
        box += 1
    }
    return seg
}

private fun castRelayTsSync(seg: ByteArray, start: Int): Boolean {
    val packet = 188
    if (start < 0 || start + packet * 3 > seg.size) return false
    return seg[start] == 0x47.toByte() &&
        seg[start + packet] == 0x47.toByte() &&
        seg[start + packet * 2] == 0x47.toByte()
}

private fun castRelayIsoBox(seg: ByteArray, start: Int): Boolean {
    if (start < 0 || start + 8 > seg.size) return false
    val type = String(seg, start + 4, 4, Charsets.ISO_8859_1)
    return type == "ftyp" || type == "styp" || type == "moof" || type == "moov" || type == "sidx"
}

/** Type to advertise after a decoy prefix is gone. Magic bytes win over the URL. */
internal fun castRelayUnwrappedType(media: ByteArray, url: String, pack: String?): String {
    return when (castRelayPackFromBytes(media)) {
        "fmp4" -> "video/mp4"
        "ts" -> "video/mp2t"
        else -> castRelaySegmentType(url, "", pack)
    }
}

/**
 * Pack hint for a CastRelay warm-body prepare-hit. Never peeks CDN segments —
 * SoftReplace zero-reprepare must stay a pure cache reuse.
 */
internal fun castRelayWarmPack(warmPack: String?, playlistText: String): String? =
    warmPack?.takeIf { it == "ts" || it == "fmp4" } ?: certainHlsPack(playlistText)

/** "fmp4" or "ts" when this playlist names its segments. Null when it does not. */
internal fun certainHlsPack(text: String): String? {
    val lower = text.lowercase()
    if (
        lower.contains("#ext-x-map") ||
        lower.contains(".m4s") ||
        lower.contains(".cmf") ||
        lower.contains(".m4a") ||
        lower.contains(".m4v") ||
        lower.contains(".mp4")
    ) {
        return "fmp4"
    }
    if (lower.contains(".ts")) return "ts"
    return null
}
