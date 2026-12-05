// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class TenraiBroadcastTest {
    private val copenhagen = ZoneId.of("Europe/Copenhagen")

    // Wednesday 3 Dec 2025, 12:00 in Copenhagen (UTC+1, winter time).
    private val now = ZonedDateTime.of(2025, 12, 3, 12, 0, 0, 0, copenhagen)

    @Test
    fun parsesMalParts() {
        val slot = parseMalBroadcast("Fridays", "23:00", "Asia/Tokyo")!!
        assertEquals(DayOfWeek.FRIDAY, slot.day)
        assertEquals(LocalTime.of(23, 0), slot.time)
        assertEquals(ZoneId.of("Asia/Tokyo"), slot.zone)
        assertEquals(DayOfWeek.SUNDAY, parseMalBroadcast("sun", "9:30", null)!!.day)
        assertEquals(LocalTime.of(9, 30), parseMalBroadcast("Sunday", "9:30", null)!!.time)
    }

    @Test
    fun unknownSlotsAreNull() {
        assertNull(parseMalBroadcast("Unknown", "23:00", "Asia/Tokyo"))
        assertNull(parseMalBroadcast("Fridays", null, "Asia/Tokyo"))
        assertNull(parseMalBroadcast(null, "23:00", "Asia/Tokyo"))
        assertNull(parseMalBroadcast("Fridays", "late", "Asia/Tokyo"))
    }

    @Test
    fun convertsToTheViewersTime() {
        val slot = parseMalBroadcast("Fridays", "23:00", "Asia/Tokyo")!!
        assertEquals("Fri 23:00 JST", slot.sourceLabel())
        assertEquals("Fri 15:00", slot.localLabel(now))
        assertEquals("Fri 23:00 JST · Fri 15:00 your time", slot.line(now))
        assertFalse(slot.sameAsLocal(now))
    }

    @Test
    fun aLateNightSlotMovesToThePreviousLocalDay() {
        val slot = parseMalBroadcast("Saturdays", "01:30", "Asia/Tokyo")!!
        assertEquals("Fri 17:30", slot.localLabel(now))
        val next = slot.nextLocal(now)
        assertEquals(DayOfWeek.FRIDAY, next.dayOfWeek)
        assertEquals(5, next.dayOfMonth)
    }

    @Test
    fun summerTimeShiftsTheLocalHour() {
        val july = ZonedDateTime.of(2025, 7, 2, 12, 0, 0, 0, copenhagen)
        val slot = parseMalBroadcast("Fridays", "23:00", "Asia/Tokyo")!!
        assertEquals("Fri 16:00", slot.localLabel(july))
    }

    @Test
    fun sameZoneShowsOneTime() {
        val tokyoNow = now.withZoneSameInstant(ZoneId.of("Asia/Tokyo"))
        val slot = parseMalBroadcast("Fridays", "23:00", "Asia/Tokyo")!!
        assertTrue(slot.sameAsLocal(tokyoNow))
        assertEquals("Fri 23:00 JST", slot.line(tokyoNow))
    }

    @Test
    fun nextStartRollsToNextWeekOnceItHasPassed() {
        val slot = parseMalBroadcast("Wednesdays", "18:00", "Asia/Tokyo")!!
        // 18:00 JST Wednesday = 10:00 Copenhagen, already passed at 12:00.
        val next = slot.nextLocal(now)
        assertEquals(10, next.dayOfMonth)
        assertEquals(10, next.hour)
    }

    @Test
    fun scheduleKeyIsMalsWeekday() {
        assertEquals("friday", malScheduleKey(DayOfWeek.FRIDAY))
    }
}
