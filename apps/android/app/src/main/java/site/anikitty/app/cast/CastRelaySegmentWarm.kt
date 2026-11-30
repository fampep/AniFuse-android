// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import site.anikitty.app.data.servers.isHlsMediaSegment
import site.anikitty.app.data.servers.segmentCacheIdentity
import site.anikitty.app.ui.player.ShadowStandbyCache
import site.anikitty.app.ui.player.shadowStandbyCacheKeyFactory
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI

/**
 * Opening media bytes SoftReplace needs after a prepare-hit master swap.
 * MAP + playhead-aligned media URIs paint before CDN segment TTFB.
 */
internal const val CAST_SEGMENT_WARM_CAP = 4

/** Per-slot body ceiling — init + lead TS/fMP4 stay under a few MB. */
internal const val CAST_SEGMENT_WARM_MAX_BYTES = 3 * 1024 * 1024

/**
 * Open the warm window this far behind the Cast playhead so SoftReplace seek
 * lands inside already-cached bytes (mirrors ShadowStandbyPrefetch lead).
 */
internal const val CAST_SEGMENT_WARM_LEAD_MS = 2_400L

/** One media URI with its EXTINF duration and absolute media-sequence. */
internal data class CastRelayMediaSegment(
    val url: String,
    val durationMs: Long,
    val mediaSequence: Long,
)

/** Unwrapped segment body keyed for CastRelay `/m/` serve hits. */
internal data class WarmSegmentBody(
    val sourceUrl: String,
    val body: ByteArray,
)

/**
 * Host-agnostic segment identity so ShadowStandbyPrefetch on CDN-B still
 * serves SoftReplace when the TV asks for the same path on CDN-A.
 */
internal fun castSegmentWarmMatches(cachedUrl: String?, requestUrl: String): Boolean {
    if (cachedUrl.isNullOrBlank() || requestUrl.isBlank()) return false
    if (cachedUrl == requestUrl) return true
    if (!isHlsMediaSegment(cachedUrl) || !isHlsMediaSegment(requestUrl)) return false
    return segmentCacheIdentity(cachedUrl) == segmentCacheIdentity(requestUrl)
}

/**
 * SoftReplace path-height drop: warmed MAP / TS / fMP4 bodies were fetched
 * under a taller variant. After the master clamps, those URLs miss the TV's
 * tighter playlist — retarget (drop stale + re-warm) with the warm-key path
 * ceiling drop.
 */
internal fun castSegmentWarmShouldRetargetOnPathHeightDrop(
    fromHeightKey: Int,
    toHeightKey: Int,
): Boolean = castWarmKeysShouldRetagOnPathCeilingDrop(fromHeightKey, toHeightKey)

/**
 * SoftReplace path-drop retarget **and** exact-hit warmLeadSegments refresh:
 * prefer the live muted ShadowStandby buffered duration; fall back to the last
 * span streamed into CastRelay so prepare-hit still covers media-sequence after
 * the keeper/prefetcher clears.
 */
internal fun castPathDropRetargetSpanMs(
    liveShadowBufferedMs: Long,
    rememberedSpanMs: Long = 0L,
): Long {
    val live = liveShadowBufferedMs.coerceAtLeast(0L)
    if (live > 0L) return live
    return rememberedSpanMs.coerceAtLeast(0L)
}

/**
 * Playhead for SoftReplace path-drop retarget / exact-hit warm refresh: muted
 * shadow position first, then the last span head, then the live Cast receiver
 * clock.
 */
internal fun castPathDropRetargetPlayheadMs(
    liveShadowPositionMs: Long,
    receiverPlayheadMs: Long,
    rememberedPlayheadMs: Long = 0L,
): Long {
    liveShadowPositionMs.takeIf { it > 0L }?.let { return it }
    rememberedPlayheadMs.takeIf { it > 0L }?.let { return it }
    return receiverPlayheadMs.coerceAtLeast(0L)
}

/**
 * SoftReplace settle / browse-away standby ticks: never trail the live Cast
 * playhead. After exact-hit stamped a muted span at T0, roll the warm window
 * with max(shadow, remembered, receiver) so mid-episode SoftReplace seeks hit
 * hot media-sequence slots instead of a stale trailing span.
 */
