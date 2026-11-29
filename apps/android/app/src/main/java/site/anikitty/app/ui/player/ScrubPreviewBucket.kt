// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

/**
 * Bucket scrub positions so SeekPreview does not decode a frame on every
 * pixel of finger motion. One-second buckets match typical VTT cue cadence
 * without starving the glass preview.
 */
internal const val SCRUB_PREVIEW_BUCKET_MS = 1_000L

/** Crossfade between VTT plates; snap when reduced-motion is on. */
internal const val SCRUB_PREVIEW_CROSSFADE_MS = 140

internal fun scrubPreviewBucketMs(
    positionMs: Long,
    bucketMs: Long = SCRUB_PREVIEW_BUCKET_MS,
): Long {
    val step = bucketMs.coerceAtLeast(1L)
    return (positionMs.coerceAtLeast(0L) / step) * step
}

/**
 * Prefer the live VTT cue span when it is known so long cues do not
 * thrash decode and short cues stay responsive.
 *
 * Prefer [scrubPreviewCueKey] when the cue start is known — a global grid
 * of the span can snap into the previous cue near boundaries.
 */
internal fun scrubPreviewBucketForCues(
    positionMs: Long,
    cueSpanMs: Long?,
): Long {
    val step = (cueSpanMs ?: SCRUB_PREVIEW_BUCKET_MS).coerceIn(250L, 2_000L)
    return scrubPreviewBucketMs(positionMs, step)
}

/**
 * Stable SeekPreview key for the cue under the finger. Pins to [cueStartMs]
 * so every position inside the cue shares one plate and never snaps into the
 * previous cue's window (a 3s cue at 3000ms must not decode at 2000ms).
 * Falls back to 1s buckets when the VTT index is still cold.
 */
internal fun scrubPreviewCueKey(
    positionMs: Long,
    cueStartMs: Long?,
): Long {
    if (cueStartMs != null && cueStartMs >= 0L) return cueStartMs
    return scrubPreviewBucketMs(positionMs)
}

/** Stable crop LRU key for a sprite sheet cell. */
internal fun thumbnailCropCacheKey(
    spriteUrl: String,
    x: Int,
    y: Int,
    w: Int,
    h: Int,
    sample: Int,
): String = "$spriteUrl#$x,$y,$w,$h@$sample"

/** Keep the last decoded plate while the next bucket is still cold. */
internal fun <T> scrubPreviewRetainFrame(previous: T?, decoded: T?): T? = decoded ?: previous

/**
 * Crossfade identity for [SeekPreview]. Advance to [scrubKey] only when a
 * real crop landed for that cue; on a decode miss keep [previousPlateKey]
 * so the glass card does not animate to a new cue stamped under a stale plate.
 * Clear / leave-bar resets to -1.
 */
internal fun scrubPreviewCommittedPlateKey(
    decoded: Boolean,
    scrubKey: Long,
    previousPlateKey: Long,
): Long {
    if (scrubKey < 0L) return -1L
    if (decoded) return scrubKey
    return previousPlateKey
}

/**
 * Chapter footer/tint position for the committed plate. Pin to [plateKey]
 * so Intro→Credits chrome cannot race ahead of a retained crop; -1 while
 * cold so shimmer stays untinted until the first decode lands.
 */
internal fun scrubPreviewCommittedChapterMs(plateKey: Long): Long =
    if (plateKey >= 0L) plateKey else -1L

/** Only wipe when the finger leaves the bar — never on a decode miss. */
internal fun scrubPreviewShouldClear(scrubbing: Boolean, scrubBucketMs: Long): Boolean =
    !scrubbing || scrubBucketMs < 0L

internal fun scrubPreviewCrossfadeMs(reducedMotion: Boolean): Int =
    if (reducedMotion) 0 else SCRUB_PREVIEW_CROSSFADE_MS

/**
 * Warm-around runs once when scrub starts — not keyed on every bucket —
 * so it does not race [ThumbnailLoader.frame] into duplicate sprite downloads.
 */
internal fun scrubPreviewWarmOnScrubStartOnly(
    scrubbing: Boolean,
    previousScrubbing: Boolean,
): Boolean = scrubbing && !previousScrubbing

/** Finger-up / seek commit — one shot warmAround at the landed fraction. */
internal fun scrubPreviewWarmOnScrubCommitOnly(
    scrubbing: Boolean,
    previousScrubbing: Boolean,
): Boolean = !scrubbing && previousScrubbing

