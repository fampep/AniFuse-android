// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * MAL's weekly broadcast slot ("Fridays", "23:00", "Asia/Tokyo"), kept as parts
 * so the app can show it in the viewer's own time zone. Pure, unit-tested.
 */
data class MalBroadcast(
    val day: DayOfWeek,
    val time: LocalTime,
    val zone: ZoneId,
) {
    /** The next start at or after [now], expressed in [now]'s zone. */
    fun nextLocal(now: ZonedDateTime): ZonedDateTime {
        val source = now.withZoneSameInstant(zone)
        var at = source.with(TemporalAdjusters.nextOrSame(day))
            .withHour(time.hour)
            .withMinute(time.minute)
            .withSecond(0)
            .withNano(0)
        if (at.isBefore(source)) at = at.plusWeeks(1)
        return at.withZoneSameInstant(now.zone)
    }

    /** "Fri 23:00 JST": the slot as MAL lists it. */
    fun sourceLabel(locale: Locale = Locale.US): String {
        // Fixed names for the usual broadcast zones: Android's ICU often prints "GMT+9" instead.
        val abbreviation = KNOWN_ZONES[zone.id] ?: run {
            val stamp = ZonedDateTime.of(2024, 1, 5, time.hour, time.minute, 0, 0, zone)
            DateTimeFormatter.ofPattern("zzz", locale).format(stamp)
        }
        return "${day.getDisplayName(TextStyle.SHORT, locale)} ${TIME.format(time)} $abbreviation"
    }

    /** "Fri 15:00": the same slot in the viewer's zone. */
    fun localLabel(now: ZonedDateTime, locale: Locale = Locale.US): String {
        val at = nextLocal(now)
        return "${at.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)} ${TIME.format(at)}"
    }

    /** True when the viewer is in the broadcaster's offset, so a second time would only repeat it. */
    fun sameAsLocal(now: ZonedDateTime): Boolean {
        val at = nextLocal(now)
        val source = at.withZoneSameInstant(zone)
        return at.dayOfWeek == source.dayOfWeek && at.toLocalTime() == source.toLocalTime()
    }

    /** "Fri 23:00 JST · Fri 15:00 your time", or just the MAL slot when both match. */
    fun line(now: ZonedDateTime, locale: Locale = Locale.US): String =
        if (sameAsLocal(now)) sourceLabel(locale) else "${sourceLabel(locale)} · ${localLabel(now, locale)} your time"

    private companion object {
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
        val KNOWN_ZONES = mapOf("Asia/Tokyo" to "JST", "Asia/Seoul" to "KST", "UTC" to "UTC", "Etc/UTC" to "UTC")
    }
}

/**
 * Parses MAL's broadcast parts. "Fridays" / "Friday" / "fri" all work; an
 * unknown day, a missing time or an "Unknown" slot returns null.
 */
fun parseMalBroadcast(day: String?, time: String?, timezone: String?): MalBroadcast? {
    val rawDay = day?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() } ?: return null
    val dayOfWeek = DayOfWeek.values().firstOrNull { entry ->
        val name = entry.name.lowercase(Locale.US)
        rawDay == name || rawDay == name + "s" || (rawDay.length >= 3 && name.startsWith(rawDay.removeSuffix("s")))
    } ?: return null
    val clock = time?.trim()?.takeIf { it.isNotEmpty() }
        ?.let { runCatching { LocalTime.parse(if (it.length == 4) "0$it" else it) }.getOrNull() }
        ?: return null
    val zone = timezone?.trim()?.takeIf { it.isNotEmpty() }
        ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
        ?: ZoneId.of("Asia/Tokyo")
    return MalBroadcast(dayOfWeek, clock, zone)
}

/** MAL weekday key for `/schedules?filter=` ("friday"). */
fun malScheduleKey(day: DayOfWeek): String = day.name.lowercase(Locale.US)