internal fun castRollingForwardWarmPlayheadMs(
    liveShadowPositionMs: Long,
    receiverPlayheadMs: Long,
    rememberedPlayheadMs: Long = 0L,
): Long = maxOf(
    liveShadowPositionMs.coerceAtLeast(0L),
    receiverPlayheadMs.coerceAtLeast(0L),
    rememberedPlayheadMs.coerceAtLeast(0L),
)

/**
 * Margin before the remembered muted span's trailing edge — mirrors
 * ShadowStandbyPrefetch reseek so CastRelay re-warms before SoftReplace seeks
 * off the hot window.
 */
internal const val CAST_ROLLING_FORWARD_WARM_MARGIN_MS = 3_200L

/**
 * SoftReplace settle status-tick cadence for rolling muted span re-warm.
 * Browse-away standby keeps [CAST_AWAY_STANDBY_WARM_INTERVAL_MS]; settle uses
 * this tighter interval while BUFFERING→PLAYING lands.
 */
internal const val CAST_ROLLING_FORWARD_SETTLE_INTERVAL_MS = 2_000L

/**
 * True when the live Cast playhead is about to walk off the remembered muted
 * media-sequence window (or no span has been stamped yet with a live head).
 * [spanMs] ≤ 0 means cold thin-lead only — never roll.
 */
internal fun castRollingForwardWarmNeeded(
    rememberedPlayheadMs: Long,
    rememberedSpanMs: Long,
    livePlayheadMs: Long,
    marginMs: Long = CAST_ROLLING_FORWARD_WARM_MARGIN_MS,
): Boolean {
    val span = rememberedSpanMs.coerceAtLeast(0L)
    if (span <= 0L) return false
    val live = livePlayheadMs.coerceAtLeast(0L)
    if (live <= 0L) return false
    val head = rememberedPlayheadMs.coerceAtLeast(0L)
    if (head <= 0L) return true
    val coveredUntil = head + span
    return live + marginMs.coerceAtLeast(0L) >= coveredUntil
}

/**
 * Masters with STREAM-INF pick a different media playlist under a tighter
 * ceiling — segment URLs change. Media-only playlists share the same span
 * across height keys, so path-drop only needs a warm touch.
 */
internal fun castSegmentWarmNeedsVariantRetarget(playlistText: String): Boolean =
    playlistText.contains("#EXT-X-STREAM-INF", ignoreCase = true)

/**
 * Keep only segment warm slots that still appear in [keepUrls]. Used by
 * SoftReplace path-height retarget (drop taller-variant leftovers) and by
 * muted-window roll-forward (drop trailing obsolete MAP/TS/fMP4).
 */
internal fun castSegmentWarmSlotsKeepLead(
    slots: List<WarmSegmentBody>,
    keepUrls: Collection<String>,
): List<WarmSegmentBody> {
    if (slots.isEmpty()) return slots
    if (keepUrls.isEmpty()) return emptyList()
    return slots.filter { slot ->
        keepUrls.any { castSegmentWarmMatches(slot.sourceUrl, it) }
    }
}

/**
 * Keep only segment warm slots that still appear in the tighter variant's
 * playhead-aligned lead span. Taller-variant leftovers would paint a 1080
 * window after SoftReplace already clamped the master to 480.
 */
internal fun castSegmentWarmSlotsRetarget(
    slots: List<WarmSegmentBody>,
    keepUrls: Collection<String>,
): List<WarmSegmentBody> = castSegmentWarmSlotsKeepLead(slots, keepUrls)

/**
 * When the muted media-sequence window rolls forward, drop MAP/TS/fMP4 bodies
 * that fall behind the new playhead. Keeps only the hot lead span so
 * SoftReplace cannot paint obsolete trailing sequence slots.
 */
internal fun castSegmentWarmSlotsEvictTrailing(
    slots: List<WarmSegmentBody>,
    keepUrls: Collection<String>,
): List<WarmSegmentBody> = castSegmentWarmSlotsKeepLead(slots, keepUrls)

