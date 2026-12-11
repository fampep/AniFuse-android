// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

/**
 * Optional stream facts a resolver actually observed.
 * Missing fields stay null so the UI draws no badge.
 */
data class SourceFields(
    val quality: String? = null,
    val audio: String? = null,
    val qualityRating: String? = null,
)

/**
 * Maps built-in resolver evidence into [SourceFields].
 * Does not invent a grade from height. Codec and channel layout are set only
 * when the playlist or provider label states them.
 */
object BuiltInSourceMeta {
    fun anikoto(providerLabel: String, audioMode: String): SourceFields {
        val quality = resolutionToken(providerLabel)
        val rating = gradeToken(providerLabel)
        return SourceFields(
            quality = quality,
            audio = modeWord(audioMode),
            qualityRating = rating,
        )
    }

    fun reanime(streamInf: String, audioMode: String, audioMedia: String? = null): SourceFields =
        fromHls(streamInf, audioMode, audioMedia)

    /** anirex.to FlixCloud masters state resolution the same way reanime does. */
    fun anirex(streamInf: String, audioMode: String, audioMedia: String? = null): SourceFields =
        fromHls(streamInf, audioMode, audioMedia)

    /** miruro.cx serves plain HLS; height comes from the variant label when present. */
    fun miruro(streamInf: String, audioMode: String, audioMedia: String? = null): SourceFields =
        fromHls(streamInf, audioMode, audioMedia)

    /** mkissa states a video height on the episode, not a grade word. */
    fun mkissa(videoHeight: Int?, audioMode: String): SourceFields = SourceFields(
        quality = videoHeight?.let { heightLabel(it) },
        audio = when {
            audioMode.equals("dub", true) -> "DUB"
            audioMode.equals("sub", true) -> "SUB"
            audioMode.equals("raw", true) -> "RAW"
            else -> null
        },
    )

    fun gotaku(streamInf: String, audioMode: String, audioMedia: String? = null): SourceFields =
        fromHls(streamInf, audioMode, audioMedia)

    /** kaa.lt states resolution on the vidstream master playlist. */
    fun kaa(streamInf: String, audioMode: String): SourceFields = fromHls(streamInf, audioMode, null)

    /** meguanime.com states resolution on its library master when it publishes one. */
    fun meguanime(streamInf: String, audioMode: String): SourceFields = fromHls(streamInf, audioMode, null)

    /** anv.to states resolution on the episode master playlist. */
    fun anv(streamInf: String, audioMode: String): SourceFields = fromHls(streamInf, audioMode, null)

    /** animex.one states resolution on the master playlist, including deeznuts.txt. */
    fun animex(streamInf: String, audioMode: String): SourceFields = fromHls(streamInf, audioMode, null)

    /** xanime.app states resolution on the master playlist. Variants are a-index-….ico. */
    fun xanime(streamInf: String, audioMode: String): SourceFields = fromHls(streamInf, audioMode, null)

    /** ani.nz states resolution on the settlar master playlist. */
    fun aninz(streamInf: String, audioMode: String): SourceFields = fromHls(streamInf, audioMode, null)

    /** anizone.to states resolution on the episode master playlist. */
    fun anizone(streamInf: String, audioMode: String): SourceFields = fromHls(streamInf, audioMode, null)

    /** voe.sx states resolution on the unpacked master playlist. */
    fun voe(streamInf: String, audioMode: String): SourceFields = fromHls(streamInf, audioMode, null)

    /** novuscloud.buzz (zanix R-Cloud) states resolution on the master playlist. */
    fun zanix(streamInf: String, audioMode: String): SourceFields = fromHls(streamInf, audioMode, null)

    /** animepahe states the picture size on the play page button, not on the playlist. */
    fun animepahe(resolution: Int, audioMode: String): SourceFields = SourceFields(
        quality = resolution.takeIf { it > 0 }?.let { heightLabel(it) },
        audio = modeWord(audioMode),
        qualityRating = null,
    )

    /** aniwaves.tv states resolution on the embed master playlist. */
    fun aniwaves(streamInf: String, audioMode: String): SourceFields = fromHls(streamInf, audioMode, null)

    /** 2dhive.com labels mirrors (BabaStream / Wavy / HiAnime); height comes from the label when present. */
    fun twodhive(streamInf: String, audioMode: String): SourceFields = fromHls(streamInf, audioMode, null)

