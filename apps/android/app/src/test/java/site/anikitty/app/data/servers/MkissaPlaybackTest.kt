// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MkissaPlaybackTest {
    @Test
    fun maskAndBootTokenMatchTheSiteBuild() {
        val mask = MkissaCrypto.maskKey()
        assertEquals(
            "b1c46bcba7cd746afe20ef61335e2656660daeeba269c1386eb5f40f4cb4ccc7",
            mask.joinToString("") { "%02x".format(it) },
        )
        assertEquals(
            "2e11bf7b1dde550ca353a5ac7949db2a2c66083585639c10201170e857b82ef2",
            MkissaCrypto.bootToken(epoch = 2967, host = "mkissa.to", group = "mkissa"),
        )
        val aes = MkissaCrypto.aesKey("lLyW/c50y4ilsVMvZK2R1Bx31EDqEgg9Mhb45hjSG8c=")
        assertEquals(
            "2578fd3669b9bfe25b91bc4e57f3b7827a7a7aab487bc9055ca30ce95466d700",
            aes.joinToString("") { "%02x".format(it) },
        )
    }

    @Test
    fun sealedQueryRoundTrips() {
        val key = MkissaCrypto.maskKey()
        val hash = MkissaCrypto.EPISODE_HASH
        val packed = MkissaCrypto.seal(key, hash, epoch = 2967, timestampMs = 1_794_753_000_000)
        val opened = MkissaCrypto.open(key, packed)
        assertEquals(
            MkissaCrypto.payload(hash, 2967, 1_794_753_000_000, MkissaCrypto.LANE, MkissaCrypto.BUILD_ID),
            opened,
        )
    }

    @Test
    fun epochCandidatesAskForTheCurrentWeekFirst() {
        val weekStart = 2967L * MkissaCrypto.EPOCH_MS
        val grace = MkissaCrypto.EPOCH_GRACE_MS
        // First day of a week: the current epoch opens, the one before is still valid.
        assertEquals(listOf(2967L, 2966L), MkissaCrypto.epochCandidates(weekStart + 60_000L))
        assertEquals(listOf(2967L, 2966L), MkissaCrypto.epochCandidates(weekStart + grace - 1))
        // Past the grace window the previous epoch is gone; stop asking for it.
        assertEquals(listOf(2967L), MkissaCrypto.epochCandidates(weekStart + grace + 1))
        assertEquals(listOf(2967L), MkissaCrypto.epochCandidates(weekStart + MkissaCrypto.EPOCH_MS - 1))
    }

    @Test
    fun searchKeepsTheShowThatListsTheEpisode() {
        val payload = """
            {"data":{"shows":{"edges":[
              {"_id":"movie","aniListId":"131680","availableEpisodesDetail":{"sub":["1"]}},
              {"_id":"season","aniListId":"195604","availableEpisodesDetail":{"sub":["2","1"],"dub":["1"]}},
              {"_id":"other","aniListId":"1","availableEpisodesDetail":{"sub":["1"]}}
            ]}}}
        """.trimIndent()
        val hit = mkissaPickShow(payload, anilistId = 195604, episode = 2, mode = "sub")
        assertEquals("season", hit?.id)
        assertEquals("2", hit?.episodeString)
        assertNull(mkissaPickShow(payload, anilistId = 999, episode = 1, mode = "sub"))
    }

    @Test
    fun searchFallsBackToTheShowNameWhenTheRowHasNoAniListId() {
        val payload = """
            {"data":{"shows":{"edges":[
              {"_id":"other","name":"Frieren Something Else","availableEpisodesDetail":{"sub":["2"]}},
              {"_id":"frieren","name":"Sousou no Frieren","englishName":"Frieren: Beyond Journey's End",
               "availableEpisodesDetail":{"sub":["1","2"]}}
            ]}}}
        """.trimIndent()
        val hit = mkissaPickShow(
            payload,
            anilistId = 0,
            episode = 2,
            mode = "sub",
            titleHint = "Frieren: Beyond Journey's End",
        )
        assertEquals("frieren", hit?.id)
        assertEquals("2", hit?.episodeString)
        // A name that matches no row is still a miss, not a guess.
        assertNull(mkissaPickShow(payload, anilistId = 0, episode = 2, mode = "sub", titleHint = "Bleach"))
    }

    @Test
    fun aReplyWithoutShowsAsksThePlainQuery() {
        assertTrue(mkissaShowsMissing("""{"errors":[{"message":"Cannot query field name"}]}"""))
        assertFalse(mkissaShowsMissing("""{"data":{"shows":{"edges":[]}}}"""))
    }

    @Test
    fun obfuscatedSourceUrlsDecode() {
        // `--` → key "s5feqxw21"; the hex is the XOR'd `/apivtwo/…clock` path.
        val mask = "s5feqxw21".fold(0) { acc, c -> acc xor c.code }
        val plain = "/apivtwo/abc/clock?id=1"
        val hex = plain.toByteArray(Charsets.UTF_8).joinToString("") { b -> "%02x".format(b.toInt() xor mask) }
        assertEquals(plain, MkissaCrypto.decodeSource("--$hex"))
        // Non-obfuscated URLs pass through untouched.
        assertEquals("/apivtwo/xyz/clock?id=2", MkissaCrypto.decodeSource("/apivtwo/xyz/clock?id=2"))
    }

    @Test
    fun clockPathBecomesTheJsonEndpoint() {
        assertEquals(
            "https://allanime.day/apivtwo/abc/clock.json?id=1",
            mkissaClockUrl("/apivtwo/abc/clock?id=1"),
        )
        assertEquals(
            "https://allanime.day/apivtwo/abc/clock.json?id=1",
            mkissaClockUrl("https://allanime.day/apivtwo/abc/clock.json?id=1"),
        )
        assertNotNull(mkissaClockPath("/apivtwo/abc/clock?id=1"))
        // A plain file is not a clock path.
        assertNull(mkissaClockPath("https://cdn.example/master.m3u8"))
    }

    @Test
    fun clockLinksKeepHlsAndSubtitles() {
        val body = """
            {"links":[
              {"link":"https://media/master.m3u8","hls":true,"resolutionStr":"1080p",
               "subtitles":[
                 {"lang":"ja-JP","src":"https://media/ja.vtt"},
                 {"lang":"en-US","src":"https://media/en.vtt","label":"English"}
               ]},
              {"link":"https://media/720.mp4","mp4":true,"resolutionStr":"720p"},
              {"link":"https://embed.example/player/1","hls":false,"mp4":false}
            ]}
        """.trimIndent()
        val sources = mkissaClockLinks(body, "sub", BuiltInSourceMeta.mkissa(1080, "sub"))
        assertEquals(2, sources.size)
        val master = sources.first()
        assertEquals("https://media/master.m3u8", master.url)
        assertEquals("1080p", master.quality)
        assertTrue(master.hls)
        // Plain HLS: the MegaPlay PNG unwrap must stay off.
        assertEquals(0, master.stripBytes)
        assertEquals("en", master.subtitles.first().language)
        assertEquals("English", master.subtitles.first().label)
        assertEquals("SUB", master.audio)
        assertEquals("ja", master.audioLanguage)
        val mp4 = sources[1]
        assertEquals("720p", mp4.quality)
        assertFalse(mp4.hls)
        assertEquals(0, mp4.stripBytes)
    }

    @Test
    fun clockLinksFallBackToTheEpisodeHeight() {
        val body = """{"links":[{"link":"https://media/master.m3u8","hls":true}]}"""
        val sources = mkissaClockLinks(body, "dub", BuiltInSourceMeta.mkissa(720, "dub"))
        assertEquals("720p", sources.single().quality)
        assertEquals("DUB", sources.single().audio)
        assertEquals("en", sources.single().audioLanguage)
    }

    @Test
    fun aPlayerRowWithAPlainMp4IsKept() {
        val row = JSONObject("""{"sourceUrl":"x","type":"player","fileExtenstion":"mp4"}""")
        val source = mkissaDirectSource(
            row,
            "https://cdn.example/file.mp4",
            "dub",
            BuiltInSourceMeta.mkissa(1080, "dub"),
        )
        assertNotNull(source)
        assertEquals("https://cdn.example/file.mp4", source!!.url)
        assertFalse(source.hls)
        assertEquals("1080p", source.quality)
        assertEquals("en", source.audioLanguage)
        assertEquals(0, source.stripBytes)

        val iframe = JSONObject("""{"type":"iframe","sourceUrl":"https://embed.example/e/1"}""")
        assertNull(mkissaDirectSource(iframe, "https://embed.example/e/1", "sub", SourceFields()))
    }

    @Test
    fun theSiteBuildIdComesFromItsVersionFile() {
        assertEquals("194", mkissaBuildId("""{"version":"194"}"""))
        assertEquals("2f9ac1", mkissaBuildId("""{"version":" 2f9ac1 "}"""))
        assertNull(mkissaBuildId("""{"version":""}"""))
        assertNull(mkissaBuildId("not json"))
    }

    @Test
    fun clockQualityIsNormalised() {
        assertEquals("1080p", qualityLabel("1080p"))
        assertEquals("1080p", qualityLabel("1080"))
        assertEquals("4K", qualityLabel("2160"))
        assertEquals("4K", qualityLabel("4K"))
        assertEquals("480p", qualityLabel("480p"))
        assertNull(qualityLabel("240"))
        assertNull(qualityLabel(""))
        // Rating order puts 4K above 1080p.
        assertTrue(resolutionValue("4K") > resolutionValue("1080p"))
    }

    @Test
    fun repeatedClockLinksCollapse() {
        val body = """
            {"links":[
              {"link":"https://cdn.example/a.mp4","mp4":true},
              {"link":"https://cdn.example/a.mp4","mp4":true}
            ]}
        """.trimIndent()
        assertEquals(1, mkissaClockLinks(body, "sub", SourceFields()).size)
    }

    @Test
    fun clockSubtitlesKeepEnglishFirst() {
        val rows = JSONArray(
            """[
                {"lang":"ja-JP","src":"https://media/sub/ja.vtt"},
                {"lang":"en-US","src":"https://media/sub/en.vtt","label":"English"}
            ]""",
        )
        val subs = mkissaSubtitles(rows)
        assertEquals("en", subs.first().language)
        assertEquals("English", subs.first().label)
        assertEquals("ja", subs[1].language)
    }

    @Test
    fun missingHeightStaysBlank() {
        val fields = BuiltInSourceMeta.mkissa(videoHeight = null, audioMode = "sub")
        assertNull(fields.quality)
        assertEquals("SUB", fields.audio)
        assertNull(BuiltInSourceMeta.mkissa(200, "raw").quality)
        assertEquals("RAW", BuiltInSourceMeta.mkissa(200, "raw").audio)
    }
}
