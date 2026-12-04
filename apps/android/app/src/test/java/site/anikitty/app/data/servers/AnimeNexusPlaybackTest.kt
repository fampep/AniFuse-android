// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimeNexusPlaybackTest {

    @Test
    fun identityAndHardFailures() {
        assertEquals("animenexus", AnimeNexusServer.ID)
        assertEquals("Anime Nexus", AnimeNexusServer(cache = null).server.name)
        assertEquals(AnimeNexusServer.SITE, AnimeNexusServer(cache = null).server.siteUrl)
        assertTrue(AnimeNexusServer.MISSING.contains("Anime Nexus"))
        assertTrue(AnimeNexusServer.DUB.contains("subbed"))
        assertTrue(isHardProviderFailure(AnimeNexusServer.BLOCKED))
        assertFalse(isHardProviderFailure(AnimeNexusServer.MISSING))
        assertFalse(isHardProviderFailure(AnimeNexusServer.DUB))
    }

    @Test
    fun showSearchDoesNotAskForIncludesThatTheEdgeBlocks() {
        val url = nexusShowsUrl("Frieren")
        assertTrue(url.startsWith("https://api.anime.nexus/api/anime/shows?search=Frieren"))
        assertTrue(url.contains("hasVideos=1"))
        assertFalse(url.contains("includes"))
        assertEquals("", nexusShowsUrl("  "))
    }

    @Test
    fun searchQueriesSplitTitleHint() {
        val queries = nexusSearchQueries("Frieren: Beyond Journey's End || mal:52991")
        assertEquals("Frieren: Beyond Journey's End", queries.first())
        assertTrue(nexusSearchQueries(null).isEmpty())
        assertTrue(nexusSearchQueries("  ").isEmpty())
    }

    @Test
    fun parseShowsDetailsEpisodesAndStream() {
        val shows = nexusParseShows(
            """
            {"data":[{"id":"show-1","slug":"frieren","name":"Frieren: Beyond Journey's End",
              "name_alt":"Sousou no Frieren","episode_count":28}]}
            """.trimIndent(),
        )
        assertEquals(1, shows.size)
        assertEquals("show-1", shows[0].id)

        val details = nexusParseDetails(
            """
            {"data":{"id":"show-1","slug":"frieren","name":"Frieren",
              "anilist_id":154587,"mal_id":52991,"episode_count":28}}
            """.trimIndent(),
        )!!
        assertEquals(154587, details.anilistId)
        assertEquals(52991, details.malId)

        val episodes = nexusParseEpisodes(
            """
            {"data":[
              {"id":"ep-1","slug":"episode-1","number":1,"title":"The Journey's End"},
              {"id":"ep-2","slug":"episode-2","number":2,"title":"It Didn't Have To Be You…"}
            ]}
            """.trimIndent(),
        )
        assertEquals(2, episodes.size)
        assertEquals("ep-1", episodes.first { it.number == 1 }.id)

        val meta = nexusParseStreamMeta(
            """
            {"data":{
              "hls":"https://api.anime.nexus/api/anime/video/01a22242-2929-7e93-8777-84e05d2471a5/stream/video.m3u8",
              "thumbnails":"https://api.anime.nexus/api/anime/video/01a22242-2929-7e93-8777-84e05d2471a5/stream/thumbnails.vtt",
              "subtitles":[
                {"id":"s1","src":"https://assets.anime.nexus/en.ass","label":"English","srcLang":"en"},
                {"id":"s2","src":"https://assets.anime.nexus/de.ass","label":"German","srcLang":"de"}
              ],
              "video_meta":{
                "audio_languages":["japanese"],
                "qualities":{"1920x1080":1,"1280x720":1,"848x480":1}
              }
            }}
            """.trimIndent(),
        )!!
        assertEquals(
            "https://api.anime.nexus/api/anime/video/01a22242-2929-7e93-8777-84e05d2471a5/stream/video.m3u8",
            meta.hls,
        )
        assertEquals("1080p", nexusBestQuality(meta.qualities))
        assertEquals("01a22242-2929-7e93-8777-84e05d2471a5", nexusVideoId(meta.hls))
        assertFalse(nexusHasDub(meta.audioLanguages))
        val caps = nexusPickSubtitles(meta.subtitles, preferEnglish = true)
        assertEquals("English", caps.first().label)
        assertEquals("text/x-ssa", caps.first().mimeType)
    }

    @Test
    fun signedQueryAndUrlBuilder() {
        val signed = nexusSignedUrl(
            baseUrl = "https://api.anime.nexus/api/anime/video/vid/stream/video.m3u8",
            token = "tok123",
            requestType = "master",
            sessionId = "sid456",
        )
        assertTrue(signed.contains("token=tok123"))
        assertTrue(signed.contains("requestType=master"))
        assertTrue(signed.contains("sessionId=sid456"))
        assertTrue(nexusIsSignedMasterUrl(signed))

        val parsed = nexusParseSignedQuery(signed)!!
        assertEquals("sid456", parsed.sessionId)
        assertEquals("tok123", parsed.masterToken)
        assertNull(nexusParseSignedQuery("https://api.anime.nexus/api/anime/video/vid/stream/video.m3u8"))
        // Manifest / thumbnail / segment tokens must never become masterToken.
        assertNull(
            nexusParseSignedQuery(
                "https://api.anime.nexus/api/anime/video/vid/stream/1080.m3u8" +
                    "?token=manifestTok&requestType=manifest&sessionId=sid456",
            ),
        )
        assertNull(
            nexusParseSignedQuery(
                "https://api.anime.nexus/api/anime/video/vid/stream/thumbnails.vtt" +
                    "?token=thumbTok&requestType=thumbnail&sessionId=sid456",
            ),
        )
        assertFalse(
            nexusIsSignedMasterUrl(
                "https://api.anime.nexus/api/anime/video/vid/stream/1080.m3u8" +
                    "?token=manifestTok&requestType=manifest&sessionId=sid456",
            ),
        )
    }

    @Test
    fun vaultInstallsOnlyFromAppliedSource() {
        NexusTokenVault.clear(NexusVaultLane.PHONE)
        NexusTokenVault.clear(NexusVaultLane.CAST)
        val videoId = "01a22242-2929-7e93-8777-84e05d2471a5"
        val bag = NexusPlayback(
            episodeId = "ep-1",
            videoId = videoId,
            fingerprint = "fp",
            sessionId = "sid",
            masterToken = "master",
            manifestToken = "manifest",
            accessToken = "access",
        )
        val source = PlayableSource(
            url = "https://api.anime.nexus/api/anime/video/$videoId/stream/video.m3u8" +
                "?token=master&requestType=master&sessionId=sid",
            headers = mapOf(
                "X-Client-Fingerprint" to "fp",
                "Authorization" to "Bearer access",
            ),
            hls = true,
            leadKey = "ep-1",
            nexus = bag,
        )
        // Resolve must not leave the vault live — applyFromSource is the gate.
        assertNull(NexusTokenVault.current(NexusVaultLane.PHONE))
        NexusTokenVault.applyFromSource(source, NexusVaultLane.PHONE)
        val live = NexusTokenVault.current(NexusVaultLane.PHONE)!!
        assertEquals("sid", live.sessionId)
        assertEquals("master", live.masterToken)
        assertEquals("manifest", live.manifestToken)
        assertEquals("fp", live.fingerprint)

        // Disk restore without bag still rebuilds from the signed master URL.
        NexusTokenVault.clear(NexusVaultLane.PHONE)
        val restored = source.copy(nexus = null)
        NexusTokenVault.applyFromSource(restored, NexusVaultLane.PHONE)
        val rebuilt = NexusTokenVault.current(NexusVaultLane.PHONE)!!
        assertEquals("sid", rebuilt.sessionId)
        assertEquals("master", rebuilt.masterToken)
        assertEquals(videoId, rebuilt.videoId)
        NexusTokenVault.clear(NexusVaultLane.PHONE)
    }

    @Test
    fun phoneVaultClearDoesNotStompCastLane() {
        NexusTokenVault.clear(NexusVaultLane.PHONE)
        NexusTokenVault.clear(NexusVaultLane.CAST)
        val castSource = PlayableSource(
            url = "https://api.anime.nexus/api/anime/video/" +
                "01a22242-2929-7e93-8777-84e05d2471a5/stream/video.m3u8" +
                "?token=castTok&requestType=master&sessionId=castSid",
            hls = true,
            nexus = NexusPlayback(
                episodeId = "ep-cast",
                videoId = "01a22242-2929-7e93-8777-84e05d2471a5",
                fingerprint = "cast-fp",
                sessionId = "castSid",
                masterToken = "castTok",
                manifestToken = "castTok",
            ),
        )
        NexusTokenVault.applyFromSource(castSource, NexusVaultLane.CAST)
        assertEquals("castSid", NexusTokenVault.current(NexusVaultLane.CAST)?.sessionId)

        // Phone leaves Cast and opens a non-Nexus title — must not clear CAST.
        NexusTokenVault.clear(NexusVaultLane.PHONE)
        assertEquals("castSid", NexusTokenVault.current(NexusVaultLane.CAST)?.sessionId)
        assertEquals("castTok", NexusTokenVault.current(NexusVaultLane.CAST)?.masterToken)

        // Phone opens a different Nexus episode — CAST lane stays intact.
        NexusTokenVault.applyFromSource(
            PlayableSource(
                url = "https://api.anime.nexus/api/anime/video/" +
                    "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee/stream/video.m3u8" +
                    "?token=phoneTok&requestType=master&sessionId=phoneSid",
                hls = true,
                nexus = NexusPlayback(
                    episodeId = "ep-phone",
                    videoId = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee",
                    fingerprint = "phone-fp",
                    sessionId = "phoneSid",
                    masterToken = "phoneTok",
                    manifestToken = "phoneTok",
                ),
            ),
            NexusVaultLane.PHONE,
        )
        assertEquals("phoneSid", NexusTokenVault.current(NexusVaultLane.PHONE)?.sessionId)
        assertEquals("castSid", NexusTokenVault.current(NexusVaultLane.CAST)?.sessionId)
        NexusTokenVault.clear(NexusVaultLane.PHONE)
        NexusTokenVault.clear(NexusVaultLane.CAST)
    }

    @Test
    fun liveEncodeKeepsNexusPlaybackBag() {
        val source = PlayableSource(
            url = "https://api.anime.nexus/api/anime/video/vid/stream/video.m3u8" +
                "?token=m&requestType=master&sessionId=s",
            hls = true,
            leadKey = "ep-9",
            nexus = NexusPlayback(
                episodeId = "ep-9",
                videoId = "vid",
                fingerprint = "fp9",
                sessionId = "s",
                masterToken = "m",
                manifestToken = "mf",
                challenge = "ch",
                encryptedSecret = "sec",
                accessToken = "at",
                watchUrl = "https://anime.nexus/watch/ep-9/slug",
                hlsUrl = "https://api.anime.nexus/api/anime/video/vid/stream/video.m3u8",
            ),
        )
        val round = LiveSourceStore.decode(LiveSourceStore.encode(listOf(source))).single()
        assertEquals("ep-9", round.nexus?.episodeId)
        assertEquals("vid", round.nexus?.videoId)
        assertEquals("fp9", round.nexus?.fingerprint)
        assertEquals("s", round.nexus?.sessionId)
        assertEquals("m", round.nexus?.masterToken)
        assertEquals("mf", round.nexus?.manifestToken)
        assertEquals("ch", round.nexus?.challenge)
        assertEquals("sec", round.nexus?.encryptedSecret)
        assertEquals("at", round.nexus?.accessToken)
        assertEquals("https://anime.nexus/watch/ep-9/slug", round.nexus?.watchUrl)
        assertEquals(
            "https://api.anime.nexus/api/anime/video/vid/stream/video.m3u8",
            round.nexus?.hlsUrl,
        )
    }

    @Test
    fun signingHosts() {
        assertTrue(
            nexusNeedsSign(
                "https://api.anime.nexus/api/anime/video/vid/stream/video.m3u8"
                    .toHttpUrl(),
            ),
        )
        assertTrue(nexusNeedsSign("https://us6.cdn.nexus/seg/0_1_v.m4s".toHttpUrl()))
        assertFalse(nexusNeedsSign("https://assets.anime.nexus/sub.ass".toHttpUrl()))
    }

    @Test
    fun titleMatchIsStrictEnough() {
        assertTrue(
            nexusTitleMatches(
                "Frieren: Beyond Journey's End",
                "Sousou no Frieren",
                "Frieren: Beyond Journey's End",
            ),
        )
        assertFalse(
            nexusTitleMatches(
                "Frieren: Beyond Journey's End Mini Anime",
                "",
                "Something Else Entirely",
            ),
        )
    }

    @Test
    fun midEpisodeRefreshSwapsTokensPerLane() = kotlinx.coroutines.runBlocking {
        NexusTokenVault.clear(NexusVaultLane.PHONE)
        NexusTokenVault.clear(NexusVaultLane.CAST)
        NexusTokenRefresh.clearBinding()

        val phoneBag = NexusPlayback(
            episodeId = "ep-phone",
            videoId = "vid-phone",
            fingerprint = "fp-phone",
            sessionId = "sid-old",
            masterToken = "master-old",
            manifestToken = "manifest-old",
            watchUrl = "https://anime.nexus/watch/ep-phone/slug",
            hlsUrl = "https://api.anime.nexus/api/anime/video/vid-phone/stream/video.m3u8",
        )
        val castBag = NexusPlayback(
            episodeId = "ep-cast",
            videoId = "vid-cast",
            fingerprint = "fp-cast",
            sessionId = "cast-old",
            masterToken = "cast-master-old",
            manifestToken = "cast-manifest-old",
            watchUrl = "https://anime.nexus/watch/ep-cast/slug",
            hlsUrl = "https://api.anime.nexus/api/anime/video/vid-cast/stream/video.m3u8",
        )
        NexusTokenVault.install(phoneBag, NexusVaultLane.PHONE)
        NexusTokenVault.install(castBag, NexusVaultLane.CAST)

        var phoneHarvests = 0
        NexusTokenRefresh.bind(
            NexusTokenHarvester { req ->
                phoneHarvests++
                assertEquals("ep-phone", req.episodeId)
                NexusHarvestedTokens(
                    sessionId = "sid-new",
                    masterToken = "master-new",
                    manifestToken = "manifest-new",
                    fingerprint = "fp-phone",
                )
            },
        )
        assertTrue(NexusTokenRefresh.refresh(NexusVaultLane.PHONE))
        assertEquals(1, phoneHarvests)
        assertEquals("sid-new", NexusTokenVault.current(NexusVaultLane.PHONE)?.sessionId)
        assertEquals("master-new", NexusTokenVault.current(NexusVaultLane.PHONE)?.masterToken)
        // CAST lane untouched by phone refresh.
        assertEquals("cast-old", NexusTokenVault.current(NexusVaultLane.CAST)?.sessionId)
        assertEquals("cast-master-old", NexusTokenVault.current(NexusVaultLane.CAST)?.masterToken)

        assertTrue(nexusAuthFailure(401))
        assertTrue(nexusAuthFailure(403))
        assertFalse(nexusAuthFailure(404))
        assertFalse(nexusAuthFailure(200))

        val fresh = NexusTokenState(
            episodeId = "e",
            videoId = "v",
            fingerprint = "f",
            sessionId = "s",
            masterToken = "m",
            manifestToken = "m",
            updatedAtMs = System.currentTimeMillis(),
        )
        assertFalse(fresh.isSoftExpired())
        assertTrue(fresh.copy(updatedAtMs = System.currentTimeMillis() - NexusTokenRefresh.SOFT_TTL_MS - 1).isSoftExpired())

        NexusTokenRefresh.clearBinding()
        NexusTokenVault.clear(NexusVaultLane.PHONE)
        NexusTokenVault.clear(NexusVaultLane.CAST)
    }
}
