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
data class GifDto(    val preview: String,
    val url: String,
)

/** Community star average for one episode, from `/v1/ratings/summary`. */
data class EpisodeRatingSummary(
    val episode: Int,
    val average: Double,
    val count: Int,
)

/** Community rating of a title: overall average plus per-episode averages. */
data class TitleRatingSummary(
    val average: Double,
    val count: Int,
    val episodes: Map<Int, EpisodeRatingSummary>,
)

/**
 * Media on a message. [kind] is "gif" or "image"; replies stay on [ChatMessageDto.replyTo].
 * Old servers omit this and only send [ChatMessageDto.gifUrl].
 */
data class ChatAttachmentDto(
    val kind: String,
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
    val authorLevel: Int = 0,
    val authorRole: String? = null,
    /** The quoted message when this is a reply; null on old servers or when the quote was hidden. */
    val replyTo: ChatReplyDto? = null,
    val attachment: ChatAttachmentDto? = null,
)

/** Short preview of a quoted chat message. */
data class ChatReplyDto(
    val id: Long,
    val username: String,
    val body: String,
    val gif: Boolean = false,
)

/** A room's pinned message as the server shows it. */
data class PinnedMessageDto(
    val id: Long,
    val username: String,
    val body: String,
    val gif: Boolean = false,
    val pinnedBy: String? = null,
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
    /** Top-level comment this reply hangs under; null for roots and old servers. */
    val parentId: Long? = null,
    val replyCount: Long = 0,
    /** Author's level when the server knows it; 0 on old servers. */
    val authorLevel: Int = 0,
    /** "admin" / "moderator" when the author is staff. */
    val authorRole: String? = null,
)

/** One room from `/v1/rooms`. Null fields are unknown, never invented. */
data class RoomDto(
    val id: String,
    val name: String,
    val kind: String,
    val anilistId: Long?,
    val coverUrl: String,
    val lastMessageId: Long?,
    val lastAuthor: String?,
    val lastBody: String?,
    val lastAt: String?,
    val messageCount: Long,
    val memberCount: Long,
    val joined: Boolean,
    /** Null for signed-out viewers and rooms never joined. */
    val unread: Long?,
    val online: Int,
    /** Watch parties only: the host's user id and what is on. */
    val hostId: Long? = null,
    val partyAnilistId: Long? = null,
    val partyEpisode: Int? = null,
    /** Staff-set slow mode in seconds (0 = off). */
    val slowModeSeconds: Int = 0,
    val pinned: PinnedMessageDto? = null,
    /** True when the server knows pins and slow mode (it sends slow_mode_seconds). */
    val roomTools: Boolean = false,
) {
    val isParty: Boolean get() = kind == "party"
}

data class GenreCountDto(val name: String, val count: Int)

/** `/v1/users/{username}` — public fields only, never email. */
data class PublicProfileDto(
    val id: Long,
    val username: String,
    val avatarUrl: String,
    val bannerUrl: String,
    val bio: String,
    val topGenres: List<GenreCountDto>,
    val activityPublic: Boolean,
    val commentCount: Long,
    val forumPostCount: Long,
    val roomMessageCount: Long,
    val likesReceived: Long,
    val level: Int = 0,
    val staffRole: String? = null,
    /** When the account was made, as the server sends it (`created`); null when it does not say. */
    val createdAt: String? = null,
)

/** One row of `/v1/users/{username}/activity`. */
data class ActivityDto(
    val type: String,
    val id: Long,
    val createdAt: String,
    val body: String,
    val spoiler: Boolean,
    val anilistId: Long?,
    val episode: Int?,
    val roomId: String?,
    val roomName: String?,
    val title: String?,
)

/** Default room the legacy chat history and socket endpoints serve. */
const val GLOBAL_ROOM_ID = "global"

internal fun JSONObject.optLongOrNull(key: String): Long? =
    if (!has(key) || isNull(key)) null else optLong(key)

