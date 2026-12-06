// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.mal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder

class MalOAuthCoreTest {
    private val allowed = Regex("^[A-Za-z0-9._~-]+$")

    @Test fun verifierIsLongEnoughAndUnreserved() {
        val v = MalOAuthCore.newVerifier()
        assertTrue(v.length in 43..128)
        assertTrue(allowed.matches(v))
        assertNotEquals(v, MalOAuthCore.newVerifier())
        assertEquals(43, MalOAuthCore.newVerifier(length = 43).length)
        assertEquals(128, MalOAuthCore.newVerifier(length = 128).length)
    }

    @Test(expected = IllegalArgumentException::class) fun shortVerifierIsRejected() {
        MalOAuthCore.newVerifier(length = 42)
    }

    @Test fun plainChallengeIsTheVerifier() {
        val v = MalOAuthCore.newVerifier()
        assertEquals(v, MalOAuthCore.challengeFor(v))
    }

    @Test fun authorizeUrlCarriesEveryParameter() {
        val url = MalOAuthCore.authorizeUrl("cid", "v".repeat(50), "st8")
        assertTrue(url.startsWith(MalOAuthCore.AUTHORIZE + "?"))
        val q = url.substringAfter('?').split('&').associate {
            it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8")
        }
        assertEquals("code", q["response_type"])
        assertEquals("cid", q["client_id"])
        assertEquals("v".repeat(50), q["code_challenge"])
        assertEquals("plain", q["code_challenge_method"])
        assertEquals("st8", q["state"])
        assertEquals("anikitty://myanimelist", q["redirect_uri"])
    }

    @Test fun tokenBodiesAreFormEncoded() {
        val body = MalOAuthCore.codeExchangeBody("cid", "a b", "ver")
        assertTrue("grant_type=authorization_code" in body)
        assertTrue("code=a+b" in body)
        assertTrue("code_verifier=ver" in body)
        assertTrue("redirect_uri=anikitty%3A%2F%2Fmyanimelist" in body)
        assertTrue("grant_type=refresh_token" in MalOAuthCore.refreshBody("cid", "r"))
    }

    private val pending = MalPendingLogin(state = "good", verifier = "ver", startedAtMs = 1_000L)

    @Test fun matchingStateGivesTheCode() {
        val r = checkMalCallback(mapOf("code" to "abc", "state" to "good"), pending, 2_000L)
        assertEquals(MalCallback.Code("abc", "ver"), r)
    }

    @Test fun wrongMissingOrStaleStateFails() {
        assertTrue(checkMalCallback(mapOf("code" to "abc", "state" to "evil"), pending, 2_000L) is MalCallback.Failed)
        assertTrue(checkMalCallback(mapOf("code" to "abc"), pending, 2_000L) is MalCallback.Failed)
        assertTrue(checkMalCallback(mapOf("code" to "abc", "state" to "good"), null, 2_000L) is MalCallback.Failed)
        val late = 1_000L + MalOAuthCore.PENDING_TTL_MS + 1
        assertTrue(checkMalCallback(mapOf("code" to "abc", "state" to "good"), pending, late) is MalCallback.Failed)
    }

    @Test fun deniedAccessReadsAsCancelled() {
        val r = checkMalCallback(mapOf("error" to "access_denied", "state" to "good"), pending, 2_000L)
        assertEquals(MalCallback.Failed("MyAnimeList sign-in was cancelled"), r)
    }
}
