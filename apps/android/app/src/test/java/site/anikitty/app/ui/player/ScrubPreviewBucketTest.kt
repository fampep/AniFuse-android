// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrubPreviewBucketTest {
    @Test
    fun bucketsCollapsePixelNoise() {
        assertEquals(0L, scrubPreviewBucketMs(0L))
        assertEquals(0L, scrubPreviewBucketMs(999L))
        assertEquals(1_000L, scrubPreviewBucketMs(1_000L))
        assertEquals(1_000L, scrubPreviewBucketMs(1_499L))
        assertEquals(2_000L, scrubPreviewBucketMs(2_001L))
        assertEquals(0L, scrubPreviewBucketMs(-50L))
    }

    @Test
    fun seekPreviewCardIsCompactOnPhone() {
        assertEquals(118f, seekPreviewCardWidthDp(360f))
        assertEquals(118f, seekPreviewCardWidthDp(479f))
        assertEquals(156f, seekPreviewCardWidthDp(480f))
        assertEquals(156f, seekPreviewCardWidthDp(900f))
        // 16:9 plane stays reserved — cold scrub must not collapse to footer-only.
        assertEquals(66.375f, seekPreviewMediaHeightDp(118f), 0.001f)
        assertEquals(87.75f, seekPreviewMediaHeightDp(156f), 0.001f)
        assertTrue(seekPreviewShowsMediaPlane(scrubbing = true))
        assertFalse(seekPreviewShowsMediaPlane(scrubbing = false))
    }

    @Test
    fun retainKeepsLastPlateOnDecodeMiss() {
        assertEquals("prev", scrubPreviewRetainFrame("prev", null))
        assertEquals("next", scrubPreviewRetainFrame("prev", "next"))
        assertNull(scrubPreviewRetainFrame<String>(null, null))
        assertTrue(scrubPreviewShouldClear(scrubbing = false, scrubBucketMs = 1_000L))
        assertFalse(scrubPreviewShouldClear(scrubbing = true, scrubBucketMs = 1_000L))
        assertTrue(scrubPreviewShouldClear(scrubbing = true, scrubBucketMs = -1L))
        assertEquals(0, scrubPreviewCrossfadeMs(reducedMotion = true))
        assertEquals(SCRUB_PREVIEW_CROSSFADE_MS, scrubPreviewCrossfadeMs(reducedMotion = false))
    }

    @Test
    fun committedPlateKeyAdvancesOnlyOnDecodeHit() {
        // Real crop for the new cue — Crossfade may advance.
        assertEquals(
            3_000L,
            scrubPreviewCommittedPlateKey(
                decoded = true,
                scrubKey = 3_000L,
                previousPlateKey = 0L,
            ),
        )
        // Decode miss — keep previous plate key under the retained bitmap.
        assertEquals(
            0L,
            scrubPreviewCommittedPlateKey(
                decoded = false,
                scrubKey = 3_000L,
                previousPlateKey = 0L,
            ),
        )
        // Leave-bar / clear resets.
        assertEquals(
            -1L,
            scrubPreviewCommittedPlateKey(
                decoded = false,
                scrubKey = -1L,
                previousPlateKey = 3_000L,
            ),
        )
        assertEquals(
            -1L,
            scrubPreviewCommittedPlateKey(
                decoded = true,
                scrubKey = -1L,
                previousPlateKey = 3_000L,
            ),
        )
        // First hit from cold plate key.
        assertEquals(
            1_000L,
            scrubPreviewCommittedPlateKey(
                decoded = true,
                scrubKey = 1_000L,
                previousPlateKey = -1L,
            ),
        )
        // Miss from cold — stay cold (shimmer) until a crop lands.
        assertEquals(
            -1L,
            scrubPreviewCommittedPlateKey(
                decoded = false,
                scrubKey = 1_000L,
                previousPlateKey = -1L,
            ),
        )
        // Chapter chrome pins to the committed plate, not the live finger.
        assertEquals(0L, scrubPreviewCommittedChapterMs(0L))
        assertEquals(3_000L, scrubPreviewCommittedChapterMs(3_000L))
        assertEquals(-1L, scrubPreviewCommittedChapterMs(-1L))
    }

    @Test
    fun adaptiveBucketsPreferCueSpan() {
        assertEquals(0L, scrubPreviewBucketForCues(400L, cueSpanMs = 500L))
        assertEquals(500L, scrubPreviewBucketForCues(500L, cueSpanMs = 500L))
        assertEquals(0L, scrubPreviewBucketForCues(900L, cueSpanMs = null))
        assertEquals(1_000L, scrubPreviewBucketForCues(1_200L, cueSpanMs = null))
        // Clamp absurd spans into 250ms…2s.
        assertEquals(0L, scrubPreviewBucketForCues(100L, cueSpanMs = 50L))
        assertEquals(0L, scrubPreviewBucketForCues(1_500L, cueSpanMs = 10_000L))
        assertEquals(2_000L, scrubPreviewBucketForCues(2_000L, cueSpanMs = 10_000L))
    }

    @Test
    fun cueKeyPinsToCueStartNotPreviousPlate() {
        // 3s cues: scrubbing at 3000ms is cue B — must not snap to 2000 (still cue A).
        assertEquals(3_000L, scrubPreviewCueKey(3_000L, cueStartMs = 3_000L))
        assertEquals(3_000L, scrubPreviewCueKey(3_500L, cueStartMs = 3_000L))
        assertEquals(0L, scrubPreviewCueKey(2_999L, cueStartMs = 0L))
        // Grid snap of a 3s span would wrongly land at 2000 for position 3000.
        assertEquals(2_000L, scrubPreviewBucketForCues(3_000L, cueSpanMs = 3_000L))
        // Cold index falls back to 1s buckets.
        assertEquals(3_000L, scrubPreviewCueKey(3_250L, cueStartMs = null))
        assertEquals(0L, scrubPreviewCueKey(400L, cueStartMs = null))
    }

    @Test
    fun seekPreviewFooterAndTalkBackStayReadable() {
        assertEquals("01:12", seekPreviewFooter("01:12", null))
        assertEquals("Intro · 01:12", seekPreviewFooter("01:12", "Intro"))
        assertEquals("Seek preview, 01:12", seekPreviewDescription("01:12", null))
        assertEquals(
            "Seek preview, Intro, 01:12",
            seekPreviewDescription("01:12", "Intro"),
        )
        assertEquals(
            "https://cdn/s.jpg#10,20,160,90@2",
            thumbnailCropCacheKey("https://cdn/s.jpg", 10, 20, 160, 90, 2),
        )
        assertTrue(scrubPreviewWarmOnScrubStartOnly(scrubbing = true, previousScrubbing = false))
        assertFalse(scrubPreviewWarmOnScrubStartOnly(scrubbing = true, previousScrubbing = true))
        assertFalse(scrubPreviewWarmOnScrubStartOnly(scrubbing = false, previousScrubbing = true))
        assertTrue(scrubPreviewWarmOnScrubCommitOnly(scrubbing = false, previousScrubbing = true))
        assertFalse(scrubPreviewWarmOnScrubCommitOnly(scrubbing = false, previousScrubbing = false))
        assertFalse(scrubPreviewWarmOnScrubCommitOnly(scrubbing = true, previousScrubbing = true))
    }

    @Test
    fun scrubCommitWarmMsMatchesCommittedFraction() {
        assertNull(scrubPreviewScrubCommitWarmMs(0.5f, durationMs = 0L))
        assertEquals(0L, scrubPreviewScrubCommitWarmMs(0f, durationMs = 100_000L))
        assertEquals(50_000L, scrubPreviewScrubCommitWarmMs(0.5f, durationMs = 100_000L))
        assertEquals(100_000L, scrubPreviewScrubCommitWarmMs(1.5f, durationMs = 100_000L))
        assertEquals(400L, scrubPreviewCommitWarmRetryMs())
        assertEquals(8, scrubPreviewCommitWarmRetryBudget())
        // Failed first warm must still allow retries (budget > 1).
        assertTrue(scrubPreviewCommitWarmRetryBudget() > 1)
        // Nearby re-scrub stays inside the 15s playhead gate once commit stamps.
        val committed = scrubPreviewScrubCommitWarmMs(0.512f, durationMs = 600_000L)!!
        assertFalse(
            scrubPreviewShouldRewarmPlayhead(
                previousWarmMs = committed,
                nextWarmMs = committed + 5_000L,
            ),
        )
    }

    @Test
    fun dragWarmClearsBeforeCommitRetrySoNearbyRescrubRewarms() {
        assertTrue(scrubPreviewMustClearDragWarmBeforeSuspend(scrubbing = false))
        assertFalse(scrubPreviewMustClearDragWarmBeforeSuspend(scrubbing = true))
        // After clear (−1), a nearby plate must rewarm — not blocked by 20s gate.
        assertTrue(scrubPreviewShouldRewarmDrag(previousWarmMs = -1L, scrubMs = 70_000L))
        assertFalse(scrubPreviewShouldRewarmDrag(previousWarmMs = 60_000L, scrubMs = 70_000L))
    }

    @Test
    fun playheadWarmTargetRequiresDuration() {
        assertNull(scrubPreviewPlayheadWarmMs(1_000L, durationMs = 0L))
        assertNull(scrubPreviewPlayheadWarmMs(1_000L, durationMs = -1L))
        assertNull(scrubPreviewPlayheadWarmMs(-1L, durationMs = 10_000L))
        assertEquals(0L, scrubPreviewPlayheadWarmMs(0L, durationMs = 10_000L))
        assertEquals(5_000L, scrubPreviewPlayheadWarmMs(5_000L, durationMs = 10_000L))
        assertEquals(10_000L, scrubPreviewPlayheadWarmMs(99_000L, durationMs = 10_000L))
    }

    @Test
    fun playheadRewarmIgnoresClockTicks() {
        assertTrue(scrubPreviewShouldRewarmPlayhead(previousWarmMs = -1L, nextWarmMs = 1_000L))
        assertFalse(scrubPreviewShouldRewarmPlayhead(previousWarmMs = 1_000L, nextWarmMs = 1_200L))
        assertTrue(scrubPreviewShouldRewarmPlayhead(previousWarmMs = 1_000L, nextWarmMs = 16_001L))
        assertTrue(scrubPreviewShouldRewarmPlayhead(previousWarmMs = 20_000L, nextWarmMs = 1_000L))
        // Cancelled warm must stay pending so the next loop retries.
        assertTrue(scrubPreviewPlayheadWarmPending(committedWarmMs = -1L))
        assertFalse(scrubPreviewPlayheadWarmPending(committedWarmMs = 5_000L))
        // Cold warmAround no-op must not commit — keep pending for retry.
        assertFalse(scrubPreviewShouldCommitWarm(warmAroundSucceeded = false))
        assertTrue(scrubPreviewShouldCommitWarm(warmAroundSucceeded = true))
        assertTrue(
            scrubPreviewPlayheadWarmPending(
                committedWarmMs = if (scrubPreviewShouldCommitWarm(false)) 1_000L else -1L,
            ),
        )
        assertFalse(
            scrubPreviewPlayheadWarmPending(
                committedWarmMs = if (scrubPreviewShouldCommitWarm(true)) 1_000L else -1L,
            ),
        )
    }

    @Test
    fun dragRewarmOnlyAfterLongJump() {
        assertFalse(scrubPreviewShouldRewarmDrag(previousWarmMs = -1L, scrubMs = -1L))
        assertTrue(scrubPreviewShouldRewarmDrag(previousWarmMs = -1L, scrubMs = 1_000L))
        // Cue-to-cue drag inside one sprite sheet stays quiet.
        assertFalse(scrubPreviewShouldRewarmDrag(previousWarmMs = 60_000L, scrubMs = 70_000L))
        // Long jump across sheets — prefetch neighbors under the finger.
        assertTrue(scrubPreviewShouldRewarmDrag(previousWarmMs = 60_000L, scrubMs = 81_000L))
        assertTrue(scrubPreviewShouldRewarmDrag(previousWarmMs = 90_000L, scrubMs = 10_000L))
        assertTrue(
            scrubPreviewShouldRewarmDrag(
                previousWarmMs = 0L,
                scrubMs = 15_000L,
                thresholdMs = 10_000L,
            ),
        )
    }

    @Test
    fun indexPollOnlyWhileScrubbingCold() {
        assertTrue(scrubPreviewShouldPollIndex(scrubbing = true, indexSettled = false))
        assertFalse(scrubPreviewShouldPollIndex(scrubbing = true, indexSettled = true))
        assertFalse(scrubPreviewShouldPollIndex(scrubbing = false, indexSettled = false))
        assertFalse(scrubPreviewShouldPollIndex(scrubbing = false, indexSettled = true))
    }

    @Test
    fun decodeRetriesUntilPlateCommits() {
        assertEquals(48L, scrubPreviewDecodeRetryMs())
        // Cold plate under a real cue — keep decoding.
        assertTrue(
            scrubPreviewShouldRetryDecode(
                scrubbing = true,
                scrubKey = 1_000L,
                plateKey = -1L,
            ),
        )
        // Retain miss — previous plate still under a new cue.
        assertTrue(
            scrubPreviewShouldRetryDecode(
                scrubbing = true,
                scrubKey = 3_000L,
                plateKey = 0L,
            ),
        )
        // Committed — stop.
        assertFalse(
            scrubPreviewShouldRetryDecode(
                scrubbing = true,
                scrubKey = 1_000L,
                plateKey = 1_000L,
            ),
        )
        // Leave-bar / clear.
        assertFalse(
            scrubPreviewShouldRetryDecode(
                scrubbing = false,
                scrubKey = 1_000L,
                plateKey = -1L,
            ),
        )
        assertFalse(
            scrubPreviewShouldRetryDecode(
                scrubbing = true,
                scrubKey = -1L,
                plateKey = -1L,
            ),
        )
    }
}
