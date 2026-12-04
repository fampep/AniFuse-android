package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryBulkMoveTest {
    @Test
    fun progressNeverRewinds() {
        assertEquals(7, libraryMoveProgress(listProgress = 7, historyEpisode = 3))
        assertEquals(9, libraryMoveProgress(listProgress = 2, historyEpisode = 9))
        assertEquals(0, libraryMoveProgress(null, null))
    }

    @Test
    fun noteUsesLabels() {
        assertEquals("Moved 1 to Watching", libraryMoveNote(1, "CURRENT"))
        assertEquals("Moved 4 to Dropped", libraryMoveNote(4, "DROPPED"))
        assertEquals(listOf("Watching", "Planning", "Paused", "Dropped"), LibraryMoveTargets.map { it.second })
    }
}
