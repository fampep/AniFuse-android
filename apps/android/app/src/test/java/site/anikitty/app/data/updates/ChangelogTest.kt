// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.updates

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.Locale

class ChangelogTest {
    private val forgejoBody = "\uFEFF> [!WARNING]\n> **Unofficial.** Not affiliated.\n\n" +
        "Dev **1.2.20b6**. The stable cut of this line will be **1.2.20**.\n\n" +
        "## Full Changelog\n\nCompared to `1.2.20b5` → `1.2.20b6` (`9f64c8a`).\n\n### Commits\n\n" +
        "- Mark the playing episode with the white title chip (`0cca0c3`)\n" +
        "- Document the push target [skip ci] (`776454d`)\n" +
        "- Home: match home.jpg 1:1 (`10099e2`)\n" +
        "- Library: match library.jpg (`6397e5f`)\n" +
        "- Extensions: match extensions.jpg (`5f544b6`)\n" +
        "- Cut 1.2.20b6 [skip ci] (`9f64c8a`)\n"

    private fun build(name: String, prerelease: Boolean, at: String, body: String = "", size: Long? = null) =
        PublishedBuild(
            versionName = name,
            tag = name,
            prerelease = prerelease,
            publishedAt = at,
            notes = body,
            apkUrl = "https://anikitty.moe/builds/AniFuse_$name.apk",
            pullRequests = emptyList(),
            apkSizeBytes = size,
        )

    @Test
    fun forgejoBodyKeepsOnlyRealChanges() {
        val changes = releaseChanges(forgejoBody)
        assertEquals(
            listOf(
                "Mark the playing episode with the white title chip",
                "Home: match home.jpg 1:1",
                "Library: match library.jpg",
                "Extensions: match extensions.jpg",
            ),
            changes,
        )
    }

    @Test
    fun githubStylePullRequestLinesLoseTheirAuthorAndLink() {
        val body = "## What's Changed\n* Fix the player retry by @fampep in https://git.anikitty.moe/anifuse/anifuse-android/pulls/12\n"
        assertEquals(listOf("Fix the player retry"), releaseChanges(body))
    }

    @Test
    fun aBodyWithoutBulletsHasNoNotes() {
        assertTrue(releaseChanges("").isEmpty())
        assertTrue(releaseChanges("> warning only\n\nJust prose.").isEmpty())
    }

    @Test
    fun previewShowsThreeLinesAndCountsTheRest() {
        val entry = changelogEntries(
            listOf(build("1.2.20b6", true, "2026-12-04T00:28:26Z", forgejoBody)),
            installed = "1.2.20b6",
        ).single()
        val notes = entry.notes()
        assertEquals(3, notes.lines.size)
        assertEquals(1, notes.more)
        assertTrue(entry.current)
    }

    @Test
    fun entriesAreNewestFirstAndOnlyTheInstalledOneIsCurrent() {
        val entries = changelogEntries(
            listOf(
                build("1.2.20b5", true, "2026-12-03T22:50:16Z"),
                build("dev", true, "2026-12-05T00:00:00Z"),
                build("1.2.20b6", true, "2026-12-04T00:28:26Z"),
            ),
            installed = "1.2.20b6",
        )
        assertEquals(listOf("1.2.20b6", "1.2.20b5"), entries.map { it.versionName })
        assertEquals(listOf(true, false), entries.map { it.current })
    }

    @Test
    fun entriesAreCapped() {
        val many = (1..30).map { build("1.2.20b$it", true, "2026-11-%02dT10:00:00Z".format(it.coerceAtMost(28))) }
        assertEquals(5, changelogEntries(many, "1.2.20b1", limit = 5).size)
    }

    @Test
    fun updateIsOfferedOnlyWhenNewerAndIgnoresBannerDismissal() {
        val releases = listOf(
            build("1.2.20b6", true, "2026-12-04T00:28:26Z"),
            build("1.2.20b7", true, "2026-12-05T00:00:00Z", size = 7_340_032L),
        )
        val offer = availableUpdate("1.2.20b6", BuildChannel.Dev, releases)
        assertEquals("1.2.20b7", offer?.versionName)
        assertEquals(7_340_032L, offer?.apkSizeBytes)
        assertNull(availableUpdate("1.2.20b7", BuildChannel.Dev, releases))
        assertNull(availableUpdate("1.2.20b6", BuildChannel.Dev, emptyList()))
    }

    @Test
    fun feedSizeIsReadFromTheApkAsset() {
        val json = """[{"tag_name":"1.2.20b6","name":"1.2.20b6","prerelease":true,"published_at":"2026-12-04T00:28:26Z",
            "body":"- One change (`abcdef1`)",
            "assets":[{"name":"notes.txt","browser_download_url":"https://x/notes.txt","size":9},
                      {"name":"AniFuse_1.2.20b6.apk","browser_download_url":"https://anikitty.moe/builds/AniFuse_1.2.20b6.apk","size":7312920}]}]"""
        val build = parseReleases(JSONArray(json)).single()
        assertEquals(7312920L, build.apkSizeBytes)
    }

    @Test
    fun sizeAndDateFormatting() {
        assertEquals("7.0 MB", formatApkSize(7_312_920L))
        assertEquals("512 KB", formatApkSize(524_288L))
        assertNull(formatApkSize(null))
        assertNull(formatApkSize(0L))
        assertEquals(
            "Dec 4, 2026",
            formatReleaseDate("2026-12-04T00:28:26Z", ZoneId.of("UTC"), Locale.US),
        )
        assertEquals("", formatReleaseDate("not a date", ZoneId.of("UTC"), Locale.US))
        assertFalse(formatReleaseDate("2026-12-04T00:28:26+01:00", ZoneId.of("UTC"), Locale.US).isEmpty())
    }
}
