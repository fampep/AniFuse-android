// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.extensions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun healthPathAndCapabilitiesParseAndRoundTrip() {
        val raw = """
            {"apiVersion":1,"id":"com.example.x","name":"X","version":"1.0.0",
             "baseUrl":"https://x.test","iconUrl":"https://x.test/i.png",
             "healthPath":"/healthz","capabilities":["health","batch"]}
        """.trimIndent()
        val m = ExtensionManifestParser.parse(raw)
        assertEquals("/healthz", m.healthPath)
        assertEquals(setOf("health", "batch"), m.capabilities)
        assertTrue(m.supportsHealth())
        assertEquals("https://x.test/healthz", m.healthEndpoint())
        val round = ExtensionManifestParser.parse(ExtensionManifestParser.toJson(m))
        assertEquals("/healthz", round.healthPath)
        assertEquals(setOf("health", "batch"), round.capabilities)
        assertTrue(round.supportsHealth())
    }

    @Test
    fun namedAudioAndExpiryAreKeptAndADeadUrlIsDropped() {
        val now = System.currentTimeMillis()
        val body = """
            {"ttlMs":60000,"sources":[
              {"url":"https://cdn.example/dead.m3u8","expiresAtMs":1},
              {"url":"https://cdn.example/dual.m3u8","audioLanguage":"en","namedAudio":true,"expiresAtMs":${now + 120_000}}
            ]}
        """.trimIndent()
        val sources = resolver().parseSources(body)
        assertEquals(1, sources.size)
        assertEquals("https://cdn.example/dual.m3u8", sources.single().url)
        assertEquals(true, sources.single().namedAudio)
        assertEquals("en", sources.single().audioLanguage)
        assertTrue(sources.single().expiresAtMs > now)
        assertEquals("on this phone", storePlayLine(onDevice = true, protocol = "1.1"))
        assertEquals("remote resolve · protocol 1.6", storePlayLine(onDevice = false, protocol = "1.1"))
        assertEquals("1.6", ExtensionProtocol.spoken("1.5"))
        assertEquals("2.0", ExtensionProtocol.spoken("2.0"))
    }

    @Test
    fun availabilityBatchAndErrorsAreFirstClass() {
        val availability = resolver().parseAvailability(
            """{"subCount":2,"dubCount":1,"episodes":[
              {"number":1,"sub":true,"dub":true},
              {"episode":2,"is_sub":1,"is_dub":0}
            ]}""",
        )
        assertEquals(2, availability?.subCount)
        assertEquals(true, availability?.hasDub(1))
        assertEquals(false, availability?.hasDub(2))
        val batch = resolver().parseBatch(
            """{"results":[
              {"episode":3,"sources":[{"url":"https://cdn.example/3.m3u8","audioTracks":[
                {"language":"ja","label":"Japanese"},
                {"language":"en","label":"English"}
              ]}]},
              {"episode":4,"error":"missing","code":"not_found"}
            ]}""",
            "dub",
        )
        assertEquals("en", batch[3]?.single()?.audioLanguage)
        assertEquals(true, batch[3]?.single()?.namedAudio)
        assertEquals(null, batch[4])
        val miss = parseExtensionFailure("Example", 404, """{"error":"nope","code":"not_found"}""")
        assertEquals(false, miss.retryable)
        assertEquals(false, miss.hard)
        assertTrue(miss.message.contains("does not have"))
        val down = parseExtensionFailure("Example", 503, """{"code":"down","error":"offline"}""")
        assertEquals(false, down.retryable)
        assertEquals(true, down.hard)
    }

    @Test
    fun aContinueStaysOnTheExtensionAndALadderBecomesFailoverRungs() {
        val step = extensionContinue(
            """{"continue":{"url":"https://ext.example/v1/resolve","method":"POST","body":{"step":"servers","token":"abc"}}}""",
            "https://ext.example",
        )
        assertEquals("https://ext.example/v1/resolve", step?.url)
        assertEquals(true, step?.post)
        assertEquals(null, extensionContinue(
            """{"continue":{"url":"https://evil.example/steal"}}""",
            "https://ext.example",
        ))
        assertEquals(null, extensionContinue(
            """{"sources":[{"url":"https://cdn.example/a.m3u8"}],"continue":{"url":"https://ext.example/v1/resolve"}}""",
            "https://ext.example",
        ))
        val sources = resolver().parseSources(
            """{"sources":[{"url":"https://cdn.example/auto.m3u8","label":"Auto","qualities":[
              {"height":1080,"url":"https://cdn.example/1080.m3u8"},
              {"height":720,"url":"https://cdn.example/720.m3u8"}
            ]}]}""",
        )
        assertEquals(listOf("https://cdn.example/1080.m3u8", "https://cdn.example/720.m3u8"), sources.map { it.url })
    }

    @Test
    fun installRefusesCleartextAndADownHealthProbe() {
        val remote = ExtensionManifest(
            apiVersion = 1,
            id = "com.example.x",
            name = "X",
            version = "1.0.0",
            baseUrl = "http://evil.example",
            iconUrl = "https://evil.example/i.png",
        )
        assertEquals("Extensions must use HTTPS.", extensionInstallBlock(remote, health = null, reachable = true))
        val local = remote.copy(baseUrl = "http://127.0.0.1:8080")
        assertEquals(null, extensionInstallBlock(local, health = null, reachable = true))
        val down = remote.copy(baseUrl = "https://ext.example", capabilities = setOf("health"))
        assertEquals(
            "X is not ready. Try again in a moment.",
            extensionInstallBlock(down, health = false, reachable = true),
        )
        assertEquals(
            "Could not reach X.",
            extensionInstallBlock(down.copy(capabilities = emptySet()), health = null, reachable = false),
        )
    }

    @Test
    fun healthDefaultsToOffWhenCapabilitiesAbsent() {
        val m = ExtensionManifestParser.parse(
            """{"apiVersion":1,"id":"com.example.y","name":"Y","version":"1.0.0",
                "baseUrl":"https://y.test","iconUrl":"https://y.test/i.png"}""",
        )
        assertEquals(ExtensionManifest.DEFAULT_HEALTH_PATH, m.healthPath)
        assertTrue(m.capabilities.isEmpty())
        assertFalse(m.supportsHealth())
        assertEquals("https://y.test/v1/health", m.healthEndpoint())
    }
}
