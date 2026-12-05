// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTest {
    @Test
    fun lockDueRules() {
        val min = 60_000L
        assertFalse(AppLock.lockDue(0L, 10 * min, min))
        assertFalse(AppLock.lockDue(10 * min, 10 * min + 30_000L, min))
        assertTrue(AppLock.lockDue(10 * min, 11 * min, min))
        assertTrue(AppLock.lockDue(10 * min, 10 * min + 1, 0L))
        // Clock went backwards: lock to be safe.
        assertTrue(AppLock.lockDue(10 * min, 5 * min, min))
    }
}
