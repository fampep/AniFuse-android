// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import site.anikitty.app.data.servers.SubtitleTrack
import java.util.Locale

/** One caption track (in-file or sidecar) for the glass Subs row. */
internal data class TextOption(
    val id: String,
    val label: String,
    /** null = off/auto (no hard override) */
    val mediaGroup: TrackGroup? = null,
    val trackIndex: Int = 0,
)

/** One audio track inside the current file. */
internal data class AudioOption(
    val id: String,
    val label: String,
    val mediaGroup: TrackGroup? = null,
    val trackIndex: Int = 0,
    val selectedByPlayer: Boolean = false,
)

/** HLS / progressive video variants the user can lock (1080p, 720p, …). */
internal data class VideoOption(
    val id: String,
    val label: String,
    val height: Int = 0,
    val width: Int = 0,
    val mediaGroup: TrackGroup? = null,
    val trackIndex: Int = 0,
)

@OptIn(UnstableApi::class)
internal fun buildTextOptions(tracks: Tracks, external: List<SubtitleTrack>): List<TextOption> {
    val out = ArrayList<TextOption>()
    out += TextOption(id = "off", label = "Off")
    out += TextOption(id = "auto", label = "Auto")
    var externalIdx = 0
    val usedIds = HashSet<String>()
    tracks.groups.forEachIndexed { _, group ->
        if (group.type != C.TRACK_TYPE_TEXT) return@forEachIndexed
        for (ti in 0 until group.length) {
            if (!group.isTrackSupported(ti)) continue
            val format: Format = group.getTrackFormat(ti)
            val label = format.label
                ?: format.language?.uppercase(Locale.US)
                ?: external.getOrNull(externalIdx)?.label
                ?: "Track ${out.size - 1}"
            externalIdx++
            var id = stableTextId(format.language, label)
            if (!usedIds.add(id)) {
                id = "$id#$ti"
                usedIds += id
            }
            out += TextOption(
                id = id,
                label = label,
                mediaGroup = group.mediaTrackGroup,
                trackIndex = ti,
            )
        }
    }
    return out
}

/** Stable across quality switches (group indices are not). */
internal fun stableTextId(language: String?, label: String): String {
    val lang = language?.trim()?.lowercase(Locale.US).orEmpty()
    val normLabel = label.trim().lowercase(Locale.US)
    return when {
        lang.isNotBlank() && lang != "und" -> "lang:$lang|$normLabel"
        else -> "label:$normLabel"
    }
}

/** Off / Auto plus one row per sidecar, for the cast caption menu. */
internal fun sidecarTextOptions(external: List<SubtitleTrack>): List<TextOption> {
    if (external.isEmpty()) return emptyList()
    return listOf(
        TextOption(id = "off", label = "Off"),
        TextOption(id = "auto", label = "Auto"),
    ) + external.map { track ->
        TextOption(
            id = stableTextId(track.language, track.label),
            label = track.label.ifBlank { "Subtitles" },
        )
    }
}

/** Language code embedded in [stableTextId], or null for off/auto/label-only. */
internal fun languageFromTextOptionId(id: String?): String? {
    if (id.isNullOrBlank() || id == "off" || id == "auto") return null
    if (!id.startsWith("lang:")) return null
    val lang = id.removePrefix("lang:").substringBefore('|').trim().lowercase(Locale.US)
    return lang.takeIf { it.isNotBlank() && it != "und" }
}

/**
 * Rematch locked captions after a source swap — lang:/label: sticky like audio.
 * Exact id → same lang prefix → label → Auto (never invent a wrong language).
 */
internal fun rematchTextId(previous: String, options: List<TextOption>): String {
    if (previous == "off" || previous == "auto") return previous
    if (options.any { it.id == previous }) return previous
    val lang = previous.removePrefix("lang:").substringBefore("|").takeIf {
        previous.startsWith("lang:")
    }
    if (!lang.isNullOrBlank()) {
        options.firstOrNull { it.id.startsWith("lang:$lang") }?.id?.let { return it }
    }
    val labelKey = when {
        previous.startsWith("label:") -> previous.removePrefix("label:")
        previous.startsWith("lang:") -> previous.substringAfter("|", "")
        else -> previous
    }
    if (labelKey.isNotBlank()) {
        options.firstOrNull {
            it.id == "label:$labelKey" || it.label.equals(labelKey, ignoreCase = true)
        }?.id?.let { return it }
    }
    return "auto"
}

/**
 * Keep prior caption language rows across a transient Off·Auto-only tracks
 * pulse after setMediaItem / prepare. Fresh language rows always win.
 */
