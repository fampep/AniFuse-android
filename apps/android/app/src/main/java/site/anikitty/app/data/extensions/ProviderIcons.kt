// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.extensions

/**
 * Site icons shipped in `assets/provider-icons`. The store and the source list
 * use these instead of a live favicon fetch, which fails for new domains.
 */
internal object ProviderIcons {
    const val DIR = "provider-icons"

    private val files = mapOf(
        "anikoto" to "anikoto.png",
        "anivault" to "anivault.png",
        "gotaku" to "gotaku.png",
        "reanime" to "reanime.png",
        "mkissa" to "mkissa.png",
        "kaa" to "kaa.png",
        "animex" to "animex.png",
        "xanime" to "xanime.png",
        "aninz" to "aninz.png",
        "anizone" to "anizone.png",
        "anipm" to "anipm.png",
        "gogoanime" to "gogoanime.png",
        "aniwaves" to "aniwaves.png",
        "animegg" to "animegg.png",
        "anigato" to "anigato.png",
        "anihosts" to "anihosts.png",
        "oneko" to "oneko.png",
        "anirex" to "anirex.png",
        "animeheaven" to "animeheaven.png",
        "twodhive" to "twodhive.png",
        "hinatatv" to "hinatatv.png",
        "mmani" to "mmani.jpg",
        "anilight" to "anilight.png",
        "pahenime" to "pahenime.png",
        "animetsu" to "animetsu.png",
        "voe" to "voe.png",
        "meguanime" to "meguanime.png",
        "anv" to "anv.png",
        "animenexus" to "animenexus.png",
        "miruro" to "miruro.png",
        "lunarx" to "lunarx.png",
        "uniquestream" to "uniquestream.png",
        "zanix" to "zanix.png",
        "anisnatch" to "anisnatch.png",
        "mangadot" to "mangadot.png",
        "comix" to "comix.png",
        "mangafire" to "mangafire.png",
        "toonkotsu" to "toonkotsu.png",
        "anikitty" to "anikitty.png",
    )

    fun url(id: String): String? {
        val file = files[id.trim().lowercase()] ?: return null
        return "file:///android_asset/$DIR/$file"
    }

    /** Stored file wins. A remote URL is only used when this id has no file yet. */
    fun prefer(id: String, remote: String?): String? = url(id) ?: remote?.takeIf { it.isNotBlank() }
}
