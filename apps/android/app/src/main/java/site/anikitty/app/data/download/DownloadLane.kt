// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.download

import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.data.servers.PlaybackHostHealth
import site.anikitty.app.data.servers.playableHost
import site.anikitty.app.data.servers.rankShadowCandidates

/**
 * Episode / binge affinity must beat a cold global health score so a 403
 * retarget does not waste the first swap on a random sibling before the CDN
 * that already played this episode. Same magnitude as shadow probes.
 */
internal const val DOWNLOAD_AFFINITY_RANK_BOOST = 2_500

/** One WorkManager chain for every episode. Parallel jobs were pulling the playing CDN. */
internal const val DOWNLOAD_LANE = "episode-download-lane"

/** How often the lane looks again while playback owns the CDN. */
internal const val LANE_YIELD_SLICE_MS = 800L

/** A dropped connection resumes this many times. Yielding to playback does not spend them. */
internal const val DOWNLOAD_IO_ATTEMPTS = 5

internal fun downloadIoShouldResume(attempt: Int): Boolean = attempt in 1 until DOWNLOAD_IO_ATTEMPTS

internal data class LaneCandidate(
    val anilistId: Int,
    val episode: Int,
    val url: String,
    val updatedAtEpochMs: Long,
)

internal sealed interface LaneChoice {
    data object Idle : LaneChoice
    data object Wait : LaneChoice
    data class Run(val anilistId: Int, val episode: Int) : LaneChoice
}

/**
 * Oldest save that is not on the CDN currently playing.
 * [deferred] rows failed this pass and wait for the next worker run.
 * When every remaining row shares the playing host, the lane waits.
 */
internal fun nextLaneDownload(
    rows: List<LaneCandidate>,
    playingHost: String?,
    deferred: Set<Pair<Int, Int>> = emptySet(),
): LaneChoice {
    if (rows.isEmpty()) return LaneChoice.Idle
    val ordered = rows.sortedWith(compareBy({ it.updatedAtEpochMs }, { it.anilistId }, { it.episode }))
    val open = ordered.filter { (it.anilistId to it.episode) !in deferred }
    if (open.isEmpty()) return LaneChoice.Wait
    val playing = playingHost?.trim()?.lowercase().orEmpty()
    if (playing.isEmpty()) return LaneChoice.Run(open.first().anilistId, open.first().episode)
    val free = open.firstOrNull { row ->
        val host = playableHost(row.url)
        host.isEmpty() || host != playing
    }
    if (free != null) return LaneChoice.Run(free.anilistId, free.episode)
    return LaneChoice.Wait
}

internal enum class DownloadTransfer { Resume, Replace, Restart, Swap, Fail }

/**
 * 206 keeps the partial file. A refusal asks for a different host.
 * 416 means the partial is useless and the next try starts over.
 */
internal fun downloadTransfer(code: Int, partBytes: Long): DownloadTransfer = when {
    code == 206 && partBytes > 0L -> DownloadTransfer.Resume
    code == 416 -> DownloadTransfer.Restart
    code in 200..299 -> DownloadTransfer.Replace
    code == 401 || code == 403 || code == 404 || code == 408 || code == 410 ||
        code == 429 || code in 500..599 -> DownloadTransfer.Swap
    else -> DownloadTransfer.Fail
}

/** A new host cannot append bytes from the CDN that just refused. */
internal fun keepPartialForNextUrl(currentUrl: String, nextUrl: String): Boolean {
    val current = playableHost(currentUrl)
    val next = playableHost(nextUrl)
    return current.isNotEmpty() && current == next
}

/**
 * HLS download arms SegmentShadow only when playback has not already claimed
 * the standby — stealing mid-watch would break live segment retarget.
 */
internal fun downloadMayArmSegmentShadow(playbackStandbyArmed: Boolean): Boolean =
    !playbackStandbyArmed

/** Warm shadow/standby host for mid-segment 403s during an HLS save. */
internal data class DownloadSegmentShadowPlan(
    val fromHost: String,
    val toHost: String,
    val headers: Map<String, String>,
)

internal fun downloadSegmentShadowPlan(
    currentUrl: String,
    cachedShadow: List<PlayableSource>,
    affinityHosts: List<String> = emptyList(),
    score: (String) -> Int = { PlaybackHostHealth.score(it) },
): DownloadSegmentShadowPlan? {
    val from = playableHost(currentUrl)
    if (from.isEmpty()) return null
    val pick = inheritDownloadSource(
        currentUrl = currentUrl,
        cached = cachedShadow,
        resolved = emptyList(),
        affinityHosts = affinityHosts,
        score = score,
    ) ?: return null
    val to = playableHost(pick.url)
    if (to.isEmpty() || to == from) return null
    return DownloadSegmentShadowPlan(fromHost = from, toHost = to, headers = pick.headers)
}