internal fun stickyTextLadder(
    fresh: List<TextOption>,
    previous: List<TextOption>,
): List<TextOption> {
    val freshHasLang = fresh.any { it.id != "off" && it.id != "auto" }
    if (freshHasLang) return fresh
    val prevHasLang = previous.any { it.id != "off" && it.id != "auto" }
    return if (prevHasLang) previous else fresh
}

/** Theater Quality chips when CastPlayer reports no ladder. */
internal fun castTheaterVideoOptions(): List<VideoOption> = listOf(
    VideoOption(id = "auto", label = "Auto (best available)"),
    VideoOption(id = "1080p", label = "1080p · Full HD", height = 1080, width = 1920),
    VideoOption(id = "720p", label = "720p · HD", height = 720, width = 1280),
    VideoOption(id = "480p", label = "480p", height = 480, width = 854),
)

@OptIn(UnstableApi::class)
internal fun buildVideoOptions(tracks: Tracks): List<VideoOption> {
    data class Cand(val height: Int, val width: Int, val group: TrackGroup, val index: Int, val bitrate: Int)
    val cands = ArrayList<Cand>()
    for (i in 0 until tracks.groups.size) {
        val group = tracks.groups[i]
        if (group.type != C.TRACK_TYPE_VIDEO) continue
        val media = group.mediaTrackGroup
        for (t in 0 until group.length) {
            if (!group.isTrackSupported(t)) continue
            val format = group.getTrackFormat(t)
            val height = format.height
            if (height <= 0) continue
            cands += Cand(
                height = height,
                width = format.width.coerceAtLeast(0),
                group = media,
                index = t,
                bitrate = format.bitrate,
            )
        }
    }
    if (cands.isEmpty()) {
        return listOf(VideoOption(id = "auto", label = "Auto (best available)"))
    }
    // One row per unique height — keep the highest-bitrate variant for that height.
    val bestByHeight = cands
        .groupBy { it.height }
        .map { (_, list) -> list.maxBy { it.bitrate } }
        .sortedByDescending { it.height }
    val out = ArrayList<VideoOption>(bestByHeight.size + 1)
    out += VideoOption(id = "auto", label = "Auto (best available)")
    for (c in bestByHeight) {
        val label = when {
            c.height >= 2160 -> "2160p · 4K"
            c.height >= 1440 -> "1440p · QHD"
            c.height >= 1080 -> "1080p · Full HD"
            c.height >= 720 -> "720p · HD"
            c.height >= 480 -> "480p"
            else -> "${c.height}p"
        }
        out += VideoOption(
            id = "${c.height}p",
            label = label,
            height = c.height,
            width = c.width,
            mediaGroup = c.group,
            trackIndex = c.index,
        )
    }
    return out
}

/**
 * Keep the phone (and Cast) resolution ladder across a transient Auto-only
 * tracks pulse after setMediaItem / prepare. Cast falls back to theater seeds
 * when neither fresh nor previous has heights.
 */
internal fun stickyVideoLadder(
    fresh: List<VideoOption>,
    previous: List<VideoOption>,
    casting: Boolean,
    theaterFallback: List<VideoOption> = emptyList(),
): List<VideoOption> {
    if (fresh.any { it.height > 0 }) return fresh
    if (previous.any { it.height > 0 }) return previous
    return if (casting) theaterFallback.ifEmpty { fresh } else fresh
}

/**
 * Sheet rows: keep a locked Np chip visible when the live ladder briefly
 * lacks that rung so the selection does not look like Auto.
 */
internal fun stickyGlassResolutions(
    options: List<VideoOption>,
    selectedId: String,
    casting: Boolean,
    theaterFallback: List<VideoOption> = emptyList(),
): List<VideoOption> {
    val base = when {
        options.any { it.height > 0 } -> options
        casting && theaterFallback.isNotEmpty() -> theaterFallback
        else -> options.ifEmpty {
            listOf(VideoOption(id = "auto", label = "Auto (best available)"))
        }
    }
    if (selectedId == "auto" || base.any { it.id == selectedId }) return base
    val height = selectedId.removeSuffix("p").toIntOrNull()?.takeIf { it > 0 } ?: return base
    val locked = VideoOption(id = selectedId, label = "${height}p", height = height)
    val auto = base.firstOrNull { it.id == "auto" }
    val rest = base.filter { it.id != "auto" }
    return listOfNotNull(auto) + locked + rest
}

