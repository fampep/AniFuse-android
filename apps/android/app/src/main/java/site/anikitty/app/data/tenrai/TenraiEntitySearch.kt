// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import org.json.JSONObject
import java.net.URLEncoder

/** A MAL character from public `/characters?q=`. */
internal data class TenraiCharacterHit(
    val malId: Int,
    val name: String,
    val nameKanji: String?,
    val imageUrl: String?,
    val favorites: Int?,
    val nicknames: List<String>,
)

/** A MAL studio / producer from public `/producers?q=`. */
internal data class TenraiStudioHit(
    val malId: Int,
    val name: String,
    val imageUrl: String?,
    val favorites: Int?,
    val established: Int?,
    val titles: Int?,
)

/** A MAL person (voice actor, director, staff) from public `/people?q=`. */
internal data class TenraiPersonHit(
    val malId: Int,
    val name: String,
    val nativeName: String?,
    val imageUrl: String?,
    val favorites: Int?,
    val birthYear: Int?,
)

/** A MAL title from public `/anime?q=` (the fields search needs, nothing more). */
internal data class TenraiTitleHit(
    val malId: Int,
    val title: String,
    val titleEnglish: String?,
    val imageUrl: String?,
    val score: Double?,
    val type: String?,
    val year: Int?,
    val episodes: Int?,
)

/**
 * Search on public Tenrai only: titles, characters and studios (people stay
 * in [TenraiPeople]). Every call is cancellable ([TenraiHttp.getStringAwait]),
 * cached on disk 10 minutes (`q=` TTL) and paced by the shared limiter.
 */
internal object TenraiEntitySearch {
    private fun enc(q: String) = URLEncoder.encode(q.trim(), Charsets.UTF_8.name())

    /** Page 1 is the default, so it adds nothing to the URL (and keeps cached responses valid). */
    private fun pageParam(page: Int) = if (page > 1) "&page=$page" else ""

    suspend fun titles(query: String, limit: Int = 12): List<TenraiTitleHit> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val body = TenraiHttp.getStringAwait("$TENRAI_BASE/anime?q=${enc(q)}&limit=${limit.coerceIn(1, 25)}&sfw")
            ?: return emptyList()
        return parseTenraiTitleHits(body)
    }

    suspend fun characters(query: String, limit: Int = 5, page: Int = 1): List<TenraiCharacterHit> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val body = TenraiHttp.getStringAwait(
            "$TENRAI_BASE/characters?q=${enc(q)}&limit=${limit.coerceIn(1, 25)}&order_by=favorites&sort=desc${pageParam(page)}",
        ) ?: return emptyList()
        return parseTenraiCharacterHits(body)
    }

    suspend fun people(query: String, limit: Int = 5, page: Int = 1): List<TenraiPersonHit> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val body = TenraiHttp.getStringAwait(
            "$TENRAI_BASE/people?q=${enc(q)}&limit=${limit.coerceIn(1, 25)}&order_by=favorites&sort=desc${pageParam(page)}",
        ) ?: return emptyList()
        return parseTenraiPersonHits(body)
    }

    suspend fun studios(query: String, limit: Int = 3, page: Int = 1): List<TenraiStudioHit> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val body = TenraiHttp.getStringAwait(
            "$TENRAI_BASE/producers?q=${enc(q)}&limit=${limit.coerceIn(1, 25)}&order_by=favorites&sort=desc${pageParam(page)}",
        ) ?: return emptyList()
        return parseTenraiStudioHits(body)
    }
}

private fun JSONObject.jpgImage(): String? =
    optJSONObject("images")?.optJSONObject("jpg")?.let { jpg ->
        jpg.optString("large_image_url").ifBlank { jpg.optString("image_url") }.takeIf { it.isNotBlank() && it != "null" }
    }

private fun JSONObject.optIntOrNull(name: String): Int? =
    if (has(name) && !isNull(name)) optInt(name, Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE } else null

