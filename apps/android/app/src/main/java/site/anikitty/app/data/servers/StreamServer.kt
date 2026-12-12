// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import androidx.compose.runtime.Immutable
import site.anikitty.app.data.skip.SkipTimes

/**
 * A selectable stream source — bundled or a user-installed HTTP extension.
 *
 * Phone obtains a playable **request URL** (+ headers). HLS download /
 * bandwidth / playback stay on-device (Media3). The dedicated Go auth server
 * never carries stream bytes.
 */
data class StreamServer(
    val id: String,
    val name: String,
    val description: String,
    /** Site / brand icon (favicon or app icon URL). Required for store extensions. */
    val iconUrl: String? = null,
    /** Origin site the resolver scrapes / fronts (for attribution in the Store). */
    val siteUrl: String? = null,
)

data class SubtitleTrack(
    val url: String,
    val label: String,
    val language: String? = null,
    val mimeType: String? = null,
    /** Catalog source id from `/v1/subs` (e.g. `anikoto`). */
    val sourceId: String? = null,
    /** Human source label from `/v1/subs` (e.g. `Anikoto`). */
    val source: String? = null,
    /**
     * Server-stamped age chip (`live`, `2m ago`, …). The player may recompute
     * from [resolvedAtMs] so a warm disk reopen still feels current.
     */
    val ageLabel: String? = null,
    /** Epoch ms when the catalog sealed this row. Zero when unknown. */
    val resolvedAtMs: Long = 0L,
    /** Stable content hash from `/v1/subs` when present — prefer over URL for dedupe. */
    val contentHash: String? = null,
) {
    /** Absolute http, file, or content URI the player can open. Relative paths stay unset. */
    fun playableUri(): android.net.Uri? {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return null
        return when {
            trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("file:", ignoreCase = true) ||
                trimmed.startsWith("content:", ignoreCase = true) -> android.net.Uri.parse(trimmed)
            trimmed.startsWith("/") -> android.net.Uri.fromFile(java.io.File(trimmed))
            else -> null
        }
    }

    /** MIME for sidecar captions. Declared type wins, then the URL suffix. */
    fun resolvedMime(): String {
        mimeType?.takeIf { it.isNotBlank() }?.let { return it }
        val probe = url.lowercase()
        return when {
            ".srt" in probe -> "application/x-subrip"
            ".ass" in probe || ".ssa" in probe -> "text/x-ssa"
            else -> "text/vtt"
        }
    }
}

@Immutable
data class PlayableSource(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val label: String = "Stream",
    /** MegaPlay PNG-disguise unwrap size for HLS segments (0 = none). */
    val stripBytes: Int = SegmentStripDataSource.DEFAULT_STRIP_BYTES,
    /**
     * AnimePapa / ani.pm PNG HLS: segment bytes are XOR'd after the PNG
     * trailer. [AnipmXorDataSource] clears them to MPEG-TS when true.
     */
    val pngXor: Boolean = false,
    val subtitles: List<SubtitleTrack> = emptyList(),
    /** Gotaku playlist/segment unwrap; when set, [GotakuObfDataSource] handles CDN crypto. */
    val gotakuObf: GotakuObf? = null,
    /** Intro / credits from the anime site that supplied this source. Empty when unknown. */
    val skip: SkipTimes = SkipTimes(),
    /** Resolver-reported picture size, e.g. "1080p" or "4K". Null when unknown. */
    val quality: String? = null,
    /** Resolver-reported audio, e.g. "AAC 2.0 · SUB". Null when unknown. */
    val audio: String? = null,
    /** Resolver-reported grade, e.g. "HD". Null when the source did not give one. */
    val qualityRating: String? = null,
    /** FlixCloud playlist key and segment mask. Null for every other source. */
    val flix: FlixUnwrap? = null,
    /**
     * Anime Nexus CDN session tokens. Attached at resolve; [NexusTokenVault]
     * installs only when this source is applied for phone or Cast playback.
     */
    val nexus: NexusPlayback? = null,
    /** Sprite-sheet WebVTT for the seek preview. Null when the source has none. */
    val thumbnails: ThumbnailTrack? = null,
    /**
     * True when [url] is an HLS playlist whose path is not `.m3u8`.
     * AnimeX names the master `deeznuts.txt`.
     */
    val hls: Boolean = false,
    /**
     * ISO 639-1 audio to prefer when one playlist lists several renditions.
     * "ja" is the original track and "en" is the English dub. Null leaves the
     * playlist default alone.
     */
    val audioLanguage: String? = null,
    /**
     * True when [url] is one master with several named audio renditions.
     * Sub and Dub are track picks, not different files. Untagged single-track
     * files stay false so the player does not silence them by language.
     */
    val namedAudio: Boolean = false,
    /**
     * Epoch ms after which this URL must not be replayed from cache.
     * Zero means the resolver did not say, so the warm cache uses its own TTL.
     */
    val expiresAtMs: Long = 0,
    /** Provider that returned this file. Null until failover names it. */
    val serverName: String? = null,
    /** Optional lead key for a provider that remembers which mirror played. */
    val leadKey: String? = null,
)

