// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MeguanimePlaybackTest {
    @Test
    fun libraryUrlIsTheOnlyFile() {
        assertEquals("meguanime", MeguanimeServer.ID)
        assertEquals("https://meguanime.com", MeguanimeServer.SITE)
        assertEquals(
            "https://lib.meguanime.com/lib/19/sub/1/index.m3u8",
            meguanimePlaylistUrl(19, 1, dub = false),
        )
        assertEquals(
            "https://lib.meguanime.com/lib/19/dub/1/index.m3u8",
            meguanimePlaylistUrl(19, 1, dub = true),
        )
        assertEquals(
            "https://lib.meguanime.com/lib/19/sub/1/eng.vtt?v=3",
            meguanimeCaptionUrl(19, 1, dub = false),
        )
        assertFalse(meguanimePlaylistUrl(19, 1, false).contains("megaplay"))
        assertFalse(meguanimePlaylistUrl(19, 1, false).contains("ani.pm"))
        assertTrue(meguanimeLooksLikeHls("#EXTM3U\n#EXTINF:10,\ne1_0000.ts\n"))
        assertFalse(meguanimeLooksLikeHls("{\"error\":true}"))
        assertTrue(isHardProviderFailure(MeguanimeServer.BLOCKED))
        assertFalse(isHardProviderFailure(MeguanimeServer.MISSING))
        assertFalse(isHardProviderFailure(MeguanimeServer.DUB))
    }

    @Test
    fun masterPlaylistKeepsTheTallestVariant() {
        val playlist = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=1280x720
            low.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=4000000,RESOLUTION=1920x1080
            high.m3u8
        """.trimIndent()
        assertTrue(meguanimeBestVariant(playlist).contains("1920x1080"))
    }

    @Test
    fun aNinetySecondDubIsAStubAndTheProxyFileStaysOnMeguanime() {
        val stub = (1..15).joinToString("\n") { "#EXTINF:6.000,\ne3_$it.ts" }
        assertEquals(90.0, meguanimeDurationSeconds(stub), 0.1)
        assertTrue(meguanimeIsStub("#EXTM3U\n$stub\n#EXT-X-ENDLIST"))
        assertFalse(meguanimeIsStub("#EXTM3U\n#EXTINF:1435.0,\nfull.ts\n"))
        val payload = """
            {"source":"https://cdn.meguanime.com/p?u=https%3A%2F%2Fmegap.example%2Fmaster.m3u8","tracks":[
              {"file":"https://cdn.meguanime.com/p?u=ja.vtt","label":"Japanese","kind":"captions"},
              {"file":"https://cdn.meguanime.com/p?u=en.vtt","label":"English","kind":"captions","default":true},
              {"file":"https://megaplay.buzz/en.vtt","label":"English","kind":"captions"}
            ]}
        """.trimIndent()
        val opened = meguanimeStream(payload)
        assertEquals("https://cdn.meguanime.com/p?u=https%3A%2F%2Fmegap.example%2Fmaster.m3u8", opened?.url)
        assertEquals(listOf("en", "ja"), opened?.captions?.map { it.language })
        assertEquals(null, meguanimeStream("""{"source":"https://megaplay.buzz/master.m3u8"}"""))
    }
}