private fun JSONObject.optStringOrNull(name: String): String? =
    if (has(name) && !isNull(name)) optString(name).trim().takeIf { it.isNotEmpty() && it != "null" } else null

/** Parses `/anime?q=` rows. Pure, unit-tested. */
internal fun parseTenraiTitleHits(body: String): List<TenraiTitleHit> {
    val rows = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return emptyList()
    val out = ArrayList<TenraiTitleHit>()
    val seen = HashSet<Int>()
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val id = row.optInt("mal_id", 0).takeIf { it > 0 } ?: continue
        if (!seen.add(id)) continue
        val title = row.optStringOrNull("title") ?: continue
        out += TenraiTitleHit(
            malId = id,
            title = title,
            titleEnglish = row.optStringOrNull("title_english"),
            imageUrl = row.jpgImage(),
            score = if (row.has("score") && !row.isNull("score")) row.optDouble("score").takeIf { it > 0.0 } else null,
            type = row.optStringOrNull("type"),
            year = row.optIntOrNull("year"),
            episodes = row.optIntOrNull("episodes"),
        )
    }
    return out
}

/** Parses `/characters?q=` rows. Pure, unit-tested. */
internal fun parseTenraiCharacterHits(body: String): List<TenraiCharacterHit> {
    val rows = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return emptyList()
    val out = ArrayList<TenraiCharacterHit>()
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val id = row.optInt("mal_id", 0).takeIf { it > 0 } ?: continue
        val name = row.optStringOrNull("name") ?: continue
        val nicknames = row.optJSONArray("nicknames")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf { n -> n.isNotEmpty() } }
        }.orEmpty()
        out += TenraiCharacterHit(id, malDisplayName(name), row.optStringOrNull("name_kanji"), row.jpgImage(), row.optIntOrNull("favorites"), nicknames)
    }
    return out
}

/** Parses `/people?q=` rows. Pure, unit-tested. */
internal fun parseTenraiPersonHits(body: String): List<TenraiPersonHit> {
    val rows = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return emptyList()
    val out = ArrayList<TenraiPersonHit>()
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val id = row.optInt("mal_id", 0).takeIf { it > 0 } ?: continue
        val name = row.optStringOrNull("name") ?: continue
        val native = listOfNotNull(row.optStringOrNull("family_name"), row.optStringOrNull("given_name"))
            .joinToString("").takeIf { it.isNotEmpty() }
        val year = row.optStringOrNull("birthday")?.take(4)?.toIntOrNull()
        out += TenraiPersonHit(id, malDisplayName(name), native, row.jpgImage(), row.optIntOrNull("favorites"), year)
    }
    return out
}

/** Parses `/producers?q=` rows: the default title, the year from `established`. Pure, unit-tested. */
internal fun parseTenraiStudioHits(body: String): List<TenraiStudioHit> {
    val rows = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return emptyList()
    val out = ArrayList<TenraiStudioHit>()
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val id = row.optInt("mal_id", 0).takeIf { it > 0 } ?: continue
        val titles = row.optJSONArray("titles")
        var name: String? = null
        if (titles != null) {
            for (t in 0 until titles.length()) {
                val entry = titles.optJSONObject(t) ?: continue
                if (entry.optString("type").equals("Default", ignoreCase = true)) {
                    name = entry.optStringOrNull("title")
                    break
                }
            }
            if (name == null) name = titles.optJSONObject(0)?.optStringOrNull("title")
        }
        name = name ?: row.optStringOrNull("name") ?: continue
        val established = row.optStringOrNull("established")?.take(4)?.toIntOrNull()
        out += TenraiStudioHit(id, name, row.jpgImage(), row.optIntOrNull("favorites"), established, row.optIntOrNull("count"))
    }
    return out
}

/** MAL lists people and characters as "Family, Given"; show "Given Family". Pure, unit-tested. */
internal fun malDisplayName(raw: String): String {
    val parts = raw.split(", ")
    return if (parts.size == 2 && parts.all { it.isNotBlank() }) "${parts[1].trim()} ${parts[0].trim()}" else raw.trim()
}
