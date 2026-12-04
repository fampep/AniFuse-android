// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** TV sign-in by QR: code parsing and the pair/start, pair/poll shapes from accounts fb1ed58. */
class AccountPairTest {
    @Test
    fun parsesTypedCodes() {
        assertEquals("ABC234", parseAccountPairCode("ABC 234"))
        assertEquals("ABC234", parseAccountPairCode(" abc-234 "))
        assertEquals("ABC234", parseAccountPairCode("abc234"))
    }

    @Test
    fun parsesQrAndAppLinks() {
        assertEquals("XYZ789", parseAccountPairCode("https://account.anikitty.moe/pair?c=XYZ789"))
        assertEquals("XYZ789", parseAccountPairCode("https://account.anikitty.moe/pair?c=xyz%20789"))
        assertEquals("XYZ789", parseAccountPairCode("anikitty://tvpair?c=XYZ789"))
    }

    @Test
    fun rejectsOtherHostsAndBadCodes() {
        assertNull(parseAccountPairCode("https://evil.example/pair?c=XYZ789"))
        assertNull(parseAccountPairCode("https://account.anikitty.moe/other?c=XYZ789"))
        assertNull(parseAccountPairCode("anikitty://pair?code=ABC234&host=192.168.1.2&port=8080"))
        assertNull(parseAccountPairCode("ABC23"))
        assertNull(parseAccountPairCode("ABC2345"))
        assertNull(parseAccountPairCode("ABC0O1")) // 0, O, 1 are not in the alphabet
        assertNull(parseAccountPairCode(""))
        assertNull(parseAccountPairCode(null))
    }

    @Test
    fun formatsAndFiltersInput() {
        assertEquals("ABC 234", spacedAccountPairCode("ABC234"))
        assertEquals("ABC234", accountPairCodeInput("abc 2340"))
        assertEquals("AB", accountPairCodeInput("a-b"))
    }

    @Test
    fun parsesStartAndPoll() {
        val start = parsePairStart(
            JSONObject(
                """{"device_code":"d3v1c3","user_code":"ABC 234","qr_url":"https://account.anikitty.moe/pair?c=ABC234",""" +
                    """"verification_url":"https://account.anikitty.moe/pair","expires_in":599,"interval":5}""",
            ),
        )
        assertEquals("d3v1c3", start.deviceCode)
        assertEquals("ABC 234", start.userCode)
        assertEquals(599, start.expiresInSec)
        assertEquals(5, start.intervalSec)

        assertEquals(PairPollResult.Pending, parsePairPoll(200, JSONObject("""{"status":"pending","interval":5}""")))
        assertEquals(PairPollResult.SlowDown(5), parsePairPoll(200, JSONObject("""{"status":"slow_down","interval":5}""")))
        assertEquals(PairPollResult.Denied, parsePairPoll(200, JSONObject("""{"status":"denied"}""")))
        assertEquals(PairPollResult.Expired, parsePairPoll(410, JSONObject("""{"status":"expired"}""")))
        val ok = parsePairPoll(
            200,
            JSONObject(
                """{"status":"approved","token":"tok","expires":"2027-03-04T00:00:00Z",""" +
                    """"user":{"id":7,"email":"a@b.c","username":"lukas","avatar_url":"","banner_url":"","bio":""}}""",
            ),
        )
        assertTrue(ok is PairPollResult.Approved)
        ok as PairPollResult.Approved
        assertEquals("tok", ok.token)
        assertEquals(7L, ok.user.id)
        assertEquals("lukas", ok.user.username)
    }
}
