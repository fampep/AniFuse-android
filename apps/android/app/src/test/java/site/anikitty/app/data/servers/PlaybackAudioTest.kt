// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackAudioTest {
    @Test
    fun theWinningProviderIsNamedAndTheSourcesPageListsEveryOne() {
        val source = PlayableSource(url = "https://cdn.example/a.m3u8", serverName = "kept")
        val named = namedByServer(
            listOf(source, PlayableSource(url = "https://cdn.example/b.m3u8")),
            " aniwaves ",
        )
        assertEquals("kept", named[0].serverName)
        assertEquals("aniwaves", named[1].serverName)
        assertEquals(
            "Aniyan, Gotaku, and aniwaves race live on this phone.",
            sourcesPageSubtitle(listOf("Aniyan", "Gotaku", "aniwaves")),
        )
        assertEquals("Installed sources appear here.", sourcesPageSubtitle(emptyList()))
    }

    @Test
    fun subAndDubStampALanguageWhenTheSourceDidNot() {
        val source = PlayableSource(url = "https://hls.example/master.m3u8", hls = true)
        assertEquals("en", playbackAudioLanguage(listOf(source), "dub").single().audioLanguage)
        assertEquals("ja", playbackAudioLanguage(listOf(source), "SUB").single().audioLanguage)
        assertEquals(source.url, playbackAudioLanguage(listOf(source), "dub").single().url)
    }

    @Test
    fun switchLabelShowsUntilTheLoadedLanguageMatches() {
        assertEquals("Switching to Dub", audioSwitchLabel("dub", "ja"))
        assertEquals("Switching to Sub", audioSwitchLabel("sub", "en"))
        assertEquals(null, audioSwitchLabel("dub", "en"))
        assertEquals(null, audioSwitchLabel("sub", null))
    }

    @Test
    fun aSupersededOrCancelledSwitchDoesNotSaveTheLanguageItLeft() {
        assertEquals(
            "dub",
            audioToPersist(
                request = 2,
                latest = 2,
                cancelled = false,
                failed = false,
                requested = "dub",
                committed = "sub",
            ),
        )
        assertEquals(
            "sub",
            audioToPersist(
                request = 2,
                latest = 2,
                cancelled = false,
                failed = true,
                requested = "dub",
                committed = "sub",
            ),
        )
        assertEquals(
            null,
            audioToPersist(
                request = 2,
                latest = 2,
                cancelled = true,
                failed = true,
                requested = "dub",
                committed = "sub",
            ),
        )
        assertEquals(
            null,
            audioToPersist(
                request = 1,
                latest = 2,
                cancelled = false,
                failed = true,
                requested = "sub",
                committed = "dub",
            ),
        )
        assertEquals(
            null,
            audioToPersist(
                request = 1,
                latest = 2,
                cancelled = true,
                failed = true,
                requested = "dub",
                committed = "sub",
            ),
        )
        assertEquals(
            null,
            audioToPersist(
                request = 2,
                latest = 2,
                cancelled = false,
                dismissed = true,
                failed = false,
                requested = "dub",
                committed = "sub",
            ),
        )
    }

    @Test
    fun aSharedMasterLocksEnglishForDubAndJapaneseForSub() {
        val master = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aac",NAME="Japanese",DEFAULT=YES,LANGUAGE="ja",URI="audio/ja/index.m3u8"
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aac",NAME="English",DEFAULT=NO,LANGUAGE="en",URI="audio/en/index.m3u8"
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aac",NAME="German",DEFAULT=NO,LANGUAGE="de",URI="audio/de/index.m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=5500000,AUDIO="aac"
            index-f1.m3u8
        """.trimIndent()
        assertEquals(setOf("ja", "en", "de"), hlsAudioLanguages(master))
        assertEquals("en", namedAudioLanguage(master, "dub"))
        assertEquals("ja", namedAudioLanguage(master, "sub"))
        assertEquals(null, namedAudioLanguage("#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\nindex.m3u8", "dub"))
        val kept = playbackAudioLanguage(
            listOf(PlayableSource(url = "https://cdn.example/master.m3u8", audioLanguage = "en", namedAudio = true)),
            "dub",
        ).single()
        assertEquals(true, kept.namedAudio)
        assertEquals("en", kept.audioLanguage)
    }

    @Test
    fun anExplicitLanguageStays() {
        val source = PlayableSource(
            url = "https://hls.example/master.m3u8",
            audioLanguage = "es",
        )
        assertEquals("es", playbackAudioLanguage(listOf(source), "dub").single().audioLanguage)
    }
}
