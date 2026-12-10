// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.extensions.isRetiredExtension

class AniPmPlaybackTest {
    @Test
    fun onlyOneBundledAniPmCard() {
        assertEquals("anipm", AniPmServer.ID)
        assertEquals("AniPM", AniPmServer(cache = null).server.name)
        assertEquals(AniPmServer.SITE, AniPmServer(cache = null).server.siteUrl)
        assertEquals(
            listOf(
                "https://ani.nz",
                "https://ani.pm",
                "https://ani.vg",
                "https://anipm.pk",
            ),
            AniPmServer.BRAND_ORIGINS,
        )
        assertEquals("https://anipm.pk", AniPmServer.SITE)
        assertEquals(listOf(AniPmServer.PAPA), AniPmServer.FALLBACK_ORIGINS)
        assertEquals(
            AniPmServer.BRAND_ORIGINS + AniPmServer.FALLBACK_ORIGINS,
            AniPmServer.ORIGINS,
        )
        // Brand first — Papa is native HLS only (Partner surface has no session).
        assertFalse(AniPmServer.BRAND_ORIGINS.contains(AniPmServer.PAPA))
        assertEquals(AniPmServer.PAPA, AniPmServer.ORIGINS.last())
        assertEquals(AniPmServer.PAPA, HinataTvServer.PAPA)
        assertFalse(isRetiredExtension("anipm", "ani.pm", "https://ani.pm"))
        // The kept card is the anipm.pk one — id, name and site agree.
        assertFalse(isRetiredExtension("anipm", "AniPM", "https://anipm.pk"))
        // Second / community ani.pm packs + former ani.nz card are retired.
        assertTrue(isRetiredExtension("site.anikitty.anipm", "Ani.pm", "https://anipm.pk"))
        assertTrue(isRetiredExtension("anipm-mirror", "ani.pm", null))
        assertTrue(isRetiredExtension("community-pack", "Something", "https://anipm.pk/watch"))
        assertTrue(isRetiredExtension("aninz", "ani.nz", "https://ani.nz"))
        assertTrue(isRetiredExtension("mirror", "Something", "https://ani.nz/watch"))
        assertTrue(isRetiredExtension("pack", "ani.vg", "https://ani.vg"))
        assertFalse(AniPmServer.MISSING.contains("404"))
        assertFalse(AniPmServer.BLOCKED.contains("403"))
    }

    @Test
    fun orderedOriginsPreferWarmMirror() {
        assertEquals(
            listOf(
                "https://anipm.pk",
                "https://ani.nz",
                "https://ani.pm",
                "https://ani.vg",
            ),
            anipmOrderedOrigins(
                AniPmServer.BRAND_ORIGINS,
                "https://anipm.pk/embed/mal/13601",
            ),
        )
        assertEquals(
            AniPmServer.BRAND_ORIGINS,
            anipmOrderedOrigins(AniPmServer.BRAND_ORIGINS, null),
        )
        // Papa watch URLs must not pin a brand race — not in BRAND_ORIGINS.
        assertNull(
            anipmOriginFromWatchUrl(
                "${AniPmServer.PAPA}/embed/mal/21",
                AniPmServer.BRAND_ORIGINS,
            ),
        )
        assertEquals(
            AniPmServer.PAPA,
            anipmOriginFromWatchUrl(
                "${AniPmServer.PAPA}/embed/mal/21",
                AniPmServer.FALLBACK_ORIGINS,
            ),
        )
        assertEquals(
            "https://ani.nz",
            anipmOriginFromWatchUrl("https://ani.nz/embed/mal/21", AniPmServer.BRAND_ORIGINS),
        )
        assertNull(anipmOriginFromWatchUrl("https://other.example/x", AniPmServer.ORIGINS))
    }