/**
 * Rematch a locked height after a source swap. A transient Auto-only ladder
 * must not unlock the user into Auto — keep [previous] so MaxVideoSize still
 * parses from the id. When a real ladder exists without the exact rung, pick
 * the closest lower-or-equal height; if every rung is higher, climb to the
 * closest above so an emergency low rematch does not stay stuck under a
 * recovered host's MaxVideoSize / castMaxHeight ceiling.
 */
internal fun rematchVideoId(previous: String, options: List<VideoOption>): String {
    if (previous == "auto") return "auto"
    if (options.any { it.id == previous }) return previous
    val height = previous.removeSuffix("p").toIntOrNull()
    if (height != null) {
        options.firstOrNull { it.height == height }?.id?.let { return it }
        // Closest lower-or-equal height if the exact rung disappeared after a source switch.
        options.filter { it.height in 1..height }.maxByOrNull { it.height }?.id?.let { return it }
        // Recovery host only offers higher rungs — climb to the nearest above.
        options.filter { it.height > height }.minByOrNull { it.height }?.id?.let { return it }
        // No usable ladder yet — keep the lock.
        return previous
    }
    return "auto"
}

/** Full language names so the Audio sheet says English / Japanese / … . */
private val audioLanguageNames = mapOf(
    "en" to "English", "eng" to "English",
    "ja" to "Japanese", "jpn" to "Japanese",
    "es" to "Spanish", "spa" to "Spanish",
    "fr" to "French", "fre" to "French", "fra" to "French",
    "de" to "German", "ger" to "German", "deu" to "German",
    "pt" to "Portuguese", "por" to "Portuguese",
    "it" to "Italian", "ita" to "Italian",
    "ko" to "Korean", "kor" to "Korean",
    "zh" to "Chinese", "chi" to "Chinese", "zho" to "Chinese",
    "ru" to "Russian", "rus" to "Russian",
    "ar" to "Arabic", "ara" to "Arabic",
    "hi" to "Hindi", "hin" to "Hindi",
    "th" to "Thai", "tha" to "Thai",
    "vi" to "Vietnamese", "vie" to "Vietnamese",
    "id" to "Indonesian", "ind" to "Indonesian",
    "tl" to "Filipino", "fil" to "Filipino", "tgl" to "Filipino",
    "tr" to "Turkish", "tur" to "Turkish",
    "pl" to "Polish", "pol" to "Polish",
    "nl" to "Dutch", "dut" to "Dutch", "nld" to "Dutch",
    "sv" to "Swedish", "swe" to "Swedish",
    "no" to "Norwegian", "nor" to "Norwegian",
    "da" to "Danish", "dan" to "Danish",
    "fi" to "Finnish", "fin" to "Finnish",
    "cs" to "Czech", "ces" to "Czech", "cze" to "Czech",
    "hu" to "Hungarian", "hun" to "Hungarian",
    "ro" to "Romanian", "ron" to "Romanian", "rum" to "Romanian",
    "uk" to "Ukrainian", "ukr" to "Ukrainian",
    "he" to "Hebrew", "heb" to "Hebrew",
    "el" to "Greek", "ell" to "Greek", "gre" to "Greek",
)

internal fun displayLanguage(tag: String?): String? {
    val code = tag?.trim()?.lowercase()?.substringBefore('-')
        ?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
        ?: return null
    audioLanguageNames[code]?.let { return it }
    return runCatching { Locale.forLanguageTag(code).displayLanguage }
        .getOrNull()
        ?.takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) }
        ?.replaceFirstChar { it.uppercase(Locale.US) }
        ?: code.uppercase(Locale.US)
}

/** Language, name, and channel layout for one in-file audio track. */
internal fun audioTrackLabel(
    language: String?,
    label: String?,
    channelCount: Int,
    index: Int,
    fallbackLabel: String = "Audio",
): String {
    val named = label?.trim().orEmpty()
    val languageName = displayLanguage(language)
    val channels = when (channelCount) {
        1 -> "Mono"
        2 -> "Stereo"
        in 6..8 -> "Surround"
        else -> null
    }
    val base = when {
        named.isNotEmpty() && languageName != null &&
            !named.equals(languageName, ignoreCase = true) ->
            "$named · $languageName"
        named.isNotEmpty() -> named
        languageName != null -> languageName
        else -> fallbackLabel
    }
    return if (channels != null && !base.contains(channels, ignoreCase = true)) "$base · $channels" else base
}