/** Committed scrub position for [ThumbnailLoader.warmAround]. */
internal fun scrubPreviewScrubCommitWarmMs(
    fraction: Float,
    durationMs: Long,
): Long? {
    if (durationMs <= 0L) return null
    return (fraction.coerceIn(0f, 1f) * durationMs).toLong().coerceIn(0L, durationMs)
}

/** Backoff between commit-warm retries after a VTT / sprite miss. */
internal fun scrubPreviewCommitWarmRetryMs(): Long = 400L

/** Max commit-warm attempts so a permanent miss cannot spin forever. */
internal fun scrubPreviewCommitWarmRetryBudget(): Int = 8

/**
 * Finger-lift must clear [lastDragWarmMs] before any commit-warm delay.
 * A nearby re-scrub cancels the retry loop mid-[delay]/[warmAround]; a
 * stale stamp would then block the 48ms drag rewarm for 20s — the miss
 * case those retries exist to cover.
 */
internal fun scrubPreviewMustClearDragWarmBeforeSuspend(scrubbing: Boolean): Boolean =
    !scrubbing

/**
 * Playhead to prefetch before scrub. Null when duration or playhead is
 * unknown — cold mid-episode resume must not invent a target.
 */
internal fun scrubPreviewPlayheadWarmMs(playheadMs: Long, durationMs: Long): Long? {
    if (durationMs <= 0L || playheadMs < 0L) return null
    return playheadMs.coerceIn(0L, durationMs)
}

/**
 * Rewarm after Skip / seek jumps; ignore 200ms clock ticks. Default
 * threshold keeps continuous playback from thrashing sprite downloads.
 * Callers must commit [previousWarmMs] only after warmAround completes —
 * a cancelled prefetch must not stick and block retries.
 */
internal fun scrubPreviewShouldRewarmPlayhead(
    previousWarmMs: Long,
    nextWarmMs: Long,
    thresholdMs: Long = 15_000L,
): Boolean {
    if (previousWarmMs < 0L) return true
    val delta = kotlin.math.abs(nextWarmMs - previousWarmMs)
    return delta >= thresholdMs.coerceAtLeast(1L)
}

/**
 * Mid-scrub long jumps cross sprite sheets — rewarm when the finger has
 * travelled far enough from the last warmAround. Same threshold family as
 * playhead rewarm so Skip and drag share one cadence.
 */
internal fun scrubPreviewShouldRewarmDrag(
    previousWarmMs: Long,
    scrubMs: Long,
    thresholdMs: Long = 20_000L,
): Boolean {
    if (scrubMs < 0L) return false
    if (previousWarmMs < 0L) return true
    val delta = kotlin.math.abs(scrubMs - previousWarmMs)
    return delta >= thresholdMs.coerceAtLeast(1L)
}

/**
 * Whether a cancelled playhead warm must still be treated as cold.
 * True when no successful warm has been committed yet.
 */
internal fun scrubPreviewPlayheadWarmPending(committedWarmMs: Long): Boolean =
    committedWarmMs < 0L

/**
 * Commit [lastPlayheadWarmMs] / [lastDragWarmMs] only when [warmAround]
 * cropped a real plate. A VTT backoff or empty-cue no-op must leave the
 * stamp pending (`-1`) so the 200ms / 48ms loops retry instead of locking
 * out rewarm for 15s / 20s.
 */
internal fun scrubPreviewShouldCommitWarm(warmAroundSucceeded: Boolean): Boolean =
    warmAroundSucceeded

/**
 * True while scrubbing and the VTT index has not settled — poll
 * [ThumbnailLoader.indexGeneration] so cold→warm cue keys recompose.
 */
internal fun scrubPreviewShouldPollIndex(
    scrubbing: Boolean,
    indexSettled: Boolean,
): Boolean = scrubbing && !indexSettled

/** Cadence for display decode retries — same family as the 48ms drag warm loop. */
internal fun scrubPreviewDecodeRetryMs(): Long = 48L

/**
 * True while scrubbing a real cue whose plate has not committed yet.
 * Keep calling [ThumbnailLoader.frame] so a late warmAround / VTT settle /
 * sprite backoff expiry can advance [plateKey] instead of leaving glass on
 * shimmer or a retained neighbor for the rest of the cue.
 *
 * [plateKey] == [scrubKey] → committed; stop.
 * [plateKey] < 0 → still cold; retry.
 * [plateKey] != [scrubKey] → retain miss; retry.
 */
internal fun scrubPreviewShouldRetryDecode(
    scrubbing: Boolean,
    scrubKey: Long,
    plateKey: Long,
): Boolean = scrubbing && scrubKey >= 0L && plateKey != scrubKey
