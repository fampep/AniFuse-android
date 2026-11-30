// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.ui.player.AbrFailoverPhase
import site.anikitty.app.ui.player.AbrNetworkClass

// castHeightKey / castSameItem / CastItemKey / castJoin live in CastLifetime.kt
class CastLifetimeTest {
    @Test
    fun theCastServiceStaysUpWhenThePlayerLeaves() {
        assertTrue(castForegroundShouldRun(casting = true, loadInFlight = false))
        assertTrue(castForegroundShouldRun(casting = false, loadInFlight = true))
        assertFalse(castForegroundShouldRun(casting = false, loadInFlight = false))
    }

    @Test
    fun reopeningTheSameEpisodeJoinsTheReceiver() {
        val item = CastItemKey(anilistId = 1, episode = 4, url = "http://relay/a", audio = "ja")
        assertTrue(castSameItem(item, item.copy()))
        assertEquals(CastJoin.Adopt, castJoin(casting = true, loadInFlight = false, sameItem = true))
        assertEquals(CastJoin.Adopt, castJoin(casting = false, loadInFlight = true, sameItem = true))
        assertEquals(CastJoin.Load, castJoin(casting = true, loadInFlight = false, sameItem = false))
        assertEquals(CastJoin.Load, castJoin(casting = false, loadInFlight = false, sameItem = true))
        assertFalse(
            castSameItem(item, item.copy(episode = 5)),
        )
        assertFalse(castSameItem(item, item.copy(height = 720)))
        assertTrue(castSameItem(item.copy(height = 720), item.copy(height = 720)))
        assertEquals(0, castHeightKey(null))
        assertEquals(0, castHeightKey(0))
        assertEquals(1080, castHeightKey(1080))
        // Reopen on Auto must join a locked TV without dropping the ceiling.
        assertTrue(
            castSameItem(
                item.copy(height = 720),
                item.copy(height = 0),
                adoptAutoHeight = true,
            ),
        )
        assertFalse(
            castSameItem(
                item.copy(height = 720),
                item.copy(height = 0),
                adoptAutoHeight = false,
            ),
        )
        // Intentional Quality change still mismatches.
        assertFalse(
            castSameItem(
                item.copy(height = 720),
                item.copy(height = 1080),
                adoptAutoHeight = true,
            ),
        )
        assertTrue(castHeightMatches(720, 0, adoptAuto = true))
        assertFalse(castHeightMatches(720, 0, adoptAuto = false))
        assertEquals("720p", castVideoIdForHeight(720))
        assertEquals("auto", castVideoIdForHeight(0))
        // Join-live keeps Auto — never rewrite to a locked Np chip.
        assertEquals("auto", castAdoptQualityChipId("auto"))
        assertEquals("720p", castAdoptQualityChipId("720p"))
        assertEquals(
            1080,
            castAdoptRenderedHeight(
                selectedVideoId = "auto",
                liveHeight = 1080,
                renderedHeight = 0,
            ),
        )
        assertEquals(
            720,
            castAdoptRenderedHeight(
                selectedVideoId = "auto",
                liveHeight = 1080,
                renderedHeight = 720,
            ),
        )
        assertEquals(
            0,
            castAdoptRenderedHeight(
                selectedVideoId = "720p",
                liveHeight = 1080,
                renderedHeight = 0,
            ),
        )
    }

    @Test
    fun abortedFollowUpKeepsTheSettledCastYield() {
        val playing = CastItemKey(1, 4, "https://cdn.example/ep4.m3u8", "ja")
        assertTrue(castKeepPlayingAfterDrop(settledTicket = 3, abortedTicket = 4, playingItem = playing))
        assertFalse(castKeepPlayingAfterDrop(settledTicket = 4, abortedTicket = 4, playingItem = playing))
        assertFalse(castKeepPlayingAfterDrop(settledTicket = 0, abortedTicket = 1, playingItem = playing))
        assertFalse(castKeepPlayingAfterDrop(settledTicket = 2, abortedTicket = 3, playingItem = null))
        assertFalse(
            castKeepPlayingAfterDrop(
                settledTicket = 3,
                abortedTicket = 4,
                playingItem = playing,
                mediaCommitted = true,
            ),
        )
        assertEquals(playing, castLoadedAfterKeep(keep = true, playingItem = playing))
        assertNull(castLoadedAfterKeep(keep = false, playingItem = playing))
        assertTrue(
            castRelayRestoreMayPublish(
                restoreEpoch = 2,
                currentEpoch = 2,
                expectedSettled = 3,
                settledTicket = 3,
                activeLoadTicket = 0,
                hasPlayingItem = true,
            ),
        )
        assertFalse(
            castRelayRestoreMayPublish(
                restoreEpoch = 2,
                currentEpoch = 3,
                expectedSettled = 3,
                settledTicket = 3,
                activeLoadTicket = 0,
                hasPlayingItem = true,
            ),
        )
        assertFalse(
            castRelayRestoreMayPublish(
                restoreEpoch = 2,
                currentEpoch = 2,
                expectedSettled = 3,
                settledTicket = 3,
                activeLoadTicket = 4,
                hasPlayingItem = true,
            ),
        )
        assertTrue(
            castRelayRestoreMayPrepare(
                restoreEpoch = 1,
                currentEpoch = 1,
                expectedSettled = 2,
                settledTicket = 2,
                activeLoadTicket = 0,
                closed = false,
            ),
        )
        assertFalse(
            castRelayRestoreMayPrepare(
                restoreEpoch = 1,
                currentEpoch = 2,
                expectedSettled = 2,
                settledTicket = 2,
                activeLoadTicket = 0,
                closed = false,
            ),
        )
        assertFalse(
            castRelayRestoreMayPrepare(
                restoreEpoch = 1,
                currentEpoch = 1,
                expectedSettled = 2,
                settledTicket = 2,
                activeLoadTicket = 0,
                closed = true,
            ),
        )
        assertTrue(castRelayPrepareStillOwns(claim = 4, prepareEpoch = 4, closed = false))
        assertFalse(castRelayPrepareStillOwns(claim = 4, prepareEpoch = 5, closed = false))
        assertFalse(castRelayPrepareStillOwns(claim = 4, prepareEpoch = 4, closed = true))
        // Stale claim after stopCasting (no active load) must tear down a revive.
        assertTrue(
            castRelayDiscardShouldStop(
                claim = 4,
                prepareEpoch = 5,
                closed = false,
                activeLoadTicket = 0,
            ),
        )
        assertTrue(
            castRelayDiscardShouldStop(
                claim = 4,
                prepareEpoch = 4,
                closed = true,
                activeLoadTicket = 0,
            ),
        )
        assertFalse(
            castRelayDiscardShouldStop(
                claim = 4,
                prepareEpoch = 4,
                closed = false,
                activeLoadTicket = 0,
            ),
        )
        // Newer load owns the relay — never kill its server.
        assertFalse(
            castRelayDiscardShouldStop(
                claim = 4,
                prepareEpoch = 5,
                closed = false,
                activeLoadTicket = 9,
            ),
        )
    }

