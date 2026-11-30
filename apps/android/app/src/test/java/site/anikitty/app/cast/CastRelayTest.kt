// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class CastRelayTest {
    @Test
    fun corsAllowsPrivateAndLocalNetwork() {
        val lines = castRelayCorsLines()
        assertTrue(lines.any { it == "Access-Control-Allow-Private-Network: true" })
        assertTrue(lines.any { it == "Access-Control-Allow-Local-Network: true" })
        assertTrue(lines.any { it.startsWith("Access-Control-Allow-Origin:") })
    }

    @Test
    fun animexTxtVariantsStayPlaylists() {
        val variant = "https://s-91.megavid.se/i/abc/s/1080p/nut-1.txt"
        val master = "https://s-91.megavid.se/i/abc/s/deeznuts.txt"
        val segment = "https://s-91.megavid.se/i/abc/s/c/frame.jpg"
        assertTrue(castRelayPlaylistUrl(master))
        assertTrue(castRelayPlaylistUrl(variant))
        assertTrue(castRelayLooksLikePlaylist(variant, emptyMap()))
        assertTrue(!castRelayPlaylistUrl(segment))
        assertTrue(
            castRelayLooksLikePlaylist(
                segment,
                mapOf("content-type" to listOf("application/vnd.apple.mpegurl")),
            ),
        )
    }

    @Test
    fun xanimeIcoVariantsStayPlaylists() {
        val variant = "https://xanivsrc10.org/media/s1v/085/92580/a-index-f1-v1-a1.ico?slug=1"
        val segmentJs = "https://xanivsrc10.org/media/s1v/085/92580/seg-1-f1-v1-a1.js"
        val segmentGif = "https://xanivsrc10.org/media/s1v/085/92580/seg-2-f1-v1-a1.gif"
        assertTrue(castRelayPlaylistUrl(variant))
        assertTrue(castRelayLooksLikePlaylist(variant, emptyMap()))
        assertTrue(!castRelayPlaylistUrl(segmentJs))
        assertTrue(!castRelayPlaylistUrl(segmentGif))
    }

    @Test
    fun castContentKeepsTheLanguageQuery() {
        val dub = castRelayContent("http://192.168.1.8:4321/index.m3u8?pack=ts&lang=en")
        assertEquals("http://192.168.1.8:4321/index.m3u8?lang=en", dub.url)
        assertEquals("ts", dub.pack)
        val sub = castRelayContent("http://192.168.1.8:4321/index.m3u8?lang=ja&pack=fmp4")
        assertEquals("http://192.168.1.8:4321/index.m3u8?lang=ja", sub.url)
        assertEquals("fmp4", sub.pack)
        val plain = castRelayContent("http://192.168.1.8:4321/index.m3u8")
        assertEquals("http://192.168.1.8:4321/index.m3u8", plain.url)
        assertEquals(null, plain.pack)
        val locked = castRelayContent("http://192.168.1.8:4321/index.m3u8?pack=ts&lang=en&h=720")
        assertEquals("http://192.168.1.8:4321/index.m3u8?lang=en&h=720", locked.url)
        assertEquals("ts", locked.pack)
    }

    @Test
    fun castUrlChangesWhenTheAudioLanguageChanges() {
        assertEquals("index.m3u8", castRelayPlaybackName(hls = true, segmentPack = null, audioLanguage = null))
        assertEquals("index.m3u8?pack=ts", castRelayPlaybackName(hls = true, segmentPack = "ts", audioLanguage = null))
        assertEquals(
            "index.m3u8?pack=ts&lang=en",
            castRelayPlaybackName(hls = true, segmentPack = "ts", audioLanguage = "en"),
        )
        assertEquals("index.m3u8?lang=ja", castRelayPlaybackName(hls = true, segmentPack = null, audioLanguage = "ja"))
        assertEquals(
            "index.m3u8?lang=ja&h=720",
            castRelayPlaybackName(hls = true, segmentPack = null, audioLanguage = "ja", maxHeight = 720),
        )
        assertEquals(
            "index.m3u8?pack=fmp4&h=1080",
            castRelayPlaybackName(hls = true, segmentPack = "fmp4", audioLanguage = null, maxHeight = 1080),
        )
        assertEquals("video.mp4", castRelayPlaybackName(hls = false, segmentPack = "ts", audioLanguage = "en"))
    }

    @Test
    fun masterDropsVariantsAboveTheQualityCeiling() {
        val master = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="a",NAME="Japanese",LANGUAGE="jpn",DEFAULT=YES
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=1280x720,AUDIO="a"
            720.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=2000000,RESOLUTION=1920x1080,AUDIO="a"
            1080.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=400000,RESOLUTION=640x360,AUDIO="a"
            360.m3u8
        """.trimIndent()
        val capped = castRelayCapHeight(master, 720)
        assertTrue(capped.contains("720.m3u8"))
        assertTrue(capped.contains("360.m3u8"))
        assertTrue(!capped.contains("1080.m3u8"))
        assertTrue(!capped.contains("1920x1080"))
        assertTrue(capped.contains("TYPE=AUDIO"))
        assertEquals(master, castRelayCapHeight(master, null))
        assertEquals(master, castRelayCapHeight(master, 0))
        assertEquals(master, castRelayCapHeight(master, 2160))
    }

    @Test
    fun ceilingAboveEveryRungKeepsTheLowest() {
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=2000000,RESOLUTION=1920x1080
            1080.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=5000000,RESOLUTION=2560x1440
            1440.m3u8
        """.trimIndent()
        val capped = castRelayCapHeight(master, 480)
        assertTrue(capped.contains("1080.m3u8"))
        assertTrue(!capped.contains("1440.m3u8"))
        assertTrue(capped.contains("1920x1080"))
    }

    @Test
    fun sharedMasterFollowsTheSelectedAudio() {
        val master = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID="subs",NAME="English",LANGUAGE="eng",DEFAULT=YES,URI="s.vtt"
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="stereo",NAME="Spanish",LANGUAGE="spa",DEFAULT=NO,AUTOSELECT=YES
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="stereo",NAME="English",LANGUAGE="eng",DEFAULT=NO,AUTOSELECT=YES
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="stereo",NAME="Japanese",LANGUAGE="jpn",DEFAULT=YES,AUTOSELECT=YES
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="commentary",NAME="Spanish",LANGUAGE="spa",DEFAULT=YES
            #EXT-X-STREAM-INF:BANDWIDTH=1,AUDIO="stereo"
            video.m3u8
        """.trimIndent()
        val dub = castRelayPreferAudio(master, "en")
        assertTrue(dub.contains("NAME=\"English\",LANGUAGE=\"eng\",DEFAULT=YES"))
        assertTrue(dub.contains("NAME=\"Japanese\",LANGUAGE=\"jpn\",DEFAULT=NO"))
        assertTrue(dub.contains("NAME=\"Spanish\",LANGUAGE=\"spa\",DEFAULT=NO,AUTOSELECT=YES"))
        assertTrue(dub.contains("GROUP-ID=\"commentary\",NAME=\"Spanish\",LANGUAGE=\"spa\",DEFAULT=YES"))
        assertTrue(dub.contains("TYPE=SUBTITLES,GROUP-ID=\"subs\",NAME=\"English\",LANGUAGE=\"eng\",DEFAULT=YES"))
        assertTrue(dub.endsWith("video.m3u8"))
        val sub = castRelayPreferAudio(master, "ja")
        assertTrue(sub.contains("LANGUAGE=\"jpn\",DEFAULT=YES"))
        assertTrue(sub.contains("LANGUAGE=\"eng\",DEFAULT=NO"))
        assertEquals(master, castRelayPreferAudio(master, "da"))
        assertEquals(master, castRelayPreferAudio(master, null))
    }

    @Test
    fun namedAudioRenditionIsEnoughWhenLanguageIsMissing() {
        val master = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,NAME="Japanese",DEFAULT=YES,URI="ja.m3u8"
            #EXT-X-MEDIA:TYPE=AUDIO,NAME="English",DEFAULT=NO,URI="en.m3u8"
        """.trimIndent()
        val dub = castRelayPreferAudio(master, "en")
        assertTrue(dub.contains("NAME=\"English\",DEFAULT=YES"))
        assertTrue(dub.contains("NAME=\"Japanese\",DEFAULT=NO"))
    }

    @Test
    fun unnamedSegmentsFollowTheBytesNotTheDisguise() {
        assertEquals("ts", castRelayPackFromBytes(byteArrayOf(0x47, 0x40, 0x00, 0x10)))
        assertEquals(
            "fmp4",
            castRelayPackFromBytes(
                byteArrayOf(0, 0, 0, 0x18, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte()),
            ),
        )
        assertNull(castRelayPackFromBytes("#EXTM3U\n".toByteArray()))
        val disguised = "https://cdn.example/hls/seg-1"
        assertEquals("video/mp4", castRelaySegmentType(disguised, "application/octet-stream", "fmp4"))
        assertEquals("video/mp4", castRelaySegmentType(disguised, "video/mp2t", "fmp4"))
        assertEquals("video/mp2t", castRelaySegmentType(disguised, "image/jpeg", "ts"))
        assertEquals("video/mp2t", castRelaySegmentType(disguised, "", null))
        assertEquals("video/mp2t", castRelaySegmentType("https://cdn.example/s/1/a", "", "fmp4"))
    }

    @Test
    fun scrapedPlaylistLinksStayInThePath() {
        val upstream = "https://cdn.example/hls/720/index.m3u8?token=a&exp=1"
        val payload = castRelayEncodeTarget(upstream)
        assertEquals(upstream, castRelayDecodeTarget(payload))
        assertEquals(upstream, castRelayTarget("/m/$payload/index.m3u8"))
        assertNull(castRelayTarget("/u"))
        assertNull(castRelayDecodeTarget("%%%%"))
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=1000
            720/index.m3u8?token=a&exp=1
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="a",NAME="Japanese",DEFAULT=YES,URI="audio.m3u8"
            #EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID="s",NAME="English",URI="sub.vtt"
            #EXTINF:4,
            seg-1.jpg
            #EXT-X-KEY:METHOD=AES-128,URI="enc.key"
            #EXT-X-MAP:URI=init.mp4
        """.trimIndent()
        val out = castRelayRewritePlaylist(master, "https://cdn.example/hls/master.m3u8") { absolute, kind ->
            "http://192.168.1.5:9/m/${castRelayEncodeTarget(absolute)}/${castRelayProxyFile(absolute, kind, null)}"
        }
        assertTrue(!out.contains("?u="))
        assertTrue(out.endsWith("\n"))
        val urls = Regex("""/m/([^/]+)/([^/\s"]+)""").findAll(out).map { match ->
            match.groupValues[2] to castRelayTarget("/m/${match.groupValues[1]}/file")
        }.toList()
        assertEquals("index.m3u8", urls[0].first)
        assertEquals(upstream, urls[0].second)
        assertEquals("index.m3u8", urls[1].first)
        assertEquals("https://cdn.example/hls/audio.m3u8", urls[1].second)
        assertEquals("subs.vtt", urls[2].first)
        assertEquals("https://cdn.example/hls/sub.vtt", urls[2].second)
        assertEquals("seg.ts", urls[3].first)
        assertEquals("https://cdn.example/hls/seg-1.jpg", urls[3].second)
        assertEquals("key.bin", urls[4].first)
        assertEquals("https://cdn.example/hls/enc.key", urls[4].second)
        assertEquals("seg.mp4", urls[5].first)
        assertEquals("https://cdn.example/hls/init.mp4", urls[5].second)
    }

    @Test
    fun aSingleMuxedVariantIsThePlaylistToCast() {
        val one = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=1
            media.m3u8
        """.trimIndent()
        assertEquals("media.m3u8", castRelaySoleVariant(one))
        val two = one + "\n#EXT-X-STREAM-INF:BANDWIDTH=2\nlow.m3u8\n"
        assertNull(castRelaySoleVariant(two))
        val split = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="a",NAME="Japanese",URI="a.m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=1,AUDIO="a"
            media.m3u8
        """.trimIndent()
        assertNull(castRelaySoleVariant(split))
    }

    @Test
    fun disguisedSegmentsPeelToARealContainer() {
        assertTrue(castRelayRealMediaSuffix("https://cdn.example/a.ts?x=1"))
        assertTrue(!castRelayRealMediaSuffix("https://cdn.example/seg-1.jpg"))
        assertTrue(!castRelayRealMediaSuffix("https://cdn.example/playlist.php?t=1"))
        val ts = ByteArray(188 * 4)
        for (index in ts.indices step 188) ts[index] = 0x47
        val wrappedTs = byteArrayOf(0xFF.toByte(), 0xD8.toByte()) + ts
        val media = castRelayUnwrapSegment(wrappedTs)
        assertEquals(0x47, media[0].toInt() and 0xFF)
        assertEquals("video/mp2t", castRelayUnwrappedType(media, "https://cdn.example/seg-1.jpg", null))
        assertTrue(castRelayUnwrapSegment(ts).contentEquals(ts))
        val junk = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val box = ByteArray(16)
        box[3] = 16
        box[4] = 'f'.code.toByte()
        box[5] = 't'.code.toByte()
        box[6] = 'y'.code.toByte()
        box[7] = 'p'.code.toByte()
        val fmp4 = castRelayUnwrapSegment(junk + box)
        assertEquals("fmp4", castRelayPackFromBytes(fmp4))
        assertEquals("video/mp4", castRelayUnwrappedType(fmp4, "https://cdn.example/seg-1.jpg", null))
    }

    @Test
    fun aniPmPngByterangeAfterUnwrapDoesNotReskipHeader() {
        val clear = ByteArray(188 * 20) { 0 }
        for (index in clear.indices step 188) clear[index] = 0x47
        // First packets carry PAT/PMT + AAC — mark them so a bad Range is obvious.
        clear[1] = 0x11
        clear[189] = 0x22
        val pngOffset = 2_963L
        // Identity unwrap keeps CDN Range (real .ts BYTERANGE).
        assertEquals(pngOffset, castRelayServePositionAfterUnwrap(clear, clear, pngOffset))
        // Peeled PNG/XOR buffer must serve clear[0], not clear[2963].
        val peeled = clear.copyOf()
        assertEquals(0L, castRelayServePositionAfterUnwrap(ByteArray(8), peeled, pngOffset))
        assertEquals(0x47, peeled[0].toInt() and 0xFF)
        assertEquals(0x11, peeled[1].toInt() and 0xFF)
        // Proxy playlist drops BYTERANGE on .png segments; keeps it on .ts.
        val media = """
            #EXTM3U
            #EXTINF:4,
            #EXT-X-BYTERANGE:94000@2963
            https://cdn.example/seg.png
            #EXTINF:4,
            #EXT-X-BYTERANGE:1000@0
            https://cdn.example/seg.ts
        """.trimIndent()
        val dropped = castRelayDropByterangeForWrappedSegments(media)
        assertTrue(!dropped.contains("2963"))
        assertTrue(dropped.contains("seg.png"))
        assertTrue(dropped.contains("#EXT-X-BYTERANGE:1000@0"))
        assertTrue(dropped.contains("seg.ts"))
    }

    @Test
    fun gzipPlaylistStillReadsAsHls() {
        val raw = "#EXTM3U\n#EXTINF:1,\nseg.ts\n".toByteArray()
        val gzip = ByteArrayOutputStream().use { out ->
            GZIPOutputStream(out).use { it.write(raw) }
            out.toByteArray()
        }
        val text = castRelayPlaylistText(gzip)
        assertTrue(text != null && text.startsWith("#EXTM3U"))
        assertNull(castRelayPlaylistText(byteArrayOf(0x47, 0x00)))
    }

    @Test
    fun segmentFormatIsOmittedUnlessThePlaylistProvesIt() {
        assertEquals("fmp4", certainHlsPack("#EXTM3U\n#EXT-X-MAP:URI=\"init.mp4\"\nseg.m4s\n"))
        assertEquals("ts", certainHlsPack("#EXTM3U\n#EXTINF:6,\nseg-1.ts\n"))
        assertNull(certainHlsPack("#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\nvideo.m3u8\n"))
    }

    @Test
    fun warmPackNeverInventedWithoutPlaylistProof() {
        assertEquals("ts", castRelayWarmPack("ts", "#EXTM3U\n#EXTINF:1,\nseg.png\n"))
        assertEquals("fmp4", castRelayWarmPack(null, "#EXTM3U\n#EXT-X-MAP:URI=\"init.mp4\"\nseg.m4s\n"))
        assertNull(castRelayWarmPack("nope", "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\nv.m3u8\n"))
        assertNull(castRelayWarmPack(null, "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\nv.m3u8\n"))
    }

    @Test
    fun leadSegmentUrlsPreferMapThenOpeningMedia() {
        val media = """
            #EXTM3U
            #EXT-X-MAP:URI="init.mp4"
            #EXTINF:4.0,
            seg-1.m4s
            #EXTINF:4.0,
            seg-2.m4s
            #EXTINF:4.0,
            seg-3.m4s
        """.trimIndent()
        assertEquals(
            listOf(
                "https://cdn.example/v/init.mp4",
                "https://cdn.example/v/seg-1.m4s",
                "https://cdn.example/v/seg-2.m4s",
            ),
            castRelayLeadSegmentUrls(media, "https://cdn.example/v/index.m3u8", limit = 3),
        )
        assertTrue(castRelayLeadSegmentUrls(media, "https://cdn.example/v/index.m3u8").size <= CAST_SEGMENT_WARM_CAP)
        // Masters must resolve a variant first — no invented segment URLs.
        assertTrue(
            castRelayLeadSegmentUrls(
                "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\n720.m3u8\n",
                "https://cdn.example/master.m3u8",
            ).isEmpty(),
        )
    }

    @Test
    fun playheadSegmentUrlsAlignToMediaSequenceWindow() {
        val media = """
            #EXTM3U
            #EXT-X-MEDIA-SEQUENCE:100
            #EXT-X-MAP:URI="init.mp4"
            #EXTINF:4.0,
            seg-100.m4s
            #EXTINF:4.0,
            seg-101.m4s
            #EXTINF:4.0,
            seg-102.m4s
            #EXTINF:4.0,
            seg-103.m4s
            #EXTINF:4.0,
            seg-104.m4s
            #EXTINF:4.0,
            seg-105.m4s
        """.trimIndent()
        val base = "https://cdn.example/v/index.m3u8"
        val parsed = castRelayParseMediaPlaylist(media, base)
        assertEquals(100L, parsed.mediaSequenceBase)
        assertEquals(100L, parsed.segments.first().mediaSequence)
        assertEquals(105L, parsed.segments.last().mediaSequence)
        // 18s playhead − 2.4s lead → ~15.6s → seg-103 (sequence 103).
        assertEquals(
            listOf(
                "https://cdn.example/v/init.mp4",
                "https://cdn.example/v/seg-103.m4s",
                "https://cdn.example/v/seg-104.m4s",
                "https://cdn.example/v/seg-105.m4s",
            ),
            castRelayPlayheadSegmentUrls(
                playlistText = media,
                baseUrl = base,
                playheadMs = 18_000L,
                limit = 4,
            ),
        )
        // Shadow span at playhead covers forward bytes by sequence.
        assertEquals(
            listOf(
                "https://cdn.example/v/init.mp4",
                "https://cdn.example/v/seg-102.m4s",
                "https://cdn.example/v/seg-103.m4s",
            ),
            castRelayPlayheadSegmentUrls(
                playlistText = media,
                baseUrl = base,
                playheadMs = 14_000L,
                limit = 3,
                spanMs = 4_000L,
            ),
        )
        assertEquals(
            0,
            castRelayPlayheadSegmentIndex(parsed.segments, playheadMs = 0L, leadMs = 0L),
        )
        assertEquals(
            3,
            castRelayPlayheadSegmentIndex(parsed.segments, playheadMs = 18_000L, leadMs = 2_400L),
        )
    }

    @Test
    fun preferredVariantPicksTallestUnderCeiling() {
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=1280x720
            720.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=2000000,RESOLUTION=1920x1080
            1080.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=400000,RESOLUTION=640x360
            360.m3u8
        """.trimIndent()
        assertEquals(
            "https://cdn.example/720.m3u8",
            castRelayPreferredVariantUri(master, "https://cdn.example/master.m3u8", maxHeight = 720),
        )
        assertEquals(
            "https://cdn.example/1080.m3u8",
            castRelayPreferredVariantUri(master, "https://cdn.example/master.m3u8", maxHeight = null),
        )
        assertNull(castRelayPreferredVariantUri("#EXTM3U\n#EXTINF:1,\nseg.ts\n", "https://cdn.example/a.m3u8", 720))
    }

    @Test
    fun segmentWarmMatchesHostAgnosticPaths() {
        assertTrue(
            castSegmentWarmMatches(
                "https://cdn-a.example/show/seg-1.ts?sig=1",
                "https://cdn-b.example/show/seg-1.ts?sig=9",
            ),
        )
        assertFalse(
            castSegmentWarmMatches(
                "https://cdn.example/show/seg-1.ts",
                "https://cdn.example/show/seg-2.ts",
            ),
        )
        assertFalse(castSegmentWarmMatches(null, "https://cdn.example/seg.ts"))
    }

    @Test
    fun segmentWarmRetargetsOnSoftReplacePathHeightDrop() {
        // SoftReplace 1080→480: taller-variant lead bodies must leave the span.
        assertTrue(castSegmentWarmShouldRetargetOnPathHeightDrop(1080, 480))
        assertTrue(castSegmentWarmShouldRetargetOnPathHeightDrop(0, 480))
        assertFalse(castSegmentWarmShouldRetargetOnPathHeightDrop(480, 1080))
        assertFalse(castSegmentWarmShouldRetargetOnPathHeightDrop(480, 480))
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=2000000,RESOLUTION=1920x1080
            1080.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=400000,RESOLUTION=640x480
            480.m3u8
        """.trimIndent()
        assertTrue(castSegmentWarmNeedsVariantRetarget(master))
        assertFalse(
            castSegmentWarmNeedsVariantRetarget(
                "#EXTM3U\n#EXTINF:4.0,\nseg-1.ts\n",
            ),
        )
        val slots = listOf(
            WarmSegmentBody("https://cdn.example/1080/init.mp4", byteArrayOf(1)),
            WarmSegmentBody("https://cdn.example/1080/seg-10.m4s", byteArrayOf(2)),
            WarmSegmentBody("https://cdn.example/480/init.mp4", byteArrayOf(3)),
            WarmSegmentBody("https://cdn.example/480/seg-10.m4s", byteArrayOf(4)),
        )
        val keep = listOf(
            "https://cdn.example/480/init.mp4",
            "https://cdn.example/480/seg-10.m4s",
            "https://cdn.example/480/seg-11.m4s",
        )
        val retargeted = castSegmentWarmSlotsRetarget(slots, keep)
        assertEquals(
            listOf(
                "https://cdn.example/480/init.mp4",
                "https://cdn.example/480/seg-10.m4s",
            ),
            retargeted.map { it.sourceUrl },
        )
        // Empty keep forces a full clear so SoftReplace cannot paint stale 1080.
        assertTrue(castSegmentWarmSlotsRetarget(slots, emptyList()).isEmpty())
        // Host-agnostic identity still matches across CDN peers under keep.
        assertEquals(
            listOf("https://cdn-a.example/480/seg-10.m4s"),
            castSegmentWarmSlotsRetarget(
                listOf(WarmSegmentBody("https://cdn-a.example/480/seg-10.m4s", byteArrayOf(9))),
                listOf("https://cdn-b.example/480/seg-10.m4s"),
            ).map { it.sourceUrl },
        )
        // Roll-forward: drop trailing obsolete MAP/TS behind the new playhead;
        // keep overlapping hot lead + init MAP.
        val rolled = listOf(
            WarmSegmentBody("https://cdn.example/v/init.mp4", byteArrayOf(1)),
            WarmSegmentBody("https://cdn.example/v/seg-10.m4s", byteArrayOf(2)),
            WarmSegmentBody("https://cdn.example/v/seg-11.m4s", byteArrayOf(3)),
            WarmSegmentBody("https://cdn.example/v/seg-12.m4s", byteArrayOf(4)),
        )
        val hotLead = listOf(
            "https://cdn.example/v/init.mp4",
            "https://cdn.example/v/seg-12.m4s",
            "https://cdn.example/v/seg-13.m4s",
            "https://cdn.example/v/seg-14.m4s",
        )
        assertEquals(
            listOf(
                "https://cdn.example/v/init.mp4",
                "https://cdn.example/v/seg-12.m4s",
            ),
            castSegmentWarmSlotsEvictTrailing(rolled, hotLead).map { it.sourceUrl },
        )
        // Dropped trailing URLs are the SoftReplace disk/allowlist fence targets.
        assertEquals(
            listOf(
                "https://cdn.example/v/seg-10.m4s",
                "https://cdn.example/v/seg-11.m4s",
            ),
            castSegmentWarmSlotsDroppedTrailing(rolled, hotLead).map { it.sourceUrl },
        )
        assertEquals(
            setOf(
                "https://cdn.example/v/init.mp4",
                "https://cdn.example/v/seg-12.m4s",
                "https://cdn.example/master.m3u8",
            ),
            castAllowlistDropTrailing(
                allowed = setOf(
                    "https://cdn.example/v/init.mp4",
                    "https://cdn.example/v/seg-10.m4s",
                    "https://cdn.example/v/seg-11.m4s",
                    "https://cdn.example/v/seg-12.m4s",
                    "https://cdn.example/master.m3u8",
                ),
                dropUrls = listOf(
                    "https://cdn.example/v/seg-10.m4s",
                    "https://cdn.example/v/seg-11.m4s",
                ),
            ),
        )
        // Host-agnostic: CDN-B peer of a dropped path leaves the allowlist too.
        assertEquals(
            setOf("https://cdn-a.example/v/seg-12.m4s"),
            castAllowlistDropTrailing(
                allowed = setOf(
                    "https://cdn-a.example/v/seg-10.m4s",
                    "https://cdn-a.example/v/seg-12.m4s",
                ),
                dropUrls = listOf("https://cdn-b.example/v/seg-10.m4s"),
            ),
        )
        // Armed keep fence blocks disk→RAM rehydrate of trailing sequences.
        assertTrue(
            castSegmentWarmMayRehydrateFromDisk(
                "https://cdn.example/v/seg-12.m4s",
                hotLead,
            ),
        )
        assertFalse(
            castSegmentWarmMayRehydrateFromDisk(
                "https://cdn.example/v/seg-10.m4s",
                hotLead,
            ),
        )
        // Empty fence (thin-lead / stopped) leaves ShadowStandby handoff open.
        assertTrue(
            castSegmentWarmMayRehydrateFromDisk(
                "https://cdn.example/v/seg-10.m4s",
                emptyList(),
            ),
        )
        // putSegmentWarm / serveBuffered absorb ride the same hot-lead fence.
        assertTrue(
            castSegmentWarmMayAbsorb(
                "https://cdn.example/v/seg-12.m4s",
                hotLead,
            ),
        )
        assertFalse(
            castSegmentWarmMayAbsorb(
                "https://cdn.example/v/seg-10.m4s",
                hotLead,
            ),
        )
        // Host-agnostic: CDN-B peer of a hot-lead path is still inside the fence.
        assertTrue(
            castSegmentWarmMayAbsorb(
                "https://cdn-b.example/v/seg-12.m4s",
                listOf("https://cdn-a.example/v/seg-12.m4s"),
            ),
        )
        assertTrue(
            castSegmentWarmMayAbsorb(
                "https://cdn.example/v/seg-10.m4s",
                emptyList(),
            ),
        )
        // Keep-fence clip: trailing URIs leave the Cast m3u8 body entirely —
        // TV never schedules them (MEDIA-SEQUENCE advances; ENDLIST/VOD stripped).
        val clipMedia = """
            #EXTM3U
            #EXT-X-VERSION:7
            #EXT-X-TARGETDURATION:4
            #EXT-X-MEDIA-SEQUENCE:100
            #EXT-X-PLAYLIST-TYPE:VOD
            #EXT-X-MAP:URI="init.mp4"
            #EXTINF:4.0,
            seg-10.m4s
            #EXTINF:4.0,
            seg-11.m4s
            #EXTINF:4.0,
            seg-12.m4s
            #EXTINF:4.0,
            seg-13.m4s
            #EXTINF:4.0,
            seg-14.m4s
            #EXT-X-ENDLIST
        """.trimIndent()
        val clipped = castRelayClipMediaPlaylistToKeepFence(
            playlistText = clipMedia,
            baseUrl = "https://cdn.example/v/index.m3u8",
            keepFence = hotLead,
        )
        assertTrue(clipped.contains("#EXT-X-MAP:URI=\"init.mp4\""))
        assertTrue(clipped.contains("seg-12.m4s"))
        assertTrue(clipped.contains("seg-13.m4s"))
        assertTrue(clipped.contains("seg-14.m4s"))
        assertFalse(clipped.contains("seg-10.m4s"))
        assertFalse(clipped.contains("seg-11.m4s"))
        assertTrue(clipped.contains("#EXT-X-MEDIA-SEQUENCE:102"))
        assertFalse(clipped.contains("#EXT-X-MEDIA-SEQUENCE:100"))
        assertFalse(clipped.contains("#EXT-X-ENDLIST"))
        assertFalse(clipped.contains("#EXT-X-PLAYLIST-TYPE"))
        // Empty fence / masters pass through unchanged.
        assertEquals(
            clipMedia,
            castRelayClipMediaPlaylistToKeepFence(
                playlistText = clipMedia,
                baseUrl = "https://cdn.example/v/index.m3u8",
                keepFence = emptyList(),
            ),
        )
        val masterPass = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\n720.m3u8\n"
        assertEquals(
            masterPass,
            castRelayClipMediaPlaylistToKeepFence(
                playlistText = masterPass,
                baseUrl = "https://cdn.example/master.m3u8",
                keepFence = hotLead,
            ),
        )
        // Host-agnostic: CDN-B keep fence still clips CDN-A trailing peers.
        val clippedPeer = castRelayClipMediaPlaylistToKeepFence(
            playlistText = clipMedia,
            baseUrl = "https://cdn.example/v/index.m3u8",
            keepFence = listOf(
                "https://cdn-b.example/v/init.mp4",
                "https://cdn-b.example/v/seg-12.m4s",
            ),
        )
        assertTrue(clippedPeer.contains("seg-12.m4s"))
        assertFalse(clippedPeer.contains("seg-10.m4s"))
        assertFalse(clippedPeer.contains("seg-14.m4s"))
        // Deny fence: presentPlaylist / allow() must not re-admit dropped trailing
        // URLs onto the TV/phone CDN path — even when rewrite still lists them.
        val denyTrailing = castAllowlistExtendDenyFence(
            denyFence = emptyList(),
            dropUrls = listOf(
                "https://cdn.example/v/seg-10.m4s",
                "https://cdn.example/v/seg-11.m4s",
            ),
            keepUrls = hotLead,
        )
        assertEquals(
            listOf(
                "https://cdn.example/v/seg-10.m4s",
                "https://cdn.example/v/seg-11.m4s",
            ),
            denyTrailing,
        )
        assertFalse(
            castAllowlistMayAdmit("https://cdn.example/v/seg-10.m4s", denyTrailing),
        )
        assertTrue(
            castAllowlistMayAdmit("https://cdn.example/v/seg-12.m4s", denyTrailing),
        )
        // Forward segments never dropped stay admitable under SoftReplace.
        assertTrue(
            castAllowlistMayAdmit("https://cdn.example/v/seg-20.m4s", denyTrailing),
        )
        // Empty deny fence leaves allow()/publish unrestricted.
        assertTrue(
            castAllowlistMayAdmit("https://cdn.example/v/seg-10.m4s", emptyList()),
        )
        // Roll-forward / seek: clearing deny for URLs back inside the hot lead.
        assertEquals(
            listOf("https://cdn.example/v/seg-10.m4s"),
            castAllowlistExtendDenyFence(
                denyFence = denyTrailing,
                dropUrls = emptyList(),
                keepUrls = listOf(
                    "https://cdn.example/v/init.mp4",
                    "https://cdn.example/v/seg-11.m4s",
                    "https://cdn.example/v/seg-12.m4s",
                ),
            ),
        )
        // Host-agnostic: CDN-B peer of a denied path stays refused.
        assertFalse(
            castAllowlistMayAdmit(
                "https://cdn-b.example/v/seg-10.m4s",
                listOf("https://cdn-a.example/v/seg-10.m4s"),
            ),
        )
        // Path-height retarget keep set is the same absorb fence as muted roll.
        val pathDropKeep = listOf(
            "https://cdn.example/480/init.mp4",
            "https://cdn.example/480/seg-10.m4s",
            "https://cdn.example/480/seg-11.m4s",
        )
        assertFalse(
            castSegmentWarmMayAbsorb(
                "https://cdn.example/1080/seg-10.m4s",
                pathDropKeep,
            ),
        )
        assertTrue(
            castSegmentWarmMayAbsorb(
                "https://cdn.example/480/seg-10.m4s",
                pathDropKeep,
            ),
        )
        // Path-height deny: taller leftovers cannot be re-allowed by rewrite.
        val pathDeny = castAllowlistExtendDenyFence(
            denyFence = emptyList(),
            dropUrls = listOf(
                "https://cdn.example/1080/init.mp4",
                "https://cdn.example/1080/seg-10.m4s",
            ),
            keepUrls = pathDropKeep,
        )
        assertFalse(
            castAllowlistMayAdmit("https://cdn.example/1080/seg-10.m4s", pathDeny),
        )
        assertTrue(
            castAllowlistMayAdmit("https://cdn.example/480/seg-10.m4s", pathDeny),
        )
        assertTrue(castSegmentWarmShouldEvictTrailingOnSpan(4_800L))
        assertFalse(castSegmentWarmShouldEvictTrailingOnSpan(0L))
        // Thin-lead fill must not clear a prior muted span via empty keep.
        assertEquals(
            rolled.map { it.sourceUrl },
            castSegmentWarmSlotsEvictTrailing(rolled, rolled.map { it.sourceUrl }).map { it.sourceUrl },
        )
        // Path-drop retarget prefers live ShadowStandby span over remembered.
        assertEquals(
            6_000L,
            castPathDropRetargetSpanMs(
                liveShadowBufferedMs = 6_000L,
                rememberedSpanMs = 2_400L,
            ),
        )
        // Cleared keeper falls back to the last span streamed into CastRelay.
        assertEquals(
            4_000L,
            castPathDropRetargetSpanMs(
                liveShadowBufferedMs = 0L,
                rememberedSpanMs = 4_000L,
            ),
        )
        assertEquals(
            0L,
            castPathDropRetargetSpanMs(
                liveShadowBufferedMs = 0L,
                rememberedSpanMs = 0L,
            ),
        )
        // Shadow playhead → remembered → receiver clock.
        assertEquals(
            18_000L,
            castPathDropRetargetPlayheadMs(
                liveShadowPositionMs = 18_000L,
                receiverPlayheadMs = 12_000L,
                rememberedPlayheadMs = 15_000L,
            ),
        )
        assertEquals(
            15_000L,
            castPathDropRetargetPlayheadMs(
                liveShadowPositionMs = 0L,
                receiverPlayheadMs = 12_000L,
                rememberedPlayheadMs = 15_000L,
            ),
        )
        assertEquals(
            12_000L,
            castPathDropRetargetPlayheadMs(
                liveShadowPositionMs = 0L,
                receiverPlayheadMs = 12_000L,
                rememberedPlayheadMs = 0L,
            ),
        )
        // Mid-show path-drop with shadow span covers forward media-sequence
        // under the tighter variant (not just the 2.4s playhead lead).
        val media480 = """
            #EXTM3U
            #EXT-X-MEDIA-SEQUENCE:100
            #EXT-X-MAP:URI="init.mp4"
            #EXTINF:4.0,
            seg-100.m4s
            #EXTINF:4.0,
            seg-101.m4s
            #EXTINF:4.0,
            seg-102.m4s
            #EXTINF:4.0,
            seg-103.m4s
            #EXTINF:4.0,
            seg-104.m4s
        """.trimIndent()
        assertEquals(
            listOf(
                "https://cdn.example/480/init.mp4",
                "https://cdn.example/480/seg-102.m4s",
                "https://cdn.example/480/seg-103.m4s",
                "https://cdn.example/480/seg-104.m4s",
            ),
            castRelayPlayheadSegmentUrls(
                playlistText = media480,
                baseUrl = "https://cdn.example/480/index.m3u8",
                playheadMs = 14_000L,
                limit = 4,
                spanMs = castPathDropRetargetSpanMs(
                    liveShadowBufferedMs = 8_000L,
                    rememberedSpanMs = 0L,
                ),
            ),
        )
    }
}
