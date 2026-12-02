// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import site.anikitty.app.BuildConfig
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/** Public origin for AniFuse cloud accounts (Caddy → :8792). */
const val ACCOUNT_API_ORIGIN = "https://account.anikitty.moe"

data class AccountUser(
    val id: Long,
    val email: String,
    val username: String,
    val avatarUrl: String = "",
    val bannerUrl: String = "",
    val bio: String = "",
)


/** One sealed vault snapshot kept on the server. */
data class VaultRevisionDto(
    val id: Long,
    val createdAt: String,
    val bytes: Long,
)

data class AccountStats(
    val totalUsers: Long,
    val activeUsers24h: Long,
    val totalInstalls: Long = 0,
    val activeInstalls24h: Long = 0,
    val totalDownloads: Long,
)

/** One signed-in device from `/v1/sessions`. */
data class AccountSessionDto(
    val id: Long,
    val ip: String,
    val platform: String,
    val userAgent: String,
    val createdAt: String,
    val lastSeenAt: String,
    val expiresAt: String,
    val current: Boolean,
)

/** One KLIPY result from the account API's GIF proxy. */
data class GifDto(
    val preview: String,
    val url: String,
)

data class ChatMessageDto(
    val id: Long,
    val userId: Long,
    val username: String,
    val body: String,
    val createdAt: String,
    val avatarUrl: String = "",
    val gifUrl: String = "",
)

data class CommentDto(
    val id: Long,
    val userId: Long,
    val username: String,
    val anilistId: Long,
    val episode: Int?,
    val body: String,
    val likes: Long,
    val liked: Boolean,
    val spoiler: Boolean,
    val createdAt: String,
    val avatarUrl: String = "",
    val gifUrl: String = "",
)

