// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.extensions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HttpExtensionProtocolTest {
    private fun resolver(): HttpExtensionResolver = HttpExtensionResolver(
        ExtensionManifest(
            apiVersion = 1,
            id = "example",
            name = "Example",
            version = "1.0.0",
            baseUrl = "https://example.test",
            iconUrl = "https://example.test/icon.png",
        ),
    )

    @Test
    fun realServerLanguageAndPriorityAreKept() {
        val body = """
            {"sources":[
              {"url":"https://cdn.example/low.m3u8","label":"720p","serverName":"Nero","audioLanguage":"ja"},
              {"url":"https://cdn.example/best.m3u8","label":"1080p","server":"Yuki","priority":10},
              {"url":"https://cdn.example/no-server.m3u8","label":"480p"}
            ]}
        """.trimIndent()
        val sources = resolver().parseSources(body)
        assertEquals("https://cdn.example/best.m3u8", sources.first().url)
        assertEquals("Yuki", sources.first().serverName)
        assertNull(sources.first().audioLanguage)
        assertEquals("Nero", sources[1].serverName)
        assertEquals("ja", sources[1].audioLanguage)
        assertNull(sources[2].serverName)
    }

    @Test
    fun drmAndNonHttpSourcesAreDropped() {
        val body = """
            {"sources":[
              {"url":"https://cdn.example/widevine.mpd","drm":true,"serverName":"Widevine"},
              {"url":"https://cdn.example/protected.mpd","protected":true},
              {"url":"ftp://cdn.example/old.m3u8"},
              {"url":"https://cdn.example/play.m3u8","label":"720p","hls":true}
            ]}
        """.trimIndent()
        val sources = resolver().parseSources(body)
        assertEquals(1, sources.size)
        assertEquals("https://cdn.example/play.m3u8", sources.single().url)
        assertTrue(sources.single().hls)
    }

    @Test
    fun malformedEntriesDoNotSinkTheGoodSources() {
        val body = """
            {"sources":[
              "https://cdn.example/bare-string.m3u8",
              {"url":"https://cdn.example/good.m3u8","label":"720p"},
              {"url":"https://cdn.example/drm.mpd","drm":true,"serverName":"Widevine"}
            ]}
        """.trimIndent()
        val sources = resolver().parseSources(body)
        assertEquals(1, sources.size)
        assertEquals("https://cdn.example/good.m3u8", sources.single().url)
    }
}