@OptIn(UnstableApi::class)
internal fun buildAudioOptions(
    tracks: Tracks,
    fallbackLabel: String = "Audio",
): List<AudioOption> {
    val out = ArrayList<AudioOption>()
    val used = HashSet<String>()
    tracks.groups.forEach { group ->
        if (group.type != C.TRACK_TYPE_AUDIO) return@forEach
        for (ti in 0 until group.length) {
            if (!group.isTrackSupported(ti)) continue
            val format = group.getTrackFormat(ti)
            val label = audioTrackLabel(
                format.language,
                format.label,
                format.channelCount,
                out.size + 1,
                fallbackLabel,
            )
            var id = stableTextId(format.language, label)
            if (!used.add(id)) {
                id = "$id#$ti"
                used += id
            }
            out += AudioOption(
                id = id,
                label = label,
                mediaGroup = group.mediaTrackGroup,
                trackIndex = ti,
                selectedByPlayer = group.isTrackSelected(ti),
            )
        }
    }
    return out
}

/** Keep prior in-file audio rows across a transient empty tracks pulse. */
internal fun stickyAudioLadder(
    fresh: List<AudioOption>,
    previous: List<AudioOption>,
): List<AudioOption> = if (fresh.isNotEmpty()) fresh else previous

/**
 * Rematch locked audio after a source swap — lang:/label: sticky like text.
 * Exact id → same lang prefix → label → Auto (never invent a wrong language).
 */
internal fun rematchAudioId(previous: String, options: List<AudioOption>): String {
    if (previous == "auto") return "auto"
    if (options.any { it.id == previous }) return previous
    val lang = previous.removePrefix("lang:").substringBefore("|").takeIf {
        previous.startsWith("lang:")
    }
    if (!lang.isNullOrBlank()) {
        options.firstOrNull { it.id.startsWith("lang:$lang") }?.id?.let { return it }
    }
    val labelKey = when {
        previous.startsWith("label:") -> previous.removePrefix("label:")
        previous.startsWith("lang:") -> previous.substringAfter("|", "")
        else -> previous
    }
    if (labelKey.isNotBlank()) {
        options.firstOrNull {
            it.id == "label:$labelKey" || it.label.equals(labelKey, ignoreCase = true)
        }?.id?.let { return it }
    }
    return "auto"
}

@OptIn(UnstableApi::class)
internal fun applyAudioSelection(
    selector: DefaultTrackSelector,
    selectedId: String,
    options: List<AudioOption>,
) {
    val params = selector.buildUponParameters()
        .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
    if (selectedId == "auto") {
        selector.parameters = params.build()
        return
    }
    val concrete = options.firstOrNull { it.id == selectedId && it.mediaGroup != null }
    selector.parameters = if (concrete?.mediaGroup != null) {
        params.setOverrideForType(
            TrackSelectionOverride(concrete.mediaGroup, listOf(concrete.trackIndex)),
        ).build()
    } else {
        params.build()
    }
}

@OptIn(UnstableApi::class)
internal fun applyVideoSelection(
    selector: DefaultTrackSelector,
    selectedId: String,
    options: List<VideoOption>,
) {
    val params = selector.buildUponParameters()
        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
    if (selectedId == "auto") {
        selector.parameters = params
            .setForceHighestSupportedBitrate(false)
            .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
            .build()
        return
    }
    // A chosen height is a ceiling. The ladder can still drop when that rung stalls.
    val concrete = options.firstOrNull { it.id == selectedId }
    val height = concrete?.height?.takeIf { it > 0 }
        ?: selectedId.removeSuffix("p").toIntOrNull()?.takeIf { it > 0 }
    selector.parameters = if (height != null) {
        params
            .setForceHighestSupportedBitrate(false)
            .setMaxVideoSize(Int.MAX_VALUE, height)
            .build()
    } else {
        params.build()
    }
}

@OptIn(UnstableApi::class)
internal fun applyTextSelection(
    selector: DefaultTrackSelector,
    selectedId: String,
    options: List<TextOption>,
    enabled: Boolean,
) {
    val params = selector.buildUponParameters()
        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        .setSelectUndeterminedTextLanguage(true)
        .setPreferredTextLanguage("en")
    if (!enabled || selectedId == "off") {
        selector.parameters = params
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        return
    }
    params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
    if (selectedId == "auto") {
        // Preferred language picks English. Locking the first group used to
        // override that and play whatever track the file listed first.
        selector.parameters = params.build()
        return
    }
    val concrete = options.firstOrNull { it.id == selectedId }
    val mediaGroup = concrete?.mediaGroup
    if (mediaGroup != null) {
        params.setOverrideForType(
            TrackSelectionOverride(mediaGroup, listOf(concrete.trackIndex)),
        )
    }
    selector.parameters = params.build()
}
