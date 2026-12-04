// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.updates

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Short notes read from a release body. [lines] are the first few changes,
 * [more] is how many further changes the body lists.
 */
data class ReleaseNotes(
    val lines: List<String>,
    val more: Int,
) {
    val isEmpty: Boolean get() = lines.isEmpty()
}

/** One row of the "What's new" list. */
data class ChangelogEntry(
    val versionName: String,
    val tag: String,
    val prerelease: Boolean,
    val publishedAt: String,
    /** Every change the release body lists, cleaned for display. */
    val changes: List<String>,
    val current: Boolean,
) {
    fun notes(limit: Int = PREVIEW_LINES): ReleaseNotes =
        ReleaseNotes(lines = changes.take(limit), more = (changes.size - limit).coerceAtLeast(0))

    companion object {
        const val PREVIEW_LINES = 3
    }
}

/**
 * Numbered releases, newest first, capped at [limit]. The release that matches
 * [installed] is flagged as current. Moving tags such as `dev` are left out.
 */
fun changelogEntries(
    releases: List<PublishedBuild>,
    installed: String,
    limit: Int = 12,
): List<ChangelogEntry> = numberedReleases(releases)
    .sortedByDescending { it.publishedAt }
    .take(limit)
    .map { build ->
        ChangelogEntry(
            versionName = build.versionName,
            tag = build.tag,
            prerelease = build.prerelease,
            publishedAt = build.publishedAt,
            changes = releaseChanges(build.notes),
            current = build.versionName == installed || build.tag.removePrefix("v") == installed,
        )
    }

/**
 * The newest build on [channel] when it is newer than [installed]. Unlike
 * [sideloadUpdate] this ignores the home banner's dismissal, so closing that
 * banner never hides the update here.
 */
fun availableUpdate(
    installed: String,
    channel: BuildChannel,
    releases: List<PublishedBuild>,
): PublishedBuild? {
    val candidate = channelBuild(channel, releases) ?: return null
    return candidate.takeIf { isNewerAppBuild(it.versionName, installed) }
}

/**
 * Pulls the list of changes out of a Forgejo or GitHub release body. Reads
 * bullet lines, drops the legal warning quote, the "Cut x" bookkeeping commit,
 * `[skip ci]` commits and the trailing commit hash. A body with no bullets
 * gives an empty list, so the screen can say so instead of inventing notes.
 */
fun releaseChanges(body: String): List<String> {
    if (body.isBlank()) return emptyList()
    val seen = LinkedHashSet<String>()
    body.replace("\uFEFF", "").replace("\r\n", "\n").lineSequence().forEach { raw ->
        val line = raw.trim()
        if (line.startsWith(">")) return@forEach
        val bullet = BULLET.matchEntire(line) ?: return@forEach
        var text = bullet.groupValues[1].trim()
        // GitHub style: "Title by @user in https://…/pull/12"
        PR_SUFFIX.find(text)?.let { text = text.substring(0, it.range.first).trim() }
        // Forgejo changelog style: "Title (`abc1234`)"
        text = TRAILING_HASH.replace(text, "").trim()
        text = text.replace("**", "").replace("`", "")
        if (text.isBlank()) return@forEach
        if (text.contains("[skip ci]", ignoreCase = true)) return@forEach
        if (CUT_COMMIT.containsMatchIn(text)) return@forEach
        seen += text
    }
    return seen.toList()
}

/** "7.0 MB" for an APK size in bytes. Null when the size is unknown. */
fun formatApkSize(bytes: Long?): String? {
    if (bytes == null || bytes <= 0L) return null
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
    else String.format(Locale.US, "%d KB", (bytes / 1024L).coerceAtLeast(1L))
}

/** "Dec 4, 2026" from a feed timestamp, in the phone's zone. Empty when it can't be read. */
fun formatReleaseDate(
    iso: String,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): String {
    if (iso.isBlank()) return ""
    val instant = runCatching { Instant.parse(iso) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(iso).toInstant() }.getOrNull()
        ?: return ""
    return DateTimeFormatter.ofPattern("MMM d, yyyy", locale).withZone(zone).format(instant)
}

private val BULLET = Regex("""^[-*]\s+(.+)$""")
private val PR_SUFFIX = Regex("""\s+by\s+@\S+\s+in\s+https?://\S+$""")
private val TRAILING_HASH = Regex("""\s*\(`?[0-9a-f]{7,40}`?\)$""")
private val CUT_COMMIT = Regex("""^Cut\s+\d""", RegexOption.IGNORE_CASE)