/** Cover art for the Downloads shelf — history wins when the row has none. */
internal fun downloadShelfCover(
    anilistId: Int,
    historyCoverById: Map<Int, String?>,
): String? = historyCoverById[anilistId]?.takeIf { it.isNotBlank() }

/**
 * CDNs to prefer while inheriting a download standby — this episode's
 * last-good host first, then newest binge seeds. The rejected host is skipped.
 */
internal fun downloadAffinityHosts(
    episodeHost: String?,
    bingeHosts: List<String>,
    avoidingHost: String,
): List<String> {
    val avoid = avoidingHost.trim().lowercase()
    val out = LinkedHashSet<String>()
    episodeHost
        ?.trim()
        ?.lowercase()
        ?.takeIf { it.isNotEmpty() && it != avoid }
        ?.let { out += it }
    for (raw in bingeHosts) {
        val host = raw.trim().lowercase()
        if (host.isNotEmpty() && host != avoid) out += host
    }
    return out.toList()
}

/**
 * Final inherit rank for one host. A sunk health score stays sunk —
 * [DOWNLOAD_AFFINITY_RANK_BOOST] must never resurrect a mid-save-dead CDN
 * above a healthy mirror (max health is +1_000).
 */
internal fun downloadInheritRankScore(
    host: String,
    affinityHosts: List<String>,
    health: Int,
): Int {
    if (health < 0) return health
    val key = host.trim().lowercase()
    val idx = affinityHosts.indexOf(key)
    if (idx < 0) return health
    val boost = (DOWNLOAD_AFFINITY_RANK_BOOST - idx * 200).coerceAtLeast(200)
    return health + boost
}

/**
 * The probed shadow wins. Otherwise the first healthy resolve on another host.
 * Prefers Race-dock health and episode/binge affinity. The URL already being
 * saved is never a standby.
 */
internal fun inheritDownloadSource(
    currentUrl: String,
    cached: List<PlayableSource>,
    resolved: List<PlayableSource>,
    affinityHosts: List<String> = emptyList(),
    score: (String) -> Int = { PlaybackHostHealth.score(it) },
): PlayableSource? {
    val host = playableHost(currentUrl)
    val dead = if (host.isEmpty()) emptySet() else setOf(host)
    val affinity = affinityHosts.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    fun pick(list: List<PlayableSource>): PlayableSource? =
        rankShadowCandidates(list, host, dead) { candidate ->
            downloadInheritRankScore(candidate, affinity, score(candidate))
        }.firstOrNull()
    return pick(cached) ?: pick(resolved)
}

/** Sub / Dub from the source key saved with the row. Missing detail stays sub. */
internal fun downloadAudioHint(sourceKey: String): String {
    val parts = sourceKey.split('\u0001')
    val language = parts.getOrNull(3)?.trim()?.lowercase()?.substringBefore('-').orEmpty()
    val described = parts.getOrNull(2)?.lowercase().orEmpty()
    return if (language == "en" || "dub" in described) "dub" else "sub"
}

internal fun downloadYields(url: String, playingHost: String?, phase: String): Boolean {
    if (phase != DownloadPhase.QUEUED.name) return false
    val playing = playingHost?.trim()?.lowercase().orEmpty()
    if (playing.isEmpty()) return false
    return playableHost(url) == playing
}

/**
 * Process-scoped owner so Cast outliving PlayerScreen still blocks the
 * download lane on the CDN the TV is pulling.
 */
internal object CastDownloadYieldOwner

internal fun downloadYieldOwner(casting: Boolean, localOwner: Any): Any =
    if (casting) CastDownloadYieldOwner else localOwner

/**
 * Host downloads must yield to. While casting, prefer the cast item URL host
 * even if the phone player is paused / the screen has left.
 */
internal fun downloadYieldPlayingHost(
    casting: Boolean,
    localSourceUrl: String?,
    castItemUrl: String?,
): String? {
    val raw = if (casting) {
        castItemUrl?.takeIf { it.isNotBlank() } ?: localSourceUrl
    } else {
        localSourceUrl
    }
    return playableHost(raw.orEmpty()).ifBlank { null }
}

/** Leave-screen clear must not wipe a host Cast already claimed. */
internal fun shouldClearLocalPlayingOnLeave(castingContinues: Boolean): Boolean = !castingContinues

internal fun downloadAhead(
    updatedAtEpochMs: Long,
    anilistId: Int,
    episode: Int,
    rows: List<LaneCandidate>,
): Int = rows.count { other ->
    if (other.anilistId == anilistId && other.episode == episode) return@count false
    other.updatedAtEpochMs < updatedAtEpochMs ||
        (other.updatedAtEpochMs == updatedAtEpochMs &&
            (other.anilistId < anilistId || (other.anilistId == anilistId && other.episode < episode)))
}