    @Test
    fun originHealthSkipsChallengedBrandEdges() {
        AnipmOriginHealth.clear()
        AnipmOriginHealth.markChallenged("https://ani.pm", nowMs = 1_000L)
        assertFalse(AnipmOriginHealth.shouldTry("https://ani.pm", nowMs = 1_000L + 1L))
        // Still inside the hold window — brand race must skip ani.pm.
        assertEquals(
            listOf("https://ani.nz", "https://ani.vg", "https://anipm.pk"),
            anipmUsableOrigins(AniPmServer.BRAND_ORIGINS, nowMs = 1_500L),
        )
        assertTrue(
            AnipmOriginHealth.shouldTry(
                "https://ani.pm",
                nowMs = 1_000L + AnipmOriginHealth.HOLD_MS + 1L,
            ),
        )
        AnipmOriginHealth.markChallenged("https://ani.pm", nowMs = 2_000L)
        AnipmOriginHealth.markOk("https://ani.pm")
        assertTrue(AnipmOriginHealth.shouldTry("https://ani.pm", nowMs = 2_500L))
        AnipmOriginHealth.clear()
    }

    @Test
    fun memoryJarSeedsCfClearanceForBrandOrigin() {
        val jar = MemoryCookieJar()
        jar.seed(
            "https://anipm.pk",
            mapOf(
                "cf_clearance" to "cleared-token",
                "__cf_bm" to "bot-manage",
            ),
        )
        val url = "https://anipm.pk/api/v1/lookup?anilist=1".toHttpUrl()
        val names = jar.loadForRequest(url).map { it.name }.toSet()
        assertTrue(names.contains("cf_clearance"))
        assertTrue(names.contains("__cf_bm"))
        assertTrue(anipmCfCookiesUsable(mapOf("cf_clearance" to "x")))
        assertFalse(anipmCfCookiesUsable(mapOf("__cf_bm" to "only-bm")))
        assertFalse(anipmCfCookiesUsable(emptyMap()))
    }

    @Test
    fun challengedBrandWaveFallsStraightToPapa() {
        AnipmOriginHealth.clear()
        val now = 10_000L
        // Lookup-path demotion (same as resolveMal on CF) must empty the brand
        // wave so openBestOnOrigins is skipped and Papa opens immediately.
        for (origin in AniPmServer.BRAND_ORIGINS) {
            AnipmOriginHealth.markChallenged(origin, nowMs = now)
        }
        assertTrue(anipmUsableOrigins(AniPmServer.BRAND_ORIGINS, nowMs = now + 1L).isEmpty())
        assertEquals(
            listOf(AniPmServer.PAPA),
            anipmUsableOrigins(AniPmServer.FALLBACK_ORIGINS, nowMs = now + 1L),
        )
        assertTrue(anipmChallenged(403, "Just a moment…"))
        assertTrue(anipmChallenged(503, "<!DOCTYPE html>cf-browser-verification"))
        AnipmOriginHealth.clear()
    }

    @Test
    fun pickBestHitPrefersBrandQualityThenSpeed() {
        fun hit(
            origin: String,
            brand: Boolean,
            quality: String?,
            latencyMs: Long,
            subs: Int = 0,
        ): AnipmOriginHit {
            val tracks = List(subs) {
                SubtitleTrack(url = "https://x/$it.vtt", label = "en")
            }
            return AnipmOriginHit(
                origin = origin,
                source = PlayableSource(
                    url = "$origin/play.m3u8",
                    headers = emptyMap(),
                    label = quality ?: "SUB",
                    quality = quality,
                    subtitles = tracks,
                ),
                brand = brand,
                height = anipmSourceHeight(
                    PlayableSource(
                        url = "$origin/play.m3u8",
                        headers = emptyMap(),
                        quality = quality,
                    ),
                ),
                latencyMs = latencyMs,
            )
        }
        assertEquals(1080, anipmSourceHeight(PlayableSource(url = "u", headers = emptyMap(), quality = "1080p")))
        assertEquals(720, anipmSourceHeight(PlayableSource(url = "u", headers = emptyMap(), quality = "1280x720")))
        assertEquals(0, anipmSourceHeight(PlayableSource(url = "u", headers = emptyMap(), quality = null)))

        val papaFast = hit(AniPmServer.PAPA, brand = false, quality = "1080p", latencyMs = 80L)
        val brand720 = hit("https://anipm.pk", brand = true, quality = "720p", latencyMs = 200L)
        val brand1080Slow = hit("https://ani.nz", brand = true, quality = "1080p", latencyMs = 400L)
        val brand1080Fast = hit("https://ani.vg", brand = true, quality = "1080p", latencyMs = 120L, subs = 2)

        // Brand beats Papa even when Papa is faster / same height.
        assertEquals(brand720.origin, anipmPickBestHit(listOf(papaFast, brand720))?.origin)
        // Among brand: higher height wins.
        assertEquals(
            brand1080Slow.origin,
            anipmPickBestHit(listOf(brand720, brand1080Slow))?.origin,
        )
        // Same height: more subs, then lower RTT.
        assertEquals(
            brand1080Fast.origin,
            anipmPickBestHit(listOf(brand1080Slow, brand1080Fast, papaFast))?.origin,
        )
        assertNull(anipmPickBestHit(emptyList()))
    }

