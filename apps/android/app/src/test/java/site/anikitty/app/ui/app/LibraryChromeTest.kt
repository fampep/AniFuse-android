package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryChromeTest {
    @Test
    fun subtitleCountsTitlesAndDownloads() {
        assertEquals("24 titles · 3 downloads", librarySubtitle(24, 3))
        assertEquals("1 title · 1 download", librarySubtitle(1, 1))
        assertEquals("0 titles", librarySubtitle(0, 0))
    }

    @Test
    fun planToWatchReadsPlanning() {
        assertEquals("Planning", libraryTabLabel("Plan to Watch"))
        assertEquals("Watching", libraryTabLabel("Watching"))
    }

    @Test
    fun newEpisodeOnlyWhenAiredPastProgress() {
        org.junit.Assert.assertTrue(libraryHasNewEpisode(7, 9, "RELEASING", 12))
        org.junit.Assert.assertFalse(libraryHasNewEpisode(8, 9, "RELEASING", 12))
        org.junit.Assert.assertFalse(libraryHasNewEpisode(0, 9, "RELEASING", 12))
        org.junit.Assert.assertFalse(libraryHasNewEpisode(5, null, "FINISHED", 12))
    }
}
