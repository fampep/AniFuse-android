// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.extensions

import site.anikitty.app.BuildConfig

/**
 * Sites the store always knows, even when the remote index has not caught up.
 * [StoreListing.playsOnDevice] is false until a resolver for that site ships
 * in the app or the user installs an extension that can resolve it.
 */
internal fun builtinStoreListings(): List<StoreListing> = listOf(
    StoreListing(
        id = ANIREX_ID,
        name = "AniRex",
        description = "On-device anirex.to resolve. FlixCloud plays on this phone.",
        github = ANIREX_SITE,
        author = "anirex.to",
        featured = true,
        iconUrl = "https://www.google.com/s2/favicons?domain=anirex.to&sz=128",
        siteUrl = ANIREX_SITE,
        version = BuildConfig.VERSION_NAME,
        protocol = "1.1",
        playsOnDevice = true,
    ),
    StoreListing(
        id = ANIMEHEAVEN_ID,
        name = "AnimeHeaven",
        description = "On-device animeheaven.me resolve. The gate file plays on this phone.",
        github = ANIMEHEAVEN_SITE,
        author = "animeheaven.me",
        featured = true,
        iconUrl = "https://www.google.com/s2/favicons?domain=animeheaven.me&sz=128",
        siteUrl = ANIMEHEAVEN_SITE,
        version = BuildConfig.VERSION_NAME,
        protocol = "1.1",
        playsOnDevice = true,
    ),
    StoreListing(
        id = ONEKO_ID,
        name = "0neko",
        description = "On-device 0neko resolve. The playlist plays on this phone.",
        github = ONEKO_SITE,
        author = "0neko.cc",
        featured = true,
        iconUrl = "https://www.google.com/s2/favicons?domain=0neko.cc&sz=128",
        siteUrl = ONEKO_SITE,
        version = BuildConfig.VERSION_NAME,
        protocol = "1.1",
        playsOnDevice = true,
    ),
    StoreListing(
        id = TWODHIVE_ID,
        name = "2Dhive",
        description = "On-device 2dhive.com resolve. BabaStream, Wavy, and HiAnime play on this phone.",
        github = TWODHIVE_SITE,
        author = "2dhive.com",
        featured = true,
        iconUrl = "https://www.google.com/s2/favicons?domain=2dhive.com&sz=128",
        siteUrl = TWODHIVE_SITE,
        version = BuildConfig.VERSION_NAME,
        protocol = "1.1",
        playsOnDevice = true,
    ),
    StoreListing(
        id = HINATATV_ID,
        name = "HinataTV",
        description = "On-device hinatatv.site resolve. AnimePapa playlists play on this phone.",
        github = HINATATV_SITE,
        author = "hinatatv.site",
        featured = true,
        iconUrl = "https://www.google.com/s2/favicons?domain=hinatatv.site&sz=128",
        siteUrl = HINATATV_SITE,
        version = BuildConfig.VERSION_NAME,
        protocol = "1.1",
        playsOnDevice = true,
    ),
    StoreListing(
        id = MMANI_ID,
        name = "MMani",
        description = "On-device mmani.com resolve. AniBD HLS plays on this phone.",
        github = MMANI_SITE,
        author = "mmani.com",
        featured = true,
        iconUrl = "https://www.google.com/s2/favicons?domain=mmani.com&sz=128",
        siteUrl = MMANI_SITE,
        version = BuildConfig.VERSION_NAME,
        protocol = "1.1",
        playsOnDevice = true,
    ),
    StoreListing(
        id = ANV_ID,
        name = "anv",
        description = "On-device anv.to resolve. Their episode file plays on this phone.",
        github = ANV_SITE,
        author = "anv.to",
        featured = true,
        iconUrl = "https://www.google.com/s2/favicons?domain=anv.to&sz=128",
        siteUrl = ANV_SITE,
        version = BuildConfig.VERSION_NAME,
        protocol = "1.1",
        playsOnDevice = true,
    ),
    StoreListing(
        id = MEGUANIME_ID,
        name = "MeguAnime",
        description = "On-device meguanime.com resolve. Their own library plays on this phone.",
        github = MEGUANIME_SITE,
        author = "meguanime.com",
        featured = true,
        iconUrl = "https://www.google.com/s2/favicons?domain=meguanime.com&sz=128",
        siteUrl = MEGUANIME_SITE,
        version = BuildConfig.VERSION_NAME,
        protocol = "1.1",
        playsOnDevice = true,
    ),
    StoreListing(
        id = ANIMETSU_ID,
        name = "Animetsu",
        description = "On-device animetsu.site resolve. The episode playlist plays on this phone.",
        github = ANIMETSU_SITE,
        author = "animetsu.site",
        featured = true,
        iconUrl = "https://www.google.com/s2/favicons?domain=animetsu.site&sz=128",
        siteUrl = ANIMETSU_SITE,
        version = BuildConfig.VERSION_NAME,
        protocol = "1.1",
        playsOnDevice = true,
    ),
    StoreListing(
        id = PAHENIME_ID,
        name = "Pahenime",
        description = "On-device pahenime.com resolve. The episode playlist plays on this phone.",
        github = PAHENIME_SITE,
        author = "pahenime.com",
        featured = true,
        iconUrl = "https://www.google.com/s2/favicons?domain=pahenime.com&sz=128",
        siteUrl = PAHENIME_SITE,
        version = BuildConfig.VERSION_NAME,
        protocol = "1.1",
        playsOnDevice = true,
    ),
    StoreListing(
        id = ANILIGHT_ID,
        name = "AniLight",
        description = "On-device anilight.live resolve. The episode file plays on this phone.",
        github = ANILIGHT_SITE,
        author = "anilight.live",
        featured = true,
        iconUrl = "https://www.google.com/s2/favicons?domain=anilight.live&sz=128",
        siteUrl = ANILIGHT_SITE,
        version = BuildConfig.VERSION_NAME,
        protocol = "1.1",
        playsOnDevice = true,
    ),
    StoreListing(
        id = ANIMENEXUS_ID,
        name = "Anime Nexus",
        description = "On-device anime.nexus resolve. Soft-sub AV1 HLS plays on this phone.",
        github = ANIMENEXUS_SITE,
        author = "anime.nexus",
        featured = true,
        iconUrl = "https://www.google.com/s2/favicons?domain=anime.nexus&sz=128",
        siteUrl = ANIMENEXUS_SITE,
        version = BuildConfig.VERSION_NAME,
        protocol = "1.1",
        playsOnDevice = true,
    ),
    StoreListing(
        id = UNIQUESTREAM_ID,
        name = "UniqueStream",
        description = "On-device anime.uniquestream.net resolve. The signed episode playlist plays on this phone.",
        github = UNIQUESTREAM_SITE,
        author = "uniquestream.net",
        featured = true,
        iconUrl = "https://www.google.com/s2/favicons?domain=anime.uniquestream.net&sz=128",
        siteUrl = UNIQUESTREAM_SITE,
        version = BuildConfig.VERSION_NAME,
        protocol = "1.1",
        playsOnDevice = true,
    ),
    StoreListing(
        id = VOE_ID,
        name = "VOE",
        description = "On-device voe.sx resolve. The episode file plays on this phone.",
        github = VOE_SITE,
        author = "voe.sx",
        featured = true,
        iconUrl = "https://www.google.com/s2/favicons?domain=voe.sx&sz=128",
        siteUrl = VOE_SITE,
        version = BuildConfig.VERSION_NAME,
        protocol = "1.1",
        playsOnDevice = true,
    ),
)