    @Test
    fun castHistoryKeepsTheLivePlayhead() {
        val target = CastProgressTarget(
            anilistId = 7,
            title = "Serial",
            episode = 3,
            totalEpisodes = 12,
            outroStartMs = null,
        )
        val written = castHistoryUpdate(
            existing = WatchHistoryEntity(
                anilistId = 7,
                title = "Serial",
                coverImageUrl = null,
                episode = 3,
                positionMs = 10_000L,
                durationMs = 1_400_000L,
                updatedAtEpochMs = 1L,
            ),
            target = target,
            positionMs = 80_000L,
            durationMs = 1_400_000L,
            now = 50L,
        )
        assertEquals(3, written?.episode)
        assertEquals(80_000L, written?.positionMs)
        assertNull(castProgressToReport(
            before = WatchHistoryEntity(7, "Serial", null, 3, 10_000L, 1_400_000L, 1L),
            written = written!!,
            watchedEpisode = 3,
        ))
    }

    @Test
    fun castHistoryDoesNotRewindALaterEpisode() {
        val target = CastProgressTarget(7, "Serial", 3, 12, null)
        val later = WatchHistoryEntity(7, "Serial", null, 6, 0L, 0L, 1L)
        assertNull(castHistoryUpdate(later, target, 80_000L, 1_400_000L, 50L))
    }

    @Test
    fun castHistoryMarksTheEpisodeNearTheEnd() {
        val target = CastProgressTarget(7, "Serial", 3, 12, outroStartMs = 1_200_000L)
        val before = WatchHistoryEntity(7, "Serial", null, 3, 10_000L, 1_400_000L, 1L)
        val written = castHistoryUpdate(before, target, 1_250_000L, 1_400_000L, 50L)
        assertEquals(4, written?.episode)
        assertEquals(0L, written?.positionMs)
        assertEquals(3, castProgressToReport(before, written!!, 3))
    }

    @Test
    fun progressStaysOnTheEpisodeTheTvIsPlaying() {
        val playing = CastItemKey(7, 3, "http://relay/a", "ja")
        val onScreen = CastProgressTarget(7, "Serial", 5, 12, null)
        val stillPlaying = CastProgressTarget(7, "Serial", 3, 12, null)
        assertFalse(castProgressMatches(onScreen, playing))
        assertTrue(castProgressMatches(stillPlaying, playing))
        val untitled = CastItemKey(0, 3, "http://relay/other", "ja")
        assertFalse(castProgressMatches(stillPlaying, untitled))
    }

    @Test
    fun progressFollowsTheEpisodeTheReceiverIsActuallyPlaying() {
        val playing = CastItemKey(7, 3, "http://relay/a", "ja")
        val onThatEpisode = CastProgressTarget(7, "Serial", 3, 12, null)
        val onALaterEpisode = CastProgressTarget(7, "Serial", 5, 12, null)
        val kept = commitCastProgress(
            screen = onThatEpisode,
            playing = playing,
            current = onThatEpisode,
            reportedThrough = 2,
        )
        assertEquals(onThatEpisode, kept.target)
        assertEquals(2, kept.reportedThrough)

        val switched = commitCastProgress(
            screen = onThatEpisode,
            playing = playing,
            current = onALaterEpisode,
            reportedThrough = 4,
        )
        assertEquals(3, switched.target?.episode)
        assertEquals(-1, switched.reportedThrough)

        // Screen navigated ahead — keep writing the TV episode, do not clear.
        val mismatch = commitCastProgress(
            screen = onALaterEpisode,
            playing = playing,
            current = onThatEpisode,
            reportedThrough = 2,
        )
        assertEquals(onThatEpisode, mismatch.target)
        assertEquals(2, mismatch.reportedThrough)
        val noReceiver = commitCastProgress(onThatEpisode, playing = null, onThatEpisode, 2)
        assertNull(noReceiver.target)
        assertTrue(castServiceOwnsProgress(casting = true, loadInFlight = false))
        assertFalse(castServiceOwnsProgress(casting = true, loadInFlight = true))
        assertFalse(castServiceOwnsProgress(casting = false, loadInFlight = false))
        // Mid-cast prepare — Room still flushes; completions still report.
        assertEquals(
            CastProgressFlush.LocalOnly,
            castProgressFlushPolicy(
                casting = true,
                loadInFlight = true,
                target = onThatEpisode,
                playing = playing,
            ),
        )
        // Credits during prepare — report must fire even under LocalOnly.
        val beforeCredits = WatchHistoryEntity(7, "Serial", null, 3, 1_000L, 1_400_000L, 1L)
        val afterCredits = castHistoryUpdate(
            existing = beforeCredits,
            target = onThatEpisode.copy(outroStartMs = 1_300_000L),
            positionMs = 1_320_000L,
            durationMs = 1_400_000L,
            now = 99L,
        )
        assertEquals(4, afterCredits?.episode)
        assertEquals(3, castProgressToReport(beforeCredits, afterCredits!!, watchedEpisode = 3))
        assertEquals(
            CastProgressFlush.LocalAndAniList,
            castProgressFlushPolicy(
                casting = true,
                loadInFlight = false,
                target = onThatEpisode,
                playing = playing,
            ),
        )
        assertEquals(
            CastProgressFlush.Skip,
            castProgressFlushPolicy(
                casting = true,
                loadInFlight = false,
                target = onALaterEpisode,
                playing = playing,
            ),
        )
        assertEquals(
            CastProgressFlush.Skip,
            castProgressFlushPolicy(
                casting = false,
                loadInFlight = false,
                target = onThatEpisode,
                playing = playing,
            ),
        )
    }

    @Test
    fun theLastScreenLeavingAfterTheCreditsStopsTheRelay() {
        assertTrue(castShouldStopWhenScreenDetaches(screensLeft = 0, episodeEnded = true, loadInFlight = false))
        assertFalse(castShouldStopWhenScreenDetaches(screensLeft = 1, episodeEnded = true, loadInFlight = false))
        assertFalse(castShouldStopWhenScreenDetaches(screensLeft = 0, episodeEnded = true, loadInFlight = true))
        assertFalse(castShouldStopWhenScreenDetaches(screensLeft = 0, episodeEnded = false, loadInFlight = false))
    }

    @Test
    fun anEpisodeSwitchKeepsTheNewCastListener() {
        val slot = CastListenerSlot<String>()
        slot.set("episode-1")
        slot.set("episode-2")
        assertFalse(slot.clear("episode-1"))
        assertEquals("episode-2", slot.current)
        assertTrue(slot.clear("episode-2"))
        assertEquals(null, slot.current)
    }

