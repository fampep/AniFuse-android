// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.diagnostics

/**
 * Strips personal data and stream details from anything sent to crash
 * reporting: URLs (stream, CDN, API) collapse to their host, query tokens
 * and bearer values are masked, and e-mail addresses are removed.
 */
internal object CrashScrub {
    private val url = Regex("""(?i)\b(https?|wss?)://([^/\s?#"']+)[^\s"']*""")
    private val query = Regex("""(?i)\b(token|access_token|key|api_key|sig|signature|auth|session|password|pass|code)=[^&\s"']+""")
    private val bearer = Regex("""(?i)\b(bearer|token)\s+[A-Za-z0-9._\-]{8,}""")
    private val email = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")

    fun text(value: String?): String? {
        if (value == null) return null
        return value
            .replace(url) { "${it.groupValues[1]}://${it.groupValues[2]}/…" }
            .replace(query) { "${it.groupValues[1]}=…" }
            .replace(bearer) { "${it.groupValues[1]} …" }
            .replace(email, "[email]")
    }

    /** Breadcrumb categories that can carry stream URLs; dropped outright. */
    fun dropsBreadcrumb(category: String?, type: String?): Boolean =
        category == "http" || type == "http" ||
            category?.startsWith("media") == true ||
            category == "okhttp"
}
