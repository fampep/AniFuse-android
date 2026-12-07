// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.mal

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MalLinkTest {
    private fun tokens(tag: String) = MalTokens("a-$tag", "r-$tag", 9_000L)

    private fun linked(at: Long, tag: String = at.toString(), tokensAt: Long = at) =
        MalLinkRecord(linkedAtMs = at, tokens = tokens(tag), tokensAtMs = tokensAt, name = "n-$tag")

    @Test
    fun nothingKnownOnEitherSideStaysEmpty() {
        val merged = mergeMalLink(MalLinkRecord(), null)
        assertFalse(merged.known)
        assertFalse(merged.connected)
        assertFalse(mergeMalLink(MalLinkRecord(), MalLinkRecord()).known)
    }

    @Test
    fun newPhoneAdoptsTheAccountsLink() {
        val merged = mergeMalLink(MalLinkRecord(), linked(100))
        assertTrue(merged.connected)
        assertEquals("r-100", merged.tokens?.refresh)
        assertEquals("n-100", merged.name)
    }

    @Test
    fun disconnectOnAnotherDeviceRemovesTheLocalLink() {
        val local = linked(100)
        val remote = MalLinkRecord(linkedAtMs = 100, unlinkedAtMs = 200)
        val merged = mergeMalLink(local, remote)
        assertFalse(merged.connected)
        assertNull(merged.tokens)
        assertEquals(200L, merged.unlinkedAtMs)
    }

    @Test
    fun reconnectAfterTheDisconnectWins() {
        val local = linked(300)
        val remote = MalLinkRecord(linkedAtMs = 100, unlinkedAtMs = 200)
        val merged = mergeMalLink(local, remote)
        assertTrue(merged.connected)
        assertEquals("r-300", merged.tokens?.refresh)
    }

    @Test
    fun aTieBetweenLinkAndDisconnectCountsAsDisconnected() {
        val merged = mergeMalLink(linked(200), MalLinkRecord(unlinkedAtMs = 200))
        assertFalse(merged.connected)
    }

    @Test
    fun orderOfSyncingDoesNotChangeTheOutcome() {
        val a = linked(100)
        val b = MalLinkRecord(linkedAtMs = 100, unlinkedAtMs = 200)
        val c = linked(300)
        val abc = mergeMalLink(mergeMalLink(a, b), c)
        val cba = mergeMalLink(mergeMalLink(c, b), a)
        assertEquals(abc.connected, cba.connected)
        assertEquals(abc.tokens, cba.tokens)
        assertEquals(abc.unlinkedAtMs, cba.unlinkedAtMs)
        assertEquals(abc.linkedAtMs, cba.linkedAtMs)
    }

    @Test
    fun newestTokensOfTheSameLinkWin() {
        val local = linked(100, tag = "old", tokensAt = 150)
        val remote = linked(100, tag = "new", tokensAt = 400)
        assertEquals("r-new", mergeMalLink(local, remote).tokens?.refresh)
        assertEquals("r-new", mergeMalLink(remote, local).tokens?.refresh)
    }

    @Test
    fun tokensRefreshedOnAnOlderLinkNeverReplaceANewerLink() {
        // This phone refreshed its tokens at 900, but the account was relinked at 300.
        val local = linked(100, tag = "old", tokensAt = 900)
        val remote = linked(300, tag = "relinked", tokensAt = 300)
        val merged = mergeMalLink(local, remote)
        assertEquals("r-relinked", merged.tokens?.refresh)
        assertEquals(300L, merged.linkedAtMs)
    }

    @Test
    fun aRejectedRefreshTokenIsNotAdoptedAgain() {
        val merged = mergeMalLink(MalLinkRecord(linkedAtMs = 100), linked(100), rejectedRefresh = "r-100")
        assertNull(merged.tokens)
        assertFalse(merged.connected)
    }

    @Test
    fun aRejectedAccountCopyDoesNotCostThisPhoneItsGoodTokens() {
        val local = linked(100, tag = "mine", tokensAt = 150)
        val remote = linked(100, tag = "dead", tokensAt = 400)
        val merged = mergeMalLink(local, remote, rejectedRefresh = "r-dead")
        assertTrue(merged.connected)
        assertEquals("r-mine", merged.tokens?.refresh)
    }

    @Test
    fun tokensFromAnOlderLinkAreNeverUsedForANewerOne() {
        // Remote relinked at 300 but its tokens are missing; this phone's tokens belong to link 100.
        val local = linked(100, tag = "old")
        val remote = MalLinkRecord(linkedAtMs = 300)
        val merged = mergeMalLink(local, remote)
        assertFalse(merged.connected)
        assertNull(merged.tokens)
        assertEquals(300L, merged.linkedAtMs)
    }

    @Test
    fun aLocalLinkSurvivesAnAccountThatNeverHadOne() {
        val merged = mergeMalLink(linked(100), null)
        assertTrue(merged.connected)
        assertTrue(mergeMalLink(linked(100), MalLinkRecord()).connected)
    }

    @Test
    fun vaultJsonRoundTripsAndOnlyCarriesTokensWhileLinked() {
        val record = linked(500).copy(picture = "https://img/p.png")
        val back = MalLinkRecord.fromJson(JSONObject(record.toJson().toString()))
        assertNotNull(back)
        assertEquals(record, back)

        val unlinked = MalLinkRecord(linkedAtMs = 100, unlinkedAtMs = 200, tokens = tokens("x"))
        val json = unlinked.toJson()
        assertFalse(json.has("access"))
        assertFalse(json.has("refresh"))
        val read = MalLinkRecord.fromJson(JSONObject(json.toString()))
        assertEquals(200L, read?.unlinkedAtMs)
        assertNull(read?.tokens)
    }

    @Test
    fun fromJsonIgnoresMissingOrEmptyBlocks() {
        assertNull(MalLinkRecord.fromJson(null))
        assertNull(MalLinkRecord.fromJson(JSONObject("{}")))
        assertNull(MalLinkRecord.fromJson(JSONObject("""{"access":"a","refresh":"r"}""")))
        val half = MalLinkRecord.fromJson(JSONObject("""{"linked_at_ms":5,"access":"a"}"""))
        assertNull(half?.tokens)
        assertEquals(5L, half?.linkedAtMs)
    }
}