    @Test
    fun castWarmMatchesOnlyTheSameUrl() {
        assertTrue(castWarmMatches("https://cdn/a.m3u8", "https://cdn/a.m3u8"))
        assertFalse(castWarmMatches("https://cdn/a.m3u8", "https://cdn/b.m3u8"))
        assertFalse(castWarmMatches(null, "https://cdn/a.m3u8"))
        assertFalse(castWarmMatches("", "https://cdn/a.m3u8"))
        assertFalse(castWarmMatches("https://cdn/a.m3u8", ""))
    }

    @Test
    fun castWarmPlaylistKeyPinsUrlAndQualityCeiling() {
        assertEquals(0, castWarmHeightKey(null))
        assertEquals(0, castWarmHeightKey(0))
        assertEquals(720, castWarmHeightKey(720))
        assertEquals(
            "https://cdn/a.m3u8#0",
            castWarmPlaylistKey("https://cdn/a.m3u8", null),
        )
        assertEquals(
            "https://cdn/a.m3u8#720",
            castWarmPlaylistKey("https://cdn/a.m3u8", 720),
        )
        assertEquals("", castWarmPlaylistKey("  ", 720))
        // Same URL + same ceiling → reuse warm cache.
        assertTrue(
            castWarmPlaylistMatches(
                cachedUrl = "https://cdn/a.m3u8",
                cachedHeightKey = 720,
                nextUrl = "https://cdn/a.m3u8",
                nextHeight = 720,
            ),
        )
        // 720p warm must not satisfy Auto handoff.
        assertFalse(
            castWarmPlaylistMatches(
                cachedUrl = "https://cdn/a.m3u8",
                cachedHeightKey = 720,
                nextUrl = "https://cdn/a.m3u8",
                nextHeight = null,
            ),
        )
        // Auto warm must not satisfy a locked ceiling.
        assertFalse(
            castWarmPlaylistMatches(
                cachedUrl = "https://cdn/a.m3u8",
                cachedHeightKey = 0,
                nextUrl = "https://cdn/a.m3u8",
                nextHeight = 1080,
            ),
        )
        assertFalse(
            castWarmPlaylistMatches(
                cachedUrl = "https://cdn/a.m3u8",
                cachedHeightKey = 720,
                nextUrl = "https://cdn/b.m3u8",
                nextHeight = 720,
            ),
        )
    }

    @Test
    fun castWarmSlotsKeepSwitchAndStandbyTogether() {
        data class Slot(val url: String, val body: String)
        var slots = emptyList<Slot>()
        fun put(url: String, body: String) {
            slots = castWarmSlotPut(slots, Slot(url, body), urlOf = { it.url })
        }
        put("https://cdn/lead.m3u8", "LEAD")
        put("https://cdn/switch.m3u8", "SWITCH")
        put("https://cdn/standby.m3u8", "STANDBY")
        // Cap is 3 — all three coexist; standby must not evict switch.
        assertEquals(
            "SWITCH",
            castWarmSlotFind(slots, "https://cdn/switch.m3u8", urlOf = { it.url })?.body,
        )
        assertEquals(
            "STANDBY",
            castWarmSlotFind(slots, "https://cdn/standby.m3u8", urlOf = { it.url })?.body,
        )
        // Fourth insert drops the oldest (lead).
        put("https://cdn/next.m3u8", "NEXT")
        assertNull(castWarmSlotFind(slots, "https://cdn/lead.m3u8", urlOf = { it.url }))
        assertEquals(
            "SWITCH",
            castWarmSlotFind(slots, "https://cdn/switch.m3u8", urlOf = { it.url })?.body,
        )
        // Same URL replace + MRU touch keeps switch hot over a later standby.
        put("https://cdn/switch.m3u8", "SWITCH2")
        put("https://cdn/standby.m3u8", "STANDBY2")
        put("https://cdn/extra.m3u8", "EXTRA")
        assertEquals(
            "SWITCH2",
            castWarmSlotFind(slots, "https://cdn/switch.m3u8", urlOf = { it.url })?.body,
        )

        var keys = emptyMap<String, Int>()
        keys = castWarmKeyPut(keys, "https://cdn/switch.m3u8", 720)
        keys = castWarmKeyPut(keys, "https://cdn/standby.m3u8", 0)
        assertTrue(castWarmKeyMatches(keys, "https://cdn/switch.m3u8", 720))
        assertTrue(castWarmKeyMatches(keys, "https://cdn/standby.m3u8", null))
        // Height mismatch must not report a hit.
        assertTrue(!castWarmKeyMatches(keys, "https://cdn/switch.m3u8", null))
        keys = castWarmKeyPut(keys, "https://cdn/a.m3u8", 0)
        keys = castWarmKeyPut(keys, "https://cdn/b.m3u8", 0)
        // Cap drops the oldest key (switch) after two more inserts.
        assertTrue(!castWarmKeyMatches(keys, "https://cdn/switch.m3u8", 720))
        assertTrue(castWarmKeyMatches(keys, "https://cdn/standby.m3u8", null))
    }

    @Test
    fun castWarmHitRequiresKeysAndRelayBody() {
        // Keys alone after the 3-slot MRU aged the body → false warm.
        assertFalse(castWarmHitConfirmed(keysHit = true, bodyPresent = false))
        assertFalse(castWarmHitConfirmed(keysHit = false, bodyPresent = true))
        assertTrue(castWarmHitConfirmed(keysHit = true, bodyPresent = true))

        var keys = castWarmKeyPut(emptyMap(), "https://cdn/standby.m3u8", 0)
        assertTrue(castWarmKeyMatches(keys, "https://cdn/standby.m3u8", null))
        // Body gone — drop the stale key so the next prefetch refetches CDN.
        keys = castWarmKeyDrop(keys, "https://cdn/standby.m3u8")
        assertTrue(!castWarmKeyMatches(keys, "https://cdn/standby.m3u8", null))
        assertTrue(keys.isEmpty())

        // Cap-aged STANDBY key must not report success without a slot body.
        keys = castWarmKeyPut(emptyMap(), "https://cdn/standby.m3u8", 0)
        keys = castWarmKeyPut(keys, "https://cdn/a.m3u8", 0)
        keys = castWarmKeyPut(keys, "https://cdn/b.m3u8", 0)
        keys = castWarmKeyPut(keys, "https://cdn/c.m3u8", 0)
        // standby aged out of the key map under the same cap as relay slots.
        assertTrue(!castWarmKeyMatches(keys, "https://cdn/standby.m3u8", null))
        // Even if a stray key survived, missing body still forces a miss.
        keys = castWarmKeyPut(keys, "https://cdn/standby.m3u8", 0)
        assertTrue(castWarmKeyMatches(keys, "https://cdn/standby.m3u8", null))
        assertFalse(
            castWarmHitConfirmed(
                keysHit = castWarmKeyMatches(keys, "https://cdn/standby.m3u8", null),
                bodyPresent = false,
            ),
        )
    }

