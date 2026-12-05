// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Test
import site.anikitty.app.data.account.CommentDto

class Round8CommentsTest {
    private fun c(id: Long, user: String, body: String, at: String, parent: Long? = null) = CommentDto(
        id = id,
        userId = id,
        username = user,
        anilistId = 1,
        episode = 8,
        body = body,
        likes = 0,
        liked = false,
        spoiler = false,
        createdAt = at,
        parentId = parent,
    )

    @Test
    fun replyQuotesTheMentionedReplyElseTheRoot() {
        val root = c(1, "mira", "That ending!", "2026-12-01T10:00:00Z")
        val r1 = c(2, "ken", "@mira agreed", "2026-12-01T10:05:00Z", parent = 1)
        val r2 = c(3, "ivo", "@ken no way", "2026-12-01T10:06:00Z", parent = 1)
        val r3 = c(4, "ivo", "plain reply", "2026-12-01T10:07:00Z", parent = 1)
        val replies = listOf(r1, r2, r3)
        assertEquals(root, quotedComment(r1, root, replies))
        assertEquals(r1, quotedComment(r2, root, replies))
        assertEquals(root, quotedComment(r3, root, replies))
        // A mention of someone with no earlier reply falls back to the root.
        val r4 = c(5, "ken", "@zed hi", "2026-12-01T10:08:00Z", parent = 1)
        assertEquals(root, quotedComment(r4, root, replies + r4))
    }

    @Test
    fun snippetDropsTheMentionAndFoldsSpace() {
        assertEquals("agreed, fully", quoteSnippet("@mira   agreed,\n fully"))
        assertEquals("abcd…", quoteSnippet("abcdefgh", max = 5))
    }

    @Test
    fun cancellingAReplyStripsOnlyItsMention() {
        assertEquals("hello", stripReplyMention("@mira hello", "mira"))
        assertEquals("@ken hello", stripReplyMention("@ken hello", "mira"))
    }

    @Test
    fun placeholderIsEpisodeScoped() {
        assertEquals("Comment on EP 8…", composerPlaceholder(signedIn = true, episode = 8))
        assertEquals("Add a comment…", composerPlaceholder(signedIn = true, episode = null))
        assertEquals("Sign in to join the thread", composerPlaceholder(signedIn = false, episode = 8))
    }
}
