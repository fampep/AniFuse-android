package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoBarTest {
    @Test
    fun undoRunsOnceForTheVisibleNote() {
        var restored = 0
        UndoBar.show("Removed A", nowMs = 0L) { restored++ }
        val id = UndoBar.current!!.id
        assertTrue(UndoBar.undo(id))
        assertFalse(UndoBar.undo(id))
        assertEquals(1, restored)
        assertNull(UndoBar.current)
    }

    @Test
    fun newerNoteReplacesOlderOne() {
        var first = 0
        UndoBar.show("Removed A", nowMs = 0L) { first++ }
        val old = UndoBar.current!!.id
        UndoBar.show("Removed B", nowMs = 10L) {}
        assertFalse(UndoBar.undo(old))
        assertEquals(0, first)
        UndoBar.dismiss(UndoBar.current!!.id)
        assertNull(UndoBar.current)
    }

    @Test
    fun noteExpiresAfterLifetime() {
        val note = UndoNote(1, "x", {}, shownAtMs = 1_000L)
        assertFalse(note.expired(1_000L + UNDO_LIFETIME_MS - 1))
        assertTrue(note.expired(1_000L + UNDO_LIFETIME_MS))
    }

    @Test
    fun continueMessageClipsLongTitles() {
        assertEquals("Removed Frieren from Continue watching", continueUndoMessage("Frieren"))
        val long = continueUndoMessage("A".repeat(50))
        assertTrue(long.startsWith("Removed " + "A".repeat(31) + "…"))
    }
}