/**
 * Segment warm slots that fall behind the new muted-window lead — RAM eviction
 * targets. SoftReplace must also fence these off disk / allowlist so
 * [serveCachedSegment] cannot rehydrate them into warm slots.
 */
internal fun castSegmentWarmSlotsDroppedTrailing(
    slots: List<WarmSegmentBody>,
    keepUrls: Collection<String>,
): List<WarmSegmentBody> {
    if (slots.isEmpty()) return emptyList()
    if (keepUrls.isEmpty()) return slots
    return slots.filter { slot ->
        keepUrls.none { castSegmentWarmMatches(slot.sourceUrl, it) }
    }
}

/**
 * Strip trailing/evicted segment URLs from a CastRelay allowlist so SoftReplace
 * cannot request obsolete MAP/TS after muted-window roll-forward. Host-agnostic
 * identity matches CDN-A / CDN-B peers of the same path.
 */
internal fun castAllowlistDropTrailing(
    allowed: Set<String>,
    dropUrls: Collection<String>,
): Set<String> {
    if (allowed.isEmpty() || dropUrls.isEmpty()) return allowed
    return allowed.filterNot { url ->
        dropUrls.any { castSegmentWarmMatches(url, it) }
    }.toSet()
}

/**
 * Armed deny-fence gate for CastRelay [allow] / [publish]. Empty fence admits
 * any URL; armed fence refuses identities SoftReplace already dropped as
 * trailing/taller so [presentPlaylist] rewrite cannot re-admit them onto the
 * TV or phone CDN path. Forward segments not on the deny list stay admitable.
 */
internal fun castAllowlistMayAdmit(
    requestUrl: String,
    denyFence: Collection<String>,
): Boolean {
    if (requestUrl.isBlank()) return false
    if (denyFence.isEmpty()) return true
    return denyFence.none { castSegmentWarmMatches(it, requestUrl) }
}

/**
 * Merge freshly dropped trailing/taller URLs into the SoftReplace deny fence,
 * then clear any identities that are back inside the hot-lead keep set
 * (muted-window roll-forward / seek / path-height re-warm).
 */
internal fun castAllowlistExtendDenyFence(
    denyFence: Collection<String>,
    dropUrls: Collection<String>,
    keepUrls: Collection<String>,
): List<String> {
    if (denyFence.isEmpty() && dropUrls.isEmpty()) return emptyList()
    val out = ArrayList<String>(denyFence.size + dropUrls.size)
    val seen = LinkedHashSet<String>()
    fun consider(url: String) {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || !seen.add(trimmed)) return
        if (keepUrls.any { castSegmentWarmMatches(it, trimmed) }) return
        out += trimmed
    }
    for (url in denyFence) consider(url)
    for (url in dropUrls) consider(url)
    return out
}

/**
 * Armed keep-fence gate for SoftReplace absorb / warm. Empty fence (thin-lead /
 * stopped) admits any URL; armed fence only admits hot-lead identities so
 * trailing URLs cannot re-enter [putSegmentWarm] / [serveBuffered] slots after
 * muted-window roll or path-height retarget — pair with [castAllowlistMayAdmit]
 * and [castRelayClipMediaPlaylistToKeepFence] so playlist rewrite cannot
 * re-admit them onto the CDN path or schedule them on Cast.
 */
internal fun castSegmentWarmMayAbsorb(
    requestUrl: String,
    keepFence: Collection<String>,
): Boolean {
    if (requestUrl.isBlank()) return false
    if (keepFence.isEmpty()) return true
    return keepFence.any { castSegmentWarmMatches(it, requestUrl) }
}

/**
 * When SoftReplace keep fence is armed, omit media URIs outside the hot-lead
 * set from the playlist body so Cast never sees or schedules trailing/taller
 * segments — not merely 403 on allowlist miss. Empty fence / master playlists
 * pass through unchanged. Rewrites `#EXT-X-MEDIA-SEQUENCE` to the first kept
 * media segment's sequence. Strips `#EXT-X-ENDLIST` / VOD playlist-type when
 * any URI is omitted so the receiver keeps refreshing as the muted window rolls.
 */
