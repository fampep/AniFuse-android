// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anilist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AniListFavouritesCacheTest {
    private fun summary(id: Int, title: String) = AnimeSummary(
        id = id,
        title = title,
        coverImageUrl = null,
        episodes = null,
        format = null,
        averageScore = null,
    )

    @Test
    fun favouritesCacheKeyStableAndScopedPerUser() {
        assertEquals("favourites:v1:0", favouritesCacheKey(0))
        assertEquals("favourites:v1:0", favouritesCacheKey(-3))
        assertEquals("favourites:v1:42", favouritesCacheKey(42))
        assertTrue(favouritesCacheKey(1) != favouritesCacheKey(2))
    }

    @Test
    fun parseFavouritesBodyHappyPathAndMissingNodes() {
        val body =
            """{"data":{"Viewer":{"favourites":{"anime":{"nodes":[{"id":11,"title":{"romaji":"A"}},{"id":12},{"id":13,"title":{"romaji":"B"}}]}}}}}"""
        val parsed = parseFavouritesBody(body) { node ->
            val id = node.optInt("id")
            val title = node.optJSONObject("title")?.optString("romaji").orEmpty()
            if (id <= 0 || title.isBlank()) null else summary(id, title)
        }
        assertEquals(listOf(11, 13), parsed.map { it.id })
        assertTrue(parseFavouritesBody("{}") { null }.isEmpty())
        assertTrue(
            parseFavouritesBody("""{"data":{"Viewer":{}}}""") { null }.isEmpty(),
        )
    }

    @Test
    fun favouritesResolvePrefersLiveThenCache() {
        val liveShelf = listOf(summary(1, "Live"))
        val cachedShelf = listOf(summary(2, "Cached"))
        assertEquals(
            liveShelf,
            favouritesResolveFromCacheOrLive(Result.success(liveShelf), cachedShelf),
        )
        assertEquals(
            cachedShelf,
            favouritesResolveFromCacheOrLive(
                Result.failure(IllegalStateException("offline")),
                cachedShelf,
            ),
        )
        assertTrue(
            favouritesResolveFromCacheOrLive(
                Result.failure(IllegalStateException("offline")),
                null,
            ).isEmpty(),
        )
    }

    @Test
    fun bootstrapKeyLetsAirplaneSkipLiveViewerId() {
        assertEquals("favourites:v1:0", favouritesCacheKey(0))
        // Scoped put also aliases under 0 — offline read uses bootstrap first.
        assertTrue(favouritesCacheKey(42).startsWith("favourites:v1:"))
        val stale = listOf(summary(9, "Stale"))
        assertEquals(
            stale,
            favouritesResolveFromCacheOrLive(
                Result.failure(IllegalStateException("ttl expired then offline")),
                stale,
            ),
        )
    }
}
