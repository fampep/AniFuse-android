// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.util.concurrent.ConcurrentHashMap

/** One weekly slot from MAL's broadcast schedule. */
internal data class TenraiScheduleItem(
    val malId: Int,
    val title: String,
    val imageUrl: String?,
    val slot: MalBroadcast?,
    val score: Double?,
    val members: Int?,
    val studios: List<String>,
)

/** A schedule row placed in the viewer's week: [localAt] is the next start in their zone. */
internal data class LocalScheduleRow(
    val item: TenraiScheduleItem,
    val localAt: ZonedDateTime,
)

/** Parses `/schedules` rows. Pure, unit-tested. */
internal fun parseTenraiSchedule(rows: JSONArray): List<TenraiScheduleItem> {
    val out = ArrayList<TenraiScheduleItem>(rows.length())
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val id = row.optInt("mal_id", 0).takeIf { it > 0 } ?: continue
        val title = row.optString("title_english").trim().takeIf { it.isNotEmpty() && !it.equals("null", true) }
            ?: row.optString("title").trim().takeIf { it.isNotEmpty() && !it.equals("null", true) }
            ?: continue
        val broadcast = row.optJSONObject("broadcast")
        val studios = ArrayList<String>()
        row.optJSONArray("studios")?.let { list ->
            for (s in 0 until list.length()) {
                list.optJSONObject(s)?.optString("name")?.trim()?.takeIf { it.isNotEmpty() }?.let(studios::add)
            }
        }
        out += TenraiScheduleItem(
            malId = id,
            title = title,
            imageUrl = row.optJSONObject("images")?.optJSONObject("jpg")
                ?.let { jpg -> jpg.optString("large_image_url").ifBlank { jpg.optString("image_url") } }
                ?.trim()?.takeIf { it.startsWith("http") },
            slot = broadcast?.let {
                parseMalBroadcast(it.optString("day"), it.optString("time"), it.optString("timezone"))
            },
            score = row.optDouble("score", Double.NaN).takeIf { !it.isNaN() && it > 0.0 },
            members = row.optInt("members", 0).takeIf { it > 0 },
            studios = studios,
        )
    }
    return out
}

/**
 * Rows that start on [localDay] in the viewer's zone, earliest first. MAL lists
 * slots by Japanese weekday, so the caller passes the neighbouring JST days too.
 * Pure, unit-tested.
 */
internal fun tenraiLocalDay(
    items: List<TenraiScheduleItem>,
    localDay: DayOfWeek,
    now: ZonedDateTime,
): List<LocalScheduleRow> = items
    .distinctBy { it.malId }
    .mapNotNull { item ->
        val slot = item.slot ?: return@mapNotNull null
        // Anchor to the start of today so a show that aired an hour ago still lists for today.
        val at = slot.nextLocal(now.toLocalDate().atStartOfDay(now.zone))
        LocalScheduleRow(item, at).takeIf { at.dayOfWeek == localDay }
    }
    .sortedBy { it.localAt.toLocalTime() }

/** MAL's weekly schedule, one request per Japanese weekday, cached 3 h. */
internal object TenraiScheduleStore {
    private const val BASE = TENRAI_BASE
    private const val TTL_MS = 3 * 60 * 60 * 1000L
    private val cache = ConcurrentHashMap<DayOfWeek, Pair<Long, List<TenraiScheduleItem>>>()

    suspend fun malDay(day: DayOfWeek): List<TenraiScheduleItem> {
        cache[day]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= TTL_MS) return value
            cache.remove(day)
        }
        return withContext(Dispatchers.IO) {
            val url = "$BASE/schedules?filter=${malScheduleKey(day)}&kids=false&sfw&limit=25&order_by=members&sort=desc"
            val body = TenraiHttp.getString(url) ?: return@withContext emptyList()
            val rows = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull()
                ?: return@withContext emptyList()
            parseTenraiSchedule(rows).also { if (it.isNotEmpty()) cache[day] = System.currentTimeMillis() to it }
        }
    }

    /** Everything that airs on [localDay] in the viewer's zone (reads the JST day before, of and after). */
    suspend fun localDay(localDay: DayOfWeek, now: ZonedDateTime = ZonedDateTime.now()): List<LocalScheduleRow> {
        val days = listOf(localDay.minus(1), localDay, localDay.plus(1))
        val items = days.flatMap { day -> runCatching { malDay(day) }.getOrDefault(emptyList()) }
        return tenraiLocalDay(items, localDay, now)
    }
}
