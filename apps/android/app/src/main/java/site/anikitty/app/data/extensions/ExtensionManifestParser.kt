// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.extensions

import org.json.JSONObject

object ExtensionManifestParser {
    fun parse(
        raw: String,
        sourceGithub: String? = null,
        manifestUrl: String? = null,
    ): ExtensionManifest {
        val o = JSONObject(raw)
        val api = o.getInt("apiVersion")
        require(api == ExtensionManifest.SUPPORTED_API) {
            "Unsupported apiVersion $api (need ${ExtensionManifest.SUPPORTED_API})"
        }
        val id = o.getString("id").trim()
        require(id.matches(Regex("""^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$"""))) {
            "Invalid extension id"
        }
        val baseUrl = o.getString("baseUrl").trim().trimEnd('/')
        require(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
            "baseUrl must be http(s)"
        }
        val iconUrl = o.optionalString("iconUrl")
            ?: error("iconUrl required — use the scraped site’s favicon / brand icon (https)")
        require(iconUrl.startsWith("http://") || iconUrl.startsWith("https://")) {
            "iconUrl must be http(s)"
        }
        val name = o.getString("name").trim()
        require(name.isNotEmpty()) { "name required" }
        val version = o.getString("version").trim()
        require(version.isNotEmpty()) { "version required" }
        val siteUrl = o.optionalString("siteUrl")
        if (siteUrl != null) {
            require(siteUrl.startsWith("http://") || siteUrl.startsWith("https://")) {
                "siteUrl must be http(s)"
            }
        }
        return ExtensionManifest(
            apiVersion = api,
            id = id,
            name = name,
            version = version,
            description = o.optString("description", "").trim(),
            author = o.optString("author", "").trim(),
            homepage = o.optionalString("homepage"),
            baseUrl = baseUrl,
            resolvePath = o.optString("resolvePath", ExtensionManifest.DEFAULT_RESOLVE_PATH)
                .ifBlank { ExtensionManifest.DEFAULT_RESOLVE_PATH },
            iconUrl = iconUrl,
            siteUrl = siteUrl,
            nsfw = o.optBoolean("nsfw", false),
            sourceGithub = sourceGithub ?: o.optionalString("sourceGithub"),
            manifestUrl = manifestUrl ?: o.optionalString("manifestUrl"),
            healthPath = o.optString("healthPath", ExtensionManifest.DEFAULT_HEALTH_PATH)
                .ifBlank { ExtensionManifest.DEFAULT_HEALTH_PATH },
            availabilityPath = o.optString("availabilityPath", ExtensionManifest.DEFAULT_AVAILABILITY_PATH)
                .ifBlank { ExtensionManifest.DEFAULT_AVAILABILITY_PATH },
            batchPath = o.optString("batchPath", ExtensionManifest.DEFAULT_BATCH_PATH)
                .ifBlank { ExtensionManifest.DEFAULT_BATCH_PATH },
            capabilities = parseCapabilities(o.optJSONArray("capabilities")),
        )
    }

    private fun parseCapabilities(arr: org.json.JSONArray?): Set<String> {
        if (arr == null || arr.length() == 0) return emptySet()
        val out = linkedSetOf<String>()
        for (i in 0 until arr.length()) {
            val cap = arr.optString(i).trim().lowercase()
            if (cap.isNotEmpty()) out += cap
        }
        return out
    }

    private fun JSONObject.optionalString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key, "").trim().takeIf { it.isNotEmpty() && it != "null" }
    }

    fun toJson(m: ExtensionManifest): String {
        val o = JSONObject()
        o.put("apiVersion", m.apiVersion)
        o.put("id", m.id)
        o.put("name", m.name)
        o.put("version", m.version)
        o.put("description", m.description)
        o.put("author", m.author)
        if (m.homepage != null) o.put("homepage", m.homepage)
        o.put("baseUrl", m.baseUrl)
        o.put("resolvePath", m.resolvePath)
        o.put("iconUrl", m.iconUrl)
        if (m.siteUrl != null) o.put("siteUrl", m.siteUrl)
        o.put("nsfw", m.nsfw)
        if (m.sourceGithub != null) o.put("sourceGithub", m.sourceGithub)
        if (m.manifestUrl != null) o.put("manifestUrl", m.manifestUrl)
        o.put("healthPath", m.healthPath)
        o.put("availabilityPath", m.availabilityPath)
        o.put("batchPath", m.batchPath)
        if (m.capabilities.isNotEmpty()) {
            val caps = org.json.JSONArray()
            m.capabilities.sorted().forEach { caps.put(it) }
            o.put("capabilities", caps)
        }
        return o.toString()
    }
}
