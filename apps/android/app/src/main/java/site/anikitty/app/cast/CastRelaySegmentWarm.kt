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
 * MAP + first media URIs paint picture before CDN segment TTFB.
 */
internal const val CAST_SEGMENT_WARM_CAP = 4

/** Per-slot body ceiling — init + lead TS/fMP4 stay under a few MB. */
internal const val CAST_SEGMENT_WARM_MAX_BYTES = 3 * 1024 * 1024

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
 * EXT-X-MAP URI (if any) plus the first media segment URLs from a *media*
 * playlist. Masters with STREAM-INF return empty — resolve a variant first.
 */
internal fun castRelayLeadSegmentUrls(
    playlistText: String,
    baseUrl: String,
    limit: Int = CAST_SEGMENT_WARM_CAP,
): List<String> {
    val cap = limit.coerceAtLeast(0)
    if (cap == 0 || playlistText.isBlank()) return emptyList()
    if (playlistText.contains("#EXT-X-STREAM-INF", ignoreCase = true)) return emptyList()
    val base = runCatching { URI(baseUrl) }.getOrNull()
    val out = ArrayList<String>(cap)
    val seen = LinkedHashSet<String>()
    fun add(raw: String) {
        if (out.size >= cap) return
        val ref = raw.trim()
        if (ref.isEmpty() || ref.startsWith("data:") || ref.startsWith("skd:")) return
        val abs = castRelayResolveLead(base, ref)
        if (abs.isEmpty() || !seen.add(abs)) return
        out += abs
    }
    for (line in playlistText.lineSequence()) {
        if (out.size >= cap) break
        val trimmed = line.trim()
        if (trimmed.isEmpty()) continue
        if (trimmed.startsWith("#EXT-X-MAP", ignoreCase = true)) {
            castRelayMapUri(trimmed)?.let(::add)
            continue
        }
        if (trimmed.startsWith("#")) continue
        add(trimmed)
    }
    return out
}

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