/**
 * Language the Sub / Dub control asked for. Providers that already know a
 * more specific code keep it.
 */
internal fun requestedAudioLanguage(audio: String): String =
    if (audio.equals("dub", ignoreCase = true)) "en" else "ja"

/**
 * Label while the loaded playlist is still the other language.
 * Null once the source matches, or when it has not reported a language yet.
 */
internal fun audioSwitchLabel(requested: String, loadedLanguage: String?): String? {
    val loaded = loadedLanguage
        ?.trim()
        ?.lowercase()
        ?.substringBefore('-')
        ?.takeIf { it.length == 2 }
        ?: return null
    if (loaded == requestedAudioLanguage(requested)) return null
    return if (requested.equals("dub", ignoreCase = true)) "Switching to Dub" else "Switching to Sub"
}

/**
 * Language to save when a Sub/Dub resolve finishes.
 * Null when this attempt must not touch the saved choice: it was cancelled,
 * the player was dismissed, or a newer episode or language request replaced it.
 * A real failure of the attempt still in front restores [committed].
 */
internal fun audioToPersist(
    request: Int,
    latest: Int,
    cancelled: Boolean,
    failed: Boolean,
    requested: String,
    committed: String,
    dismissed: Boolean = false,
): String? {
    if (cancelled || dismissed || request != latest) return null
    return if (failed) committed else requested
}

/**
 * Playback captions come from the subtitle library. Provider sidecar lists
 * are dropped so the app does not play files it scraped itself.
 */
internal fun withLibrarySubtitles(
    sources: List<PlayableSource>,
    captions: List<SubtitleTrack>,
): List<PlayableSource> = sources.map { source -> source.copy(subtitles = captions) }

/** Keep a name a source already carries. Fill the rest from the provider that won. */
/**
 * Put lower rungs of the same file immediately after the one that failed.
 * A 1080 and its 720 share host and headers. A different provider stays behind them.
 */
internal fun ladderFailoverOrder(sources: List<PlayableSource>): List<PlayableSource> {
    if (sources.size < 2) return sources
    val used = BooleanArray(sources.size)
    val out = ArrayList<PlayableSource>(sources.size)
    for (i in sources.indices) {
        if (used[i]) continue
        val head = sources[i]
        used[i] = true
        out += head
        val siblings = sources.indices
            .filter { j -> !used[j] && samePlaybackLadder(head, sources[j]) }
            .sortedByDescending { qualityLabelHeight(sources[it].label) }
        for (j in siblings) {
            used[j] = true
            out += sources[j]
        }
    }
    return out
}

/** Same CDN file, different height. Referer and server name must agree when both sides have them. */
internal fun samePlaybackLadder(a: PlayableSource, b: PlayableSource): Boolean {
    if (a.url == b.url) return false
    val hostA = playbackHostOf(a.url)
    val hostB = playbackHostOf(b.url)
    if (hostA.isEmpty() || hostA != hostB) return false
    val refA = headerValue(a.headers, "Referer")
    val refB = headerValue(b.headers, "Referer")
    if (refA != null && refB != null && refA != refB) return false
    val nameA = a.serverName?.trim()?.takeIf { it.isNotEmpty() }
    val nameB = b.serverName?.trim()?.takeIf { it.isNotEmpty() }
    if (nameA != null && nameB != null && !nameA.equals(nameB, ignoreCase = true)) return false
    return true
}

/** Next file after [index]. A lower rung of the same stream wins over a different provider. */
internal fun nextLadderIndex(sources: List<PlayableSource>, index: Int): Int? {
    val failed = sources.getOrNull(index) ?: return (index + 1).takeIf { it in sources.indices }
    val failedHeight = qualityLabelHeight(failed.label)
    val sibling = sources.indices
        .filter { it != index && samePlaybackLadder(failed, sources[it]) }
        .filter { qualityLabelHeight(sources[it].label) < failedHeight }
        .maxByOrNull { qualityLabelHeight(sources[it].label) }
    return sibling ?: (index + 1).takeIf { it in sources.indices }
}

internal fun qualityLabelHeight(label: String): Int {
    Regex("""(\d{3,4})\s*p""", RegexOption.IGNORE_CASE).find(label)?.groupValues?.get(1)
        ?.toIntOrNull()?.let { return it }
    return when {
        label.contains("4k", true) || label.contains("2160", true) -> 2160
        label.contains("1440", true) -> 1440
        label.contains("1080", true) -> 1080
        label.contains("720", true) -> 720
        label.contains("480", true) -> 480
        else -> 0
    }
}