    /**
     * animegg.org names each file on the embed, for example "1080p" or "HD".
     * The grade is kept only when that label states one.
     */
    fun animegg(fileLabel: String, audioMode: String): SourceFields {
        val listed = fromHls(fileLabel, audioMode, null)
        return listed.copy(qualityRating = gradeToken(fileLabel))
    }

    /** anigato.lol states resolution on the /api/stream master playlist. */
    fun anigato(streamInf: String, audioMode: String): SourceFields = fromHls(streamInf, audioMode, null)

    /**
     * gogoanime.by names the server button (HD, SD) and MegaVid masters also
     * state RESOLUTION and CODECS.
     */
    fun gogo(siteLabel: String, streamInf: String, audioMode: String): SourceFields {
        val fromPlaylist = fromHls(streamInf, audioMode, null)
        return fromPlaylist.copy(
            quality = fromPlaylist.quality ?: resolutionToken(siteLabel),
            qualityRating = gradeToken(siteLabel),
        )
    }

    /** HTTP extensions: copy the optional JSON fields and nothing else. */
    fun fromExtension(quality: String?, audio: String?, qualityRating: String?): SourceFields =
        SourceFields(
            quality = quality?.trim()?.ifBlank { null },
            audio = audio?.trim()?.ifBlank { null },
            qualityRating = qualityRating?.trim()?.ifBlank { null },
        )

    private fun fromHls(streamInf: String, audioMode: String, audioMedia: String?): SourceFields {
        val quality = resolutionToken(streamInf)
        val codecs = attr(streamInf, "CODECS").orEmpty()
        val codec = audioCodec(codecs)
        val channels = channelLayout(attr(streamInf, "CHANNELS") ?: attr(audioMedia.orEmpty(), "CHANNELS"))
        val mode = modeWord(audioMode)
        val audio = listOfNotNull(codec, channels, mode).joinToString(" · ").ifBlank { null }
        return SourceFields(quality = quality, audio = audio, qualityRating = null)
    }

    private fun resolutionToken(text: String): String? {
        Regex("""RESOLUTION=\d+x(\d+)""", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)
            ?.toIntOrNull()
            ?.let { return heightLabel(it) }
        Regex("""(\d{3,4})\s*p""", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)
            ?.toIntOrNull()
            ?.let { return heightLabel(it) }
        if (Regex("""\b4\s*k\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)) return "4K"
        return null
    }

    private fun heightLabel(height: Int): String? = when {
        height >= 2000 -> "4K"
        height >= 360 -> "${height}p"
        else -> null
    }

    private fun gradeToken(text: String): String? {
        val hit = Regex("""\b(UHD|FHD|HD|SD|HQ)\b""", RegexOption.IGNORE_CASE).find(text) ?: return null
        return hit.groupValues[1].uppercase()
    }

    private fun modeWord(audioMode: String): String? = when {
        audioMode.equals("dub", true) -> "DUB"
        audioMode.equals("sub", true) -> "SUB"
        else -> null
    }

    private fun attr(line: String, name: String): String? {
        if (line.isBlank()) return null
        val quoted = Regex("""$name="([^"]*)"""", RegexOption.IGNORE_CASE).find(line)
        if (quoted != null) return quoted.groupValues[1]
        return Regex("""$name=([^,\s]+)""", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1)
    }

    private fun audioCodec(codecs: String): String? {
        val parts = codecs.split(',').map { it.trim().lowercase() }
        return when {
            parts.any { it.startsWith("mp4a") || it.startsWith("aac") } -> "AAC"
            parts.any { it.startsWith("ac-3") || it == "ac3" } -> "AC3"
            parts.any { it.startsWith("ec-3") || it == "eac3" } -> "EAC3"
            parts.any { it.startsWith("opus") } -> "Opus"
            parts.any { it.startsWith("flac") } -> "FLAC"
            parts.any { it.startsWith("dts") } -> "DTS"
            else -> null
        }
    }

    private fun channelLayout(raw: String?): String? = when (raw?.trim()) {
        "1" -> "1.0"
        "2" -> "2.0"
        "6" -> "5.1"
        "8" -> "7.1"
        else -> null
    }
}