class AccountApi(
    private val origin: String = ACCOUNT_API_ORIGIN,
) {
    private val clientUserAgent: String =
        "AniFuse/${BuildConfig.VERSION_NAME} (Android ${Build.VERSION.SDK_INT}; ${Build.MODEL})"

    private val clientPlatform: String = run {
        val maker = Build.MANUFACTURER.trim().replaceFirstChar { it.uppercase() }
        listOf(maker, Build.MODEL.trim(), "· Android ${Build.VERSION.RELEASE}")
            .filter { it.isNotBlank() }
            .joinToString(" ")
    }

    suspend fun register(email: String, username: String, password: String): Pair<String, AccountUser> =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("email", email.trim())
                .put("username", username.trim())
                .put("password", password)
            val json = postJson("/v1/register", body, token = null)
            parseAuth(json)
        }

    suspend fun login(email: String, password: String): Pair<String, AccountUser> =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("email", email.trim())
                .put("password", password)
            val json = postJson("/v1/login", body, token = null)
            parseAuth(json)
        }

    suspend fun logout(token: String) = withContext(Dispatchers.IO) {
        runCatching { postJson("/v1/logout", JSONObject(), token) }
        Unit
    }

    suspend fun me(token: String): AccountUser = withContext(Dispatchers.IO) {
        val json = getJson("/v1/me", token)
        parseUser(json.getJSONObject("user"))
    }

    /** Update the KLIPY avatar/banner or bio. Null fields stay unchanged. */
    suspend fun patchProfile(
        token: String,
        avatarUrl: String? = null,
        bannerUrl: String? = null,
        bio: String? = null,
    ): AccountUser = withContext(Dispatchers.IO) {
        val body = JSONObject()
        if (avatarUrl != null) body.put("avatar_url", avatarUrl)
        if (bannerUrl != null) body.put("banner_url", bannerUrl)
        if (bio != null) body.put("bio", bio)
        val json = patchJson("/v1/me", body, token)
        parseUser(json.getJSONObject("user"))
    }

    suspend fun heartbeat(token: String) = withContext(Dispatchers.IO) {
        runCatching { postJson("/v1/heartbeat", JSONObject(), token) }
        Unit
    }

    suspend fun putVault(token: String, vaultJson: JSONObject) = withContext(Dispatchers.IO) {
        putJson("/v1/vault", vaultJson, token)
        Unit
    }

    suspend fun getVault(token: String): JSONObject? = withContext(Dispatchers.IO) {
        val json = getJson("/v1/vault", token)
        if (json.isNull("vault")) null else json.getJSONObject("vault")
    }

    suspend fun listVaultRevisions(token: String): List<VaultRevisionDto> =
        withContext(Dispatchers.IO) {
            val json = getJson("/v1/vault/revisions", token)
            val arr = json.optJSONArray("revisions") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val row = arr.optJSONObject(i) ?: continue
                    add(
                        VaultRevisionDto(
                            id = row.optLong("id"),
                            createdAt = row.optString("created_at"),
                            bytes = row.optLong("bytes"),
                        ),
                    )
                }
            }
        }

    suspend fun getVaultRevision(token: String, id: Long): JSONObject? =
        withContext(Dispatchers.IO) {
            val json = getJson("/v1/vault/revisions/$id", token)
            if (json.isNull("vault")) null else json.getJSONObject("vault")
        }

    suspend fun linkAniList(token: String, accessToken: String, meta: JSONObject) =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("access_token", accessToken)
                .put("meta", meta)
            putJson("/v1/links/anilist", body, token)
            Unit
        }

    suspend fun unlinkAniList(token: String) = withContext(Dispatchers.IO) {
        deleteJson("/v1/links/anilist", token)
        Unit
    }

    suspend fun listLinks(token: String): List<String> = withContext(Dispatchers.IO) {
        val json = getJson("/v1/links", token)
        val arr = json.optJSONArray("links") ?: JSONArray()
        buildList {
            for (i in 0 until arr.length()) {
                add(arr.getJSONObject(i).optString("provider"))
            }
        }
    }

    suspend fun listSessions(token: String): List<AccountSessionDto> = withContext(Dispatchers.IO) {
        val json = getJson("/v1/sessions", token)
        val arr = json.optJSONArray("sessions") ?: JSONArray()
        buildList {
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i)
                if (row != null) {
                    add(
                        AccountSessionDto(
                            id = row.optLong("id"),
                            ip = row.optString("ip"),
                            platform = row.optString("platform"),
                            userAgent = row.optString("user_agent"),
                            createdAt = row.optString("created_at"),
                            lastSeenAt = row.optString("last_seen_at"),
                            expiresAt = row.optString("expires_at"),
                            current = row.optBoolean("current"),
                        ),
                    )
                }
            }
        }
    }

    /** Revoke one device. Returns true when the revoked session was this one. */
    suspend fun revokeSession(token: String, sessionId: Long): Boolean =
        withContext(Dispatchers.IO) {
            val json = deleteJson("/v1/sessions/$sessionId", token)
            json.optBoolean("current")
        }

    /** Sign every other device out. Returns how many sessions were removed. */
    suspend fun revokeOtherSessions(token: String): Long = withContext(Dispatchers.IO) {
        val json = postJson("/v1/sessions/revoke-others", JSONObject(), token)
        json.optLong("revoked")
    }

    /** Anonymous install heartbeat: random id, app version, platform. */
    suspend fun pingInstall(installId: String, version: String): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = JSONObject()
                    .put("install_id", installId)
                    .put("version", version)
                    .put("platform", "android")
                postJson("/v1/installs/ping", body, token = null)
                true
            }.getOrDefault(false)
        }

    suspend fun stats(): AccountStats = withContext(Dispatchers.IO) {
        val json = getJson("/v1/stats", token = null)
        AccountStats(
            totalUsers = json.optLong("total_users"),
            activeUsers24h = json.optLong("active_users_24h"),
            totalInstalls = json.optLong("total_installs"),
            activeInstalls24h = json.optLong("active_installs_24h"),
            totalDownloads = json.optLong("total_downloads"),
        )
    }

    /**
     * KLIPY search proxied through the account API. Empty [query] returns
     * trending GIFs, which is what the in-app avatar/banner picker opens with.
     */
    suspend fun searchGifs(query: String, token: String? = null): List<GifDto> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            val path = if (q.isEmpty()) {
                "/v1/gifs/search"
            } else {
                "/v1/gifs/search?q=" + java.net.URLEncoder.encode(q, "UTF-8")
            }
            val json = getJson(path, token)
            val arr = json.optJSONArray("gifs") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val row = arr.optJSONObject(i)
                    if (row != null) {
                        val url = row.optString("url").trim()
                        if (url.startsWith("https://")) {
                            add(GifDto(preview = row.optString("preview").ifBlank { url }, url = url))
                        }
                    }
                }
            }
        }

    suspend fun chatHistory(): List<ChatMessageDto> = withContext(Dispatchers.IO) {
        val json = getJson("/v1/chat/history", token = null)
        val arr = json.optJSONArray("messages") ?: JSONArray()
        buildList {
            for (i in 0 until arr.length()) {
                val m = arr.getJSONObject(i)
                add(
                    ChatMessageDto(
                        id = m.optLong("id"),
                        userId = m.optLong("user_id"),
                        username = m.optString("username"),
                        body = m.optString("body"),
                        createdAt = m.optString("created_at"),
                        avatarUrl = m.optString("avatar_url"),
                        gifUrl = m.optString("gif_url"),
                    ),
                )
            }
        }
    }

    suspend fun listComments(
        anilistId: Long,
        episode: Int? = null,
        token: String? = null,
    ): List<CommentDto> = withContext(Dispatchers.IO) {
        val q = buildString {
            append("/v1/comments?anilist_id=").append(anilistId)
            if (episode != null) append("&episode=").append(episode)
        }
        val json = getJson(q, token)
        val arr = json.optJSONArray("comments") ?: JSONArray()
        buildList {
            for (i in 0 until arr.length()) {
                add(parseComment(arr.getJSONObject(i)))
            }
        }
    }

    suspend fun postComment(
        token: String,
        anilistId: Long,
        body: String,
        episode: Int? = null,
        spoiler: Boolean = false,
    ): CommentDto = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("anilist_id", anilistId)
            .put("body", body.trim())
            .put("spoiler", spoiler)
        if (episode != null) payload.put("episode", episode)
        val json = postJson("/v1/comments", payload, token)
        parseComment(json.getJSONObject("comment"))
    }

    suspend fun deleteComment(token: String, commentId: Long) = withContext(Dispatchers.IO) {
        deleteJson("/v1/comments/$commentId", token)
        Unit
    }

    suspend fun likeComment(token: String, commentId: Long): Pair<Long, Boolean> =
        withContext(Dispatchers.IO) {
            val json = postJson("/v1/comments/$commentId/like", JSONObject(), token)
            json.optLong("likes") to json.optBoolean("liked")
        }

    suspend fun reportComment(token: String, commentId: Long, reason: String = "spam") =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("reason", reason)
            postJson("/v1/comments/$commentId/report", body, token)
            Unit
        }

    private fun parseComment(obj: JSONObject) = CommentDto(
        id = obj.optLong("id"),
        userId = obj.optLong("user_id"),
        username = obj.optString("username"),
        anilistId = obj.optLong("anilist_id"),
        episode = if (obj.isNull("episode")) null else obj.optInt("episode"),
        body = obj.optString("body"),
        likes = obj.optLong("likes"),
        liked = obj.optBoolean("liked"),
        spoiler = obj.optBoolean("spoiler"),
        createdAt = obj.optString("created_at"),
        avatarUrl = obj.optString("avatar_url"),
        gifUrl = obj.optString("gif_url"),
    )

    private fun parseAuth(json: JSONObject): Pair<String, AccountUser> {
        val token = json.getString("token")
        return token to parseUser(json.getJSONObject("user"))
    }

    private fun parseUser(obj: JSONObject) = AccountUser(
        id = obj.getLong("id"),
        email = obj.getString("email"),
        username = obj.getString("username"),
        avatarUrl = obj.optString("avatar_url"),
        bannerUrl = obj.optString("banner_url"),
        bio = obj.optString("bio"),
    )

    private fun getJson(path: String, token: String?): JSONObject {
        val conn = open(path, "GET", token)
        return readBody(conn)
    }

    private fun postJson(path: String, body: JSONObject, token: String?): JSONObject {
        val conn = open(path, "POST", token)
        writeBody(conn, body)
        return readBody(conn)
    }

    private fun putJson(path: String, body: JSONObject, token: String?): JSONObject {
        val conn = open(path, "PUT", token)
        writeBody(conn, body)
        return readBody(conn)
    }

    private fun patchJson(path: String, body: JSONObject, token: String?): JSONObject {
        val conn = open(path, "PATCH", token)
        writeBody(conn, body)
        return readBody(conn)
    }

    private fun deleteJson(path: String, token: String?): JSONObject {
        val conn = open(path, "DELETE", token)
        return readBody(conn)
    }

    private fun open(path: String, method: String, token: String?): HttpURLConnection {
        val conn = (URL("$origin$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("User-Agent", clientUserAgent)
            setRequestProperty("X-AniFuse-Platform", clientPlatform)
            if (!token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
            doInput = true
            if (method == "POST" || method == "PUT" || method == "PATCH") doOutput = true
        }
        return conn
    }

    private fun writeBody(conn: HttpURLConnection, body: JSONObject) {
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
    }

    private fun readBody(conn: HttpURLConnection): JSONObject {
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.use { inp ->
            BufferedReader(InputStreamReader(inp, Charsets.UTF_8)).readText()
        }.orEmpty()
        val json = if (text.isBlank()) JSONObject() else JSONObject(text)
        if (code !in 200..299) {
            throw IllegalStateException(json.optString("error").ifBlank { "HTTP $code" })
        }
        return json
    }
}