internal const val ANIREX_ID = "anirex"
internal const val ANIREX_SITE = "https://anirex.to/"
internal const val ANIMEHEAVEN_ID = "animeheaven"
internal const val ANIMEHEAVEN_SITE = "https://animeheaven.me/"
internal const val ONEKO_ID = "oneko"
internal const val ONEKO_SITE = "https://beta.0neko.cc/"
internal const val TWODHIVE_ID = "twodhive"
internal const val TWODHIVE_SITE = "https://2dhive.com/"
internal const val HINATATV_ID = "hinatatv"
internal const val HINATATV_SITE = "https://hinatatv.site/"
internal const val MMANI_ID = "mmani"
internal const val MMANI_SITE = "https://mmani.com/"
internal const val ANV_ID = "anv"
internal const val ANV_SITE = "https://anv.to/"
internal const val MEGUANIME_ID = "meguanime"
internal const val MEGUANIME_SITE = "https://meguanime.com/"
internal const val ANIMETSU_ID = "animetsu"
internal const val ANIMETSU_SITE = "https://animetsu.site/"
internal const val PAHENIME_ID = "pahenime"
internal const val PAHENIME_SITE = "https://pahenime.com/"
internal const val ANILIGHT_ID = "anilight"
internal const val ANILIGHT_SITE = "https://anilight.live/"
internal const val ANIMENEXUS_ID = "animenexus"
internal const val ANIMENEXUS_SITE = "https://anime.nexus/"
internal const val UNIQUESTREAM_ID = "uniquestream"
internal const val UNIQUESTREAM_SITE = "https://anime.uniquestream.net/"
internal const val VOE_ID = "voe"
internal const val VOE_SITE = "https://voe.sx/"

internal fun isCatalogSite(listing: StoreListing): Boolean = !listing.playsOnDevice

internal fun storeListingMatches(listing: StoreListing, query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    return listing.name.contains(q, ignoreCase = true) ||
        listing.description.contains(q, ignoreCase = true) ||
        listing.author.contains(q, ignoreCase = true) ||
        listing.id.contains(q, ignoreCase = true) ||
        listing.siteUrl.orEmpty().contains(q, ignoreCase = true)
}

internal enum class StoreCardRole {
    Selected,
    Deprecated,
    Use,
    Install,
    OpenSite,
    Example,
}

/** What the store card's primary button does. Catalog sites open the origin. */
internal fun storeCardRole(
    selected: Boolean,
    deprecated: Boolean,
    onDevice: Boolean,
    bundled: Boolean,
    sample: Boolean,
    catalogSite: Boolean,
): StoreCardRole = when {
    selected -> StoreCardRole.Selected
    deprecated -> StoreCardRole.Deprecated
    sample && !onDevice && !bundled -> StoreCardRole.Example
    catalogSite && !onDevice && !bundled -> StoreCardRole.OpenSite
    onDevice || bundled -> StoreCardRole.Use
    else -> StoreCardRole.Install
}