    @Test
    fun castSiblingWarmFillsFreeSlotsRaceOrdered() {
        assertEquals(3, castSiblingWarmSlotsFree(warmKeyCount = 0))
        assertEquals(1, castSiblingWarmSlotsFree(warmKeyCount = 2))
        assertEquals(0, castSiblingWarmSlotsFree(warmKeyCount = 3))
        assertEquals(0, castSiblingWarmSlotsFree(warmKeyCount = 5))
        assertEquals(40, castSiblingWarmLoadPollBudget())
        assertEquals(0, castSiblingWarmLoadPollBudget(maxPolls = -1))
        // Armed STANDBY not yet rememberWarm'd — reserve one seat so siblings
        // cannot age the standby master out of the 3-slot MRU.
        assertEquals(1, castSiblingWarmStandbyReserve(
            standbyUrl = "https://cdn/standby.m3u8",
            settledUrl = "https://cdn/lead.m3u8",
            standbyAlreadyWarm = false,
        ))
        assertEquals(0, castSiblingWarmStandbyReserve(
            standbyUrl = "https://cdn/standby.m3u8",
            settledUrl = "https://cdn/lead.m3u8",
            standbyAlreadyWarm = true,
        ))
        assertEquals(0, castSiblingWarmStandbyReserve(
            standbyUrl = "https://cdn/lead.m3u8",
            settledUrl = "https://cdn/lead.m3u8",
            standbyAlreadyWarm = false,
        ))
        assertEquals(0, castSiblingWarmStandbyReserve(
            standbyUrl = null,
            settledUrl = "https://cdn/lead.m3u8",
            standbyAlreadyWarm = false,
        ))
        // LEAD only + STANDBY reserved → one sibling seat, not two.
        assertEquals(
            1,
            castSiblingWarmSlotsFree(warmKeyCount = 1, reserved = 1),
        )
        assertEquals(
            0,
            castSiblingWarmSlotsFree(warmKeyCount = 2, reserved = 1),
        )
        assertTrue(
            castSiblingWarmAllowed(
                casting = true,
                settledUrl = "https://cdn/lead.m3u8",
                loadInFlight = false,
                freeSlots = 2,
            ),
        )
        assertFalse(
            castSiblingWarmAllowed(
                casting = true,
                settledUrl = "https://cdn/lead.m3u8",
                loadInFlight = false,
                freeSlots = 0,
            ),
        )
        assertFalse(
            castSiblingWarmAllowed(
                casting = false,
                settledUrl = "https://cdn/lead.m3u8",
                loadInFlight = false,
                freeSlots = 2,
            ),
        )
        assertFalse(
            castSiblingWarmAllowed(
                casting = true,
                settledUrl = null,
                loadInFlight = false,
                freeSlots = 2,
            ),
        )
        val urls = listOf(
            "https://cdn/lead.m3u8",
            "https://cdn/hot.m3u8",
            "https://cdn/cold.m3u8",
            "https://cdn/warm.m3u8",
        )
        val scores = mapOf(0 to 10, 1 to 900, 2 to 50, 3 to 400)
        // Free 2 slots — skip playing (0) and already-warm hot; take warm then cold by score.
        assertEquals(
            listOf(3, 2),
            castSiblingWarmIndices(
                count = 4,
                playingIndex = 0,
                settledUrl = urls[0],
                urlOf = { urls[it] },
                alreadyWarm = { it == "https://cdn/hot.m3u8" },
                scoreOf = { scores[it] ?: 0 },
                limit = 2,
            ),
        )
        // Settled URL duplicate in another index is skipped.
        assertEquals(
            listOf(1),
            castSiblingWarmIndices(
                count = 3,
                playingIndex = 0,
                settledUrl = "https://cdn/a.m3u8",
                urlOf = { listOf("https://cdn/a.m3u8", "https://cdn/b.m3u8", "https://cdn/a.m3u8")[it] },
                alreadyWarm = { false },
                scoreOf = { 1 },
                limit = 3,
            ),
        )
        assertEquals(
            emptyList<Int>(),
            castSiblingWarmIndices(
                count = 2,
                playingIndex = 0,
                settledUrl = "https://cdn/a.m3u8",
                urlOf = { listOf("https://cdn/a.m3u8", "https://cdn/b.m3u8")[it] },
                alreadyWarm = { true },
                scoreOf = { 1 },
                limit = 2,
            ),
        )
    }

    @Test
    fun castStandbyPrefetchOnlyWhileCastingDifferentUrl() {
        assertTrue(
            castStandbyPrefetchAllowed(
                casting = true,
                settledUrl = "https://cdn/lead.m3u8",
                standbyUrl = "https://cdn/standby.m3u8",
                loadInFlight = false,
            ),
        )
        assertFalse(
            castStandbyPrefetchAllowed(
                casting = false,
                settledUrl = "https://cdn/lead.m3u8",
                standbyUrl = "https://cdn/standby.m3u8",
                loadInFlight = false,
            ),
        )
        assertFalse(
            castStandbyPrefetchAllowed(
                casting = true,
                settledUrl = "https://cdn/lead.m3u8",
                standbyUrl = "https://cdn/lead.m3u8",
                loadInFlight = false,
            ),
        )
        assertFalse(
            castStandbyPrefetchAllowed(
                casting = true,
                settledUrl = "https://cdn/lead.m3u8",
                standbyUrl = "https://cdn/standby.m3u8",
                loadInFlight = true,
            ),
        )
    }

    @Test
    fun castNextEpisodePrefetchOnlyWhileCastingDifferentUrl() {
        assertTrue(
            castNextEpisodePrefetchAllowed(
                casting = true,
                settledUrl = "https://cdn/ep1.m3u8",
                nextUrl = "https://cdn/ep2.m3u8",
                loadInFlight = false,
            ),
        )
        assertFalse(
            castNextEpisodePrefetchAllowed(
                casting = false,
                settledUrl = "https://cdn/ep1.m3u8",
                nextUrl = "https://cdn/ep2.m3u8",
                loadInFlight = false,
            ),
        )
        assertFalse(
            castNextEpisodePrefetchAllowed(
                casting = true,
                settledUrl = "https://cdn/ep1.m3u8",
                nextUrl = "https://cdn/ep1.m3u8",
                loadInFlight = false,
            ),
        )
        assertFalse(
            castNextEpisodePrefetchAllowed(
                casting = true,
                settledUrl = "https://cdn/ep1.m3u8",
                nextUrl = "https://cdn/ep2.m3u8",
                loadInFlight = true,
            ),
        )
        assertFalse(
            castNextEpisodePrefetchAllowed(
                casting = true,
                settledUrl = "https://cdn/ep1.m3u8",
                nextUrl = null,
                loadInFlight = false,
            ),
        )
    }

