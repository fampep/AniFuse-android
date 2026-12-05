// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TenraiHttpTest {
    @Test
    fun limiterNeverStartsMoreThanFourInASecond() {
        var now = 0L
        val limiter = TenraiRateLimiter(clock = { now }, sleep = { now += it })
        val starts = (1..9).map { limiter.acquire(); now }
        assertEquals(listOf(0L, 0L, 0L, 0L, 1000L, 1000L, 1000L, 1000L, 2000L), starts)
    }

    @Test
    fun limiterHoldsTheMinuteCeiling() {
        var now = 0L
        val limiter = TenraiRateLimiter(perSecond = 1000, perMinute = 110, clock = { now }, sleep = { now += it })
        repeat(110) { limiter.acquire() }
        assertEquals(0L, now)
        limiter.acquire()
        assertEquals(60_000L, now)
    }

    @Test
    fun penaltyDelaysTheNextStart() {
        var now = 0L
        val limiter = TenraiRateLimiter(clock = { now }, sleep = { now += it })
        limiter.penalize(5_000L)
        limiter.acquire()
        assertEquals(5_000L, now)
    }

    @Test
    fun retryAfterReadsSecondsDatesAndGarbage() {
        assertEquals(7_000L, tenraiRetryAfterMs("7", 0L))
        assertEquals(2_000L, tenraiRetryAfterMs(null, 0L))
        assertEquals(2_000L, tenraiRetryAfterMs("soon", 0L))
        val at = java.time.ZonedDateTime.parse("Wed, 21 Oct 2026 07:28:10 GMT", java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME)
            .toInstant().toEpochMilli()
        assertEquals(10_000L, tenraiRetryAfterMs("Wed, 21 Oct 2026 07:28:10 GMT", at - 10_000L))
    }

    @Test
    fun breakerOpensAfterThreeFailuresAndClosesOnSuccess() {
        var now = 0L
        val breaker = TenraiBreaker(clock = { now })
        repeat(2) { breaker.failure() }
        assertFalse(breaker.isOpen())
        breaker.failure()
        assertTrue(breaker.isOpen())
        now = 60_001L
        assertFalse(breaker.isOpen())
        breaker.failure(); breaker.success(); breaker.failure(); breaker.failure()
        assertFalse(breaker.isOpen())
    }

    @Test
    fun ttlFollowsTheEndpoint() {
        assertEquals(6 * 3600L, tenraiTtlSeconds("/v1/anime/1/full", null))
        assertEquals(1800L, tenraiTtlSeconds("/v1/top/anime", "limit=10"))
        assertEquals(600L, tenraiTtlSeconds("/v1/anime", "q=naruto"))
        assertEquals(3 * 3600L, tenraiTtlSeconds("/v1/seasons/2026/fall", "page=1"))
    }

    @Test
    fun fallbackMapsPrimaryToTheMirrorOnly() {
        val mapped = tenraiFallbackUrl("$TENRAI_BASE/anime/20/full?x=1".toHttpUrl())
        assertEquals("$TENRAI_FALLBACK_BASE/anime/20/full?x=1", mapped.toString())
        assertNull(tenraiFallbackUrl("$TENRAI_FALLBACK_BASE/anime/20/full".toHttpUrl()))
        assertNull(tenraiFallbackUrl("https://example.com/v1/anime".toHttpUrl()))
    }

    // --- retry interceptor against a scripted terminal interceptor ---

    private class Script(private val replies: ArrayDeque<(Request) -> Response>) : Interceptor {
        val seen = mutableListOf<String>()
        override fun intercept(chain: Interceptor.Chain): Response {
            seen += chain.request().url.toString()
            return replies.removeFirst()(chain.request())
        }
    }

    private fun reply(code: Int, vararg headers: Pair<String, String>): (Request) -> Response = { req ->
        Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("m")
            .apply { headers.forEach { header(it.first, it.second) } }
            .body("{}".toResponseBody()).build()
    }

    private fun client(script: Script, sleeps: MutableList<Long>, now: () -> Long = { 0L }): OkHttpClient {
        val limiter = TenraiRateLimiter(clock = now, sleep = {})
        return OkHttpClient.Builder()
            .addInterceptor(TenraiRetryInterceptor(TenraiBreaker(clock = now), { limiter }, { sleeps += it }, now))
            .addInterceptor(script)
            .build()
    }

    private fun get(c: OkHttpClient, url: String = "$TENRAI_BASE/anime/1/full") =
        c.newCall(Request.Builder().url(url).build()).execute()

    @Test
    fun a429WaitsRetryAfterThenRetriesTheSameUrl() {
        val script = Script(ArrayDeque(listOf(reply(429, "Retry-After" to "3"), reply(200))))
        val sleeps = mutableListOf<Long>()
        val r = get(client(script, sleeps))
        assertEquals(200, r.code)
        // Waited the full Retry-After, in short slices so a cancelled call can leave early.
        assertEquals(3_000L, sleeps.sum())
        assertTrue(sleeps.all { it <= 100L })
        assertEquals(2, script.seen.size)
        assertEquals(script.seen[0], script.seen[1])
    }

    @Test
    fun aFailingPrimaryFallsBackToTheMirror() {
        val script = Script(ArrayDeque(listOf(reply(503), reply(503), reply(200))))
        val sleeps = mutableListOf<Long>()
        val r = get(client(script, sleeps))
        assertEquals(200, r.code)
        assertEquals(3, script.seen.size)
        assertTrue(script.seen[2].startsWith(TENRAI_FALLBACK_BASE))
    }

    @Test
    fun a404IsReturnedAsIsWithoutFallback() {
        val script = Script(ArrayDeque(listOf(reply(404))))
        val r = get(client(script, mutableListOf()))
        assertEquals(404, r.code)
        assertEquals(1, script.seen.size)
    }

    @Test
    fun aLongRetryAfterGivesUpInsteadOfBlocking() {
        val script = Script(ArrayDeque(listOf(reply(429, "Retry-After" to "120"), reply(200))))
        val sleeps = mutableListOf<Long>()
        val r = get(client(script, sleeps))
        assertTrue(sleeps.isEmpty())
        assertEquals(200, r.code) // served by the mirror
        assertTrue(script.seen[1].startsWith(TENRAI_FALLBACK_BASE))
    }
}
