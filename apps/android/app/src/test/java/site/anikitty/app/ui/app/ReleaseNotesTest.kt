// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesTest {
    @Test
    fun headingsBulletsAndParagraphsKeepTheirOrder() {
        val blocks = parseReleaseNotes(
            """
            # 1.2.17

            What's new.

            ## Providers
            - **anigato** works again
            * kaa episode pages
            1. mkissa bootstrap

            Player is unchanged.
            """.trimIndent(),
        )
        assertEquals(ReleaseNoteBlock.Heading(1, "1.2.17"), blocks[0])
        assertEquals(ReleaseNoteBlock.Paragraph("What's new."), blocks[1])
        assertEquals(ReleaseNoteBlock.Heading(2, "Providers"), blocks[2])
        assertEquals(ReleaseNoteBlock.Bullet("**anigato** works again"), blocks[3])
        assertEquals(ReleaseNoteBlock.Bullet("kaa episode pages"), blocks[4])
        assertEquals(ReleaseNoteBlock.Bullet("mkissa bootstrap"), blocks[5])
        assertEquals(ReleaseNoteBlock.Paragraph("Player is unchanged."), blocks[6])
    }

    @Test
    fun calloutsKeepTheKindTitleAndLines() {
        val blocks = parseReleaseNotes(
            """
            > [!WARNING]
            > Install notes
            > - Back up first
            > - Sideload only

            After the note.
            """.trimIndent(),
        )
        val callout = blocks.first() as ReleaseNoteBlock.Callout
        assertEquals("warning", callout.kind)
        assertEquals("Install notes", callout.title)
        assertEquals(listOf("- Back up first", "- Sideload only"), callout.lines)
        assertEquals(ReleaseNoteBlock.Paragraph("After the note."), blocks[1])
    }

    @Test
    fun blankBodyHasNoBlocks() {
        assertTrue(parseReleaseNotes("  \n\n ").isEmpty())
    }
}
