// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.servers.PlayableSource

class DownloadLaneTest {
    private fun row(id: Int, episode: Int, host: String, at: Long) = LaneCandidate(
        anilistId = id,
        episode = episode,
        url = "https://$host/ep.m3u8",
        updatedAtEpochMs = at,
    )

    @Test
    fun theLaneSkipsTheCdnThatIsPlaying() {
        val rows = listOf(
            row(1, 1, "cdn-a.example", 1L),
            row(1, 2, "cdn-b.example", 2L),
            row(2, 1, "cdn-a.example", 3L),
        )
        val pick = nextLaneDownload(rows, playingHost = "cdn-a.example")
        assertEquals(LaneChoice.Run(1, 2), pick)
        assertEquals(LaneChoice.Wait, nextLaneDownload(listOf(rows[0]), "CDN-A.example"))
        assertEquals(LaneChoice.Idle, nextLaneDownload(emptyList(), "cdn-a.example"))
        assertEquals(LaneChoice.Run(1, 1), nextLaneDownload(rows, playingHost = null))
    }

    @Test
    fun aDeferredRowWaitsAndDoesNotBlockAFreeHost() {
        val rows = listOf(row(1, 1, "cdn-b.example", 1L), row(1, 2, "cdn-c.example", 2L))
        assertEquals(
            LaneChoice.Run(1, 2),
            nextLaneDownload(rows, playingHost = null, deferred = setOf(1 to 1)),
        )
        assertEquals(
            LaneChoice.Wait,
            nextLaneDownload(rows, playingHost = null, deferred = setOf(1 to 1, 1 to 2)),
        )
    }

    @Test
    fun aRefusalSwapsHostAndKeepsAPartialOnlyOnTheSameHost() {
        assertEquals(DownloadTransfer.Resume, downloadTransfer(206, partBytes = 40L))
        assertEquals(DownloadTransfer.Replace, downloadTransfer(200, partBytes = 40L))
        assertEquals(DownloadTransfer.Restart, downloadTransfer(416, partBytes = 40L))
        assertEquals(DownloadTransfer.Swap, downloadTransfer(403, partBytes = 40L))
        assertEquals(DownloadTransfer.Swap, downloadTransfer(503, partBytes = 0L))
        assertEquals(DownloadTransfer.Fail, downloadTransfer(302, partBytes = 0L))
        assertTrue(keepPartialForNextUrl("https://cdn-a.example/a.mp4", "https://cdn-a.example/a.mp4?sig=2"))
        assertFalse(keepPartialForNextUrl("https://cdn-a.example/a.mp4", "https://cdn-b.example/a.mp4"))
    }

    @Test
    fun theShadowHostIsInheritedBeforeAColdResolve() {
        val current = "https://cdn-a.example/play.m3u8"
        val shadow = PlayableSource(url = "https://cdn-b.example/warm.m3u8")
        val resolved = PlayableSource(url = "https://cdn-c.example/fresh.m3u8")
        assertEquals(shadow.url, inheritDownloadSource(current, listOf(shadow), listOf(resolved))?.url)
        assertEquals(resolved.url, inheritDownloadSource(current, emptyList(), listOf(resolved))?.url)
        assertNull(
            inheritDownloadSource(
                current,
                listOf(PlayableSource(url = current)),
                listOf(PlayableSource(url = "https://user@cdn-a.example/other.m3u8")),
            ),
        )
    }

    @Test
    fun inheritPrefersHealthAndEpisodeAffinityOverPlaylistOrder() {
        val current = "https://cdn-a.example/play.m3u8"
        val mid = PlayableSource(url = "https://cdn-mid.example/b.m3u8")
        val hot = PlayableSource(url = "https://cdn-hot.example/c.m3u8")
        val scores = mapOf("cdn-mid.example" to 100, "cdn-hot.example" to 900)
        assertEquals(
            hot.url,
            inheritDownloadSource(
                currentUrl = current,
                cached = listOf(mid, hot),
                resolved = emptyList(),
                score = { scores[it] ?: 0 },
            )?.url,
        )
        assertEquals(
            listOf("cdn.episode", "cdn.binge"),
            downloadAffinityHosts(
                episodeHost = "cdn.episode",
                bingeHosts = listOf("cdn.binge", "cdn.episode"),
                avoidingHost = "cdn-a.example",
            ),
        )
        // Affinity beats a colder healthy mirror.
        assertEquals(
            mid.url,
            inheritDownloadSource(
                currentUrl = current,
                cached = listOf(hot, mid),
                resolved = emptyList(),
                affinityHosts = listOf("cdn-mid.example"),
                score = { scores[it] ?: 0 },
            )?.url,
        )
        // Sunk affinity must not outrank a healthy mirror (−1000 + 2500).
        assertEquals(-1_000, downloadInheritRankScore("cdn-mid.example", listOf("cdn-mid.example"), -1_000))
        assertEquals(
            hot.url,
            inheritDownloadSource(
                currentUrl = current,
                cached = listOf(mid, hot),
                resolved = emptyList(),
                affinityHosts = listOf("cdn-mid.example"),
                score = { if (it == "cdn-mid.example") -1_000 else scores[it] ?: 0 },
            )?.url,
        )
    }

