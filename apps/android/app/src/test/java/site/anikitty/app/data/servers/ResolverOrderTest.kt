// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Test

class ResolverOrderTest {
    @Test
    fun rankPlayableByHostHealthPrefersHotCdnAndKeepsEqualScoreOrder() {
        val cold = PlayableSource(url = "https://cdn-cold.example/a.m3u8", label = "cold")
        val hot = PlayableSource(url = "https://cdn-hot.example/b.m3u8", label = "hot")
        val mid = PlayableSource(url = "https://cdn-mid.example/c.m3u8", label = "mid")
        val scores = mapOf(
            "cdn-cold.example" to 50,
            "cdn-hot.example" to 900,
            "cdn-mid.example" to 400,
        )
        val ranked = rankPlayableByHostHealth(listOf(cold, hot, mid)) { scores[it] ?: 0 }
        assertEquals(listOf("hot", "mid", "cold"), ranked.map { it.label })

        val tiedA = PlayableSource(url = "https://cdn-a.example/a.m3u8", label = "a")
        val tiedB = PlayableSource(url = "https://cdn-b.example/b.m3u8", label = "b")
        val stable = rankPlayableByHostHealth(listOf(tiedA, tiedB)) { 100 }
        assertEquals(listOf("a", "b"), stable.map { it.label })

        assertEquals(listOf(cold), rankPlayableByHostHealth(listOf(cold)))
        assertEquals(emptyList<PlayableSource>(), rankPlayableByHostHealth(emptyList()))
    }

    @Test
    fun preferHealthyHostsKeepsPreferredHead() {
        val preferred = "head"
        val ordered = listOf(preferred, "dead", "hot")
        val ranked = preferHealthyHosts(ordered) { id ->
            when (id) {
                "hot" -> 900
                "dead" -> -1_000
                else -> 0
            }
        }
        assertEquals(listOf("head", "hot", "dead"), ranked)
    }
}