    @Test
    fun partnerCatalogueUrlsPreferBrandPartnerPath() {
        assertTrue(anipmIsBrandOrigin("https://ani.nz"))
        assertTrue(anipmIsBrandOrigin("https://ani.nz/"))
        assertTrue(anipmIsBrandOrigin("https://ani.pm"))
        assertFalse(anipmIsBrandOrigin(AniPmServer.PAPA))
        assertEquals(
            "https://ani.nz/api/partner/v1/lookup?anilist=21",
            anipmLookupUrl("https://ani.nz", 21),
        )
        assertEquals(
            "https://ani.nz/api/partner/v1/titles?q=One%20Piece&limit=10",
            anipmTitlesUrl("https://ani.nz", "One Piece"),
        )
        // Papa stays on legacy /api/v1 — no Partner surface.
        assertEquals(
            "${AniPmServer.PAPA}/api/v1/lookup?anilist=21",
            anipmLookupUrl(AniPmServer.PAPA, 21),
        )
        assertEquals(
            "${AniPmServer.PAPA}/api/v1/titles?q=Frieren&limit=10",
            anipmTitlesUrl(AniPmServer.PAPA, "Frieren"),
        )
    }

    @Test
    fun noNativeSessionIsSoftMissNotDemotion() {
        assertTrue(anipmNoNativeSession(405))
        assertTrue(anipmNoNativeSession(501))
        assertFalse(anipmNoNativeSession(403))
        assertFalse(anipmNoNativeSession(404))
        assertFalse(anipmNoNativeSession(200))
        assertFalse(AniPmServer.NO_NATIVE.contains("403"))
        assertFalse(isHardProviderFailure(AniPmServer.NO_NATIVE))
        assertTrue(isHardProviderFailure(AniPmServer.BLOCKED))

        AnipmOriginHealth.clear()
        val now = 20_000L
        // Soft 405 path never calls markChallenged — Partner catalogue stays tryable.
        AnipmOriginHealth.markOk("https://ani.nz")
        assertTrue(AnipmOriginHealth.shouldTry("https://ani.nz", nowMs = now + 1L))
        // CF challenge still demotes; soft miss must not share that path.
        AnipmOriginHealth.markChallenged("https://ani.pm", nowMs = now)
        assertFalse(AnipmOriginHealth.shouldTry("https://ani.pm", nowMs = now + 1L))
        assertTrue(AnipmOriginHealth.shouldTry("https://ani.nz", nowMs = now + 1L))
        AnipmOriginHealth.clear()
    }

    @Test
    fun softBrandOpenLeavesRaceBudgetForPapa() {
        // Soft probe must be far below Race resolve + full brand open so Papa
        // still runs after resolveMal + soft awaitAll.
        assertTrue(AniPmServer.BRAND_SOFT_OPEN_TIMEOUT_MS < AniPmServer.BRAND_OPEN_TIMEOUT_MS)
        assertTrue(AniPmServer.BRAND_SOFT_OPEN_TIMEOUT_MS <= 1_500L)
        assertTrue(
            AniPmServer.BRAND_SOFT_OPEN_TIMEOUT_MS + 2_000L < RESOLVE_TIMEOUT_MS,
        )
    }