internal fun castRelayClipMediaPlaylistToKeepFence(
    playlistText: String,
    baseUrl: String,
    keepFence: Collection<String>,
): String {
    if (playlistText.isBlank() || keepFence.isEmpty()) return playlistText
    if (playlistText.contains("#EXT-X-STREAM-INF", ignoreCase = true)) return playlistText
    val base = runCatching { URI(baseUrl) }.getOrNull()
    val parsed = castRelayParseMediaPlaylist(playlistText, baseUrl)
    if (parsed.mapUrl == null && parsed.segments.isEmpty()) return playlistText
    fun kept(url: String): Boolean =
        keepFence.any { castSegmentWarmMatches(it, url) }
    val keepMap = parsed.mapUrl?.let { kept(it) } == true
    var firstKeptSeq: Long? = null
    for (seg in parsed.segments) {
        if (!kept(seg.url)) continue
        if (firstKeptSeq == null) firstKeptSeq = seg.mediaSequence
    }
    val omitAny = (parsed.mapUrl != null && !keepMap) ||
        parsed.segments.any { !kept(it.url) }
    if (!omitAny) return playlistText
    val out = ArrayList<String>(parsed.segments.size * 2 + 16)
    val pending = ArrayList<String>(4)
    var wroteMediaSequence = false
    fun flushPending(keep: Boolean) {
        if (keep) out.addAll(pending)
        pending.clear()
    }
    fun emitMediaSequenceIfNeeded() {
        if (wroteMediaSequence) return
        val seq = firstKeptSeq ?: return
        out += "#EXT-X-MEDIA-SEQUENCE:$seq"
        wroteMediaSequence = true
    }
    for (raw in playlistText.lineSequence()) {
        val line = raw.removeSuffix("\r")
        val trimmed = line.trim()
        if (trimmed.isEmpty()) {
            if (pending.isEmpty()) out += line
            continue
        }
        if (trimmed.startsWith("#")) {
            val upper = trimmed.uppercase()
            when {
                upper.startsWith("#EXT-X-MEDIA-SEQUENCE") -> {
                    // Emit with the first kept segment's sequence before MAP / URI.
                }
                upper.startsWith("#EXT-X-MAP") -> {
                    val ref = castRelayMapUri(trimmed)
                    val abs = if (ref.isNullOrEmpty()) "" else castRelayResolveLead(base, ref)
                    if (abs.isNotEmpty() && kept(abs)) {
                        emitMediaSequenceIfNeeded()
                        out += line
                    }
                }
                // Clipped window must refresh — VOD ENDLIST would end after hot lead.
                upper.startsWith("#EXT-X-ENDLIST") -> Unit
                upper.startsWith("#EXT-X-PLAYLIST-TYPE") -> Unit
                castRelayIsSegmentPreludeTag(upper) -> pending += line
                else -> {
                    flushPending(keep = false)
                    out += line
                }
            }
            continue
        }
        val abs = castRelayResolveLead(base, trimmed)
        if (abs.isEmpty() || abs.startsWith("data:") || abs.startsWith("skd:")) {
            flushPending(keep = false)
            continue
        }
        if (kept(abs)) {
            emitMediaSequenceIfNeeded()
            flushPending(keep = true)
            out += line
        } else {
            flushPending(keep = false)
        }
    }
    flushPending(keep = false)
    if (!wroteMediaSequence) emitMediaSequenceIfNeeded()
    val joined = out.joinToString("\n")
    return if (joined.endsWith("\n")) joined else "$joined\n"
}

/** Tags that bind to the next media URI line in an HLS media playlist. */
private fun castRelayIsSegmentPreludeTag(upper: String): Boolean =
    upper.startsWith("#EXTINF") ||
        upper.startsWith("#EXT-X-BYTERANGE") ||
        upper.startsWith("#EXT-X-BITRATE") ||
        upper.startsWith("#EXT-X-GAP") ||
        upper.startsWith("#EXT-X-PROGRAM-DATE-TIME") ||
        (upper.startsWith("#EXT-X-DISCONTINUITY") &&
            !upper.startsWith("#EXT-X-DISCONTINUITY-SEQUENCE"))

