// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.fanart

import org.json.JSONObject
import site.anikitty.app.data.tmdb.TitleArt

/** One fanart.tv image, already filtered to an http URL. */
data class FanartImage(
    val url: String,
    val lang: String?,
    val likes: Int,
    val season: Int? = null,
    val name: String? = null,
)

/**
 * Artwork for one title, already picked. TMDB is applied first at the merge
 * step; this set is only the fanart.tv side.
 */
data class FanartSet(
    val logoUrl: String? = null,
    val logos: List<String> = emptyList(),
    val backgrounds: List<String> = emptyList(),
    val banners: List<String> = emptyList(),
    val posters: List<String> = emptyList(),
    val thumbs: List<String> = emptyList(),
    val seasonPosters: Map<Int, String> = emptyMap(),
    val seasonThumbs: Map<Int, String> = emptyMap(),
    val characters: List<FanartImage> = emptyList(),
) {
    val thumbUrl: String? get() = thumbs.firstOrNull()
    val bannerUrl: String? get() = banners.firstOrNull()
    val posterUrl: String? get() = posters.firstOrNull()
}

private val TV_LOGOS = listOf("clearlogo", "hdtvlogo", "hdclearart", "clearart")
private val MOVIE_LOGOS = listOf("hdmovielogo", "movielogo", "hdmovieclearart", "movieclearart")
private val TV_BACKGROUNDS = listOf("show4kbackground", "showbackground")
private val MOVIE_BACKGROUNDS = listOf("moviebackground")
private val TV_BANNERS = listOf("tvbanner")
private val MOVIE_BANNERS = listOf("moviebanner")
private val TV_POSTERS = listOf("tvposter")
private val MOVIE_POSTERS = listOf("movieposter")
private val TV_THUMBS = listOf("tvthumb")
private val MOVIE_THUMBS = listOf("moviethumb")

/** Parse a fanart.tv TV or movie payload. Empty keys are skipped. */
fun parseFanart(body: String, movie: Boolean): FanartSet {
    val json = runCatching { JSONObject(body) }.getOrNull() ?: return FanartSet()
    val logos = ranked(json, if (movie) MOVIE_LOGOS else TV_LOGOS)
    val backgrounds = ranked(json, if (movie) MOVIE_BACKGROUNDS else TV_BACKGROUNDS)
    val banners = ranked(json, if (movie) MOVIE_BANNERS else TV_BANNERS)
    val posters = ranked(json, if (movie) MOVIE_POSTERS else TV_POSTERS)
    val thumbs = ranked(json, if (movie) MOVIE_THUMBS else TV_THUMBS)
    return FanartSet(
        logoUrl = logos.firstOrNull()?.url,
        logos = logos.map { it.url }.distinct(),
        backgrounds = backgrounds.map { it.url }.distinct(),
        banners = banners.map { it.url }.distinct(),
        posters = posters.map { it.url }.distinct(),
        thumbs = thumbs.map { it.url }.distinct(),
        seasonPosters = bestBySeason(readImages(json.optJSONArray("seasonposter"))),
        seasonThumbs = bestBySeason(readImages(json.optJSONArray("seasonthumb"))),
        characters = readImages(json.optJSONArray("characterart")),
    )
}

/**
 * English or untagged images first, then likes. A missing language is treated
 * as textless, which is what we want for logos and backgrounds.
 */
fun pickFanart(images: List<FanartImage>): FanartImage? =
    images.maxWithOrNull(compareBy<FanartImage> { preferredLang(it.lang) }.thenBy { it.likes })

fun preferredLang(lang: String?): Boolean {
    val value = lang?.trim().orEmpty()
    return value.isEmpty() || value.equals("en", ignoreCase = true) || value.equals("00", ignoreCase = true)
}

/** TMDB stays first; fanart fills gaps and is appended alongside. */
fun TitleArt.withFanart(fanart: FanartSet): TitleArt {
    val logos = (logoGallery + fanart.logos).distinct()
    val backdrops = (backdrops + fanart.backgrounds).distinct()
    val posters = (posters + fanart.posters).distinct()
    return copy(
        logoUrl = logoUrl ?: fanart.logoUrl,
        logoGallery = logos,
        backdrops = backdrops,
        posters = posters,
        banners = (banners + fanart.banners).distinct(),
        thumbUrl = thumbUrl ?: fanart.thumbUrl,
    )
}

/**
 * Match a character to fanart.tv character art only when the name lines up
 * with the filename or an explicit name. Loose single-word hits are ignored.
 */
fun matchCharacterArt(characters: List<FanartImage>, characterName: String): String? {
    val wanted = nameKey(characterName)
    if (wanted.length < 4) return null
    val hits = characters.mapNotNull { image ->
        val key = nameKey(image.name ?: nameFromUrl(image.url) ?: return@mapNotNull null)
        if (key.length < 4) return@mapNotNull null
        val score = when {
            key == wanted -> 3
            key.contains(wanted) || wanted.contains(key) -> 2
            else -> 0
        }
        if (score == 0) null else Triple(score, image.likes, image.url)
    }
    return hits.maxWithOrNull(compareBy<Triple<Int, Int, String>> { it.first }.thenBy { it.second })?.third
}

internal fun nameFromUrl(url: String): String? {
    val file = url.substringAfterLast('/').substringBeforeLast('.')
    if (file.isBlank()) return null
    // Drop a trailing fanart id ("naruto-uzumaki-5c8a1f").
    return file.replace(Regex("-[0-9a-f]{4,}$"), "").replace('-', ' ').replace('_', ' ')
}

internal fun nameKey(raw: String): String =
    raw.lowercase()
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()
        .replace(Regex("^(the|a|an) "), "")

private fun ranked(json: JSONObject, keys: List<String>): List<FanartImage> {
    val images = keys.flatMap { key -> readImages(json.optJSONArray(key)) }
    val preferred = images.filter { preferredLang(it.lang) }.sortedByDescending { it.likes }
    val rest = images.filterNot { preferredLang(it.lang) }.sortedByDescending { it.likes }
    return (preferred + rest).distinctBy { it.url }
}

private fun bestBySeason(images: List<FanartImage>): Map<Int, String> {
    val out = LinkedHashMap<Int, String>()
    images.groupBy { it.season }.forEach { (season, group) ->
        if (season != null && season >= 0) pickFanart(group)?.let { out[season] = it.url }
    }
    return out
}

private fun readImages(list: org.json.JSONArray?): List<FanartImage> {
    if (list == null) return emptyList()
    return buildList {
        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i) ?: continue
            val url = item.optString("url").trim()
            if (!url.startsWith("http")) continue
            val lang = item.optString("lang").trim().takeIf { it.isNotEmpty() && it != "00" }
                ?: item.optString("language").trim().takeIf { it.isNotEmpty() }
            val likes = item.optString("likes").toIntOrNull() ?: item.optInt("likes", 0)
            val season = item.optString("season").toIntOrNull() ?: item.optInt("season", -1).takeIf { it >= 0 }
            val name = item.optString("name").trim().takeIf { it.isNotEmpty() && it != "null" }
            add(FanartImage(url, lang, likes, season, name))
        }
    }
}
