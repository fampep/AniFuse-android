// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anifuse

import org.json.JSONArray
import org.json.JSONObject

/**
 * Response models for the AniFuse resolver API
 * (https://github.com/fampep/anifuse). The server is a self-hosted Go
 * service; these mirror its JSON wire format.
 */

/** `/healthz` — liveness of the resolver and its provider registry. */
data class AnifuseHealth(
    val status: String,
    val providers: Int,
    val uptimeSeconds: Long,
    val demo: Boolean,
    val unhealthy: Int,
) {
    val ok: Boolean get() = status.equals("ok", ignoreCase = true)
}

internal fun healthFromJson(root: JSONObject): AnifuseHealth = AnifuseHealth(
    status = root.optString("status", ""),
    providers = root.optInt("providers", 0),
    uptimeSeconds = root.optLong("uptimeSeconds", 0L),
    demo = root.optBoolean("demo", false),
    unhealthy = root.optInt("unhealthy", 0),
)

/** One entry of `/v1/providers` — a bundled resolver site with live health. */
data class AnifuseProvider(
    val id: String,
    val name: String,
    val siteUrl: String?,
    val bundled: Boolean,
    val status: String,
    val successRate: Double,
    val attempts: Int,
    val cooldownSeconds: Int,
) {
    val healthy: Boolean get() = status.equals("ok", ignoreCase = true)
    val degraded: Boolean get() = status.equals("degraded", ignoreCase = true)
    val down: Boolean get() = status.equals("down", ignoreCase = true)
    val ratePercent: Int get() = (successRate * 100).toInt().coerceIn(0, 100)
}

internal fun providerFromJson(obj: JSONObject): AnifuseProvider = AnifuseProvider(
    id = obj.optString("id", ""),
    name = obj.optString("name", ""),
    siteUrl = obj.optString("siteUrl").takeIf { it.isNotBlank() },
    bundled = obj.optBoolean("bundled", false),
    status = obj.optString("status", ""),
    successRate = obj.optDouble("successRate", 0.0),
    attempts = obj.optInt("attempts", 0),
    cooldownSeconds = obj.optInt("cooldownSeconds", 0),
)

internal fun providersFromJson(root: JSONObject): List<AnifuseProvider> {
    val arr = root.optJSONArray("providers") ?: JSONArray()
    return buildList {
        for (i in 0 until arr.length()) {
            add(providerFromJson(arr.getJSONObject(i)))
        }
    }.sortedWith(compareByDescending<AnifuseProvider> { it.healthy }
        .thenByDescending { it.successRate }
        .thenBy { it.name.lowercase() })
}

/**
 * One row of the `/v1/latest` newest-episodes feed.
 *
 * Most providers only ship a single [episode]. Optional [latestSub] /
 * [latestDub] / [audio] / [anilistId] are parsed when present so Home can
 * build a true max-across-providers Sub/Dub ledger without a resolve race.
 */
data class AnifuseLatestItem(
    val provider: String,
    val title: String,
    val episode: Int,
    val imageUrl: String?,
    val siteUrl: String?,
    val updatedAt: String?,
    val latestSub: Int? = null,
    val latestDub: Int? = null,
    val audio: String? = null,
    val anilistId: Int? = null,
)

internal fun latestFromJson(root: JSONObject): List<AnifuseLatestItem> {
    val arr = root.optJSONArray("latest") ?: JSONArray()
    return buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            add(
                AnifuseLatestItem(
                    provider = obj.optString("provider", ""),
                    title = obj.optString("title", "").trim(),
                    episode = obj.optInt("episode", 0),
                    imageUrl = firstNonBlank(obj, "imageUrl", "image_url", "poster"),
                    siteUrl = firstNonBlank(obj, "siteUrl", "site_url", "url"),
                    updatedAt = firstNonBlank(obj, "updatedAt", "updated_at"),
                    latestSub = firstPositive(obj, "latestSub", "latest_sub", "sub"),
                    latestDub = firstPositive(obj, "latestDub", "latest_dub", "dub"),
                    audio = firstNonBlank(obj, "audio", "audioType", "audio_type"),
                    anilistId = firstPositive(obj, "anilistId", "anilist_id", "aniListId", "mediaId"),
                ),
            )
        }
    }
}

private fun firstNonBlank(obj: JSONObject, vararg keys: String): String? {
    for (key in keys) {
        val value = obj.optString(key).takeIf { it.isNotBlank() }
        if (value != null) return value
    }
    return null
}

private fun firstPositive(obj: JSONObject, vararg keys: String): Int? {
    for (key in keys) {
        if (!obj.has(key) || obj.isNull(key)) continue
        val n = obj.optInt(key, 0)
        if (n > 0) return n
    }
    return null
}