    @Test
    fun castNextEpisodeWarmLeadSkipsBlankAndSettledMatch() {
        val next = site.anikitty.app.data.servers.PlayableSource(
            url = "https://cdn/ep2.m3u8",
            quality = "1080p",
        )
        assertEquals(
            next.url,
            castNextEpisodeWarmLead(listOf(next), "https://cdn/ep1.m3u8")?.url,
        )
        assertNull(castNextEpisodeWarmLead(emptyList(), "https://cdn/ep1.m3u8"))
        assertNull(castNextEpisodeWarmLead(null, "https://cdn/ep1.m3u8"))
        assertNull(
            castNextEpisodeWarmLead(
                listOf(next.copy(url = "https://cdn/ep1.m3u8")),
                "https://cdn/ep1.m3u8",
            ),
        )
        assertEquals(
            next.url,
            castNextEpisodeWarmLead(listOf(next), null)?.url,
        )
    }

    @Test
    fun castWarmMayPrefetchDifferentUrlWhileSettled() {
        // Mid-cast Sources switch — ephemeral master fetch, never bind live factories.
        assertTrue(
            castWarmMayPrefetch(
                settledUrl = "https://cdn/settled.m3u8",
                nextUrl = "https://cdn/next.m3u8",
                loadInFlight = false,
            ),
        )
        // Same URL while settled — Quality ceiling / audio retag stays ephemeral.
        assertTrue(
            castWarmMayPrefetch(
                settledUrl = "https://cdn/a.m3u8",
                nextUrl = "https://cdn/a.m3u8",
                loadInFlight = false,
            ),
        )
        // Connecting — no settled URL — still warmForCast / bind path.
        assertFalse(
            castWarmMayPrefetch(
                settledUrl = null,
                nextUrl = "https://cdn/next.m3u8",
                loadInFlight = false,
            ),
        )
        assertFalse(
            castWarmMayPrefetch(
                settledUrl = "https://cdn/settled.m3u8",
                nextUrl = "https://cdn/next.m3u8",
                loadInFlight = true,
            ),
        )
        assertEquals(
            "Warming stream…",
            castTheaterSwitchHint(warming = true, ready = false),
        )
        assertEquals(
            "Starting on your TV…",
            castTheaterSwitchHint(warming = false, ready = true),
        )
        assertNull(castTheaterSwitchHint(warming = false, ready = false))
        // Ready first-attach must warm unless join-live or Connecting already did.
        assertTrue(castFirstAttachShouldWarm(joinLiveAdopt = false, warmConfirmed = false))
        assertFalse(castFirstAttachShouldWarm(joinLiveAdopt = true, warmConfirmed = false))
        assertFalse(castFirstAttachShouldWarm(joinLiveAdopt = false, warmConfirmed = true))
        assertFalse(castFirstAttachShouldWarm(joinLiveAdopt = true, warmConfirmed = true))
        // Stale warm+load must not overwrite a newer resume ticket.
        assertTrue(castAttachLoadStillCurrent(ticket = 2, current = 2))
        assertFalse(castAttachLoadStillCurrent(ticket = 1, current = 2))
    }

    @Test
    fun castWarmMustNotStompSettledFactories() {
        // Connecting — warm is free.
        assertTrue(
            castWarmMayBind(
                casting = false,
                settledUrl = null,
                nextUrl = "https://cdn/a.m3u8",
                loadInFlight = false,
            ),
        )
        // Same URL as settled — warm is fine (idempotent bind).
        assertTrue(
            castWarmMayBind(
                casting = true,
                settledUrl = "https://cdn/a.m3u8",
                nextUrl = "https://cdn/a.m3u8",
                loadInFlight = false,
            ),
        )
        // Pending switch while TV still plays settled — must not rewrite factories.
        assertFalse(
            castWarmMayBind(
                casting = true,
                settledUrl = "https://cdn/settled.m3u8",
                nextUrl = "https://cdn/next.m3u8",
                loadInFlight = false,
            ),
        )
        // casting=false but settled still set (stale flag / teardown race) —
        // settledUrl wins; do not rewrite factories for a different URL.
        assertFalse(
            castWarmMayBind(
                casting = false,
                settledUrl = "https://cdn/settled.m3u8",
                nextUrl = "https://cdn/next.m3u8",
                loadInFlight = false,
            ),
        )
        // Same settled URL with casting=false is still a safe idempotent warm.
        assertTrue(
            castWarmMayBind(
                casting = false,
                settledUrl = "https://cdn/a.m3u8",
                nextUrl = "https://cdn/a.m3u8",
                loadInFlight = false,
            ),
        )
        // settleReady flipped casting before writing settledSource — refuse.
        assertFalse(
            castWarmMayBind(
                casting = true,
                settledUrl = null,
                nextUrl = "https://cdn/next.m3u8",
                loadInFlight = false,
            ),
        )
        // Load already owns prepareGate path — warm stays out.
        assertFalse(
            castWarmMayBind(
                casting = false,
                settledUrl = null,
                nextUrl = "https://cdn/a.m3u8",
                loadInFlight = true,
            ),
        )
    }

    @Test
    fun castTheaterWarmHintSurfacesHandoffProgress() {
        assertNull(castTheaterWarmHint(pending = false, connecting = true, warmReady = false))
        assertEquals(
            "Warming stream…",
            castTheaterWarmHint(pending = true, connecting = true, warmReady = false),
        )
        assertEquals(
            "Starting on your TV…",
            castTheaterWarmHint(pending = true, connecting = true, warmReady = true),
        )
        assertEquals(
            "Connecting to your TV",
            castTheaterWarmHint(pending = true, connecting = false, warmReady = false),
        )
    }

    @Test
    fun effectiveHeightAutoUsesNetworkCap() {
        assertEquals(null, castEffectiveMaxHeight(selectedHeight = null, network = AbrNetworkClass.Wifi))
        assertEquals(720, castEffectiveMaxHeight(selectedHeight = null, network = AbrNetworkClass.UnmeteredCellular))
        assertEquals(480, castEffectiveMaxHeight(selectedHeight = null, network = AbrNetworkClass.Metered))
        assertEquals(360, castEffectiveMaxHeight(selectedHeight = null, network = AbrNetworkClass.Offline))
    }

    @Test
    fun effectiveHeightLockedClampsUnderNetwork() {
        assertEquals(480, castEffectiveMaxHeight(selectedHeight = 1080, network = AbrNetworkClass.Metered))
        assertEquals(720, castEffectiveMaxHeight(selectedHeight = 1080, network = AbrNetworkClass.UnmeteredCellular))
        assertEquals(360, castEffectiveMaxHeight(selectedHeight = 720, network = AbrNetworkClass.Offline))
        assertEquals(480, castEffectiveMaxHeight(selectedHeight = 480, network = AbrNetworkClass.Metered))
    }

