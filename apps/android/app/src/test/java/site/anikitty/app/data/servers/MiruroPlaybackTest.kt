// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MiruroPlaybackTest {
    @Test
    fun searchPageMatchesTheAnilistIdNotTheFirstCard() {
        val html = """
            data:{mode:"anime",items:[{id:"wHWR9m4VQ8GLW4GP9_ZTblQXn9f0phB8",external_ids:{mal:["52991"],anilist:["154587"]},title:{romaji:"Sousou no Frieren",english:"Frieren: Beyond Journey's End",native:"葬送のフリーレン"}},{id:"SK52mdO6qnw8XIYKrONsSFw_u7tCOy0a",external_ids:{anilist:["209939"]},title:{romaji:"Sousou no Frieren 3rd Season",english:null,native:"葬送のフリーレン 第3期"}}]}
            <a href="/info/wHWR9m4VQ8GLW4GP9_ZTblQXn9f0phB8/sousou-no-frieren"></a>
        """.trimIndent()
        val cards = miruroSearchCards(html)
        val hit = miruroPickCard(cards, 154587, "Frieren: Beyond Journey's End")
        assertEquals("wHWR9m4VQ8GLW4GP9_ZTblQXn9f0phB8", hit?.id)
        assertEquals("sousou-no-frieren", hit?.slug)
        assertEquals(154587, hit?.anilistId)
        assertEquals("SK52mdO6qnw8XIYKrONsSFw_u7tCOy0a", miruroPickCard(cards, 209939, "Frieren")?.id)
        assertEquals(listOf("Frieren"), miruroSearchQueries("Frieren || mal:52991"))
    }

    @Test
    fun infoCardCoverStillMatchesWhenTheItemsBlobIsMissing() {
        val html = """
            <a href="/info/wHWR9m4VQ8GLW4GP9_ZTblQXn9f0phB8/sousou-no-frieren">
              <img src="https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx154587-qQTzQnEJJ3oB.jpg">
            </a>
        """.trimIndent()
        val hit = miruroPickCard(miruroSearchCards(html), 154587, "Frieren")
        assertEquals("sousou-no-frieren", hit?.slug)
        assertEquals(154587, hit?.anilistId)
    }

    @Test
    fun playbackUsesTheMirrorRefererNotMiruro() {
        val page = """
            tracks:[{track:"ssub",providers:[{provider:"sun",servers:[
              {server:"icarus-3-1",headers:{Origin:"https://ultracloud.cc",Referer:"https://ultracloud.cc/"},embed:null,streams:[{url:"https://cove.reefwintercloud.top/a/master.m3u8?token=1",format:"hls"}]},
              {server:"HD-1",headers:{Referer:"https://megaplay.buzz/"},streams:[{url:"https://megap.shiora.top/a/master.m3u8?token=1",format:"hls"}]}
            ],subtitles:[{language:"en",label:"English",file:"https://subst.example/en.vtt",format:"vtt"}]}],
            {track:"dub",providers:[{servers:[
              {server:"Vid",headers:{Referer:"https://krussdomi.com/"},streams:[{url:"https://hls.krussdomi.com/manifest/x/master.m3u8"}]}
            ]}]}]
        """.trimIndent()
        val sub = miruroPlayableSources(page, "sub")
        assertEquals("https://cove.reefwintercloud.top/a/master.m3u8?token=1", sub.first().url)
        assertEquals("icarus-3-1", sub.first().serverName)
        assertEquals("HD-1", sub[1].serverName)
        assertEquals("https://ultracloud.cc/", sub.first().headers["Referer"])
        assertEquals("https://ultracloud.cc", sub.first().headers["Origin"])
        assertNull(sub[1].headers["Origin"])
        assertEquals("https://megaplay.buzz/", sub[1].headers["Referer"])
        assertEquals(0, sub.first().stripBytes)
        assertTrue(sub.first().hls)
        assertEquals("ja", sub.first().audioLanguage)
        assertEquals("https://subst.example/en.vtt", sub.first().subtitles.single().url)
        assertTrue(sub.none { it.headers["Referer"] == "https://miruro.cx/" })

        val dub = miruroPlayableSources(page, "dub")
        assertEquals("https://hls.krussdomi.com/manifest/x/master.m3u8", dub.single().url)
        assertEquals("Vid", dub.single().serverName)
        assertEquals("https://krussdomi.com/", dub.single().headers["Referer"])
        assertEquals("en", dub.single().audioLanguage)
        assertTrue(MiruroServer.MISSING.contains("Miruro"))
    }
}
