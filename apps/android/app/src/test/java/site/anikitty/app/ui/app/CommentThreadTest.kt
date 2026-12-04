// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Test
import site.anikitty.app.data.account.CommentDto

class CommentThreadTest {
    private fun c(id: Long, user: String, body: String, at: String) = CommentDto(
        id = id, userId = id, username = user, anilistId = 1, episode = 5, body = body,
        likes = 0, liked = false, spoiler = false, createdAt = at,
    )

    @Test
    fun mentionRepliesHangUnderTheMentionedComment() {
        val himmel = c(1, "Himmel", "Beautiful episode", "2026-12-01T10:00:00Z")
        val fern = c(2, "Fern", "@Himmel the palette is next level", "2026-12-01T11:00:00Z")
        val stark = c(3, "Stark", "Spoiler stuff", "2026-12-01T10:30:00Z")
        val threads = threadByMention(listOf(stark, himmel, fern))
        assertEquals(listOf(stark, himmel), threads.map { it.first })
        assertEquals(listOf(fern), threads[1].second)
    }

    @Test
    fun mentionWithoutEarlierCommentStaysTopLevel() {
        val a = c(1, "a1", "@nobody hi", "2026-12-01T10:00:00Z")
        val b = c(2, "b1", "@a1 later", "2026-12-01T09:00:00Z")
        val threads = threadByMention(listOf(a, b))
        assertEquals(2, threads.size)
    }
}
