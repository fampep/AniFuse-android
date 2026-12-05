// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

/*
 * Settings page navigation on the phone: the Profile tab is the root, the
 * gear opens Settings, and the AniFuse account page groups the account
 * screens. Each page remembers where it was opened from so back returns
 * there. The trail is a "|"-joined string so rememberSaveable can keep it.
 */

/** Root page of the settings feed: "profile" on the phone tab, "hub" elsewhere (TV). */
internal fun settingsRoot(splitProfile: Boolean): String = if (splitProfile) "profile" else "hub"

private const val SETTINGS_TRAIL_MAX = 12

/** Trail after opening a page on top of [current]. */
internal fun settingsPush(trail: String, current: String): String {
    val parts = settingsTrailParts(trail) + current
    return parts.takeLast(SETTINGS_TRAIL_MAX).joinToString("|")
}

/** Page to show after back, and the remaining trail. An empty trail falls back to [root]. */
internal fun settingsPop(trail: String, root: String): Pair<String, String> {
    val parts = settingsTrailParts(trail)
    if (parts.isEmpty()) return root to ""
    return parts.last() to parts.dropLast(1).joinToString("|")
}

internal fun settingsTrailParts(trail: String): List<String> =
    trail.split('|').filter { it.isNotBlank() }

