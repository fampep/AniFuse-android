package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.download.EpisodeDownloadEntity

class DownloadShelfFilterTest {
    private fun row(ep: Int, phase: String) = EpisodeDownloadEntity(
        anilistId = 1, episode = ep, title = "T", sourceKey = "k", url = "u", headersJson = "{}",
        hls = false, stripBytes = 0, phase = phase, progressPercent = 0, localPath = null, error = null,
        updatedAtEpochMs = 0L,
    )

    @Test
    fun chipsCountEachBucket() {
        val rows = listOf(row(1, "READY"), row(2, "READY"), row(3, "RUNNING"), row(4, "FAILED"))
        assertEquals(
            listOf("All · 4", "Ready · 2", "In progress · 1", "Failed · 1"),
            downloadFilterChips(rows).map { it.second },
        )
        assertTrue(DownloadFilter.Active.matches("QUEUED"))
    }

    @Test
    fun singleBucketHidesTheRow() {
        assertTrue(downloadFilterChips(listOf(row(1, "READY"), row(2, "READY"))).isEmpty())
    }

    @Test
    fun undoMessageCounts() {
        assertEquals("Removed 1 download", downloadUndoMessage(1))
        assertEquals("Removed 3 downloads", downloadUndoMessage(3))
    }
}
