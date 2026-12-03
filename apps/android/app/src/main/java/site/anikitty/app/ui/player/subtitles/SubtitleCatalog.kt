// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import site.anikitty.app.data.servers.SubtitleTrack
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * One catalog row for the AniFuse subtitle page — source, language, age.
 * Built from [sub.anikitty.moe](https://sub.anikitty.moe) `/v1/subs` plus
 * provider sidecars; never re-contacts a source within an episode session.
 */
internal data class SubtitleCatalogEntry(
    val id: String,
    val track: SubtitleTrack,
    val sourceId: String,
    val sourceLabel: String,
    val language: String,
    val resolvedAtMs: Long,
    val ageLabel: String,
    val qualityRank: Int = 0,
)

internal data class SubtitleCatalogCandidate(
    val track: SubtitleTrack,
    val sourceId: String,
    val sourceLabel: String,
    val resolvedAtMs: Long,
    val qualityRank: Int = 0,
    val contentHash: String? = null,
)

/** Episode-scoped gate: each source id is contacted at most once. */
internal class SubtitleCatalogSession(val episodeKey: String) {
    private val contacted = ConcurrentHashMap.newKeySet<String>()

    fun mayContact(sourceId: String): Boolean {
        val key = normalizeSourceId(sourceId)
        return contacted.add(key)
    }

    fun wasContacted(sourceId: String): Boolean =
        contacted.contains(normalizeSourceId(sourceId))

    fun contactedSources(): Set<String> = contacted.toSet()
}

internal fun normalizeSourceId(raw: String): String {
    val s = raw.trim().lowercase(Locale.US).map { ch ->
        if (ch.isLetterOrDigit()) ch else '-'
    }.joinToString("")
    return s.trim('-').ifEmpty { "unknown" }.replace(Regex("-{2,}"), "-")
}

internal fun normalizeSubtitleLanguage(raw: String?): String {
    val s = raw?.trim()?.lowercase(Locale.US)?.substringBefore('-').orEmpty()
    return when (s) {
        "english", "eng", "en" -> "en"
        "japanese", "jpn", "jp", "ja" -> "ja"
        "spanish", "spa", "es" -> "es"
        "french", "fra", "fre", "fr" -> "fr"
        "german", "deu", "ger", "de" -> "de"
        "", "und", "unknown" -> "und"
        else -> if (s.length in 2..3) s else "und"
    }
}

internal fun subtitleContentKey(track: SubtitleTrack, contentHash: String? = null): String {
    val hash = contentHash?.trim()?.lowercase(Locale.US).orEmpty()
    if (hash.isNotEmpty()) return "hash:$hash"
    val url = track.url.trim()
    if (url.isEmpty()) return "empty"
    val id = Regex("""[?&]id=([a-fA-F0-9]{64})""").find(url)?.groupValues?.get(1)
    if (!id.isNullOrEmpty()) return "file:${id.lowercase(Locale.US)}"
    return "url:${url.lowercase(Locale.US)}"
}

internal fun subtitleSourceLangKey(sourceId: String, language: String?): String =
    "${normalizeSourceId(sourceId)}|${normalizeSubtitleLanguage(language)}"

internal fun subtitleQualityRank(track: SubtitleTrack): Int {
    var q = 10
    val mime = track.resolvedMime().lowercase(Locale.US)
    q += when {
        "ssa" in mime || "ass" in mime -> 30
        "vtt" in mime -> 20
        "subrip" in mime || "srt" in mime -> 15
        else -> 0
    }
    if (track.label.contains("SDH", ignoreCase = true)) q += 5
    return q
}

internal fun subtitleAgeLabel(resolvedAtMs: Long, nowMs: Long): String {
    if (resolvedAtMs <= 0L) return "live"
    val age = (nowMs - resolvedAtMs).coerceAtLeast(0L)
    if (age < 15_000L) return "live"
    val sec = age / 1000L
    return when {
        sec < 60L -> "just now"
        sec < 3600L -> "${sec / 60L}m ago"
        sec < 86400L -> "${sec / 3600L}h ago"
        else -> "${sec / 86400L}d ago"
    }
}

/** Prefer sealed [resolvedAtMs], then a server-stamped [ageLabel], else live. */
internal fun subtitleCatalogAgeLabel(
    resolvedAtMs: Long,
    stampedAgeLabel: String?,
    nowMs: Long,
): String {
    if (resolvedAtMs > 0L) return subtitleAgeLabel(resolvedAtMs, nowMs)
    val stamped = stampedAgeLabel?.trim().orEmpty()
    if (stamped.isNotEmpty()) return stamped
    return "live"
}

/** Fresh / warm / cache-hit chips stay filled white; aged chips stay hollow. */
internal fun subtitleAgeChipLive(ageLabel: String): Boolean {
    val a = ageLabel.trim().lowercase(Locale.US)
    return a == "live" || a == "just now" || a == "warm" || a == "cached"
}

/**
 * Dedup: collapse identical content keys, then keep at most one row per
 * sourceId+language (highest quality, then freshest).
 */
internal fun dedupeSubtitleCatalog(
    candidates: List<SubtitleCatalogCandidate>,
    nowMs: Long = System.currentTimeMillis(),
): List<SubtitleCatalogEntry> {
    data class Ranked(val c: SubtitleCatalogCandidate, val rank: Int)

    fun better(a: Ranked, b: Ranked): Boolean {
        if (a.rank != b.rank) return a.rank > b.rank
        if (a.c.resolvedAtMs != b.c.resolvedAtMs) return a.c.resolvedAtMs > b.c.resolvedAtMs
        return a.c.track.url.length > b.c.track.url.length
    }

    val byContent = LinkedHashMap<String, Ranked>()
    for (c in candidates) {
        val url = c.track.url.trim()
        if (url.isEmpty() && c.contentHash.isNullOrBlank()) continue
        val ranked = Ranked(
            c = c.copy(
                sourceId = normalizeSourceId(c.sourceId),
                qualityRank = if (c.qualityRank != 0) c.qualityRank else subtitleQualityRank(c.track),
            ),
            rank = if (c.qualityRank != 0) c.qualityRank else subtitleQualityRank(c.track),
        )
        val key = subtitleContentKey(ranked.c.track, ranked.c.contentHash)
        val prev = byContent[key]
        if (prev == null || better(ranked, prev)) byContent[key] = ranked
    }

    val bySourceLang = LinkedHashMap<String, Ranked>()
    for (ranked in byContent.values) {
        val sk = subtitleSourceLangKey(ranked.c.sourceId, ranked.c.track.language)
        val prev = bySourceLang[sk]
        if (prev == null || better(ranked, prev)) bySourceLang[sk] = ranked
    }

    return bySourceLang.values.map { ranked ->
        val c = ranked.c
        val lang = normalizeSubtitleLanguage(c.track.language)
        val id = stableTextId(lang, c.track.label.ifBlank { lang })
        SubtitleCatalogEntry(
            id = id,
            track = c.track.copy(language = lang),
            sourceId = c.sourceId,
            sourceLabel = c.sourceLabel.ifBlank { c.sourceId },
            language = lang,
            resolvedAtMs = c.resolvedAtMs,
            ageLabel = subtitleCatalogAgeLabel(c.resolvedAtMs, c.track.ageLabel, nowMs),
            qualityRank = ranked.rank,
        )
    }
}

/** Aggregate provider sidecars + catalog/library tracks into catalog candidates. */
internal fun aggregateSubtitleCandidates(
    providerBySource: List<Pair<String, List<SubtitleTrack>>>,
    library: List<SubtitleTrack>,
    librarySourceId: String = "library",
    librarySourceLabel: String = "Library",
    libraryResolvedAtMs: Long = 0L,
    catalogRows: List<SubtitleCatalogCandidate> = emptyList(),
): List<SubtitleCatalogCandidate> {
    val out = ArrayList<SubtitleCatalogCandidate>()
    for ((source, tracks) in providerBySource) {
        val sid = normalizeSourceId(source)
        for (track in tracks) {
            out += SubtitleCatalogCandidate(
                track = track,
                sourceId = sid,
                sourceLabel = source.ifBlank { sid },
                resolvedAtMs = 0L,
                qualityRank = subtitleQualityRank(track),
            )
        }
    }
    for (track in library) {
        val sid = track.sourceId?.trim()?.takeIf { it.isNotEmpty() } ?: librarySourceId
        val slabel = track.source?.trim()?.takeIf { it.isNotEmpty() }
            ?: librarySourceLabel
        val resolved = if (track.resolvedAtMs > 0L) track.resolvedAtMs else libraryResolvedAtMs
        out += SubtitleCatalogCandidate(
            track = track,
            sourceId = sid,
            sourceLabel = slabel,
            resolvedAtMs = resolved,
            qualityRank = subtitleQualityRank(track),
            contentHash = track.contentHash,
        )
    }
    out += catalogRows
    return out
}