internal fun downloadShelfSubtitle(
    episode: Int,
    phase: String,
    percent: Int,
    error: String?,
    url: String,
    playingHost: String?,
    ahead: Int,
    /** Wi-Fi only is on and the phone is off Wi-Fi: the save is held, not queued behind others. */
    wifiOnly: Boolean = false,
    unmetered: Boolean = true,
): String {
    val place = when {
        phase == DownloadPhase.READY.name -> "Saved"
        phase == DownloadPhase.PAUSED.name -> "Paused"
        phase == DownloadPhase.FAILED.name -> error?.takeIf { it.isNotBlank() } ?: "Failed"
        phase == DownloadPhase.RUNNING.name && percent > 0 -> "Saving $percent%"
        downloadHoldReason(phase, wifiOnly, unmetered) != null -> "Waiting for Wi-Fi"
        downloadYields(url, playingHost, phase) -> "Waiting"
        phase == DownloadPhase.QUEUED.name && ahead > 0 -> "In line"
        phase == DownloadPhase.QUEUED.name -> "Queued"
        phase == DownloadPhase.RUNNING.name -> "Saving"
        else -> "Queued"
    }
    return "EP $episode · $place"
}

/** Glass phase chip for the offline Downloads shelf — not a poster caption. */
internal fun downloadShelfPhaseChip(
    phase: String,
    percent: Int,
    url: String,
    playingHost: String?,
    ahead: Int,
): String = when {
    phase == DownloadPhase.READY.name -> "SAVED"
    phase == DownloadPhase.PAUSED.name -> "PAUSED"
    phase == DownloadPhase.FAILED.name -> "FAILED"
    downloadYields(url, playingHost, phase) -> "WAITING"
    phase == DownloadPhase.RUNNING.name -> if (percent > 0) "SAVING $percent%" else "SAVING"
    phase == DownloadPhase.QUEUED.name && ahead > 0 -> "QUEUED"
    phase == DownloadPhase.QUEUED.name -> "QUEUED"
    else -> "QUEUED"
}

internal enum class DownloadShelfAction { Play, Retry, Resume, Open, Cancel }

/** Tap routing for a download shelf card. */
internal fun downloadShelfAction(phase: String): DownloadShelfAction = when (phase) {
    DownloadPhase.READY.name -> DownloadShelfAction.Play
    DownloadPhase.FAILED.name -> DownloadShelfAction.Retry
    DownloadPhase.PAUSED.name -> DownloadShelfAction.Resume
    DownloadPhase.QUEUED.name, DownloadPhase.RUNNING.name -> DownloadShelfAction.Cancel
    else -> DownloadShelfAction.Open
}

/** Monochrome storage headroom for the Downloads shelf header. */
internal fun downloadShelfStorageLabel(usedBytes: Long, freeBytes: Long): String {
    val used = formatDownloadBytes(usedBytes.coerceAtLeast(0L))
    val free = formatDownloadBytes(freeBytes.coerceAtLeast(0L))
    return "$used used · $free free"
}

internal fun formatDownloadBytes(bytes: Long): String {
    if (bytes < 1024L) return "${bytes}B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.0fKB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format("%.1fMB", mb)
    return String.format("%.2fGB", mb / 1024.0)
}

/** Sum local progressive file sizes; HLS rows without a path contribute 0. */
internal fun downloadShelfUsedBytes(rows: List<EpisodeDownloadEntity>): Long =
    rows.sumOf { row ->
        val path = row.localPath?.takeIf { it.isNotBlank() } ?: return@sumOf 0L
        runCatching { java.io.File(path).length().coerceAtLeast(0L) }.getOrDefault(0L)
    }

internal fun downloadButtonLabel(status: DownloadStatus): String = when {
    status.label == "Waiting" -> "Waiting"
    status.label == "In line" -> "In line"
    status.label == "Queued" -> "Queued"
    status.label == "Paused" -> "Paused"
    status.label == "Saving…" -> "Saving"
    status.label == "Saved" -> "Saved"
    status.label.startsWith("Saving ") -> status.label.removePrefix("Saving ")
    status.label.startsWith("Retry") -> "Retry"
    else -> "Download"
}

/** Status code buried in an OkHttp or Media3 message. */
internal fun httpCodeIn(error: Throwable?): Int? {
    var current = error
    var guard = 0
    while (current != null && guard < 8) {
        val message = current.message.orEmpty()
        Regex("""(?:Response code|HTTP(?: status)?)[: ]+(\d{3})""").find(message)?.let {
            return it.groupValues[1].toInt()
        }
        current = current.cause
        guard++
    }
    return null
}