    @Test
    fun effectiveHeightWifiKeepsSelectedLock() {
        assertEquals(1080, castEffectiveMaxHeight(selectedHeight = 1080, network = AbrNetworkClass.Wifi))
        assertEquals(720, castEffectiveMaxHeight(selectedHeight = 720, network = AbrNetworkClass.Wifi))
        assertEquals(null, castEffectiveMaxHeight(selectedHeight = 0, network = AbrNetworkClass.Wifi))
    }

    @Test
    fun softReplaceCeilingClampsWeakPathEvenOnWifi() {
        // SoftReplace Auto onto a dying mirror — path ∩ network, not stamp alone.
        assertEquals(
            480,
            castEffectiveMaxHeight(
                selectedHeight = null,
                network = AbrNetworkClass.Wifi,
                hostRttMs = 600L,
            ),
        )
        assertEquals(
            480,
            castEffectiveMaxHeight(
                selectedHeight = 1080,
                network = AbrNetworkClass.Wifi,
                hostRttMs = 600L,
            ),
        )
        assertEquals(
            720,
            castEffectiveMaxHeight(
                selectedHeight = 1080,
                network = AbrNetworkClass.Wifi,
                hostRttMs = 400L,
            ),
        )
        assertEquals(
            1080,
            castEffectiveMaxHeight(
                selectedHeight = 1080,
                network = AbrNetworkClass.Wifi,
                hostRttMs = 200L,
            ),
        )
        assertEquals(
            1080,
            castEffectiveMaxHeight(
                selectedHeight = 1080,
                network = AbrNetworkClass.Wifi,
                hostRttMs = 80L,
            ),
        )
        // Metered SoftReplace stays at the tighter of stamp / path / net.
        assertEquals(
            480,
            castSoftReplaceMaxHeight(
                stampedHeight = 1080,
                network = AbrNetworkClass.Metered,
                mirrorUrl = null,
            ),
        )
        assertEquals(
            null,
            castSoftReplaceMaxHeight(
                stampedHeight = null,
                network = AbrNetworkClass.Wifi,
                mirrorUrl = null,
            ),
        )
    }

    @Test
    fun selectedChipHeightKeepsAutoNullForJoinLive() {
        assertEquals(null, castSelectedChipHeight(selectedVideoId = "auto", optionHeight = 1080))
        assertEquals(720, castSelectedChipHeight(selectedVideoId = "720p", optionHeight = 720))
        assertEquals(1080, castSelectedChipHeight(selectedVideoId = "1080p", optionHeight = null))
        // Cellular Auto identity stays 0 so adoptAuto can join a locked TV.
        val chip = castSelectedChipHeight(selectedVideoId = "auto", optionHeight = null)
        val relay = castEffectiveMaxHeight(chip, AbrNetworkClass.Metered)
        assertEquals(null, chip)
        assertEquals(480, relay)
        assertEquals(0, castHeightKey(chip))
        assertTrue(
            castSameItem(
                CastItemKey(anilistId = 1, episode = 1, url = "http://a", audio = "ja", height = 1080),
                CastItemKey(anilistId = 1, episode = 1, url = "http://a", audio = "ja", height = castHeightKey(chip)),
                adoptAutoHeight = true,
            ),
        )
    }

    @Test
    fun relayCeilingChangedOnlyWhenKeyMoves() {
        assertFalse(castRelayCeilingChanged(720, 720))
        assertTrue(castRelayCeilingChanged(0, 720))
        assertTrue(castRelayCeilingChanged(1080, 720))
        // 720p lock on Wi‑Fi→LTE: effective stays 720 — no mid-cast reload.
        val wifi = castHeightKey(castEffectiveMaxHeight(720, AbrNetworkClass.Wifi))
        val lte = castHeightKey(castEffectiveMaxHeight(720, AbrNetworkClass.UnmeteredCellular))
        assertFalse(castRelayCeilingChanged(wifi, lte))
    }

    @Test
    fun failoverReclampsCastCeilingOnUpgradeDuringHold() {
        val metered = AbrNetworkClass.Metered
        val wifi = AbrNetworkClass.Wifi
        assertTrue(
            castFailoverShouldReclampCeiling(
                previousNetwork = metered,
                nextNetwork = wifi,
                selectedHeight = null,
                phase = AbrFailoverPhase.Cap,
            ),
        )
        assertFalse(
            castFailoverShouldReclampCeiling(
                previousNetwork = wifi,
                nextNetwork = metered,
                selectedHeight = null,
                phase = AbrFailoverPhase.Soft,
            ),
        )
        assertFalse(
            castFailoverShouldReclampCeiling(
                previousNetwork = metered,
                nextNetwork = wifi,
                selectedHeight = null,
                phase = AbrFailoverPhase.Idle,
            ),
        )
        assertEquals(Int.MAX_VALUE, castRelayCeilingRank(null))
        assertEquals(480, castRelayCeilingRank(480))
    }

    @Test
    fun prefetchMaxHeightTracksLiveNetworkDuringHold() {
        assertEquals(
            480,
            castPrefetchMaxHeight(selectedHeight = null, network = AbrNetworkClass.Metered),
        )
        assertEquals(
            null,
            castPrefetchMaxHeight(selectedHeight = null, network = AbrNetworkClass.Wifi),
        )
        assertEquals(
            720,
            castPrefetchMaxHeight(selectedHeight = 1080, network = AbrNetworkClass.UnmeteredCellular),
        )
    }

    @Test
    fun warmKeysRetagOnRelayReclampLift() {
        var keys = castWarmKeyPut(emptyMap(), "https://cdn/standby.m3u8", 480)
        keys = castWarmKeyPut(keys, "https://cdn/next.m3u8", 480)
        keys = castWarmKeyPut(keys, "https://cdn/sibling.m3u8", 720)
        assertTrue(!castWarmKeyMatches(keys, "https://cdn/standby.m3u8", null))
        keys = castWarmKeysRetag(keys, fromHeightKey = 480, toHeightKey = 0)
        assertTrue(castWarmKeyMatches(keys, "https://cdn/standby.m3u8", null))
        assertTrue(castWarmKeyMatches(keys, "https://cdn/next.m3u8", null))
        assertTrue(castWarmKeyMatches(keys, "https://cdn/sibling.m3u8", 720))
        assertTrue(
            castWarmKeysShouldRetagOnRelayReclamp(
                loadedRelayKey = 480,
                nextRelayKey = 0,
                nextRelayRank = Int.MAX_VALUE,
                loadedRelayRank = 480,
                phase = AbrFailoverPhase.Cap,
            ),
        )
        assertFalse(
            castWarmKeysShouldRetagOnRelayReclamp(
                loadedRelayKey = 480,
                nextRelayKey = 0,
                nextRelayRank = Int.MAX_VALUE,
                loadedRelayRank = 480,
                phase = AbrFailoverPhase.Idle,
            ),
        )
    }