/**
 * Disk→RAM rehydrate fence for [serveCachedSegment] — same hot-lead predicate as
 * [castSegmentWarmMayAbsorb] so ShadowStandby cannot resurrect trailing MAP/TS.
 */
internal fun castSegmentWarmMayRehydrateFromDisk(
    requestUrl: String,
    keepFence: Collection<String>,
): Boolean = castSegmentWarmMayAbsorb(requestUrl, keepFence)

/**
 * Muted-window warm ([spanMs] > 0) must evict trailing obsolete bodies before
 * filling the new hot lead. Thin-lead fills ([spanMs] = 0) leave siblings alone.
 */
internal fun castSegmentWarmShouldEvictTrailingOnSpan(spanMs: Long): Boolean =
    spanMs.coerceAtLeast(0L) > 0L

/**
 * EXT-X-MAP URI (if any) plus the first media segment URLs from a *media*
 * playlist. Masters with STREAM-INF return empty — resolve a variant first.
 */
internal fun castRelayLeadSegmentUrls(
    playlistText: String,
    baseUrl: String,
    limit: Int = CAST_SEGMENT_WARM_CAP,
): List<String> = castRelayPlayheadSegmentUrls(
    playlistText = playlistText,
    baseUrl = baseUrl,
    playheadMs = 0L,
    limit = limit,
)

/**
 * MAP + media-sequence window around [playheadMs] (minus [leadMs]).
 *
 * Mid-episode SoftReplace seeks the TV to the live Cast playhead — warming
 * playlist-head seg-1 misses ShadowStandbyPrefetch spans. When [spanMs] > 0
 * (muted shadow buffered duration), take enough segments to cover that span
 * up to [limit] so disk hits stream into CastRelay by sequence.
 *
 * Masters with STREAM-INF return empty — resolve a variant first.
 */
internal fun castRelayPlayheadSegmentUrls(
    playlistText: String,
    baseUrl: String,
    playheadMs: Long,
    limit: Int = CAST_SEGMENT_WARM_CAP,
    leadMs: Long = CAST_SEGMENT_WARM_LEAD_MS,
    spanMs: Long = 0L,
): List<String> {
    val cap = limit.coerceAtLeast(0)
    if (cap == 0 || playlistText.isBlank()) return emptyList()
    if (playlistText.contains("#EXT-X-STREAM-INF", ignoreCase = true)) return emptyList()
    val parsed = castRelayParseMediaPlaylist(playlistText, baseUrl)
    if (parsed.mapUrl == null && parsed.segments.isEmpty()) return emptyList()
    val out = ArrayList<String>(cap)
    val seen = LinkedHashSet<String>()
    fun add(url: String?) {
        if (out.size >= cap) return
        val abs = url?.trim().orEmpty()
        if (abs.isEmpty() || !seen.add(abs)) return
        out += abs
    }
    add(parsed.mapUrl)
    if (parsed.segments.isEmpty()) return out
    val head = playheadMs <= 0L
    val startIndex = if (head) {
        0
    } else {
        castRelayPlayheadSegmentIndex(
            segments = parsed.segments,
            playheadMs = playheadMs,
            leadMs = leadMs,
        )
    }
    val needMs = if (head) {
        Long.MAX_VALUE // take until cap
    } else {
        (spanMs.coerceAtLeast(0L) + leadMs.coerceAtLeast(0L)).coerceAtLeast(1L)
    }
    var covered = 0L
    var i = startIndex.coerceIn(0, parsed.segments.lastIndex)
    while (i < parsed.segments.size && out.size < cap) {
        val seg = parsed.segments[i]
        add(seg.url)
        covered += seg.durationMs.coerceAtLeast(0L)
        if (!head && covered >= needMs && out.size >= 2) break
        i++
    }
    return out
}

/**
 * Index of the media segment that covers (playhead − lead), clamped to the
 * playlist. Empty lists return 0.
 */
