// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.mal

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MalTokensTest {
    private class Box(var tokens: MalTokens?)

    @Test fun parseReadsExpiry() {
        val t = MalTokens.parse("""{"token_type":"Bearer","expires_in":3600,"access_token":"a","refresh_token":"r"}""", 1_000L)
        assertEquals(MalTokens("a", "r", 1_000L + 3_600_000L), t)
        assertNull(MalTokens.parse("""{"access_token":"a"}""", 0L))
        assertNull(MalTokens.parse("nope", 0L))
    }

    @Test fun freshTokenIsUsedWithoutRefreshing() = runBlocking {
        val box = Box(MalTokens("a", "r", 10_000_000L))
        var refreshes = 0
        val gate = MalTokenGate({ box.tokens }, { box.tokens = it }, { refreshes++; null }, clock = { 0L })
        assertEquals("a", gate.access())
        assertEquals(0, refreshes)
    }

    @Test fun expiredTokenRefreshesOnceForManyCallers() = runBlocking {
        val box = Box(MalTokens("old", "r1", 0L))
        var refreshes = 0
        val gate = MalTokenGate(
            { box.tokens },
            { box.tokens = it },
            { r -> refreshes++; delay(20); assertEquals("r1", r); MalTokens("new", "r2", 10_000_000L) },
            clock = { 1_000L },
        )
        val got = (1..5).map { async { gate.access() } }.awaitAll()
        assertEquals(List(5) { "new" }, got)
        assertEquals(1, refreshes)
        assertEquals("r2", box.tokens?.refresh)
    }

    @Test fun unauthorizedRefreshesButReusesANewerToken() = runBlocking {
        val box = Box(MalTokens("a", "r", 10_000_000L))
        var refreshes = 0
        val gate = MalTokenGate({ box.tokens }, { box.tokens = it }, { refreshes++; MalTokens("b", "r2", 10_000_000L) }, clock = { 0L })
        assertEquals("b", gate.afterUnauthorized("a"))
        // A second caller that also failed with "a" gets "b" without another refresh.
        assertEquals("b", gate.afterUnauthorized("a"))
        assertEquals(1, refreshes)
    }

    @Test fun rejectedRefreshSignsOut() = runBlocking {
        val box = Box(MalTokens("a", "r", 0L))
        val gate = MalTokenGate({ box.tokens }, { box.tokens = it }, { null }, clock = { 1_000L })
        val failed = runCatching { gate.access() }.exceptionOrNull()
        assertTrue(failed is MalSignedOutException)
        assertNull(box.tokens)
        assertNull(gate.access())
    }
}