    @Test
    fun warmKeysRetagOnSoftReplacePathCeilingDrop() {
        // SoftReplace onto a weak RTT host: 1080 warm must retag to 480 so
        // prepare-hit matches without cold-repreparing the uncapped master.
        var keys = castWarmKeyPut(emptyMap(), "https://cdn/standby.m3u8", 1080)
        keys = castWarmKeyPut(keys, "https://cdn/sibling.m3u8", 720)
        assertTrue(!castWarmKeyMatches(keys, "https://cdn/standby.m3u8", 480))
        assertTrue(
            castWarmKeyMatchesAllowingPathDrop(keys, "https://cdn/standby.m3u8", 480),
        )
        assertTrue(
            castWarmKeysShouldRetagOnPathCeilingDrop(
                fromHeightKey = 1080,
                toHeightKey = 480,
            ),
        )
        // Auto / uncapped warm (0) also drops under a path clamp.
        assertTrue(
            castWarmKeysShouldRetagOnPathCeilingDrop(
                fromHeightKey = 0,
                toHeightKey = 480,
            ),
        )
        // Lift stays on relay-reclamp / prefetch — not SoftReplace path-drop.
        assertFalse(
            castWarmKeysShouldRetagOnPathCeilingDrop(
                fromHeightKey = 480,
                toHeightKey = 1080,
            ),
        )
        assertFalse(
            castWarmKeysShouldRetagOnPathCeilingDrop(
                fromHeightKey = 480,
                toHeightKey = 0,
            ),
        )
        keys = castWarmKeysRetagUrl(keys, "https://cdn/standby.m3u8", toHeightKey = 480)
        assertTrue(castWarmKeyMatches(keys, "https://cdn/standby.m3u8", 480))
        // Sibling host keeps its own path key — SoftReplace retag is URL-scoped.
        assertTrue(castWarmKeyMatches(keys, "https://cdn/sibling.m3u8", 720))
        assertEquals(1080, castWarmKeyHeight(keys, "https://cdn/sibling.m3u8"))
        assertEquals(480, castWarmKeyHeight(keys, "https://cdn/standby.m3u8"))
        // Exact match still short-circuits allowing-path-drop.
        assertTrue(castWarmKeyMatchesAllowingPathDrop(keys, "https://cdn/standby.m3u8", 480))
        // Tighter→looser SoftReplace probe is not a path-drop retag.
        assertTrue(!castWarmKeyMatches(keys, "https://cdn/standby.m3u8", 1080))
        assertTrue(!castWarmKeyMatchesAllowingPathDrop(keys, "https://cdn/standby.m3u8", 1080))
        // Segment-span retarget rides the same path-drop predicate.
        assertTrue(castSegmentWarmShouldRetargetOnPathHeightDrop(1080, 480))
        assertFalse(castSegmentWarmShouldRetargetOnPathHeightDrop(480, 0))
        // Path-drop re-warm must carry ShadowStandby spanMs (not thin lead-only).
        assertEquals(
            5_000L,
            castPathDropRetargetSpanMs(liveShadowBufferedMs = 5_000L, rememberedSpanMs = 0L),
        )
        assertEquals(
            3_200L,
            castPathDropRetargetSpanMs(liveShadowBufferedMs = 0L, rememberedSpanMs = 3_200L),
        )
        // SoftReplace exact-hit warmLeadSegments refresh reuses the same helpers
        // (live shadow → remembered) so zero-reprepare keeps the full muted window.
        assertEquals(
            7_500L,
            castPathDropRetargetSpanMs(liveShadowBufferedMs = 7_500L, rememberedSpanMs = 1_000L),
        )
        assertEquals(
            4_800L,
            castPathDropRetargetSpanMs(liveShadowBufferedMs = 0L, rememberedSpanMs = 4_800L),
        )
        assertEquals(
            22_000L,
            castPathDropRetargetPlayheadMs(
                liveShadowPositionMs = 22_000L,
                receiverPlayheadMs = 10_000L,
                rememberedPlayheadMs = 18_000L,
            ),
        )
        // Rolling forward: never trail the live Cast playhead after exact-hit
        // stamped a muted span at T0 — max(shadow, remembered, receiver).
        assertEquals(
            60_000L,
            castRollingForwardWarmPlayheadMs(
                liveShadowPositionMs = 22_000L,
                receiverPlayheadMs = 60_000L,
                rememberedPlayheadMs = 18_000L,
            ),
        )
        assertEquals(
            22_000L,
            castRollingForwardWarmPlayheadMs(
                liveShadowPositionMs = 22_000L,
                receiverPlayheadMs = 10_000L,
                rememberedPlayheadMs = 18_000L,
            ),
        )
        // SoftReplace settle / standby: re-warm when TV walks off the trailing span.
        assertTrue(
            castRollingForwardWarmNeeded(
                rememberedPlayheadMs = 10_000L,
                rememberedSpanMs = 5_000L,
                livePlayheadMs = 14_000L,
                marginMs = 3_200L,
            ),
        )
        assertFalse(
            castRollingForwardWarmNeeded(
                rememberedPlayheadMs = 10_000L,
                rememberedSpanMs = 8_000L,
                livePlayheadMs = 12_000L,
                marginMs = 3_200L,
            ),
        )
        assertFalse(
            castRollingForwardWarmNeeded(
                rememberedPlayheadMs = 10_000L,
                rememberedSpanMs = 0L,
                livePlayheadMs = 60_000L,
            ),
        )
        assertTrue(
            castRollingForwardWarmNeeded(
                rememberedPlayheadMs = 0L,
                rememberedSpanMs = 5_000L,
                livePlayheadMs = 30_000L,
            ),
        )
        assertEquals(3_200L, CAST_ROLLING_FORWARD_WARM_MARGIN_MS)
        assertEquals(2_000L, CAST_ROLLING_FORWARD_SETTLE_INTERVAL_MS)
        // Roll-forward muted span must evict trailing bodies; thin lead must not.
        assertTrue(castSegmentWarmShouldEvictTrailingOnSpan(6_000L))
        assertFalse(castSegmentWarmShouldEvictTrailingOnSpan(0L))
        val trailing = listOf(
            WarmSegmentBody("https://cdn.example/ts/seg-1.ts", byteArrayOf(1)),
            WarmSegmentBody("https://cdn.example/ts/seg-2.ts", byteArrayOf(2)),
            WarmSegmentBody("https://cdn.example/ts/seg-3.ts", byteArrayOf(3)),
        )
        val hotLead = listOf(
            "https://cdn.example/ts/seg-3.ts",
            "https://cdn.example/ts/seg-4.ts",
        )
        assertEquals(
            listOf("https://cdn.example/ts/seg-3.ts"),
            castSegmentWarmSlotsEvictTrailing(trailing, hotLead).map { it.sourceUrl },
        )
        // Disk/allowlist fence targets = RAM slots SoftReplace must not rehydrate.
        assertEquals(
            listOf(
                "https://cdn.example/ts/seg-1.ts",
                "https://cdn.example/ts/seg-2.ts",
            ),
            castSegmentWarmSlotsDroppedTrailing(trailing, hotLead).map { it.sourceUrl },
        )
        assertFalse(
            castSegmentWarmMayRehydrateFromDisk(
                "https://cdn.example/ts/seg-1.ts",
                hotLead,
            ),
        )
        assertTrue(
            castSegmentWarmMayRehydrateFromDisk(
                "https://cdn.example/ts/seg-3.ts",
                hotLead,
            ),
        )
        // CDN absorb (putSegmentWarm / serveBuffered) refuses the same trailing set.
        assertFalse(
            castSegmentWarmMayAbsorb(
                "https://cdn.example/ts/seg-1.ts",
                hotLead,
            ),
        )
        assertTrue(
            castSegmentWarmMayAbsorb(
                "https://cdn.example/ts/seg-3.ts",
                hotLead,
            ),
        )
        assertEquals(
            setOf("https://cdn.example/ts/seg-3.ts"),
            castAllowlistDropTrailing(
                allowed = setOf(
                    "https://cdn.example/ts/seg-1.ts",
                    "https://cdn.example/ts/seg-2.ts",
                    "https://cdn.example/ts/seg-3.ts",
                ),
                dropUrls = listOf(
                    "https://cdn.example/ts/seg-1.ts",
                    "https://cdn.example/ts/seg-2.ts",
                ),
            ),
        )
        // presentPlaylist / allow() deny fence: dropped trailing cannot re-enter.
        val deny = castAllowlistExtendDenyFence(
            denyFence = emptyList(),
            dropUrls = listOf(
                "https://cdn.example/ts/seg-1.ts",
                "https://cdn.example/ts/seg-2.ts",
            ),
            keepUrls = hotLead,
        )
        assertFalse(castAllowlistMayAdmit("https://cdn.example/ts/seg-1.ts", deny))
        assertTrue(castAllowlistMayAdmit("https://cdn.example/ts/seg-3.ts", deny))
        assertTrue(castAllowlistMayAdmit("https://cdn.example/ts/seg-5.ts", deny))
        // Keep-fence clip: trailing leave the Cast m3u8; only hot-lead URIs remain.
        val tsPlaylist = """
            #EXTM3U
            #EXT-X-MEDIA-SEQUENCE:1
            #EXTINF:4.0,
            seg-1.ts
            #EXTINF:4.0,
            seg-2.ts
            #EXTINF:4.0,
            seg-3.ts
            #EXTINF:4.0,
            seg-4.ts
            #EXT-X-ENDLIST
        """.trimIndent()
        val tsClipped = castRelayClipMediaPlaylistToKeepFence(
            playlistText = tsPlaylist,
            baseUrl = "https://cdn.example/ts/index.m3u8",
            keepFence = hotLead,
        )
        assertTrue(tsClipped.contains("seg-3.ts"))
        assertTrue(tsClipped.contains("seg-4.ts"))
        assertFalse(tsClipped.contains("seg-1.ts"))
        assertFalse(tsClipped.contains("seg-2.ts"))
        assertTrue(tsClipped.contains("#EXT-X-MEDIA-SEQUENCE:3"))
        assertFalse(tsClipped.contains("#EXT-X-ENDLIST"))
    }

