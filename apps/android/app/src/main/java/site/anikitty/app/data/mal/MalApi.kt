// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.mal

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import site.anikitty.app.data.net.await
import java.io.IOException
import java.util.concurrent.TimeUnit

/** A MAL answer that was not a success; [code] decides retry vs drop. */
internal class MalHttpException(val code: Int) : IOException("MyAnimeList answered HTTP $code")

/**
 * Official MyAnimeList API v2 for the signed-in person's own list. Every call
 * carries a bearer token from [gate]; a 401 refreshes once (single-flight) and
 * retries, a 429 backs off and retries twice. Calls are cancellable.
 */
internal class MalApi(
    private val clientId: () -> String,
    private val gate: MalTokenGate,
    private val http: OkHttpClient = DEFAULT_HTTP,
) {
    /** Exchanges the redirect code for tokens. Null when MAL refused it. */
    suspend fun exchange(code: String, verifier: String): MalTokens? =
        tokenCall(MalOAuthCore.codeExchangeBody(clientId(), code, verifier))

    /** Used by [MalTokenGate]. Null when the refresh token is no longer accepted. */
    suspend fun refresh(refreshToken: String): MalTokens? =
        tokenCall(MalOAuthCore.refreshBody(clientId(), refreshToken))

    private suspend fun tokenCall(body: String): MalTokens? {
        val request = Request.Builder()
            .url(MalOAuthCore.TOKEN)
            .post(body.toRequestBody(FORM))
            .build()
        http.newCall(request).await().use { response ->
            val text = withContext(Dispatchers.IO) { response.body?.string().orEmpty() }
            if (response.code == 400 || response.code == 401) return null
            if (!response.isSuccessful) throw IOException("MyAnimeList sign-in failed (HTTP ${response.code})")
            return MalTokens.parse(text, System.currentTimeMillis())
                ?: throw IOException("MyAnimeList sent an unreadable token")
        }
    }

    suspend fun me(): MalUser? = authed { b -> b.url("$BASE/users/@me?fields=picture").get() }
        ?.let { parseMalUser(it) }

    /** The whole list, page by page (1000 rows each, MAL's maximum). */
    suspend fun animeList(): List<MalListEntry> {
        val out = ArrayList<MalListEntry>()
        var url: String? = "$BASE/users/@me/animelist?fields=list_status&limit=1000&nsfw=true"
        var pages = 0
        while (url != null && pages < MAX_PAGES) {
            val target = url
            val body = authed { b -> b.url(target).get() } ?: break
            val page = parseMalListPage(body)
            out += page.entries
            url = page.next
            pages++
        }
        return out.distinctBy { it.malId }
    }

    /** PATCH my_list_status. Fields left null are not sent. */
    suspend fun updateEntry(malId: Int, status: String?, watched: Int?, score: Int?): Boolean {
        val fields = buildList {
            status?.let { add("status" to it) }
            watched?.let { add("num_watched_episodes" to it.coerceAtLeast(0).toString()) }
            score?.let { add("score" to it.coerceIn(0, 10).toString()) }
        }
        if (fields.isEmpty() || malId <= 0) return false
        val body = MalOAuthCore.form(*fields.toTypedArray()).toRequestBody(FORM)
        return authed { b -> b.url("$BASE/anime/$malId/my_list_status").patch(body) } != null
    }

    suspend fun deleteEntry(malId: Int): Boolean {
        if (malId <= 0) return false
        // 404 means it was not on the list; that is the outcome we wanted.
        return authed(okOn404 = true) { b -> b.url("$BASE/anime/$malId/my_list_status").delete() } != null
    }

    /**
     * MyAnimeList id for a manga title, or null. Only an exact title match is
     * accepted, so a series is never pushed to the wrong entry.
     */
    suspend fun findManga(title: String): Int? {
        val wanted = title.trim()
        if (wanted.isEmpty()) return null
        val query = java.net.URLEncoder.encode(wanted, Charsets.UTF_8.name())
        val body = authed { b -> b.url("$BASE/manga?q=$query&limit=5&fields=id,title").get() } ?: return null
        val root = runCatching { org.json.JSONObject(body) }.getOrNull() ?: return null
        val rows = root.optJSONArray("data") ?: return null
        for (index in 0 until rows.length()) {
            val node = rows.optJSONObject(index)?.optJSONObject("node") ?: continue
            val id = node.optInt("id", 0)
            if (id > 0 && node.optString("title").trim().equals(wanted, ignoreCase = true)) return id
        }
        return null
    }

    /** PATCH a manga's my_list_status. Fields left null are not sent. */
    suspend fun updateManga(malId: Int, status: String?, chapters: Int?): Boolean {
        val fields = buildList {
            status?.let { add("status" to it) }
            chapters?.let { add("num_chapters_read" to it.coerceAtLeast(0).toString()) }
        }
        if (fields.isEmpty() || malId <= 0) return false
        val body = MalOAuthCore.form(*fields.toTypedArray()).toRequestBody(FORM)
        return authed { b -> b.url("$BASE/manga/$malId/my_list_status").patch(body) } != null
    }

    /** Body text on success, null on a 404 that the caller accepts; throws otherwise. */
    private suspend fun authed(okOn404: Boolean = false, build: (Request.Builder) -> Request.Builder): String? {
        var token = gate.access() ?: throw MalSignedOutException()
        var refreshed = false
        var attempt = 0
        while (true) {
            val request = build(Request.Builder()).header("Authorization", "Bearer $token").build()
            http.newCall(request).await().use { response ->
                when {
                    response.isSuccessful -> return withContext(Dispatchers.IO) { response.body?.string().orEmpty() }
                    response.code == 401 && !refreshed -> {
                        refreshed = true
                        token = gate.afterUnauthorized(token) ?: throw MalSignedOutException()
                    }
                    response.code == 401 -> throw MalSignedOutException()
                    response.code == 404 && okOn404 -> return ""
                    response.code == 429 && attempt < 2 -> {
                        val wait = malBackoffMs(attempt, response.header("Retry-After"))
                        attempt++
                        response.close()
                        delay(wait)
                    }
                    else -> throw MalHttpException(response.code)
                }
            }
        }
    }

    companion object {
        const val BASE = "https://api.myanimelist.net/v2"
        private const val MAX_PAGES = 20
        private val FORM = "application/x-www-form-urlencoded".toMediaType()
        private val DEFAULT_HTTP: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build()
        }
    }
}