    @Test
    fun papaStaysAheadOfBrandWhenBothReady() {
        fun hit(origin: String, brand: Boolean) = AnipmOriginHit(
            origin = origin,
            source = PlayableSource(url = "$origin/p.m3u8", headers = emptyMap()),
            brand = brand,
            height = 1080,
            latencyMs = 50L,
        )
        val brand = hit("https://ani.nz", brand = true)
        val papa = hit(AniPmServer.PAPA, brand = false)
        // Papa is the reliable native HLS lane; the brand only wins when Papa misses.
        assertEquals(papa.origin, anipmPreferBrandOverPapa(brand, papa)?.origin)
        assertEquals(papa.origin, anipmPreferBrandOverPapa(null, papa)?.origin)
        assertNull(anipmPreferBrandOverPapa(null, null))
        assertEquals(brand.origin, anipmPreferBrandOverPapa(brand, null)?.origin)
        // Brand early win must not cancel Papa — a Settlar frame can still miss.
        // Cancel bridges to OkHttp Call.cancel() via executeCancellable.
        assertFalse(anipmShouldCancelPapa(brand))
        assertFalse(anipmShouldCancelPapa(null))
    }

    @Test
    fun partnerEmbedPinsBrandAffinityWhenPapaWins() {
        val papa = AnipmOriginHit(
            origin = AniPmServer.PAPA,
            source = PlayableSource(url = "${AniPmServer.PAPA}/p.m3u8", headers = emptyMap()),
            brand = false,
            height = 1080,
            latencyMs = 40L,
        )
        val brand = AnipmOriginHit(
            origin = "https://ani.nz",
            source = PlayableSource(url = "https://ani.nz/p.m3u8", headers = emptyMap()),
            brand = true,
            height = 1080,
            latencyMs = 80L,
        )
        val partnerEmbed = "https://ani.nz/embed/ani/21/1/sub"
        // Papa HLS — still keep Partner brand embed for next-Play catalogue affinity.
        assertEquals(
            partnerEmbed,
            anipmResolveWatchUrl(papa, malId = 21, partnerEmbed = partnerEmbed),
        )
        // Brand winner keeps native mal embed path.
        assertEquals(
            "https://ani.nz/embed/mal/21",
            anipmResolveWatchUrl(brand, malId = 21, partnerEmbed = partnerEmbed),
        )
        // No Partner embed — fall back to winner origin.
        assertEquals(
            "${AniPmServer.PAPA}/embed/mal/21",
            anipmResolveWatchUrl(papa, malId = 21, partnerEmbed = null),
        )
        assertNull(anipmCatalogueEmbed(JSONObject("""{"malId":1}"""), null))
        assertEquals(
            partnerEmbed,
            anipmCatalogueEmbed(JSONObject("""{"embed":"$partnerEmbed"}"""), null),
        )
        // ResolveCache short-circuit only when watchUrl is already brand embed.
        assertTrue(anipmIsBrandEmbedUrl(partnerEmbed))
        assertTrue(anipmIsBrandEmbedUrl("https://ani.nz/embed/mal/21"))
        assertFalse(anipmIsBrandEmbedUrl("${AniPmServer.PAPA}/embed/mal/21"))
        assertFalse(anipmIsBrandEmbedUrl("${AniPmServer.PAPA}/p.m3u8"))
        assertFalse(anipmIsBrandEmbedUrl(null))
        assertFalse(anipmIsBrandEmbedUrl(""))
        // Known MAL (cache / mal: hint) must skip fuzzy /titles.
        assertFalse(anipmShouldFuzzyTitles(knownMal = 21))
        assertFalse(anipmShouldFuzzyTitles(knownMal = 52991))
        assertTrue(anipmShouldFuzzyTitles(knownMal = 0))
        assertTrue(anipmShouldFuzzyTitles(knownMal = -1))
        // Stale Papa pin must not masquerade as Partner embed for affinity.
        assertEquals(
            "${AniPmServer.PAPA}/embed/mal/21",
            anipmResolveWatchUrl(
                papa,
                malId = 21,
                partnerEmbed = "${AniPmServer.PAPA}/embed/mal/21",
            ),
        )
    }

