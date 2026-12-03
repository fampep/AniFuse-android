// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import site.anikitty.app.data.servers.isHlsMediaSegment
import site.anikitty.app.data.servers.segmentCacheIdentity
import java.io.File

/**
 * Shared LRU byte cache for the live phone player and the muted shadow
 * ExoPlayer. Segment keys ignore host so a standby CDN warm-up still hits
 * when the primary swaps (or [site.anikitty.app.data.servers.SegmentShadow]
 * retargets) onto that path.
 *
 * Kept separate from [site.anikitty.app.data.download.EpisodeDownloadCache]
 * — downloads use a NoOp evictor; this lane must stay bounded.
 */
@UnstableApi
internal object ShadowStandbyCache {
    private const val MAX_BYTES = 96L * 1024L * 1024L
    private val lock = Any()
    private var cache: SimpleCache? = null

    fun get(context: Context): SimpleCache = synchronized(lock) {
        cache ?: SimpleCache(
            File(context.applicationContext.cacheDir, "shadow-standby"),
            LeastRecentlyUsedCacheEvictor(MAX_BYTES),
            StandaloneDatabaseProvider(context.applicationContext),
        ).also { cache = it }
    }
}

/** Host-agnostic identity so CDN-A and CDN-B share the same segment slot. */
@UnstableApi
internal fun shadowStandbyCacheKeyFactory(): CacheKeyFactory =
    CacheKeyFactory { spec ->
        val raw = spec.key ?: spec.uri.toString()
        if (isHlsMediaSegment(raw)) {
            segmentCacheIdentity(raw)
        } else {
            raw.substringBefore('?').substringBefore('#')
        }
    }

/**
 * Read/write wrapper around the standby LRU. [CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR]
 * keeps a corrupt slot from blocking a live failover.
 */
@UnstableApi
internal fun shadowStandbyCacheDataSourceFactory(
    context: Context,
    upstream: DataSource.Factory,
): CacheDataSource.Factory =
    CacheDataSource.Factory()
        .setCache(ShadowStandbyCache.get(context))
        .setCacheKeyFactory(shadowStandbyCacheKeyFactory())
        .setUpstreamDataSourceFactory(upstream)
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
