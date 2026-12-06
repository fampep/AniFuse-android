// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LunarxPlaybackTest {
    private val episodes = """
        {"data":[
          {"number":1,
           "subProviders":[{"default":true,"id":"nero","tip":"Fastest"},{"default":false,"id":"yuki"},{"default":false,"id":"sora"}],
           "dubProviders":[{"default":true,"id":"yuki"}]},
          {"number":2,
           "subProviders":[{"id":"sora"}],
           "dubProviders":[]}
        ]}
    """.trimIndent()

    @Test
    fun providersComeFromTheServerListAndSkipTheParty() {
        assertEquals(listOf("nero", "yuki", "sora"), lunarPickProviders(episodes, 1, "sub"))
        assertEquals(listOf("yuki"), lunarPickProviders(episodes, 1, "dub"))
        assertEquals(listOf("sora"), lunarPickProviders(episodes, 2, "sub"))
        assertEquals(emptyList<String>(), lunarPickProviders(episodes, 2, "dub"))
        // No episode row means no server, not the party player.
        assertEquals(emptyList<String>(), lunarPickProviders(episodes, 9, "sub"))
    }

    @Test
    fun aPlainServerUrlIsPlayableWithItsOwnHeaders() {
        val payload = """
            {"success":true,"data":{
              "headers":{"Origin":"https://megaplay.buzz","Referer":"https://megaplay.buzz/"},
              "sources":[{"isM3U8":true,"quality":"1080p","type":"video/mpegurl","url":"https://hls.example/master.m3u8?t=1"}],
              "subtitles":[{"lang":"en","label":"English","url":"https://subs.example/en.vtt"}]
            }}
        """.trimIndent()
        val sources = lunarParseSources(payload, "yuki", "sub")
        assertEquals(1, sources.size)
        assertEquals("https://hls.example/master.m3u8?t=1", sources[0].url)
        assertEquals("Yuki", sources[0].serverName)
        assertEquals("1080p", sources[0].quality)
        assertEquals("https://megaplay.buzz/", sources[0].headers["Referer"])
        assertTrue(sources[0].hls)
        assertEquals("https://subs.example/en.vtt", sources[0].subtitles.single().url)
    }

    @Test
    fun anOpaqueTokenIsLeftForThePageToDecode() {
        val payload = """
            {"success":true,"data":{
              "headers":{"Referer":"https://animex.one/"},
              "sources":[{"quality":"auto","type":"application/vnd.apple.mpegurl","url":"TT3Whkz_kZDqUqWX"}]
            }}
        """.trimIndent()
        assertTrue(lunarParseSources(payload, "nero", "sub").isEmpty())
    }

    @Test
    fun theSnifferPrefersTheListedServerAndIgnoresNoise() {
        val urls = listOf(
            "https://cdn.example/poster.jpg",
            "https://other.example/master.m3u8",
            "https://hls.krussdomi.com/manifest/x/master.m3u8",
        )
        assertEquals(
            "https://hls.krussdomi.com/manifest/x/master.m3u8",
            webStreamPick(urls, listOf("krussdomi")),
        )
        assertEquals("https://other.example/master.m3u8", webStreamPick(urls, emptyList()))
        assertNull(webStreamPick(listOf("https://cdn.example/poster.jpg"), emptyList()))
    }

    @Test
    fun namesAndQualityStayReal() {
        assertEquals("Nero", lunarProviderName("nero"))
        assertEquals("SV-2", lunarProviderName("sv-2"))
        assertNull(lunarQuality("auto"))
        assertNull(lunarQuality(""))
        assertEquals("720p", lunarQuality("720p"))
        assertEquals(
            "https://lunarx.lol/anime/154587/1/3?audio=dub",
            lunarWatchUrl(154587, 3, "dub"),
        )
    }

    private val thirdParty = """
        {"anilist_id":21,"episode":1,"data":[
          {"access_id":"a1","server":"sv-2","audio":"dual","player_url":"https://flixcloud.cc/e/a1?v=2"},
          {"access_id":"a2","server":"sv-3","audio":"sub","player_url":"https://flixcloud.cc/e/a2?v=2"},
          {"access_id":"a3","server":"sv-4","audio":"dub","player_url":"https://flixcloud.cc/e/a3?v=2"}
        ]}
    """.trimIndent()

    @Test
    fun theThirdPartyMirrorIsListedForTheRequestedAudio() {
        assertEquals(
            listOf("https://flixcloud.cc/e/a1?v=2", "https://flixcloud.cc/e/a2?v=2"),
            lunarThirdPartyEmbeds(thirdParty, "sub").map { it.playerUrl },
        )
        assertEquals(
            listOf("https://flixcloud.cc/e/a1?v=2", "https://flixcloud.cc/e/a3?v=2"),
            lunarThirdPartyEmbeds(thirdParty, "dub").map { it.playerUrl },
        )
        assertEquals("sv-2", lunarThirdPartyEmbeds(thirdParty, "sub").first().server)
        assertTrue(lunarThirdPartyEmbeds("""{"data":[]}""", "sub").isEmpty())
        assertTrue(lunarThirdPartyEmbeds("not json", "sub").isEmpty())
    }

    @Test
    fun dualEmbedsPlayOnBothAudiosButOneLanguageDoesNot() {
        assertTrue(lunarAudioMatches("dual", dub = false))
        assertTrue(lunarAudioMatches("dual", dub = true))
        assertTrue(lunarAudioMatches("", dub = true))
        assertTrue(lunarAudioMatches("sub", dub = false))
        assertTrue(!lunarAudioMatches("sub", dub = true))
        assertTrue(lunarAudioMatches("dub", dub = true))
        assertTrue(!lunarAudioMatches("dub", dub = false))
    }
}