    @Test
    fun glassPhaseChipsAndTapActionsRouteTheShelf() {
        assertEquals(
            "WAITING",
            downloadShelfPhaseChip("QUEUED", 0, "https://cdn-a.example/a.mp4", "cdn-a.example", 0),
        )
        assertEquals(
            "SAVING 40%",
            downloadShelfPhaseChip("RUNNING", 40, "https://cdn-b.example/a.mp4", null, 0),
        )
        assertEquals("SAVED", downloadShelfPhaseChip("READY", 100, "https://x", null, 0))
        assertEquals("FAILED", downloadShelfPhaseChip("FAILED", 0, "https://x", null, 0))
        assertEquals(DownloadShelfAction.Play, downloadShelfAction("READY"))
        assertEquals(DownloadShelfAction.Retry, downloadShelfAction("FAILED"))
        assertEquals(DownloadShelfAction.Cancel, downloadShelfAction("QUEUED"))
        assertEquals("12KB used · 1.5MB free", downloadShelfStorageLabel(12L * 1024, (1.5 * 1024 * 1024).toLong()))
        assertEquals(0L, downloadShelfUsedBytes(emptyList()))
    }

    @Test
    fun theShelfSaysWaitingWhilePlaybackOwnsTheHost() {
        val line = downloadShelfSubtitle(
            episode = 4,
            phase = "QUEUED",
            percent = 0,
            error = null,
            url = "https://cdn-a.example/a.mp4",
            playingHost = "cdn-a.example",
            ahead = 0,
        )
        assertEquals("EP 4 · Waiting", line)
        assertEquals(
            "EP 4 · In line",
            downloadShelfSubtitle(4, "QUEUED", 0, null, "https://cdn-b.example/a.mp4", "cdn-a.example", ahead = 2),
        )
        assertEquals(
            "EP 4 · Saving 40%",
            downloadShelfSubtitle(4, "RUNNING", 40, null, "https://cdn-b.example/a.mp4", null, ahead = 0),
        )
        val waiting = downloadStatus(
            PlayableSource(url = "https://cdn-a.example/a.mp4"),
            saved = null,
        )
        assertEquals("Download", downloadButtonLabel(waiting))
    }

    @Test
    fun queuedCopyNamesTheWaitOnTheButton() {
        val remote = PlayableSource(url = "https://cdn-a.example/a.mp4")
        val queued = SavedEpisode(
            anilistId = 1,
            episode = 1,
            sourceKey = sourceKey(remote),
            url = remote.url,
            headers = emptyMap(),
            hls = false,
            phase = DownloadPhase.QUEUED,
            progressPercent = 0,
            localPath = null,
            error = null,
        )
        val status = downloadStatus(remote, queued, playingHost = "cdn-a.example")
        assertEquals("Waiting", status.label)
        assertEquals("Waiting", downloadButtonLabel(status))
        assertFalse(status.canStart)
        val moved = queued.copy(sourceKey = "shadow", url = "https://cdn-b.example/a.mp4")
        assertEquals("Queued", downloadStatus(remote, moved, playingHost = "cdn-a.example").label)
        assertEquals("In line", downloadStatus(remote, queued, ahead = 2).label)
        assertEquals(
            "dub",
            downloadAudioHint("label\u0001\u0001English dub\u0001en\u0001https://cdn/a"),
        )
        assertEquals("sub", downloadAudioHint("label"))
        assertEquals(403, httpCodeIn(IllegalStateException("Response code: 403")))
        assertTrue(downloadIoShouldResume(1))
        assertTrue(downloadIoShouldResume(2))
        assertTrue(downloadIoShouldResume(3))
        assertTrue(downloadIoShouldResume(4))
        assertFalse(downloadIoShouldResume(5))
    }

