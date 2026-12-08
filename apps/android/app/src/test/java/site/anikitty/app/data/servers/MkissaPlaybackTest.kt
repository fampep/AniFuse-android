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
            "bf361698a6d16452c45e4275a207fcf4cca67dd1b1b4ca397cdd5e5375ddf400",
            mask.joinToString("") { "%02x".format(it) },
        )
        // This token was accepted by the live bootstrap endpoint (HTTP 200).
        assertEquals(
            "f823b5b8dd263c3fa0a5b0cde60925668683f2917e656bea9640936be3bfc64d",
            MkissaCrypto.bootToken(epoch = 5, host = "mkissa.to", group = "mkissa"),
        )
        val aes = MkissaCrypto.aesKey("tCO14XTwhSwG93k8au4o0PSIKUCJNsDi71EcMRoce3w=")
        assertEquals(
            "0b15a379d221e17ec2a93b49c8e9d424382e549138820adb938c42626fc18f7c",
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
    fun epochCandidatesAskForTheCurrentBucketFirst() {
        val bucketStart = 5L * MkissaCrypto.EPOCH_MS
        val grace = MkissaCrypto.EPOCH_GRACE_MS
        // First day of a bucket: the current epoch opens, the one before is still valid.
        assertEquals(listOf(5L, 4L), MkissaCrypto.epochCandidates(bucketStart + 60_000L))
        assertEquals(listOf(5L, 4L), MkissaCrypto.epochCandidates(bucketStart + grace - 1))
        // Past the grace window the previous epoch is gone; stop asking for it.
        assertEquals(listOf(5L), MkissaCrypto.epochCandidates(bucketStart + grace + 1))
        assertEquals(listOf(5L), MkissaCrypto.epochCandidates(bucketStart + MkissaCrypto.EPOCH_MS - 1))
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
    fun anEpisodeTheCatalogDoesNotListIsAMiss() {
        val payload = """
            {"data":{"shows":{"edges":[
              {"_id":"season","aniListId":"195604","availableEpisodesDetail":{"sub":["1","2"],"dub":[]}}
            ]}}}
        """.trimIndent()
        // Listed: resolved from the catalog.
        assertEquals("2", mkissaPickShow(payload, 195604, 2, "sub")?.episodeString)
        // The row lists sub episodes and this one is not among them: no ask.
        assertNull(mkissaPickShow(payload, 195604, 9, "sub"))
        // An empty dub list is not a listing, so the fallback still applies.
        assertEquals("9", mkissaPickShow(payload, 195604, 9, "dub")?.episodeString)
    }

    @Test
    fun theSitesSoftRefusalsKeepTheSourceUsable() {
        // Measured on the live API: the episode field answers these two.
        assertEquals(
            MkissaServer.CAPTCHA,
            mkissaGate("""{"errors":[{"message":"NEED_CAPTCHA","path":["episode"]}],"data":{"episode":null}}"""),
        )
        assertEquals(
            MkissaServer.THROTTLED,
            mkissaGate("""{"errors":[{"message":"Too many requests, please try again in 5 seconds."}]}"""),
        )
        assertNull(mkissaGate("""{"data":{"episode":{"sourceUrls":[]}}}"""))
        assertNull(mkissaGate("not json"))
        // Neither message may read as a hard failure, or the source is sunk for
        // every later title. These are the words the app treats as hard.
        for (message in listOf(MkissaServer.CAPTCHA, MkissaServer.THROTTLED)) {
            val lower = message.lowercase()
            assertFalse(lower.contains("could not be reached"))
            assertFalse(lower.contains("blocked"))
            assertFalse(lower.contains("timeout"))
            assertFalse(lower.contains("challenge"))
            assertFalse(lower.contains("cloudflare"))
        }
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