    @Test
    fun playerApiLookupAndSessionBuildPlaylist() {
        // Legacy Papa nested title object.
        val lookup = """
            {"data":[{"found":true,"query":{"anilist":154587},
              "title":{"anilistId":154587,"malId":52991,"title":"Frieren: Beyond Journey's End"}}]}
        """.trimIndent()
        assertEquals(52991, anipmMalFromLookup(lookup, 154587))

        // Partner catalogue — flat malId + available flag (ani.nz/developers).
        val partner = """
            {"data":[{"query":{"anilist":"21"},"available":true,"anilistId":21,
              "malId":21,"title":"One Piece","embed":"https://ani.nz/embed/ani/21/1/sub"}]}
        """.trimIndent()
        assertEquals(21, anipmMalFromLookup(partner, 21))
        assertEquals(
            "https://ani.nz/embed/ani/21/1/sub",
            anipmCatalogueFromLookup(partner, 21)?.embedUrl,
        )
        assertNull(
            anipmMalFromLookup(
                """{"data":[{"available":false,"anilistId":21,"malId":21,"title":"One Piece"}]}""",
                21,
            ),
        )

        val titles = """
            {"data":[
              {"anilistId":21,"malId":21,"title":"One Piece"},
              {"anilistId":154587,"malId":52991,"title":"Frieren: Beyond Journey's End"}
            ],"total":2}
        """.trimIndent()
        assertEquals(52991, anipmPickTitle(titles, 154587, "Frieren"))

        val session = anipmParseSession(
            """{"expiresAt":1795830775,"token":"2.52991.1.tok"}""",
        )
        assertEquals("2.52991.1.tok", session?.token)
        // Wire expiry is Unix seconds — cache stores millis.
        assertEquals(1_795_830_775_000L, session?.expiresAt)
        assertEquals(1_795_830_775_000L, anipmExpiresAtMs(1_795_830_775L))
        assertEquals(1_795_830_775_000L, anipmExpiresAtMs(1_795_830_775_000L))
        assertEquals(0L, anipmExpiresAtMs(0L))
        assertEquals(
            "${AniPmServer.PAPA}/playlists/52991_ep1/master.direct.pls?lang=sub&t=2.52991.1.tok",
            anipmMediaPlaylistUrl(AniPmServer.PAPA, 52991, 1, "sub", "2.52991.1.tok"),
        )
        assertEquals(
            "${AniPmServer.PAPA}/playlists/52991_ep1/sub.direct.pls?t=2.52991.1.tok",
            anipmDirectMediaPlaylistUrl(AniPmServer.PAPA, 52991, 1, "sub", "2.52991.1.tok"),
        )
        assertEquals(
            "https://ani.nz/playlists/52991_ep1/master.direct.pls?lang=dub&t=2.52991.1.tok",
            anipmMediaPlaylistUrl("https://ani.nz", 52991, 1, "dub", "2.52991.1.tok"),
        )
        assertTrue(anipmIsHls("#EXTM3U\n#EXTINF:4.0,\nseg.ts"))
        assertFalse(anipmIsHls("player required"))
        assertNull(anipmParseSession("""{"error":{"code":"media-unavailable"}}"""))
    }

    @Test
    fun skipAndSubtitlesParse() {
        val skip = anipmSkip("""{"op":{"start":10.5,"end":90.0},"ed":{"start":1300.0,"end":1350.0}}""")
        assertEquals(10.5, skip.intro?.startSec ?: -1.0, 0.01)
        assertEquals(1350.0, skip.outro?.endSec ?: -1.0, 0.01)

        val tracks = anipmSubtitles(
            """{"tracks":[{"default":true,"label":"English","lang":"en","type":"vtt","url":"/subtitles/52991/1/sub/1.vtt"}]}""",
            origin = "https://anipm.pk",
            token = "tok",
        )
        assertEquals(1, tracks.size)
        assertEquals("English", tracks[0].label)
        assertTrue(tracks[0].url.startsWith("https://anipm.pk/subtitles/"))
        assertTrue(tracks[0].url.contains("t=tok"))
        assertEquals(listOf("Frieren"), anipmTitles("Frieren || mal:52991"))
    }

