// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anifuse

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import site.anikitty.app.BuildConfig
import site.anikitty.app.data.extensions.ExtensionHttp
import site.anikitty.app.data.net.await
import site.anikitty.app.data.net.runCatchingCancellable
import java.time.OffsetDateTime
import java.time.temporal.IsoFields
import java.time.ZoneOffset

/** One episode AnimeSchedule.net lists as released (or airing) in a given audio track. */
data class ScheduledEpisode(
    val title: String,
    val romaji: String,
    val english: String,
    val episode: Int,
    val airedAtEpochSec: Long,
    val dub: Boolean,
)

/**
 * Official AnimeSchedule.net v3 timetables (https://animeschedule.net/api/v3/documentation).
 * Sub and dub release times come from here, which beats guessing from provider counts.
 *
 * The app token is a build config value (`ANIMESCHEDULE_TOKEN`) and is never committed. With
 * no token this source reports nothing and Home keeps using the provider ledger. The site's
 * terms ask for a visible AnimeSchedule.net credit wherever this data shows.
 */
object AnimeScheduleDub {
    private const val BASE = "https://animeschedule.net/api/v3/timetables"
    private const val CACHE_MS = 5 * 60 * 1000L

    private data class Entry(val at: Long, val rows: List<ScheduledEpisode>)

    private val memo = HashMap<String, Entry>()

    val available: Boolean get() = BuildConfig.ANIMESCHEDULE_TOKEN.isNotBlank()

    /** Episodes already aired this week and last, newest first, for one track. */
    suspend fun released(dub: Boolean, nowMs: Long = System.currentTimeMillis()): List<ScheduledEpisode> {
        if (!available) return emptyList()
        val now = OffsetDateTime.ofInstant(java.time.Instant.ofEpochMilli(nowMs), ZoneOffset.UTC)
        val weeks = listOf(now, now.minusWeeks(1))
        val rows = weeks.flatMap { day ->
            week(dub, day.get(IsoFields.WEEK_BASED_YEAR), day.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))
        }
        return rows
            .filter { it.airedAtEpochSec in 1..(nowMs / 1000L) }
            .sortedByDescending { it.airedAtEpochSec }
    }

    private suspend fun week(dub: Boolean, year: Int, week: Int): List<ScheduledEpisode> {
        val type = if (dub) "dub" else "sub"
        val key = "$type:$year:$week"
        val now = System.currentTimeMillis()
        synchronized(memo) { memo[key]?.takeIf { now - it.at in 0..CACHE_MS } }?.let { return it.rows }
        val rows = runCatchingCancellable { fetch(type, year, week) }.getOrNull() ?: return emptyList()
        synchronized(memo) { memo[key] = Entry(now, rows) }
        return rows
    }

    private suspend fun fetch(type: String, year: Int, week: Int): List<ScheduledEpisode> =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("$BASE/$type?year=$year&week=$week&tz=UTC")
                .header("Accept", "application/json")
                .header("Authorization", "Bearer ${BuildConfig.ANIMESCHEDULE_TOKEN}")
                .header("User-Agent", "AniFuse/1")
                .get()
                .build()
            ExtensionHttp.client.newCall(req).await().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                parse(resp.body?.string().orEmpty(), type == "dub")
            }
        }

    internal fun parse(body: String, dub: Boolean): List<ScheduledEpisode> {
        val arr = runCatching { JSONArray(body) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                // `sub` falls back to raw upstream; keep only the track we asked for.
                val air = o.optString("airType")
                if (air.isNotEmpty() && air != (if (dub) "dub" else "sub")) continue
                val episode = o.optInt("episodeNumber")
                if (episode <= 0) continue
                val at = runCatching { OffsetDateTime.parse(o.optString("episodeDate")).toEpochSecond() }
                    .getOrDefault(0L)
                add(
                    ScheduledEpisode(
                        title = o.optString("title"),
                        romaji = o.optString("romaji"),
                        english = o.optString("english"),
                        episode = episode,
                        airedAtEpochSec = at,
                        dub = dub,
                    ),
                )
            }
        }
    }
}