internal fun JSONObject.optStringOrNull(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

internal fun parseChatMessage(m: JSONObject) = ChatMessageDto(
    id = m.optLong("id"),
    userId = m.optLong("user_id"),
    username = m.optString("username"),
    body = m.optString("body"),
    createdAt = m.optString("created_at"),
    avatarUrl = m.optString("avatar_url"),
    gifUrl = m.optString("gif_url"),
    authorLevel = m.optInt("author_level"),
    authorRole = m.optStringOrNull("author_role"),
    replyTo = m.optJSONObject("reply_to")?.let(::parseReplyPreview),
    attachment = parseChatAttachment(m),
)

/** Prefers the attachment object. A bare gif_url from an older server becomes a gif attachment. */
internal fun parseChatAttachment(m: JSONObject): ChatAttachmentDto? {
    val obj = m.optJSONObject("attachment")
    if (obj != null) {
        val kind = obj.optString("kind").trim()
        val url = obj.optString("url").trim()
        if (kind.isNotEmpty() && url.isNotEmpty()) return ChatAttachmentDto(kind, url)
    }
    val gif = m.optString("gif_url").trim()
    return if (gif.isNotEmpty()) ChatAttachmentDto("gif", gif) else null
}

internal fun parseReplyPreview(o: JSONObject): ChatReplyDto? {
    val id = o.optLong("id")
    if (id <= 0) return null
    return ChatReplyDto(id = id, username = o.optString("username"), body = o.optString("body"), gif = o.optBoolean("gif"))
}

internal fun parsePinned(o: JSONObject?): PinnedMessageDto? {
    if (o == null) return null
    val id = o.optLong("id")
    if (id <= 0) return null
    return PinnedMessageDto(
        id = id,
        username = o.optString("username"),
        body = o.optString("body"),
        gif = o.optBoolean("gif"),
        pinnedBy = o.optStringOrNull("pinned_by"),
    )
}

internal fun parseCommentJson(obj: JSONObject) = CommentDto(
    id = obj.optLong("id"),
    userId = obj.optLong("user_id"),
    username = obj.optString("username"),
    anilistId = obj.optLong("anilist_id"),
    episode = if (obj.isNull("episode") || !obj.has("episode")) null else obj.optInt("episode"),
    body = obj.optString("body"),
    likes = obj.optLong("likes"),
    liked = obj.optBoolean("liked"),
    spoiler = obj.optBoolean("spoiler"),
    createdAt = obj.optString("created_at"),
    avatarUrl = obj.optString("avatar_url"),
    gifUrl = obj.optString("gif_url"),
    parentId = obj.optLongOrNull("parent_id")?.takeIf { it > 0 },
    replyCount = obj.optLong("reply_count"),
    authorLevel = obj.optInt("author_level"),
    authorRole = obj.optStringOrNull("author_role"),
)

internal fun parseRoom(obj: JSONObject): RoomDto {
    val last = obj.optJSONObject("last_message")
    return RoomDto(
        id = obj.optString("id"),
        name = obj.optString("name"),
        kind = obj.optString("kind"),
        anilistId = obj.optLongOrNull("anilist_id"),
        coverUrl = obj.optString("cover_url"),
        lastMessageId = last?.optLongOrNull("id"),
        lastAuthor = last?.optStringOrNull("username"),
        lastBody = last?.let { m ->
            m.optString("body").ifBlank { if (m.optString("gif_url").isNotBlank()) "GIF" else "" }
        }?.takeIf { it.isNotBlank() },
        lastAt = last?.optStringOrNull("created_at"),
        messageCount = obj.optLong("message_count"),
        memberCount = obj.optLong("member_count"),
        joined = obj.optBoolean("joined"),
        unread = obj.optLongOrNull("unread"),
        online = obj.optInt("online"),
        hostId = obj.optLongOrNull("host_id"),
        partyAnilistId = obj.optLongOrNull("party_anilist_id"),
        partyEpisode = obj.optLongOrNull("party_episode")?.toInt(),
        slowModeSeconds = obj.optInt("slow_mode_seconds").coerceAtLeast(0),
        pinned = parsePinned(obj.optJSONObject("pinned")),
        roomTools = obj.has("slow_mode_seconds"),
    )
}

internal fun parseRooms(json: JSONObject): List<RoomDto> {
    val arr = json.optJSONArray("rooms") ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            val row = arr.optJSONObject(i) ?: continue
            val room = parseRoom(row)
            if (room.id.isNotBlank()) add(room)
        }
    }
}