internal fun castRelayPlayheadSegmentIndex(
    segments: List<CastRelayMediaSegment>,
    playheadMs: Long,
    leadMs: Long = CAST_SEGMENT_WARM_LEAD_MS,
): Int {
    if (segments.isEmpty()) return 0
    val target = (playheadMs.coerceAtLeast(0L) - leadMs.coerceAtLeast(0L)).coerceAtLeast(0L)
    var elapsed = 0L
    for (i in segments.indices) {
        val dur = segments[i].durationMs.coerceAtLeast(0L)
        val end = elapsed + dur
        if (target < end || dur == 0L) return i
        elapsed = end
    }
    return segments.lastIndex
}

/**
 * Parse `#EXT-X-MEDIA-SEQUENCE`, optional MAP, and EXTINF media URIs from a
 * *media* playlist. Masters return empty segments.
 */
internal fun castRelayParseMediaPlaylist(
    playlistText: String,
    baseUrl: String,
): CastRelayParsedMediaPlaylist {
    if (playlistText.isBlank()) {
        return CastRelayParsedMediaPlaylist(mapUrl = null, mediaSequenceBase = 0L, segments = emptyList())
    }
    if (playlistText.contains("#EXT-X-STREAM-INF", ignoreCase = true)) {
        return CastRelayParsedMediaPlaylist(mapUrl = null, mediaSequenceBase = 0L, segments = emptyList())
    }
    val base = runCatching { URI(baseUrl) }.getOrNull()
    var mapUrl: String? = null
    var seqBase = 0L
    val segments = ArrayList<CastRelayMediaSegment>(64)
    var pendingDurationMs: Long? = null
    var nextSeq = 0L
    var seqInitialized = false
    for (line in playlistText.lineSequence()) {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) continue
        when {
            trimmed.startsWith("#EXT-X-MEDIA-SEQUENCE", ignoreCase = true) -> {
                val value = trimmed.substringAfter(':', "").trim().toLongOrNull()
                if (value != null) {
                    seqBase = value.coerceAtLeast(0L)
                    if (!seqInitialized) {
                        nextSeq = seqBase
                        seqInitialized = true
                    }
                }
            }
            trimmed.startsWith("#EXT-X-MAP", ignoreCase = true) -> {
                castRelayMapUri(trimmed)?.let { ref ->
                    val abs = castRelayResolveLead(base, ref)
                    if (abs.isNotEmpty()) mapUrl = abs
                }
            }
            trimmed.startsWith("#EXTINF", ignoreCase = true) -> {
                val raw = trimmed.substringAfter(':', "").substringBefore(',').trim()
                val seconds = raw.toDoubleOrNull() ?: 0.0
                pendingDurationMs = (seconds * 1000.0).toLong().coerceAtLeast(0L)
            }
            trimmed.startsWith("#") -> Unit
            else -> {
                val abs = castRelayResolveLead(base, trimmed)
                if (abs.isEmpty() || abs.startsWith("data:") || abs.startsWith("skd:")) {
                    pendingDurationMs = null
                    continue
                }
                if (!seqInitialized) {
                    nextSeq = seqBase
                    seqInitialized = true
                }
                segments += CastRelayMediaSegment(
                    url = abs,
                    durationMs = pendingDurationMs ?: 0L,
                    mediaSequence = nextSeq,
                )
                nextSeq++
                pendingDurationMs = null
            }
        }
    }
    return CastRelayParsedMediaPlaylist(
        mapUrl = mapUrl,
        mediaSequenceBase = seqBase,
        segments = segments,
    )
}

/** Parsed media playlist slice used by playhead / lead warm selectors. */
internal data class CastRelayParsedMediaPlaylist(
    val mapUrl: String?,
    val mediaSequenceBase: Long,
    val segments: List<CastRelayMediaSegment>,
)

/**
 * Tallest `#EXT-X-STREAM-INF` URI at or under [maxHeight] (Quality ceiling).
 * Null when [masterText] is already a media playlist or has no variants.
 */