    @Test
    fun midCastDeferNetworkOnlyReloadDuringFailoverHold() {
        assertTrue(castMidCastDeferNetworkOnlyReload(AbrFailoverPhase.Cap))
        assertFalse(castMidCastDeferNetworkOnlyReload(AbrFailoverPhase.Idle))
        assertTrue(
            castMidCastShouldDeferNetworkOnlyReload(
                phase = AbrFailoverPhase.Climb,
                loadedRelayKey = 480,
                nextRelayKey = 0,
                chipUnchanged = true,
            ),
        )
        assertFalse(
            castMidCastShouldDeferNetworkOnlyReload(
                phase = AbrFailoverPhase.Climb,
                loadedRelayKey = 480,
                nextRelayKey = 0,
                chipUnchanged = false,
            ),
        )
        assertTrue(
            castMidCastShouldReclampRelayNotReload(
                phase = AbrFailoverPhase.Soft,
                loadedRelayKey = 480,
                nextRelayKey = 0,
                nextRelayRank = Int.MAX_VALUE,
                loadedRelayRank = 480,
                chipUnchanged = true,
            ),
        )
        assertFalse(
            castMidCastShouldReclampRelayNotReload(
                phase = AbrFailoverPhase.Soft,
                loadedRelayKey = 0,
                nextRelayKey = 480,
                nextRelayRank = 480,
                loadedRelayRank = Int.MAX_VALUE,
                chipUnchanged = true,
            ),
        )
    }

    @Test
    fun joinLiveAutoSkipsReloadAgainstLockedTv() {
        // Chip Auto + metered relay 480 must still adopt a 1080 lock after join.
        assertEquals(
            0,
            castMidCastIdentityHeight(
                chipHeight = null,
                relayHeight = 480,
                joinLiveAdopt = true,
            ),
        )
        assertTrue(
            castMidCastShouldSkipReload(
                joinLiveAdopt = true,
                chipHeight = null,
                loadedHeight = 1080,
                relayHeight = 480,
            ),
        )
        // Join-live onto uncapped Auto must still reclamp Wi‑Fi→LTE (0 → 720).
        assertFalse(
            castMidCastShouldSkipReload(
                joinLiveAdopt = true,
                chipHeight = null,
                loadedHeight = 0,
                relayHeight = 720,
            ),
        )
        // Without join, Auto Wi‑Fi→LTE must reclamp (0 → 720).
        assertFalse(
            castMidCastShouldSkipReload(
                joinLiveAdopt = false,
                chipHeight = null,
                loadedHeight = 0,
                relayHeight = 720,
            ),
        )
        // Unchanged 720 lock across class flip — skip.
        assertTrue(
            castMidCastShouldSkipReload(
                joinLiveAdopt = false,
                chipHeight = 720,
                loadedHeight = 720,
                relayHeight = 720,
            ),
        )
        // After join latch is consumed, a prior net-cap write (720) must still
        // reclamp when relay drops to metered 480 — not latch as a user lock.
        assertFalse(
            castMidCastShouldSkipReload(
                joinLiveAdopt = false,
                chipHeight = null,
                loadedHeight = 720,
                relayHeight = 480,
            ),
        )
    }
}