internal fun parseGenres(arr: JSONArray?): List<GenreCountDto> = buildList {
    if (arr == null) return@buildList
    for (i in 0 until arr.length()) {
        val g = arr.optJSONObject(i) ?: continue
        val name = g.optString("name").trim()
        if (name.isNotEmpty()) add(GenreCountDto(name, g.optInt("count")))
    }
}

internal fun parsePublicProfile(json: JSONObject): PublicProfileDto {
    val u = json.getJSONObject("user")
    return PublicProfileDto(
        id = u.optLong("id"),
        username = u.optString("username"),
        avatarUrl = u.optString("avatar_url"),
        bannerUrl = u.optString("banner_url"),
        bio = u.optString("bio"),
        topGenres = parseGenres(u.optJSONArray("top_genres")),
        activityPublic = u.optBoolean("activity_public", true),
        commentCount = u.optLong("comment_count"),
        forumPostCount = u.optLong("forum_post_count"),
        roomMessageCount = u.optLong("room_message_count"),
        likesReceived = u.optLong("likes_received"),
        level = u.optInt("level"),
        staffRole = u.optStringOrNull("staff_role"),
        // The public profile calls it "created"; never filled in when the server leaves it out.
        createdAt = u.optStringOrNull("created") ?: u.optStringOrNull("created_at"),
    )
}

internal fun parseActivity(json: JSONObject): List<ActivityDto> {
    val arr = json.optJSONArray("activity") ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            val a = arr.optJSONObject(i) ?: continue
            add(
                ActivityDto(
                    type = a.optString("type"),
                    id = a.optLong("id"),
                    createdAt = a.optString("created_at"),
                    body = a.optString("body"),
                    spoiler = a.optBoolean("spoiler"),
                    anilistId = a.optLongOrNull("anilist_id"),
                    episode = if (a.has("episode") && !a.isNull("episode")) a.optInt("episode") else null,
                    roomId = a.optStringOrNull("room_id"),
                    roomName = a.optStringOrNull("room_name"),
                    title = a.optStringOrNull("title"),
                ),
            )
        }
    }
}

/**
 * The backend only accepts https covers from AniList / MAL / anikitty.moe
 * (same list as validCoverURL server-side); anything else is sent as "".
 */
internal fun roomCoverUrlOrEmpty(raw: String?): String {
    val url = raw?.trim().orEmpty()
    if (url.isEmpty() || url.length > 512) return ""
    val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return ""
    if (uri.scheme != "https" || uri.userInfo != null) return ""
    return when (uri.host?.lowercase()) {
        "s4.anilist.co", "img.anili.st", "cdn.myanimelist.net", "anikitty.moe" -> url
        else -> ""
    }
}

/** Session token from a `/v1/login`, `/v1/register` or `/v1/me/password` reply. */
internal fun parseRotatedToken(json: JSONObject): String? = json.optStringOrNull("token")

/** WebSocket URL for one room; the global room keeps the legacy path. */
internal fun roomSocketUrl(origin: String, roomId: String, token: String): String {
    val base = origin.replace("https://", "wss://").replace("http://", "ws://")
    val t = java.net.URLEncoder.encode(token, Charsets.UTF_8.name())
    return if (roomId == GLOBAL_ROOM_ID) {
        "$base/v1/chat/ws?token=$t"
    } else {
        "$base/v1/rooms/${java.net.URLEncoder.encode(roomId, Charsets.UTF_8.name())}/ws?token=$t"
    }
}

/** 403: not allowed (staff only, or this account is banned / timed out). Never worth a retry. */
class AccountForbiddenException(message: String) : IllegalStateException(message)

/** `/v1/login` answered "password ok, now a code" for a 2FA account. */
class TwoFactorRequiredException(val challengeToken: String) : Exception("Enter the code from your authenticator app")

