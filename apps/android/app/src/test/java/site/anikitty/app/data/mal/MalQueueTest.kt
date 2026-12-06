// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.mal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MalQueueTest {
    @Test
    fun editsCoalescePerTitle() {
        val q = MalQueue()
            .enqueue(21, 1, MalEdit(status = "watching", watched = 3), nowMs = 10)
            .enqueue(21, 1, MalEdit(score = 8), nowMs = 20)
        assertEquals(1, q.size)
        val p = q.items.getValue(21)
        assertEquals("watching", p.status)
        assertEquals(3, p.watched)
        assertEquals(8, p.score)
        assertEquals(20L, p.updatedAtMs)
    }

    @Test
    fun deleteReplacesAndLaterEditCancelsDelete() {
        val deleted = MalQueue()
            .enqueue(5, 1, MalEdit(status = "watching", watched = 2, score = 7), 1)
            .enqueue(5, 1, MalEdit(delete = true), 2)
        val d = deleted.items.getValue(5)
        assertTrue(d.delete)
        assertNull(d.status)
        assertNull(d.score)
        val back = deleted.enqueue(5, 1, MalEdit(status = "plan_to_watch"), 3).items.getValue(5)
        assertFalse(back.delete)
        assertEquals("plan_to_watch", back.status)
        assertNull(back.score)
    }

    @Test
    fun invalidMalIdIsIgnored() {
        assertEquals(0, MalQueue().enqueue(0, 1, MalEdit(watched = 1), 1).size)
    }

    @Test
    fun sentOnlyDropsTheVersionThatWasSent() {
        val q = MalQueue().enqueue(9, 1, MalEdit(watched = 1), 100)
        val inFlight = q.items.getValue(9)
        val editedMeanwhile = q.enqueue(9, 1, MalEdit(watched = 2), 200)
        assertEquals(1, editedMeanwhile.sent(inFlight).size)
        assertEquals(0, q.sent(inFlight).size)
    }

    @Test
    fun retryBacksOffAndDueRespectsIt() {
        val q = MalQueue().enqueue(9, 1, MalEdit(watched = 1), 100)
        val item = q.items.getValue(9)
        val r1 = q.retryLater(item, nowMs = 1_000)
        assertEquals(1, r1.items.getValue(9).attempts)
        assertEquals(1_000 + 30_000L, r1.items.getValue(9).nextAttemptAtMs)
        assertTrue(r1.due(1_000).isEmpty())
        assertEquals(1, r1.due(31_000).size)
        val r2 = r1.retryLater(r1.items.getValue(9), nowMs = 31_000)
        assertEquals(31_000 + 60_000L, r2.items.getValue(9).nextAttemptAtMs)
        assertEquals(1, r2.readyNow().due(31_000).size)
    }

    @Test
    fun backoffIsCappedAtAnHour() {
        assertEquals(30_000L, MalQueue.backoffMs(1))
        assertEquals(60_000L, MalQueue.backoffMs(2))
        assertEquals(3_600_000L, MalQueue.backoffMs(50))
    }

    @Test
    fun aNewEditResetsBackoff() {
        val q = MalQueue().enqueue(9, 1, MalEdit(watched = 1), 100)
        val waiting = q.retryLater(q.items.getValue(9), 1_000)
        val p = waiting.enqueue(9, 1, MalEdit(watched = 2), 2_000).items.getValue(9)
        assertEquals(0, p.attempts)
        assertEquals(0L, p.nextAttemptAtMs)
    }

    @Test
    fun jsonRoundTrip() {
        val q = MalQueue()
            .enqueue(1, 11, MalEdit(status = "completed", watched = 12, score = 9), 5)
            .enqueue(2, 22, MalEdit(delete = true), 6)
        val back = MalQueue.fromJson(q.toJson())
        assertEquals(q, back)
        assertEquals(0, MalQueue.fromJson("not json").size)
        assertEquals(0, MalQueue.fromJson(null).size)
    }

    @Test
    fun httpOutcomes() {
        assertEquals(MalPushOutcome.SENT, malPushOutcome(200))
        assertEquals(MalPushOutcome.SIGNED_OUT, malPushOutcome(401))
        assertEquals(MalPushOutcome.DROP, malPushOutcome(404))
        assertEquals(MalPushOutcome.DROP, malPushOutcome(400))
        assertEquals(MalPushOutcome.RETRY, malPushOutcome(429))
        assertEquals(MalPushOutcome.RETRY, malPushOutcome(503))
    }

    @Test
    fun libraryPlanSkipsTitlesWithoutMalId() {
        val plan = malLibraryPlan(
            listOf(
                MalLibraryRow(1, 100, "CURRENT", 3, 12, 80),
                MalLibraryRow(2, null, "COMPLETED", 12, 12, null),
                MalLibraryRow(3, 300, null, 12, 12, null),
                MalLibraryRow(4, 400, null, 0, null, null),
                MalLibraryRow(5, 0, "PLANNING", 0, null, null),
            ),
        )
        assertEquals(2, plan.skipped)
        assertEquals(listOf(1, 3), plan.sends.map { it.first.anilistId })
        assertEquals(MalEdit(status = "watching", watched = 3, score = 8), plan.sends[0].second)
        assertEquals(MalEdit(status = "completed", watched = 12, score = null), plan.sends[1].second)
    }
}
