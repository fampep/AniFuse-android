// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.data.servers.ladderFailoverOrder
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceFailoverTest {
    @Test
    fun aDeadHighRungFallsToTheSameFileBeforeAnotherProvider() {
        val headers = mapOf("Referer" to "https://watch.example/")
        val sources = listOf(
            PlayableSource(url = "https://cdn.example/1080.m3u8", label = "1080p", headers = headers, serverName = "HD"),
            PlayableSource(url = "https://other.example/1080.m3u8", label = "1080p", serverName = "Other"),
            PlayableSource(url = "https://cdn.example/720.m3u8", label = "720p", headers = headers, serverName = "HD"),
        )
        val ordered = ladderFailoverOrder(sources)
        assertEquals("https://cdn.example/720.m3u8", ordered[1].url)
        val decision = sourceFailover(
            index = 0,
            count = sources.size,
            livePositionMs = 8_000L,
            heldResumeMs = 0L,
            historyMs = 0L,
            allowHistory = false,
            sources = sources,
        )
        assertEquals(2, decision.nextIndex)
        assertEquals(8_000L, decision.resumeMs)
        assertEquals(2, lowerRungIndex(sources, 0, emptySet()))
        assertEquals(null, lowerRungIndex(sources, 0, setOf("cdn.example")))
    }

    @Test
    fun bufferedPlaybackKeepsTheLivePlayheadOnTheNextSource() {
        val decision = sourceFailover(
            index = 0,
            count = 3,
            livePositionMs = 12_400L,
            heldResumeMs = 2_000L,
            historyMs = 90_000L,
            allowHistory = true,
        )
        assertEquals(1, decision.nextIndex)
        assertEquals(12_400L, decision.resumeMs)
    }

    @Test
    fun errorBeforePlaybackUsesHistoryOnlyWhenAllowed() {
        val withHistory = sourceFailover(
            index = 0,
            count = 2,
            livePositionMs = 0L,
            heldResumeMs = 0L,
            historyMs = 48_000L,
            allowHistory = true,
        )
        assertEquals(48_000L, withHistory.resumeMs)
        val midEpisode = sourceFailover(
            index = 1,
            count = 2,
            livePositionMs = 400L,
            heldResumeMs = 0L,
            historyMs = 48_000L,
            allowHistory = false,
        )
        assertNull(midEpisode.nextIndex)
        assertEquals(400L, midEpisode.resumeMs)
    }

    @Test
    fun deadHostIsSkippedForADifferentCdn() {
        val urls = listOf(
            "https://cdn-a.example/a.m3u8",
            "https://user:token@cdn-a.example:443/b.m3u8?sig=1",
            "https://cdn-b.example/c.m3u8",
        )
        assertEquals("cdn-a.example", playbackHost(urls[0]))
        assertEquals("cdn-a.example", playbackHost(urls[1]))
        assertEquals(2, nextHealthySource(urls, 0, setOf("cdn-a.example")))
        // Playing the last row may still recover an earlier healthy host.
        assertEquals(0, nextHealthySource(urls, 2, setOf("cdn-b.example")))
        assertEquals(
            null,
            nextHealthySource(urls, 0, setOf("cdn-a.example", "cdn-b.example")),
        )
    }

    @Test
    fun failoverPrefersRaceScoreOverPlaylistOrder() {
        val urls = listOf(
            "https://cdn-hot.example/a.m3u8",
            "https://cdn-mid.example/b.m3u8",
            "https://cdn-dead.example/c.m3u8",
            "https://cdn-warm.example/d.m3u8",
        )
        val scores = mapOf(
            "cdn-hot.example" to 900,
            "cdn-mid.example" to 100,
            "cdn-warm.example" to 400,
            "cdn-dead.example" to 50,
        )
        // Playing the dead row — HOT earlier in the list must win (not forward-only).
        assertEquals(
            0,
            nextHealthySource(urls, fromIndex = 2, deadHosts = setOf("cdn-dead.example")) {
                scores[it] ?: 0
            },
        )
        // Higher score beats an earlier playlist index (warm 400 > mid 100).
        assertEquals(
            3,
            nextHealthySource(urls, fromIndex = 0, deadHosts = setOf("cdn-hot.example")) {
                scores[it] ?: 0
            },
        )
        // Equal scores → stable lower index.
        assertEquals(
            0,
            nextHealthySource(urls, fromIndex = 2, deadHosts = setOf("cdn-dead.example")) { 10 },
        )
        // All remaining dead → null.
        assertNull(
            nextHealthySource(
                urls,
                fromIndex = 0,
                deadHosts = setOf(
                    "cdn-hot.example",
                    "cdn-mid.example",
                    "cdn-dead.example",
                    "cdn-warm.example",
                ),
            ) { scores[it] ?: 0 },
        )
    }

    @Test
    fun exhaustedStallDefersWhileRefreshOverlayOwns() {
        assertTrue(stallExhaustedShouldDeferToRefresh(refreshingSources = true))
        assertFalse(stallExhaustedShouldDeferToRefresh(refreshingSources = false))
        // Post-swap settle must also defer — late stall from dead URL.
        assertTrue(
            stallExhaustedShouldDeferToRefresh(
                refreshingSources = false,
                settleAfterResolve = true,
            ),
        )
        assertFalse(
            stallExhaustedShouldDeferToRefresh(
                refreshingSources = false,
                settleAfterResolve = false,
            ),
        )
        // Settle/refresh: defer walk/paint; shadow only while still refreshing.
        assertTrue(
            phoneErrorDuringSettleShouldDefer(
                refreshingSources = true,
                settleAfterResolve = false,
                freshResolveHeld = false,
            ),
        )
        assertTrue(
            phoneErrorDuringSettleShouldDefer(
                refreshingSources = false,
                settleAfterResolve = true,
                freshResolveHeld = false,
            ),
        )
        assertTrue(
            phoneErrorDuringSettleShouldDefer(
                refreshingSources = false,
                settleAfterResolve = false,
                freshResolveHeld = true,
            ),
        )
        assertFalse(
            phoneErrorDuringSettleShouldDefer(
                refreshingSources = false,
                settleAfterResolve = false,
                freshResolveHeld = false,
            ),
        )
        // Cast failCastSource / cast applyPlaybackError defer matches phone.
        assertTrue(
            castFailShouldDefer(
                refreshingSources = true,
                settleAfterResolve = false,
                freshResolveHeld = false,
            ),
        )
        assertTrue(
            castFailShouldDefer(
                refreshingSources = false,
                settleAfterResolve = true,
                freshResolveHeld = false,
            ),
        )
        // Lone freshResolve must NOT defer failCastSource — reclaim needs recoverExhausted.
        assertFalse(
            castFailShouldDefer(
                refreshingSources = false,
                settleAfterResolve = false,
                freshResolveHeld = true,
            ),
        )
        assertFalse(
            castFailShouldDefer(
                refreshingSources = false,
                settleAfterResolve = false,
                freshResolveHeld = false,
            ),
        )
        assertTrue(phoneSettleAllowsShadowSwap(refreshingSources = true, settleAfterResolve = false))
        assertFalse(phoneSettleAllowsShadowSwap(refreshingSources = false, settleAfterResolve = true))
        assertFalse(phoneSettleAllowsShadowSwap(refreshingSources = true, settleAfterResolve = true))
        // Settle stall must not sink playlist[0] (already the standby).
        assertFalse(settleStallShouldSinkPlaylistHost(settleAfterResolve = true))
        assertTrue(settleStallShouldSinkPlaylistHost(settleAfterResolve = false))
        // Cast trickle mirrors phone: settle defer, refresh shadow-only, else failCast.
        assertEquals(
            CastTrickleAction.Defer,
            castTrickleStallAction(refreshingSources = false, settleAfterResolve = true),
        )
        assertEquals(
            CastTrickleAction.ShadowOnly,
            castTrickleStallAction(refreshingSources = true, settleAfterResolve = false),
        )
        assertEquals(
            CastTrickleAction.Defer,
            castTrickleStallAction(refreshingSources = true, settleAfterResolve = true),
        )
        assertEquals(
            CastTrickleAction.FailCast,
            castTrickleStallAction(refreshingSources = false, settleAfterResolve = false),
        )
        // Soft settle Defers; hard fail Defers only while predecessor still live.
        assertEquals(
            CastTrickleAction.Defer,
            castFailSourceAction(
                refreshingSources = false,
                settleAfterResolve = true,
                wantUrl = "https://cdn/b.m3u8",
                castPlayingUrl = "https://cdn/a.m3u8",
                castLoadedUrl = "https://cdn/a.m3u8",
            ),
        )
        assertTrue(
            castFailIsPredecessorStillLive(
                wantUrl = "https://cdn/b.m3u8",
                castPlayingUrl = "https://cdn/a.m3u8",
                castLoadedUrl = "https://cdn/a.m3u8",
            ),
        )
        // abortLoad cleared URLs before onError — still FailCast (want load died).
        assertFalse(
            castFailIsPredecessorStillLive(
                wantUrl = "https://cdn/b.m3u8",
                castPlayingUrl = null,
                castLoadedUrl = null,
            ),
        )
        assertEquals(
            CastTrickleAction.FailCast,
            castFailSourceAction(
                refreshingSources = false,
                settleAfterResolve = true,
                wantUrl = "https://cdn/b.m3u8",
                castPlayingUrl = null,
                castLoadedUrl = null,
            ),
        )
        assertEquals(
            CastTrickleAction.FailCast,
            castFailSourceAction(
                refreshingSources = false,
                settleAfterResolve = true,
                wantUrl = "https://cdn/b.m3u8",
                castPlayingUrl = "https://cdn/b.m3u8",
                castLoadedUrl = "https://cdn/b.m3u8",
            ),
        )
        // Cast settle waits on receiver media — phone Exo match is not enough.
        assertFalse(
            castSettleMediaMatches(
                wantUrl = "https://cdn/b.m3u8",
                castPlayingUrl = null,
                castLoadedUrl = "https://cdn/a.m3u8",
                loadInFlight = false,
            ),
        )
        assertFalse(
            castSettleMediaMatches(
                wantUrl = "https://cdn/b.m3u8",
                castPlayingUrl = "https://cdn/b.m3u8",
                castLoadedUrl = "https://cdn/b.m3u8",
                loadInFlight = true,
            ),
        )
        assertTrue(
            castSettleMediaMatches(
                wantUrl = "https://cdn/b.m3u8",
                castPlayingUrl = "https://cdn/b.m3u8",
                castLoadedUrl = "https://cdn/a.m3u8",
                loadInFlight = false,
            ),
        )
        assertFalse(
            castSettleLatchShouldClear(
                settleAfterResolve = true,
                isCasting = true,
                phoneUri = "https://cdn/b.m3u8",
                wantUrl = "https://cdn/b.m3u8",
                castPlayingUrl = null,
                castLoadedUrl = "https://cdn/a.m3u8",
                loadInFlight = false,
                deadlinePassed = false,
            ),
        )
        assertTrue(
            castSettleLatchShouldClear(
                settleAfterResolve = true,
                isCasting = true,
                phoneUri = "https://cdn/a.m3u8",
                wantUrl = "https://cdn/b.m3u8",
                castPlayingUrl = "https://cdn/b.m3u8",
                castLoadedUrl = "https://cdn/b.m3u8",
                loadInFlight = false,
                deadlinePassed = false,
            ),
        )
        assertTrue(
            castSettleLatchShouldClear(
                settleAfterResolve = true,
                isCasting = false,
                phoneUri = "https://cdn/b.m3u8",
                wantUrl = "https://cdn/b.m3u8",
                castPlayingUrl = null,
                castLoadedUrl = null,
                loadInFlight = false,
                deadlinePassed = false,
            ),
        )
        assertTrue(
            castSettleLatchShouldClear(
                settleAfterResolve = true,
                isCasting = true,
                phoneUri = "https://cdn/b.m3u8",
                wantUrl = "https://cdn/b.m3u8",
                castPlayingUrl = null,
                castLoadedUrl = null,
                loadInFlight = true,
                deadlinePassed = true,
            ),
        )
        assertEquals(SETTLE_LATCH_MS, settleLatchDeadlineMs(isCasting = false))
        assertEquals(CAST_SETTLE_LATCH_MS, settleLatchDeadlineMs(isCasting = true))
        assertTrue(CAST_SETTLE_LATCH_MS > SETTLE_LATCH_MS)
        // Cast or phone shadow mid-refresh aborts in-flight recoverExhausted.
        assertTrue(
            shadowSwapAbortsInFlightResolve(
                refreshingSources = true,
                settleAfterResolve = false,
                freshResolveHeld = false,
            ),
        )
        assertTrue(
            shadowSwapAbortsInFlightResolve(
                refreshingSources = false,
                settleAfterResolve = false,
                freshResolveHeld = true,
            ),
        )
        assertFalse(
            shadowSwapAbortsInFlightResolve(
                refreshingSources = false,
                settleAfterResolve = false,
                freshResolveHeld = false,
            ),
        )
    }

    @Test
    fun exhaustedCasMissReclaimsAfterFinishedResolve() {
        // In-flight overlay — keep deferring (do not paint error).
        assertTrue(recoverExhaustedCasMissShouldDefer(refreshingSources = true))
        // Post-swap settle holds the latch — do not reclaim into a second resolve.
        assertTrue(
            recoverExhaustedCasMissShouldDefer(
                refreshingSources = false,
                settleAfterResolve = true,
            ),
        )
        // Finished resolve left a stale latch — reclaim and continue.
        assertFalse(
            recoverExhaustedCasMissShouldDefer(
                refreshingSources = false,
                settleAfterResolve = false,
            ),
        )
    }

    @Test
    fun stallCanWalkEarlierPeersAfterScoreJump() {
        val urls = listOf(
            "https://cdn-a.example/a.m3u8",
            "https://cdn-b.example/b.m3u8",
            "https://cdn-zombie.example/c.m3u8",
        )
        // On last row — forward-only size>index+1 would refuse; peer check walks back.
        assertTrue(
            failoverHasHealthyPeer(urls, fromIndex = 2, deadHosts = emptySet()) { 0 },
        )
        // All peers dead — stall path must still recoverExhausted (not skip trip).
        assertFalse(
            failoverHasHealthyPeer(
                urls,
                fromIndex = 2,
                deadHosts = setOf("cdn-a.example", "cdn-b.example"),
            ) { 0 },
        )
        assertFalse(
            failoverHasHealthyPeer(
                urls,
                fromIndex = 1,
                deadHosts = setOf("cdn-a.example", "cdn-b.example", "cdn-zombie.example"),
            ) { 0 },
        )
        // Mid-list still sees peers (current host treated as blocked for the probe).
        assertTrue(
            failoverHasHealthyPeer(urls, fromIndex = 1, deadHosts = emptySet()) { 0 },
        )
    }

    @Test
    fun freshResolveMustChangeTheUrls() {
        assertEquals(false, hasNewPlayableUrls(listOf("https://cdn/a"), listOf("https://cdn/a")))
        assertEquals(false, hasNewPlayableUrls(listOf("https://cdn/a"), emptyList()))
        assertEquals(true, hasNewPlayableUrls(listOf("https://cdn/a?sig=old"), listOf("https://cdn/a?sig=new")))
    }

    @Test
    fun phoneFailUrlSuppressesSameMediaAndStalePlayer() {
        assertTrue(failUrlShouldSuppress("https://cdn/a", "https://cdn/a"))
        assertFalse(failUrlShouldSuppress("https://cdn/a", "https://cdn/b"))
        assertFalse(failUrlShouldSuppress(null, "https://cdn/a"))
        assertFalse(failUrlShouldSuppress("https://cdn/a", null))
        assertFalse(failUrlShouldSuppress("  ", "https://cdn/a"))
        // Playlist advanced; Media3 still on the dead remote URI (stamp optional).
        assertTrue(
            phoneFailStalePlayerShouldShadowOnly(
                playerUrl = "https://cdn/dead",
                playlistUrl = "https://cdn/fresh",
            ),
        )
        assertFalse(
            phoneFailStalePlayerShouldShadowOnly(
                playerUrl = "https://cdn/same",
                playlistUrl = "https://cdn/same",
            ),
        )
        // Offline file: vs https source — never stale.
        assertFalse(
            phoneFailStalePlayerShouldShadowOnly(
                playerUrl = "file:///data/ep.mp4",
                playlistUrl = "https://cdn/ep.mp4",
            ),
        )
        assertFalse(
            phoneFailStalePlayerShouldShadowOnly(
                playerUrl = "https://cdn/dead",
                playlistUrl = "https://cdn/fresh",
                playingOffline = true,
            ),
        )
        assertFalse(
            phoneFailStalePlayerShouldShadowOnly(
                playerUrl = null,
                playlistUrl = "https://cdn/a",
            ),
        )
        assertTrue(playerUrlIsRemoteHttp("https://cdn/a"))
        assertFalse(playerUrlIsRemoteHttp("file:///data/ep.mp4"))
    }

    @Test
    fun refreshBlockedHostsUnionsPlayingAndDeadHosts() {
        val blocked = refreshBlockedHosts(
            playingHost = "cdn-live.example",
            deadHosts = setOf("cdn-a.example", "CDN-A.EXAMPLE", "https://user@cdn-b.example:443/x"),
        )
        assertEquals(
            setOf("cdn-live.example", "cdn-a.example", "cdn-b.example"),
            blocked,
        )
        assertEquals(
            setOf("cdn-z.example"),
            refreshBlockedHosts("https://cdn-z.example/ep.m3u8", emptySet()),
        )
    }

    @Test
    fun failoverGlassCopyMatchesShadowAndColdModes() {
        val shadow = failoverGlassCopy(PlayerFailoverMode.ShadowInstant, "cdn-b.example")
        assertEquals("Switching to standby · cdn-b.example", shadow.title)
        assertEquals("Instant shadow lane — no resolve", shadow.subtitle)
        val hot = failoverGlassCopy(
            PlayerFailoverMode.ShadowInstant,
            "cdn-b.example",
            prefetchHot = true,
        )
        assertEquals("Shadow buffer hot — near-zero rebuffer", hot.subtitle)
        val cold = failoverGlassCopy(PlayerFailoverMode.ColdResolve, "cdn-dead.example")
        assertEquals("Fresh stream · skipping cdn-dead.example", cold.title)
        assertEquals("Probing the next healthy CDN", cold.subtitle)
        val coldBare = failoverGlassTitle(PlayerFailoverMode.ColdResolve, null)
        assertEquals("Looking for a fresh stream…", coldBare)
    }

    @Test
    fun decoderGlitchDoesNotBurnAPlayingSource() {
        assertEquals(SourceRecovery.NextSource, sourceRecovery(2004, 403, 12_000L))
        assertEquals(SourceRecovery.SeekLive, sourceRecovery(1002, null, 4_000L))
        assertEquals(SourceRecovery.RetrySame, sourceRecovery(4003, null, 20_000L))
        assertEquals(SourceRecovery.NextSource, sourceRecovery(4001, null, 0L))
        assertEquals(SourceRecovery.GiveUp, sourceRecovery(4001, null, 30_000L))
        assertEquals(403, httpStatusOf(IllegalStateException("Response code: 403")))
    }

    @Test
    fun failUrlSuppressesOnlyTheSameNonBlankStamp() {
        val url = "https://cdn.example/ep1.m3u8"
        assertTrue(failUrlShouldSuppress(url, url))
        assertFalse(failUrlShouldSuppress(null, url))
        assertFalse(failUrlShouldSuppress("", url))
        assertFalse(failUrlShouldSuppress(url, null))
        assertFalse(failUrlShouldSuppress(url, "https://cdn.example/ep2.m3u8"))
        assertFalse(failUrlShouldSuppress("  ", "  "))
    }

    @Test
    fun failUrlLatchScopeBumpsWithPlayAttempt() {
        val first = failUrlLatchScope(anilistId = 42, episode = 3, playAttempt = 0)
        val retry = failUrlLatchScope(anilistId = 42, episode = 3, playAttempt = 1)
        val sameEpisode = failUrlLatchScope(anilistId = 42, episode = 3, playAttempt = 0)
        val nextEpisode = failUrlLatchScope(anilistId = 42, episode = 4, playAttempt = 0)
        assertEquals(first, sameEpisode)
        assertNotEquals(first, retry)
        assertNotEquals(first, nextEpisode)
        // LaunchedEffect(castFailLatch) clears the stable stamp in place.
        assertEquals(1, retry.playAttempt)
    }

    @Test
    fun clearFailUrlLatchLetsSameCdnFailAgain() {
        val stamp = arrayOfNulls<String>(1)
        val url = "https://cdn.example/ep1.m3u8"
        stamp[0] = url
        assertTrue(failUrlShouldSuppress(stamp[0], url))
        clearFailUrlLatch(stamp)
        assertNull(stamp[0])
        assertFalse(failUrlShouldSuppress(stamp[0], url))
    }
}
