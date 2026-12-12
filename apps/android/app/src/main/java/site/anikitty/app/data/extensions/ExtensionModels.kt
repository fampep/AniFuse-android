// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.extensions

/**
 * Installed / store-listed AniFuse stream extension (apiVersion 1).
 * Auth VPS + Media3 stay in the APK; extensions only resolve playable URLs.
 */
data class ExtensionManifest(
    val apiVersion: Int,
    val id: String,
    val name: String,
    val version: String,
    val description: String = "",
    val author: String = "",
    val homepage: String? = null,
    val baseUrl: String,
    val resolvePath: String = DEFAULT_RESOLVE_PATH,
    /** Required HTTPS icon of the site this extension scrapes / fronts. */
    val iconUrl: String,
    /** Public site origin shown in the Store (usually the scraped host). */
    val siteUrl: String? = null,
    val nsfw: Boolean = false,
    /** GitHub repo URL this was installed from (if any). */
    val sourceGithub: String? = null,
    /** Raw manifest URL used for updates. */
    val manifestUrl: String? = null,
    /** GET health path for a cheap readiness probe (protocol 1.3). */
    val healthPath: String = DEFAULT_HEALTH_PATH,
    /** POST path for the episode map (protocol 1.5). */
    val availabilityPath: String = DEFAULT_AVAILABILITY_PATH,
    /** POST path that resolves several episodes in one call (protocol 1.5). */
    val batchPath: String = DEFAULT_BATCH_PATH,
    /** Capabilities this server advertises: `health`, `availability`, `batch`, … */
    val capabilities: Set<String> = emptySet(),
) {
    fun resolveEndpoint(): String = baseUrl.trimEnd('/') + "/" + resolvePath.trimStart('/')

    fun healthEndpoint(): String = baseUrl.trimEnd('/') + "/" + healthPath.trimStart('/')

    fun availabilityEndpoint(): String = baseUrl.trimEnd('/') + "/" + availabilityPath.trimStart('/')

    fun batchEndpoint(): String = baseUrl.trimEnd('/') + "/" + batchPath.trimStart('/')

    /** A 1.3 server that declares `"health"` can be probed cheaply before a resolve. */
    fun supportsHealth(): Boolean = "health" in capabilities

    /** A 1.5 server that can say which episodes have Sub and Dub without a resolve. */
    fun supportsAvailability(): Boolean = "availability" in capabilities

    /** A 1.5 server that can resolve the playing episode and the next one together. */
    fun supportsBatch(): Boolean = "batch" in capabilities

    companion object {
        const val SUPPORTED_API = 1
        const val DEFAULT_RESOLVE_PATH = "/v1/resolve"
        const val DEFAULT_HEALTH_PATH = "/v1/health"
        const val DEFAULT_AVAILABILITY_PATH = "/v1/availability"
        const val DEFAULT_BATCH_PATH = "/v1/batch"
    }
}

data class StoreListing(
    val id: String,
    val name: String,
    val description: String,
    val github: String,
    val author: String = "",
    val featured: Boolean = false,
    val manifestPath: String? = null,
    /** Site icon shown in the Store grid (required for new listings). */
    val iconUrl: String? = null,
    val siteUrl: String? = null,
    /** Extension semver from the store index. Manifest `version` is what an install updates to. */
    val version: String? = null,
    /** Protocol document the index claimed. The phone speaks 1.4 and still accepts 1.x. */
    val protocol: String? = null,
    /**
     * Deprecated / retired listings stay visible for reference but leave
     * the playback race. Live bundled sites are never marked this way.
     */
    val deprecated: Boolean = false,
    /**
     * False when the store knows the site but this phone has no resolver for it.
     * The card opens the site. It does not join the playback race.
     */
    val playsOnDevice: Boolean = true,
)

/**
 * Settlar and Yozora are retired aliases. Miruro ships again as an on-device
 * resolver (`MiruroServer`) that calls miruro.cx from the phone.
 * The only live ani.pm card is the bundled [anipm] resolver — every other
 * ani.pm / anipm.pk / ani.nz listing (community mirrors, old settlar packs,
 * the former standalone ani.nz card) is retired so the Store and Race dock
 * never show two ani.pm sites. Same rule for Anime Nexus: only the bundled
 * [animenexus] card stays. The hosted AniFuse API is a playback parachute,
 * never a Store listing.
 */
internal fun isRetiredExtension(id: String, name: String = "", siteUrl: String? = null): Boolean {
    fun norm(raw: String) = raw.trim().lowercase().replace(".", "").replace(" ", "").replace("-", "").replace("_", "")
    val key = norm(id)
    if (key == "settlar" || key == "yozora" || key == "miruro" || key == "aninz" || key == "zanix") {
        return true
    }
    val label = norm(name)
    if (label == "settlar" || label == "yozora" ||
        label == "miruro" ||
        label == "aninz" ||
        label == "zanix"
    ) {
        return true
    }
    // AniFuse is the hosted resolve API, not a store extension — no card.
    if (key == "siteanikittyanifuse" || label == "anifuse" || label == "anifuseapi") {
        return true
    }
    // One ani.pm only — the bundled id. Drop every other pack for that site.
    if (key != "anipm" && isAniPmAlias(key, label, siteUrl)) return true
    // One anime.nexus only — the bundled on-device resolver.
    if (key != "animenexus" && isAnimeNexusAlias(key, label, siteUrl)) return true
    return false
}

/** True when a listing is clearly anime.nexus but not the bundled id. */
internal fun isAnimeNexusAlias(idNorm: String, nameNorm: String, siteUrl: String?): Boolean {
    if (nameNorm == "animenexus") return true
    if (idNorm.contains("animenexus") && idNorm != "animenexus") return true
    val host = siteUrl
        ?.trim()
        ?.lowercase()
        ?.removePrefix("https://")
        ?.removePrefix("http://")
        ?.substringBefore('/')
        ?.substringBefore(':')
        ?.removePrefix("www.")
        .orEmpty()
    return host == "anime.nexus"
}

/** True when a listing is clearly ani.pm / anipm.pk / ani.nz / ani.vg but not the bundled id. */
internal fun isAniPmAlias(idNorm: String, nameNorm: String, siteUrl: String?): Boolean {
    if (nameNorm == "anipm" || nameNorm == "anipmpk" || nameNorm == "aninz" || nameNorm == "anivg") {
        return true
    }
    if (idNorm == "anipmpk" || idNorm == "aninz" || idNorm == "anivg" ||
        idNorm.endsWith("anipm") || idNorm.contains("anipmpk")
    ) {
        return true
    }
    val host = siteUrl
        ?.trim()
        ?.lowercase()
        ?.removePrefix("https://")
        ?.removePrefix("http://")
        ?.substringBefore('/')
        ?.substringBefore(':')
        ?.removePrefix("www.")
        .orEmpty()
    return host == "ani.pm" || host == "anipm.pk" || host == "ani.nz" || host == "ani.vg"
}

data class StoreIndex(
    val apiVersion: Int,
    val updatedAt: String?,
    val extensions: List<StoreListing>,
    /** Which index URL served this payload (for Store status chrome). */
    val sourceUrl: String? = null,
    /** Every index that contributed listings, extensions repo first when present. */
    val sourceUrls: List<String> = emptyList(),
)
