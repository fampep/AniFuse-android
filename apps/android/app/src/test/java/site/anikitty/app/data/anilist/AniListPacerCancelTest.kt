// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anilist

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AniListPacerCancelTest {
    @Test
    fun aCallCancelledWhileQueuedGivesItsSlotBack() = runBlocking {
        var now = 0L
        var cancelSleep = false
        val pacer = AniListPacer(
            clock = { now },
            sleep = { wait ->
                if (cancelSleep) throw CancellationException("newer keystroke")
                now += wait
            },
        )
        pacer.run(background = false) { }
        cancelSleep = true
        try {
            pacer.run(background = false) { error("must not start") }
        } catch (_: CancellationException) {
        }
        cancelSleep = false
        var started = -1L
        pacer.run(background = false) { started = now }
        assertEquals(700L, started)
    }

    @Test
    fun aCancelledInteractiveCallDoesNotHoldBackgroundSync() = runBlocking {
        var now = 0L
        var cancelSleep = false
        val pacer = AniListPacer(
            clock = { now },
            sleep = { wait ->
                if (cancelSleep) throw CancellationException("cancelled")
                now += wait
            },
        )
        pacer.run(background = false) { }
        cancelSleep = true
        try {
            pacer.run(background = false) { }
        } catch (_: CancellationException) {
        }
        cancelSleep = false
        var ran = false
        pacer.run(background = true) { ran = true }
        assertTrue(ran)
    }
}