private fun playbackHostOf(url: String): String =
    url.substringAfter("://", url).substringBefore("/").substringBefore("?").substringBefore(":").lowercase()

private fun headerValue(headers: Map<String, String>, name: String): String? =
    headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.takeIf { it.isNotBlank() }

internal fun namedByServer(sources: List<PlayableSource>, serverName: String): List<PlayableSource> {
    val name = serverName.trim()
    if (name.isEmpty()) return sources
    return sources.map { source ->
        if (!source.serverName.isNullOrBlank()) source else source.copy(serverName = name)
    }
}

/**
 * Sources page line. The Anikoto slot is Aniyan now. Every other name is
 * the provider's own label, including ones added after the sentence was written.
 */
internal fun sourcesPageSubtitle(names: List<String>): String {
    val shown = names.map { name ->
        if (name.equals("Anikoto", ignoreCase = true) || name.equals("Aniyan", ignoreCase = true)) {
            "Aniyan"
        } else {
            name.trim()
        }
    }.filter { it.isNotEmpty() }
    val list = when (shown.size) {
        0 -> return "Installed sources appear here."
        1 -> shown.single()
        else -> shown.dropLast(1).joinToString(", ") + ", and " + shown.last()
    }
    return "$list race live on this phone."
}

internal fun playbackAudioLanguage(sources: List<PlayableSource>, audio: String): List<PlayableSource> {
    val language = requestedAudioLanguage(audio)
    return sources.map { source ->
        if (!source.audioLanguage.isNullOrBlank()) source
        else source.copy(audioLanguage = language)
    }
}

/** Languages on `#EXT-X-MEDIA:TYPE=AUDIO` lines. Empty when the file has one untagged track. */
internal fun hlsAudioLanguages(playlist: String): Set<String> {
    val out = LinkedHashSet<String>()
    for (line in playlist.lineSequence()) {
        val trimmed = line.trim()
        if (!trimmed.startsWith("#EXT-X-MEDIA", ignoreCase = true)) continue
        if (!trimmed.contains("TYPE=AUDIO", ignoreCase = true)) continue
        val raw = Regex("""LANGUAGE="([^"]+)"""", RegexOption.IGNORE_CASE)
            .find(trimmed)
            ?.groupValues
            ?.getOrNull(1)
            ?: continue
        val code = raw.trim().lowercase().substringBefore('-').takeIf { it.length == 2 } ?: continue
        out += code
    }
    return out
}

/**
 * Language to lock when Sub/Dub share one master. Null for a single-track file,
 * and null when the asked-for language is not in the playlist.
 */
internal fun namedAudioLanguage(playlist: String, audio: String): String? {
    val languages = hlsAudioLanguages(playlist)
    if (languages.size < 2) return null
    val want = requestedAudioLanguage(audio)
    return want.takeIf { it in languages }
}

/** Thumbnail VTT plus the headers its sprite sheets require. */
@Immutable
data class ThumbnailTrack(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
)

/** Keys Media3 needs to turn a FlixCloud response into a normal HLS stream. */
data class FlixUnwrap(
    val playlistKey: String,
    val segmentMask: String,
    val englishAudio: Boolean,
    /** FlixCloud master `?token=` — key.bin needs it to be served. */
    val token: String = "",
)

/** Anime Nexus CDN signing bag carried on the winning [PlayableSource]. */
data class NexusPlayback(
    val episodeId: String,
    val videoId: String,
    val fingerprint: String,
    val sessionId: String,
    val masterToken: String,
    val manifestToken: String,
    val challenge: String = "",
    val encryptedSecret: String = "",
    val accessToken: String = "",
    /** Watch page used to re-harvest tokens mid-episode (401/403). */
    val watchUrl: String = "",
    /** Unsigned HLS master URL paired with [watchUrl] for refresh. */
    val hlsUrl: String = "",
)

interface StreamResolver {
    val server: StreamServer

    /**
     * Resolve a direct playable URL on-device / via extension HTTP.
     * @param titleHint AniList / display title to help map the watch page.
     */
    suspend fun resolve(
        anilistId: Int,
        episode: Int,
        audio: String = "sub",
        titleHint: String? = null,
    ): List<PlayableSource>
}

/** Outcome of [ServerCatalog.resolveWithFailover] across installed providers. */
data class ResolveFailoverResult(
    val sources: List<PlayableSource>,
    val server: StreamServer,
    /** True when a provider other than the previously selected one won. */
    val usedFallback: Boolean,
    val attempted: List<String> = emptyList(),
)