    @Test
    fun resumeRequiresAMatchingContentRange() {
        assertEquals(100L, contentRangeStart("bytes 100-999/2000"))
        assertEquals(40L, contentRangeStart("BYTES 40-/80"))
        assertNull(contentRangeStart(null))
        assertEquals(999L, contentRangeEnd("bytes 100-999/2000"))
        assertNull(contentRangeEnd("bytes 40-/80"))
        assertEquals(2000L, contentRangeTotal("bytes 100-999/2000"))
        assertNull(contentRangeTotal("bytes 40-99/*"))
        assertTrue(contentRangeMatches(40L, "bytes 40-99/200"))
        assertFalse(contentRangeMatches(40L, "bytes 0-99/200"))
        assertFalse(contentRangeMatches(40L, null))
        // Inverted end or total smaller than the resume point — restart.
        assertFalse(contentRangeMatches(40L, "bytes 40-20/200"))
        assertFalse(contentRangeMatches(40L, "bytes 40-99/20"))
        assertEquals(
            DownloadTransfer.Resume,
            downloadTransferValidated(206, partBytes = 40L, contentRange = "bytes 40-99/200"),
        )
        assertEquals(
            DownloadTransfer.Restart,
            downloadTransferValidated(206, partBytes = 40L, contentRange = "bytes 0-99/200"),
        )
        assertEquals(
            DownloadTransfer.Restart,
            downloadTransferValidated(206, partBytes = 40L, contentRange = null),
        )
        assertEquals(
            DownloadTransfer.Restart,
            downloadTransferValidated(206, partBytes = 40L, contentRange = "bytes 40-20/200"),
        )
        assertEquals(
            DownloadTransfer.Replace,
            downloadTransferValidated(200, partBytes = 40L, contentRange = null),
        )
    }

    @Test
    fun castYieldKeepsDownloadLaneOffTheTvCdn() {
        val local = Any()
        assertEquals(CastDownloadYieldOwner, downloadYieldOwner(casting = true, localOwner = local))
        assertEquals(local, downloadYieldOwner(casting = false, localOwner = local))
        assertEquals(
            "cdn-cast.example",
            downloadYieldPlayingHost(
                casting = true,
                localSourceUrl = "https://cdn-phone.example/ep.m3u8",
                castItemUrl = "https://cdn-cast.example/ep.m3u8",
            ),
        )
        assertEquals(
            "cdn-phone.example",
            downloadYieldPlayingHost(
                casting = false,
                localSourceUrl = "https://cdn-phone.example/ep.m3u8",
                castItemUrl = "https://cdn-cast.example/ep.m3u8",
            ),
        )
        // Before playingItem lands, fall back to local — never stamp a blank host.
        assertEquals(
            "cdn-phone.example",
            downloadYieldPlayingHost(
                casting = true,
                localSourceUrl = "https://cdn-phone.example/ep.m3u8",
                castItemUrl = null,
            ),
        )
        assertNull(
            downloadYieldPlayingHost(
                casting = true,
                localSourceUrl = null,
                castItemUrl = "  ",
            ),
        )
        assertFalse(shouldClearLocalPlayingOnLeave(castingContinues = true))
        assertTrue(shouldClearLocalPlayingOnLeave(castingContinues = false))
    }

    @Test
    fun hlsDownloadArmsShadowOnlyWhenPlaybackIsIdle() {
        assertTrue(downloadMayArmSegmentShadow(playbackStandbyArmed = false))
        assertFalse(downloadMayArmSegmentShadow(playbackStandbyArmed = true))
        val plan = downloadSegmentShadowPlan(
            currentUrl = "https://cdn-a.example/ep.m3u8",
            cachedShadow = listOf(
                PlayableSource(
                    url = "https://cdn-b.example/ep.m3u8",
                    headers = mapOf("Referer" to "https://b"),
                ),
            ),
        )
        assertEquals("cdn-a.example", plan?.fromHost)
        assertEquals("cdn-b.example", plan?.toHost)
        assertNull(
            downloadSegmentShadowPlan(
                currentUrl = "https://cdn-a.example/ep.m3u8",
                cachedShadow = emptyList(),
            ),
        )
        assertEquals(
            "https://cover.example/a.jpg",
            downloadShelfCover(21, mapOf(21 to "https://cover.example/a.jpg")),
        )
        assertNull(downloadShelfCover(21, mapOf(21 to "  ")))
    }

    @Test
    fun shortEofDoesNotCountAsComplete() {
        assertEquals(1_040L, downloadExpectedTotal(40L, bodyContentLength = 1_000L, contentRange = null))
        assertEquals(
            2_000L,
            downloadExpectedTotal(40L, bodyContentLength = -1L, contentRange = "bytes 40-1999/2000"),
        )
        assertEquals(-1L, downloadExpectedTotal(0L, bodyContentLength = -1L, contentRange = null))
        assertTrue(downloadBodyComplete(2_000L, expectedTotal = 2_000L))
        assertFalse(downloadBodyComplete(1_500L, expectedTotal = 2_000L))
        assertTrue(downloadBodyComplete(80L, expectedTotal = -1L))
        assertFalse(downloadBodyComplete(0L, expectedTotal = -1L))
    }
}
