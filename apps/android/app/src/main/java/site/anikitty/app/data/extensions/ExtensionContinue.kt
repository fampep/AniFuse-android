// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.extensions

import org.json.JSONObject
import java.net.URI

/**
 * One more step in a resolve. On-device sources already walk suggest → page →
 * servers → embed. A remote extension used to have to finish that walk inside
 * one 30s POST. Protocol 1.6 lets it hand the phone the next request instead.
 *
 * The next URL must stay on the extension's own host. The phone is not an
 * open proxy for whatever host a response names.
 */
internal data class ExtensionContinue(
    val url: String,
    val post: Boolean,
    val body: String,
)

internal fun extensionContinue(body: String, extensionBase: String): ExtensionContinue? {
    val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
    if (root.optJSONArray("sources")?.length() ?: 0 > 0) return null
    val step = root.optJSONObject("continue") ?: return null
    val url = step.optString("url").trim()
    if (!url.startsWith("http")) return null
    if (!sameExtensionHost(url, extensionBase)) return null
    val method = step.optString("method").trim().ifBlank { "POST" }
    val post = !method.equals("GET", ignoreCase = true)
    val posted = step.optJSONObject("body")?.toString() ?: "{}"
    return ExtensionContinue(url = url, post = post, body = posted)
}

internal fun sameExtensionHost(url: String, base: String): Boolean {
    val left = hostOf(url) ?: return false
    val right = hostOf(base) ?: return false
    return left == right
}

private fun hostOf(raw: String): String? = runCatching {
    URI(raw).host?.trim()?.lowercase()?.removePrefix("www.")?.takeIf { it.isNotEmpty() }
}.getOrNull()

/** Quality rungs on one source. Empty when the server sent a single URL. */
internal fun extensionLadder(source: JSONObject): List<Pair<String, String>> {
    val rows = source.optJSONArray("qualities") ?: return emptyList()
    val out = ArrayList<Pair<String, String>>()
    val seen = HashSet<String>()
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val url = row.optString("url").trim()
        if (!url.startsWith("http") || !seen.add(url)) continue
        val height = row.optInt("height", 0).takeIf { it > 0 }
        val label = row.optString("label").trim().ifBlank {
            height?.let { "${it}p" } ?: row.optString("quality").trim().ifBlank { "Stream" }
        }
        out += url to label
    }
    return out
}