    @Test
    fun sessionCacheSkipsColdRoundTripUntilSkew() {
        AnipmSessionCache.clear()
        // Live wire seconds → millis via parse; cache keys compare wall-clock millis.
        val parsed = anipmParseSession("""{"expiresAt":1795830775,"token":"warm-tok"}""")!!
        AnipmSessionCache.put("https://anipm.pk", 52991, 1, "sub", parsed)
        assertEquals(
            "warm-tok",
            AnipmSessionCache.get(
                "https://anipm.pk/",
                52991,
                1,
                "SUB",
                nowMs = parsed.expiresAt - AnipmSessionCache.SKEW_MS - 1_000L,
            )?.token,
        )
        // Inside skew window → miss so Media3 never rides an expiring token.
        assertNull(
            AnipmSessionCache.get(
                "https://anipm.pk",
                52991,
                1,
                "sub",
                nowMs = parsed.expiresAt - AnipmSessionCache.SKEW_MS + 1L,
            ),
        )
        // Papa origin is a separate lane from ani.pm brand.
        assertNull(AnipmSessionCache.get(HinataTvServer.PAPA, 52991, 1, "sub", nowMs = 1_000L))
        AnipmSessionCache.put(HinataTvServer.PAPA, 61990, 1, "dub", AnipmSession("papa", 9_999_999L))
        assertEquals(
            "papa",
            AnipmSessionCache.get(HinataTvServer.PAPA, 61990, 1, "dub", nowMs = 1_000L)?.token,
        )
        AnipmSessionCache.clear()
    }

    @Test
    fun flixJarIsSharedAcrossProviders() {
        FlixCookieJar.jar.seed("https://flixcloud.cc", mapOf("session" to "shared"))
        val cookies = FlixCookieJar.jar.loadForRequest(
            "https://flixcloud.cc/e/example".toHttpUrl(),
        )
        assertTrue(cookies.any { it.name == "session" && it.value == "shared" })
    }

    @Test
    fun transientNetworkMissDoesNotPoisonOrigin() {
        assertFalse(isHardProviderFailure(AniPmServer.TRANSIENT))
        assertTrue(isHardProviderFailure(AniPmServer.BLOCKED))
        AnipmOriginHealth.clear()
        AnipmOriginHealth.markOk("https://ani.nz")
        assertTrue(AnipmOriginHealth.shouldTry("https://ani.nz"))
    }

    @Test
    fun hlsGateRejectsHtmlErrorPages() {
        assertTrue(anipmIsHls("#EXTM3U\n#EXT-X-VERSION:3"))
        assertTrue(anipmIsHls("#EXTINF:10,\nseg.ts"))
        assertFalse(anipmIsHls("<!DOCTYPE html><html><body>Just a moment</body></html>"))
        assertFalse(anipmIsHls("""{"error":"expired"}"""))
        assertFalse(anipmIsHls("Player required"))
    }

    @Test
    fun coreBootstrapReadsMalIdAndTrackCounts() {
        val info = anipmCoreInfoFromJson(
            """
            {"malId":49891,"episodeCount":12,"subCount":12,"dubCount":6,
             "hasDub":true,"status":"Finished"}
            """.trimIndent(),
        )
        assertTrue(info != null)
        val core = requireNotNull(info)
        assertEquals(49891, core.malId)
        assertEquals(12, core.episodeCount)
        assertTrue(core.hasTrack("sub", 12))
        assertTrue(core.hasTrack("dub", 6))
        assertFalse(core.hasTrack("dub", 7))
    }

    @Test
    fun coreBootstrapTreatsUnreleasedDubAsMissing() {
        val noDub = AnipmCoreInfo(
            malId = 1,
            episodeCount = 12,
            subCount = 12,
            dubCount = 0,
            hasDub = false,
            status = "Finished",
        )
        assertFalse(noDub.hasTrack("dub", 1))
        assertTrue(noDub.hasTrack("sub", 12))

        val unknown = AnipmCoreInfo(2, 0, -1, -1, hasDub = true, status = "")
        assertTrue(unknown.hasTrack("sub", 12))
        assertTrue(unknown.hasTrack("dub", 12))

        // hasDub without a count is unknown, not an empty dub lane.
        val dubCountMissing = AnipmCoreInfo(3, 12, 12, 0, hasDub = true, status = "")
        assertTrue(dubCountMissing.hasTrack("dub", 12))
    }

    @Test
    fun coreBootstrapRejectsPayloadWithoutMalId() {
        assertNull(anipmCoreInfoFromJson("""{"id":139587}"""))
        assertNull(anipmCoreInfoFromJson("not json"))
    }
}