internal fun castRelayPreferredVariantUri(
    masterText: String,
    baseUrl: String,
    maxHeight: Int?,
): String? {
    if (!masterText.contains("#EXT-X-STREAM-INF", ignoreCase = true)) return null
    val capped = castRelayCapHeight(masterText, maxHeight)
    val base = runCatching { URI(baseUrl) }.getOrNull()
    data class Variant(val height: Int?, val uri: String)
    val variants = ArrayList<Variant>(8)
    val lines = capped.lines()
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
        variants += Variant(height = height, uri = castRelayResolveLead(base, lines[j].trim()))
        i = j + 1
    }
    if (variants.isEmpty()) return null
    val ranked = variants.sortedWith(
        compareByDescending<Variant> { it.height ?: -1 }
            .thenBy { it.uri },
    )
    return ranked.firstOrNull()?.uri?.takeIf { it.isNotEmpty() }
}

/**
 * Drop trailing/evicted sequence bodies from the shared ShadowStandby LRU so
 * SoftReplace cannot rehydrate them into CastRelay warm slots after RAM eviction.
 */
@OptIn(UnstableApi::class)
internal fun shadowStandbyRemoveCached(
    context: Context,
    urls: Collection<String>,
) {
    if (urls.isEmpty()) return
    runCatching {
        val cache = ShadowStandbyCache.get(context)
        val keyFactory = shadowStandbyCacheKeyFactory()
        for (url in urls) {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) continue
            val key = keyFactory.buildCacheKey(DataSpec(Uri.parse(trimmed)))
            cache.removeResource(key)
        }
    }
}

/**
 * Read bytes ShadowStandbyPrefetch already pulled into the shared LRU.
 * Returns null on a miss so CastRelay can fall through to CDN warm/serve.
 */
@OptIn(UnstableApi::class)
internal fun shadowStandbyCachedBytes(
    context: Context,
    url: String,
    maxBytes: Int = CAST_SEGMENT_WARM_MAX_BYTES,
): ByteArray? {
    val trimmed = url.trim()
    if (trimmed.isEmpty() || maxBytes <= 0) return null
    return runCatching {
        val cache = ShadowStandbyCache.get(context)
        val keyFactory = shadowStandbyCacheKeyFactory()
        val key = keyFactory.buildCacheKey(DataSpec(Uri.parse(trimmed)))
        val contiguous = cache.getCachedLength(key, 0L, maxBytes.toLong())
        if (contiguous <= 0L) return@runCatching null
        val length = contiguous.coerceAtMost(maxBytes.toLong())
        val missFactory = DataSource.Factory {
            object : BaseDataSource(/*isNetwork=*/false) {
                override fun open(dataSpec: DataSpec): Long =
                    throw IOException("shadow-standby-cache-miss")

                override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                    C.RESULT_END_OF_INPUT

                override fun getUri(): Uri? = null

                override fun close() = Unit
            }
        }
        val ds = CacheDataSource.Factory()
            .setCache(cache)
            .setCacheKeyFactory(keyFactory)
            .setUpstreamDataSourceFactory(missFactory)
            .createDataSource()
        try {
            ds.open(DataSpec.Builder().setUri(Uri.parse(trimmed)).setLength(length).build())
            val out = ByteArrayOutputStream(length.toInt().coerceAtLeast(256))
            val buf = ByteArray(16 * 1024)
            var total = 0L
            while (total < length) {
                val n = ds.read(buf, 0, minOf(buf.size.toLong(), length - total).toInt())
                if (n == C.RESULT_END_OF_INPUT || n < 0) break
                out.write(buf, 0, n)
                total += n.toLong()
            }
            out.toByteArray().takeIf { it.isNotEmpty() }
        } finally {
            runCatching { ds.close() }
        }
    }.getOrNull()
}

private val CAST_MAP_URI_QUOTED = Regex("""URI="([^"]*)"""", RegexOption.IGNORE_CASE)
private val CAST_MAP_URI_BARE = Regex("""URI=([^",\s]+)""", RegexOption.IGNORE_CASE)

private fun castRelayMapUri(line: String): String? {
    CAST_MAP_URI_QUOTED.find(line)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
        ?.let { return it }
    return CAST_MAP_URI_BARE.find(line)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
}

private fun castRelayResolveLead(base: URI?, ref: String): String {
    if (base == null) return ref
    return runCatching { base.resolve(ref).toString() }.getOrDefault(ref)
}