data class TwoFactorStatusDto(val enabled: Boolean, val pending: Boolean, val backupCodesLeft: Int)

data class TwoFactorSetupDto(
    val secret: String,
    val otpauthUri: String,
    val label: String,
    val digits: Int,
    val period: Int,
)

internal fun parseLoginChallenge(json: JSONObject): String? =
    if (json.optBoolean("two_factor_required")) json.optStringOrNull("challenge_token") else null

internal fun parseTwoFactorStatus(json: JSONObject) = TwoFactorStatusDto(
    enabled = json.optBoolean("enabled"),
    pending = json.optBoolean("pending"),
    backupCodesLeft = json.optInt("backup_codes_left"),
)

internal fun parseTwoFactorSetup(json: JSONObject) = TwoFactorSetupDto(
    secret = json.getString("secret"),
    otpauthUri = json.getString("otpauth_uri"),
    label = json.optString("label"),
    digits = json.optInt("digits", 6),
    period = json.optInt("period", 30),
)

internal fun parseBackupCodes(json: JSONObject): List<String> {
    val arr = json.optJSONArray("backup_codes") ?: return emptyList()
    return (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
}

/** Digits only, at most six — what a paste or SMS-style autofill leaves after cleanup. */
internal fun otpDigits(raw: String, length: Int = 6): String = raw.filter { it in '0'..'9' }.take(length)

/** "JBSWY3DPEHPK3PXP" → "JBSW Y3DP EHPK 3PXP" for typing it in by hand. */
internal fun groupSetupKey(secret: String): String = secret.uppercase().filter { it.isLetterOrDigit() }.chunked(4).joinToString(" ")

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
            // Accounts with 2FA get a short-lived challenge instead of a token.
            parseLoginChallenge(json)?.let { throw TwoFactorRequiredException(it) }
            parseAuth(json)
        }

    /** Second login step: a 6-digit TOTP code or a backup code. */
    suspend fun loginTwoFactor(challengeToken: String, code: String, backup: Boolean): Pair<String, AccountUser> =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("challenge_token", challengeToken)
            if (backup) body.put("backup_code", code.trim()) else body.put("code", otpDigits(code))
            parseAuth(postJson("/v1/login/2fa", body, token = null))
        }

    suspend fun twoFactorStatus(token: String): TwoFactorStatusDto = withContext(Dispatchers.IO) {
        parseTwoFactorStatus(getJson("/v1/me/2fa", token))
    }

    /** Starts setup: a fresh pending secret (2FA stays off until [confirmTwoFactor]). */
    suspend fun setupTwoFactor(token: String): TwoFactorSetupDto = withContext(Dispatchers.IO) {
        parseTwoFactorSetup(postJson("/v1/me/2fa/setup", JSONObject(), token))
    }

    /** Turns 2FA on; returns the 10 backup codes (shown once). */
    suspend fun confirmTwoFactor(token: String, code: String): List<String> = withContext(Dispatchers.IO) {
        parseBackupCodes(postJson("/v1/me/2fa/confirm", JSONObject().put("code", otpDigits(code)), token))
    }

    /** Turning 2FA off needs the password and a TOTP or backup code. */
    suspend fun disableTwoFactor(token: String, password: String, code: String) = withContext(Dispatchers.IO) {
        postJson("/v1/me/2fa/disable", JSONObject().put("password", password).put("code", code.trim()), token)
        Unit
    }

    suspend fun regenerateBackupCodes(token: String, code: String): List<String> = withContext(Dispatchers.IO) {
        parseBackupCodes(postJson("/v1/me/2fa/backup-codes", JSONObject().put("code", code.trim()), token))
    }

    /** True when this account is bound to a Discord user. The Discord id stays on the server. */
    suspend fun discordLinkStatus(token: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val json = getJson("/v1/discord/link", token)
        json.optBoolean("linked") to json.optString("name")
    }

    /** A short single-use code. Enter it in Discord, #roles, Link AniFuse account. */
    suspend fun discordLinkCode(token: String): String = withContext(Dispatchers.IO) {
        postJson("/v1/discord/link/code", JSONObject(), token).getString("code")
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

/**
     * Manga reading progress. The server keeps whichever copy is newer, so an
     * offline device can never roll a reader back to an older page.
     */
    suspend fun pushMangaProgress(token: String, rows: JSONArray) = withContext(Dispatchers.IO) {
        postJson("/v1/manga/progress", JSONObject().put("progress", rows), token)
        Unit
    }

    suspend fun pullMangaProgress(token: String, sinceMs: Long): JSONArray = withContext(Dispatchers.IO) {
        val json = getJson("/v1/manga/progress?since=$sinceMs", token)
        json.optJSONArray("progress") ?: JSONArray()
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

    /**
     * "Watching now" heartbeat for one title. The answer carries the live
     * count, so one request does both jobs. Null when the call failed.
     */
    suspend fun watchingTouch(installId: String, anilistId: Int): Int? =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = JSONObject()
                    .put("install_id", installId)
                    .put("anilist_id", anilistId)
                postJson("/v1/watching", body, token = null).optInt("watching")
            }.getOrNull()
        }

    /** How many installs are on a title right now. Null when the call failed. */
    suspend fun watchingCount(anilistId: Int): Int? = withContext(Dispatchers.IO) {
        runCatching { getJson("/v1/watching/$anilistId", token = null).optInt("watching") }.getOrNull()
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

    suspend fun chatHistory(roomId: String = GLOBAL_ROOM_ID): List<ChatMessageDto> = withContext(Dispatchers.IO) {
        val path = if (roomId == GLOBAL_ROOM_ID) {
            "/v1/chat/history"
        } else {
            "/v1/rooms/${java.net.URLEncoder.encode(roomId, "UTF-8")}/history"
        }
        val json = getJson(path, token = null)
        val arr = json.optJSONArray("messages") ?: JSONArray()
        buildList {
            for (i in 0 until arr.length()) {
                add(parseChatMessage(arr.getJSONObject(i)))
            }
        }
    }

    /** Rooms list; with a token it carries joined + unread for this account. */
    suspend fun listRooms(token: String?): List<RoomDto> = withContext(Dispatchers.IO) {
        parseRooms(getJson("/v1/rooms", token))
    }

    /** Opens (or returns) the one room for an AniList title and joins it. */
    suspend fun openAnimeRoom(token: String, anilistId: Long, name: String, coverUrl: String?): RoomDto =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("anilist_id", anilistId)
                .put("name", name)
                .put("cover_url", roomCoverUrlOrEmpty(coverUrl))
            parseRoom(postJson("/v1/rooms", body, token).getJSONObject("room"))
        }

    /** Marks the room read up to [messageId] (0 = everything); returns unread left. */
    /** Starts a watch party (an invite-only room you host) for one episode. */
    suspend fun createParty(token: String, anilistId: Long, episode: Int, name: String, coverUrl: String?): RoomDto =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("anilist_id", anilistId)
                .put("episode", episode)
                .put("name", name.take(80))
                .put("cover_url", roomCoverUrlOrEmpty(coverUrl))
            parseRoom(postJson("/v1/rooms/party", body, token).getJSONObject("room"))
        }

    /** One room by id (joins nothing). 404 surfaces as an exception. */
    suspend fun getRoom(token: String?, roomId: String): RoomDto = withContext(Dispatchers.IO) {
        parseRoom(getJson("/v1/rooms/${java.net.URLEncoder.encode(roomId, "UTF-8")}", token).getJSONObject("room"))
    }

    suspend fun markRoomRead(token: String, roomId: String, messageId: Long = 0): Long =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("message_id", messageId)
            postJson("/v1/rooms/${java.net.URLEncoder.encode(roomId, "UTF-8")}/read", body, token)
                .optLong("unread")
        }

    /** Pins a message in the room (staff only; the server checks the role and logs it). */
    suspend fun pinMessage(token: String, roomId: String, messageId: Long): PinnedMessageDto? =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("message_id", messageId)
            parsePinned(postJson("/v1/rooms/${java.net.URLEncoder.encode(roomId, "UTF-8")}/pin", body, token).optJSONObject("pinned"))
        }

    suspend fun unpinMessage(token: String, roomId: String) = withContext(Dispatchers.IO) {
        deleteJson("/v1/rooms/${java.net.URLEncoder.encode(roomId, "UTF-8")}/pin", token)
        Unit
    }

    /** Sets the room's slow mode (0 = off; staff only). */
    suspend fun setSlowMode(token: String, roomId: String, seconds: Int) = withContext(Dispatchers.IO) {
        val body = JSONObject().put("seconds", seconds)
        postJson("/v1/rooms/${java.net.URLEncoder.encode(roomId, "UTF-8")}/slow-mode", body, token)
        Unit
    }

    /**
     * Title rooms for this season. [anilistIds] are the season's titles the app
     * already knows; empty asks for recently active title rooms. Throws on
     * servers without the endpoint, which callers treat as "not available".
     */
    suspend fun seasonalRooms(token: String?, anilistIds: List<Int>): List<RoomDto> = withContext(Dispatchers.IO) {
        val ids = anilistIds.filter { it > 0 }.distinct().take(50).joinToString(",")
        val path = if (ids.isEmpty()) "/v1/rooms/seasonal" else "/v1/rooms/seasonal?ids=$ids"
        val json = getJson(path, token)
        if (!json.has("rooms")) throw IllegalStateException("seasonal rooms not available")
        parseRooms(json)
    }

    suspend fun leaveRoom(token: String, roomId: String) = withContext(Dispatchers.IO) {
        deleteJson("/v1/rooms/${java.net.URLEncoder.encode(roomId, "UTF-8")}/join", token)
        Unit
    }

    suspend fun publicProfile(username: String): PublicProfileDto = withContext(Dispatchers.IO) {
        parsePublicProfile(getJson("/v1/users/${java.net.URLEncoder.encode(username, "UTF-8")}", token = null))
    }

    suspend fun activity(username: String, token: String?, limit: Int = 12): List<ActivityDto> =
        withContext(Dispatchers.IO) {
            parseActivity(
                getJson("/v1/users/${java.net.URLEncoder.encode(username, "UTF-8")}/activity?limit=$limit", token),
            )
        }

    /**
     * Publishes the phone-derived genre summary (or clears it with an empty
     * list). The server never reads the vault for this.
     */
    suspend fun putProfileSummary(
        token: String,
        topGenres: List<GenreCountDto>?,
        activityPublic: Boolean? = null,
    ) = withContext(Dispatchers.IO) {
        val body = JSONObject()
        if (topGenres != null) {
            body.put(
                "top_genres",
                JSONArray().apply {
                    topGenres.forEach { put(JSONObject().put("name", it.name).put("count", it.count)) }
                },
            )
        }
        if (activityPublic != null) body.put("activity_public", activityPublic)
        putJson("/v1/me/profile-summary", body, token)
        Unit
    }

    /**
     * Registers this device's UnifiedPush endpoint (from its distributor, e.g.
     * the ntfy app) with the Web Push keys and the AniList ids it wants
     * new-episode alerts for. Returns whether the server sends push at all.
     */
    suspend fun putPushToken(
        token: String,
        endpoint: String,
        p256dh: String?,
        auth: String?,
        followed: List<Long>,
    ): Boolean = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("type", "unifiedpush")
            .put("token", endpoint)
            .put("platform", "android")
            .put("followed", JSONArray().apply { followed.forEach { put(it) } })
        if (!p256dh.isNullOrBlank() && !auth.isNullOrBlank()) {
            body.put("p256dh", p256dh).put("auth", auth)
        }
        putJson("/v1/me/push-token", body, token).optBoolean("unifiedpush", false)
    }

    suspend fun deletePushToken(token: String, deviceToken: String) = withContext(Dispatchers.IO) {
        postJson("/v1/me/push-token/remove", JSONObject().put("token", deviceToken), token)
        Unit
    }

    /** Public nightly-backup summary (no paths or secrets). */
    suspend fun backupStatus(): BackupStatusDto = withContext(Dispatchers.IO) {
        parseBackupStatus(getJson("/v1/status/backups", null))
    }

    /**
     * Changes the password. The server signs every device out and returns a
     * fresh token, which the caller must store (see [AccountStore.saveSession]).
     */
    suspend fun changePassword(token: String, current: String, next: String): Pair<String, AccountUser> =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("current_password", current).put("new_password", next)
            parseAuth(postJson("/v1/me/password", body, token))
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
        parentId: Long? = null,
    ): CommentDto = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("anilist_id", anilistId)
            .put("body", body.trim())
            .put("spoiler", spoiler)
        if (episode != null) payload.put("episode", episode)
        if (parentId != null && parentId > 0) payload.put("parent_id", parentId)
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

    // ——— staff tools (the server checks the role on every call) ———

    private fun staffPath(path: String): String {
        require(path.startsWith("/v1/admin/")) { "not a staff path" }
        return path
    }

    /** Episode star ratings (1..5) stored on the account, keyed by episode. */
    suspend fun episodeRatings(token: String, anilistId: Int): Map<Int, Int> =
        withContext(Dispatchers.IO) {
            val json = getJson("/v1/ratings?anilist_id=$anilistId", token)
            val rows = json.optJSONArray("ratings") ?: JSONArray()
            buildMap {
                for (i in 0 until rows.length()) {
                    val row = rows.optJSONObject(i) ?: continue
                    val episode = row.optInt("episode", 0)
                    val stars = row.optInt("stars", 0)
                    if (episode > 0 && stars in 1..5) put(episode, stars)
                }
            }
        }

    /** Stores one episode rating on the account; 0 clears it. */
    suspend fun putEpisodeRating(
        token: String,
        anilistId: Int,
        episode: Int,
        stars: Int,
    ): Boolean = withContext(Dispatchers.IO) {
        putJson(
            "/v1/ratings/$anilistId/$episode",
            JSONObject().put("stars", stars.coerceIn(0, 5)),
            token,
        )
        true
    }

    /** Community average for a title and each episode; null on failure. */
    suspend fun ratingSummary(anilistId: Int): TitleRatingSummary? = withContext(Dispatchers.IO) {
        val json = runCatching {
            getJson("/v1/ratings/summary?anilist_id=$anilistId", null)
        }.getOrNull() ?: return@withContext null
        val summary = json.optJSONObject("summary") ?: return@withContext null
        val rows = json.optJSONArray("episodes") ?: JSONArray()
        val episodes = LinkedHashMap<Int, EpisodeRatingSummary>(rows.length())
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val episode = row.optInt("episode", 0)
            val count = row.optInt("count", 0)
            if (episode <= 0 || count <= 0) continue
            episodes[episode] = EpisodeRatingSummary(
                episode = episode,
                average = row.optDouble("average", 0.0),
                count = count,
            )
        }
        TitleRatingSummary(
            average = summary.optDouble("average", 0.0),
            count = summary.optInt("count", 0),
            episodes = episodes,
        )
    }

    suspend fun staffGet(token: String, path: String): JSONObject = withContext(Dispatchers.IO) {
        getJson(staffPath(path), token)
    }

    suspend fun staffPost(token: String, path: String, body: JSONObject = JSONObject()): JSONObject =
        withContext(Dispatchers.IO) { postJson(staffPath(path), body, token) }

    suspend fun staffDelete(token: String, path: String): JSONObject = withContext(Dispatchers.IO) {
        deleteJson(staffPath(path), token)
    }

    /** Own ban / timeout / warnings, and staff role. */
    suspend fun standing(token: String): StandingDto = withContext(Dispatchers.IO) {
        parseStanding(getJson("/v1/me/standing", token))
    }

    suspend fun markWarningsSeen(token: String) = withContext(Dispatchers.IO) {
        postJson("/v1/me/standing/seen", JSONObject(), token)
    }

    /** Own level, XP, streak and badges. */
    suspend fun myLevel(token: String): LevelDto = withContext(Dispatchers.IO) {
        parseLevel(getJson("/v1/me/level", token).optJSONObject("level") ?: JSONObject())
    }

    /** Send up to 50 XP claims; the server answers per claim and with the new level. */
    suspend fun postXpEvents(token: String, events: List<JSONObject>): XpSyncDto = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        events.take(50).forEach { arr.put(it) }
        parseXpSync(postJson("/v1/me/xp/events", JSONObject().put("events", arr), token))
    }

    /** Top list by XP, all time or the last 7 days; with [token] also your own rank. */
    suspend fun leaderboard(period: String, token: String?, limit: Int = 50): LeaderboardDto = withContext(Dispatchers.IO) {
        val p = if (period == "week") "week" else "all"
        parseLeaderboard(getJson("/v1/levels/leaderboard?period=$p&limit=${limit.coerceIn(1, 100)}", token?.takeIf { it.isNotBlank() }))
    }

    /** Team posts, pinned first; with [token] also likes, votes and unread. */
    suspend fun announcements(token: String?, limit: Int = 30): AnnouncementsDto = withContext(Dispatchers.IO) {
        parseAnnouncements(getJson("/v1/announcements?limit=${limit.coerceIn(1, 50)}", token?.takeIf { it.isNotBlank() }))
    }

    suspend fun markAnnouncementsRead(token: String) = withContext(Dispatchers.IO) {
        postJson("/v1/announcements/read", JSONObject(), token)
        Unit
    }

    /** Toggles your like; returns (liked, likes). */
    suspend fun likeAnnouncement(token: String, id: Long): Pair<Boolean, Int> = withContext(Dispatchers.IO) {
        val o = postJson("/v1/announcements/$id/like", JSONObject(), token)
        o.optBoolean("liked") to o.optInt("likes")
    }

    suspend fun voteAnnouncement(token: String, id: Long, optionId: Long): AnnPollDto? = withContext(Dispatchers.IO) {
        parseAnnPoll(postJson("/v1/announcements/$id/vote", JSONObject().put("option_id", optionId), token).optJSONObject("poll"))
    }

    /** Your newest XP awards. */
    suspend fun xpHistory(token: String, limit: Int = 30): List<XpHistoryDto> = withContext(Dispatchers.IO) {
        parseXpHistory(getJson("/v1/me/xp/history?limit=${limit.coerceIn(1, 100)}", token))
    }

    /** Someone's public level (level, title, badge count). */
    suspend fun userLevel(username: String): PublicLevelDto = withContext(Dispatchers.IO) {
        parsePublicLevel(getJson("/v1/users/${java.net.URLEncoder.encode(username, "UTF-8")}/level", null))
    }

    /**
     * Phone side of TV sign-in by QR: approve (or deny) the code the TV shows.
     * Returns the TV's name. Unknown, used and expired codes all fail the same way.
     */
    suspend fun approvePair(token: String, userCode: String, approve: Boolean = true): String =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("user_code", userCode).put("approve", approve)
            postJson("/v1/pair/approve", body, token).optString("device_name").ifBlank { "TV" }
        }

    /** TV side: a fresh device code + the short code / QR link to show. */
    suspend fun pairStart(deviceName: String): PairStartDto = withContext(Dispatchers.IO) {
        parsePairStart(postJson("/v1/pair/start", JSONObject().put("device_name", deviceName.take(60)), token = null))
    }

    /** TV side: one poll. 410 means expired/used (start over). */
    suspend fun pairPoll(deviceCode: String): PairPollResult = withContext(Dispatchers.IO) {
        val conn = open("/v1/pair/poll", "POST", null)
        writeBody(conn, JSONObject().put("device_code", deviceCode))
        val code = conn.responseCode
        if (code == 410) {
            conn.errorStream?.close()
            return@withContext PairPollResult.Expired
        }
        parsePairPoll(code, readBody(conn))
    }

    private fun parseComment(obj: JSONObject) = parseCommentJson(obj)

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
        if (code == 403) {
            throw AccountForbiddenException(json.optString("error").ifBlank { "Not allowed" })
        }
        if (code !in 200..299) {
            throw IllegalStateException(json.optString("error").ifBlank { "HTTP $code" })
        }
        return json
    }
}
