// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CastAttachTest {
    @Test
    fun staysIdleWhenNoSession() {
        val decision = reduceCastAttach(
            pending = false,
            loadStarted = false,
            sessionUp = false,
            hasSource = true,
        )
        assertFalse(decision.pending)
        assertFalse(decision.loadStarted)
        assertFalse(decision.load)
    }

    @Test
    fun remembersASessionThatArrivesBeforeTheStream() {
        val waiting = reduceCastAttach(
            pending = false,
            loadStarted = false,
            sessionUp = true,
            hasSource = false,
        )
        assertTrue(waiting.pending)
        assertFalse(waiting.load)

        val ready = reduceCastAttach(
            pending = waiting.pending,
            loadStarted = waiting.loadStarted,
            sessionUp = true,
            hasSource = true,
        )
        assertTrue(ready.load)
        assertTrue(ready.loadStarted)
        assertFalse(ready.pending)
    }

    @Test
    fun loadsImmediatelyWhenTheSessionAndStreamAreBothReady() {
        val decision = reduceCastAttach(
            pending = false,
            loadStarted = false,
            sessionUp = true,
            hasSource = true,
        )
        assertTrue(decision.load)
        assertEquals(false, decision.pending)
    }

    @Test
    fun doesNotLoadAgainAfterTheAttachStarted() {
        val again = reduceCastAttach(
            pending = false,
            loadStarted = true,
            sessionUp = true,
            hasSource = true,
        )
        assertFalse(again.load)
        assertTrue(again.loadStarted)
    }

    @Test
    fun aDroppedSessionCanAttachAgainLater() {
        val dropped = reduceCastAttach(
            pending = true,
            loadStarted = true,
            sessionUp = false,
            hasSource = true,
        )
        assertFalse(dropped.pending)
        assertFalse(dropped.loadStarted)

        val again = reduceCastAttach(
            pending = dropped.pending,
            loadStarted = dropped.loadStarted,
            sessionUp = true,
            hasSource = true,
        )
        assertTrue(again.load)
    }

    @Test
    fun aConnectingSessionWaitsForTheReceiverClient() {
        val waiting = reduceCastAttach(
            pending = false,
            loadStarted = true,
            sessionUp = false,
            hasSource = true,
            sessionConnecting = true,
        )
        assertTrue(waiting.pending)
        assertFalse(waiting.load)
        assertFalse(waiting.loadStarted)
    }

    @Test
    fun aSourceChangeReloadsWhileTheFirstLoadIsInFlight() {
        val again = reduceCastAttach(
            pending = false,
            loadStarted = true,
            sessionUp = true,
            hasSource = true,
            sourceChanged = true,
        )
        assertTrue(again.load)
        assertTrue(again.loadStarted)
        assertFalse(again.pending)
    }

    @Test
    fun savedResumeBeatsALocalPlayerThatHasNotStarted() {
        assertEquals(
            90_000L,
            castAttachPositionMs(
                localPositionMs = 0L,
                resumeAtMs = 0L,
                startPositionMs = 90_000L,
                allowHistoryFallback = true,
            ),
        )
        assertEquals(
            40_000L,
            castAttachPositionMs(
                localPositionMs = 500L,
                resumeAtMs = 40_000L,
                startPositionMs = 0L,
                allowHistoryFallback = true,
            ),
        )
    }

    @Test
    fun aLivePlayheadBeatsAnOlderSavedResume() {
        assertEquals(
            30_000L,
            castAttachPositionMs(
                localPositionMs = 30_000L,
                resumeAtMs = 90_000L,
                startPositionMs = 90_000L,
                allowHistoryFallback = true,
            ),
        )
    }

    @Test
    fun pendingResumeBeatsPlaybackThatRanFromTheStart() {
        assertEquals(
            90_000L,
            castAttachPositionMs(
                localPositionMs = 5_000L,
                resumeAtMs = 0L,
                startPositionMs = 90_000L,
                allowHistoryFallback = true,
                pendingResume = true,
            ),
        )
    }

    @Test
    fun liveCommitKeepsStampedResumePastColdStartIntro() {
        // Phone played 5s during deferred wait; stamped attach was mid-episode.
        assertEquals(
            90_000L,
            castLiveCommitPositionMs(stampedMs = 90_000L, phoneMs = 5_000L),
        )
        // Live watch past the stamp advances the TV commit.
        assertEquals(
            95_000L,
            castLiveCommitPositionMs(stampedMs = 90_000L, phoneMs = 95_000L),
        )
        // Released player / zero clock falls back to the stamp.
        assertEquals(
            90_000L,
            castLiveCommitPositionMs(stampedMs = 90_000L, phoneMs = 0L, knownMs = 0L),
        )
        // History that lands during the wait while phone is still cold-start.
        assertEquals(
            90_000L,
            castLiveCommitPositionMs(
                stampedMs = 0L,
                phoneMs = 2_000L,
                lateResumeMs = 90_000L,
            ),
        )
        // Past the cold-start window, late history must not yank a live watch.
        assertEquals(
            5_000L,
            castLiveCommitPositionMs(
                stampedMs = 0L,
                phoneMs = 5_000L,
                lateResumeMs = 90_000L,
            ),
        )
    }

    @Test
    fun thePhoneStaysQuietWhileTheTvHasTheEpisode() {
        assertTrue(castPhoneShouldStayQuiet(casting = true, handoff = false, pending = false))
        // Handoff / pending without a committed MediaItem keeps the phone playing.
        assertFalse(castPhoneShouldStayQuiet(casting = false, handoff = true, pending = false))
        assertFalse(castPhoneShouldStayQuiet(casting = false, handoff = false, pending = true))
        assertTrue(
            castPhoneShouldStayQuiet(
                casting = false,
                handoff = true,
                pending = false,
                receiverReady = true,
            ),
        )
        assertTrue(
            castPhoneShouldStayQuiet(
                casting = false,
                handoff = false,
                pending = true,
                receiverReady = true,
            ),
        )
        assertFalse(castPhoneShouldStayQuiet(casting = false, handoff = false, pending = false))
        assertTrue(castHandoffChromeVisible(casting = false, handoff = true, pending = false))
        assertTrue(castHandoffChromeVisible(casting = false, handoff = false, pending = true))
        assertFalse(castHandoffChromeVisible(casting = false, handoff = false, pending = false))
        // Connecting chrome must not mute or freeze phone transport.
        assertTrue(castHandoffChromeVisible(casting = false, handoff = true, pending = true))
        assertFalse(
            castPhoneShouldStayQuiet(
                casting = false,
                handoff = true,
                pending = true,
                receiverReady = false,
            ),
        )
        // Connecting badge may show, but PlayerView stays until media commits.
        assertFalse(castBlanksPhoneSurface(casting = false, mediaCommitted = false))
        assertTrue(castBlanksPhoneSurface(casting = false, mediaCommitted = true))
        assertTrue(castBlanksPhoneSurface(casting = true, mediaCommitted = false))
        assertFalse(castTransportOwnsPlayer(casting = false, mediaCommitted = false))
        assertTrue(castTransportOwnsPlayer(casting = false, mediaCommitted = true))
        assertTrue(castTransportOwnsPlayer(casting = true, mediaCommitted = false))
        // Apply is the inverse of stayQuiet — settled cast / receiver-ready skip.
        assertFalse(
            castPhoneShouldApplyMedia(casting = true, handoff = false, pending = false),
        )
        assertFalse(
            castPhoneShouldApplyMedia(
                casting = false,
                handoff = true,
                pending = false,
                receiverReady = true,
            ),
        )
        assertFalse(
            castPhoneShouldApplyMedia(
                casting = false,
                handoff = false,
                pending = true,
                receiverReady = true,
            ),
        )
        // Handoff / pending without receiver — phone keeps the episode during connect.
        assertTrue(
            castPhoneShouldApplyMedia(
                casting = false,
                handoff = true,
                pending = false,
                receiverReady = false,
            ),
        )
        assertTrue(
            castPhoneShouldApplyMedia(
                casting = false,
                handoff = false,
                pending = true,
                receiverReady = false,
            ),
        )
        assertTrue(
            castPhoneShouldApplyMedia(casting = false, handoff = false, pending = false),
        )
        // Cast-end re-apply must not rewind when resumeAtMs was cleared to 0.
        assertEquals(
            90_000L,
            castPhoneApplyStartMs(resumeAtMs = 0L, positionMs = 88_000L, playheadMs = 90_000L),
        )
        assertEquals(
            12_000L,
            castPhoneApplyStartMs(resumeAtMs = 12_000L, positionMs = 0L, playheadMs = 0L),
        )
        assertEquals(
            0L,
            castPhoneApplyStartMs(resumeAtMs = 0L, positionMs = 0L, playheadMs = 0L),
        )
        // Caption attach waits until phone Exo holds the live playlist URL.
        assertFalse(
            castPhoneCaptionAttachAllowed(
                applyMedia = true,
                liveUri = "https://cdn/old.m3u8",
                wantUrl = "https://cdn/new.m3u8",
            ),
        )
        assertFalse(
            castPhoneCaptionAttachAllowed(
                applyMedia = false,
                liveUri = "https://cdn/new.m3u8",
                wantUrl = "https://cdn/new.m3u8",
            ),
        )
        assertTrue(
            castPhoneCaptionAttachAllowed(
                applyMedia = true,
                liveUri = "https://cdn/new.m3u8",
                wantUrl = "https://cdn/new.m3u8",
            ),
        )
    }

    @Test
    fun postSettlePlayheadConfirmUsesTightSlack() {
        assertTrue(
            castReceiverNeedsSeek(
                requestedMs = 90_000L,
                receiverMs = 88_500L,
                slackMs = CAST_PLAYHEAD_CONFIRM_SLACK_MS,
            ),
        )
        assertFalse(
            castReceiverNeedsSeek(
                requestedMs = 90_000L,
                receiverMs = 89_700L,
                slackMs = CAST_PLAYHEAD_CONFIRM_SLACK_MS,
            ),
        )
        assertFalse(
            castReceiverNeedsSeek(
                requestedMs = 90_000L,
                receiverMs = 88_500L,
                slackMs = CAST_PLAYHEAD_LOAD_SLACK_MS,
            ),
        )
    }

    @Test
    fun aReceiverThatOpenedAtTheStartCatchesThePlayhead() {
        assertTrue(castReceiverNeedsSeek(requestedMs = 90_000L, receiverMs = 0L))
        assertFalse(castReceiverNeedsSeek(requestedMs = 90_000L, receiverMs = 88_000L))
        assertFalse(castReceiverNeedsSeek(requestedMs = 2_000L, receiverMs = 0L))
        assertTrue(castReceiverNeedsSeek(requestedMs = 4_000L, receiverMs = 20 * 60_000L))
        assertFalse(castReceiverNeedsSeek(requestedMs = -1L, receiverMs = 90_000L))
    }

    @Test
    fun joiningAnInFlightLoadDoesNotSeekTheTv() {
        assertFalse(castMayCorrectReceiver(playheadRequested = false, requestedMs = -1L, receiverMs = 90_000L))
        assertFalse(
            castMayCorrectReceiver(
                playheadRequested = false,
                requestedMs = 20 * 60_000L,
                receiverMs = 0L,
            ),
        )
        assertFalse(castMayCorrectReceiver(playheadRequested = true, requestedMs = -1L, receiverMs = 90_000L))
        assertTrue(castMayCorrectReceiver(playheadRequested = true, requestedMs = 90_000L, receiverMs = 0L))
    }

    @Test
    fun aFailedHandoffLetsThePhonePlay() {
        val release = releaseCastHandoff(receiverStillPlaying = false)
        assertTrue(release.clearHandoff)
        assertTrue(release.playOnPhone)
        assertFalse(castPhoneShouldStayQuiet(casting = false, handoff = false, pending = false))
    }

    @Test
    fun aReceiverThatIsStillPlayingIsNotAHandBack() {
        val release = releaseCastHandoff(receiverStillPlaying = true)
        assertFalse(release.clearHandoff)
        assertFalse(release.playOnPhone)
    }

    @Test
    fun aFailedEpisodeChangeDoesNotReuseThePreviousClock() {
        assertEquals(
            0L,
            castPhoneKnownPosition(
                loadRequested = true,
                sentPositionMs = 0L,
                screenPositionMs = 0L,
                playheadMs = 20 * 60_000L,
            ),
        )
        assertEquals(
            90_000L,
            castPhoneKnownPosition(
                loadRequested = true,
                sentPositionMs = 90_000L,
                screenPositionMs = 0L,
                playheadMs = 20 * 60_000L,
            ),
        )
        assertEquals(
            90_000L,
            castPhoneKnownPosition(
                loadRequested = false,
                sentPositionMs = -1L,
                screenPositionMs = 90_000L,
                playheadMs = 90_000L,
            ),
        )
    }

    @Test
    fun aDisconnectDuringEpisodeChangeKeepsTheNewEpisode() {
        assertEquals(
            0L,
            castDisconnectResumeMs(
                casting = true,
                clockStale = true,
                loadRequested = true,
                sentPositionMs = 0L,
                screenPositionMs = 0L,
                playheadMs = 0L,
                receiverMs = 20 * 60_000L,
            ),
        )
        assertEquals(
            90_000L,
            castDisconnectResumeMs(
                casting = true,
                clockStale = true,
                loadRequested = true,
                sentPositionMs = 90_000L,
                screenPositionMs = 0L,
                playheadMs = 0L,
                receiverMs = 20 * 60_000L,
            ),
        )
        assertEquals(
            20 * 60_000L,
            castDisconnectResumeMs(
                casting = true,
                clockStale = false,
                loadRequested = false,
                sentPositionMs = -1L,
                screenPositionMs = 0L,
                playheadMs = 0L,
                receiverMs = 20 * 60_000L,
            ),
        )
    }

    @Test
    fun aRemountedEpisodeDoesNotInheritTheReceiverClock() {
        assertEquals(
            0L,
            castDisconnectResumeMs(
                casting = false,
                clockStale = false,
                loadRequested = false,
                sentPositionMs = -1L,
                screenPositionMs = 0L,
                playheadMs = 0L,
                receiverMs = 20 * 60_000L,
            ),
        )
        assertEquals(
            90_000L,
            castDisconnectResumeMs(
                casting = false,
                clockStale = false,
                loadRequested = true,
                sentPositionMs = 90_000L,
                screenPositionMs = 0L,
                playheadMs = 0L,
                receiverMs = 20 * 60_000L,
            ),
        )
    }

    @Test
    fun thePhoneResumesWhereTheTvWas() {
        assertEquals(90_000L, castPhoneResumeTarget(localMs = 0L, knownMs = 90_000L))
        assertNull(castPhoneResumeTarget(localMs = 90_000L, knownMs = 91_000L))
        assertNull(castPhoneResumeTarget(localMs = 0L, knownMs = 0L))
        assertNull(castPhoneResumeTarget(localMs = 0L, knownMs = 300L))
        assertEquals(800L, castPhoneResumeTarget(localMs = 0L, knownMs = 800L))
    }

    @Test
    fun earlyPhonePlaybackStillKeepsSavedCastResume() {
        assertEquals(
            90_000L,
            castAttachPositionMs(
                localPositionMs = 2_500L,
                resumeAtMs = 90_000L,
                startPositionMs = 0L,
                allowHistoryFallback = true,
            ),
        )
    }

    @Test
    fun aKnownLiveClockBeatsSavedHistory() {
        assertEquals(
            90_000L,
            castAttachPositionMs(
                localPositionMs = 90_000L,
                resumeAtMs = 0L,
                startPositionMs = 30_000L,
                allowHistoryFallback = true,
                pendingResume = false,
            ),
        )
    }

    @Test
    fun historyIsIgnoredAfterThePersonMovedOn() {
        assertEquals(
            0L,
            castAttachPositionMs(
                localPositionMs = 0L,
                resumeAtMs = 0L,
                startPositionMs = 90_000L,
                allowHistoryFallback = false,
            ),
        )
    }

    @Test
    fun connectedWithoutAClientIsStillConnecting() {
        assertEquals(
            CastSessionReadiness.Connecting,
            castSessionReadiness(
                connected = true,
                hasRemoteClient = false,
                playerSessionAvailable = false,
            ),
        )
    }

    @Test
    fun aRemoteClientIsReady() {
        assertEquals(
            CastSessionReadiness.Ready,
            castSessionReadiness(
                connected = true,
                hasRemoteClient = true,
                playerSessionAvailable = false,
            ),
        )
    }

    @Test
    fun castPlayerWithoutAClientIsStillConnecting() {
        assertEquals(
            CastSessionReadiness.Connecting,
            castSessionReadiness(
                connected = false,
                hasRemoteClient = false,
                playerSessionAvailable = true,
            ),
        )
    }

    @Test
    fun aLaterSessionSignalClearsGiveUpBeforeTheClientExists() {
        val reset = reduceCastGiveUp(
            gaveUp = true,
            retry = 3,
            pending = false,
            availabilitySignaled = true,
            clientReady = false,
        )
        assertFalse(reset.gaveUp)
        assertEquals(0, reset.retry)
        assertTrue(reset.pending)
        assertFalse(reset.load)
    }

    @Test
    fun aReadyClientAfterGiveUpLoadsOnce() {
        val reset = reduceCastGiveUp(
            gaveUp = true,
            retry = 3,
            pending = false,
            availabilitySignaled = true,
            clientReady = true,
        )
        assertFalse(reset.gaveUp)
        assertTrue(reset.load)
        assertFalse(reset.pending)
    }

    @Test
    fun giveUpStaysUntilANewSessionSignal() {
        val reset = reduceCastGiveUp(
            gaveUp = true,
            retry = 3,
            pending = false,
            availabilitySignaled = false,
            clientReady = false,
        )
        assertTrue(reset.gaveUp)
        assertFalse(reset.load)
    }

    @Test
    fun clientRetriesBackOffThenStop() {
        assertEquals(120L, castClientRetryDelayMs(1))
        assertEquals(240L, castClientRetryDelayMs(2))
        assertEquals(480L, castClientRetryDelayMs(3))
        assertEquals(960L, castClientRetryDelayMs(4))
        assertEquals(1_920L, castClientRetryDelayMs(5))
        assertEquals(1_920L, castClientRetryDelayMs(6))
        assertEquals(null, castClientRetryDelayMs(7))
        assertEquals(null, castClientRetryDelayMs(0))
    }

    @Test
    fun noSessionIsDown() {
        assertEquals(
            CastSessionReadiness.Down,
            castSessionReadiness(
                connected = false,
                hasRemoteClient = false,
                playerSessionAvailable = false,
            ),
        )
    }
}
