// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.json.JSONArray
import org.json.JSONObject

// Shapes for the staff screens. The server only ever sends masked emails and
// counts; nothing here carries a password, token or key.

data class StandingDto(
    val banned: Boolean,
    val banReason: String?,
    val timeoutUntil: String?,
    val timeoutReason: String?,
    val warnings: List<SanctionDto>,
    val staffRole: String?,
) {
    val limited: Boolean get() = banned || timeoutUntil != null
}

data class SanctionDto(
    val id: Long,
    val kind: String,
    val reason: String,
    val until: String?,
    val createdAt: String,
    val createdBy: String?,
    val revokedAt: String?,
    val seen: Boolean,
)

data class AdminUserDto(
    val id: Long,
    val username: String,
    val emailMasked: String,
    val avatarUrl: String,
    val createdAt: String,
    val lastSeenAt: String,
    val level: Int,
    val xp: Long,
    val staffRole: String?,
    val banned: Boolean,
    val timedOut: Boolean,
)

data class StaffCommentDto(
    val id: Long,
    val anilistId: Long,
    val episode: Int?,
    val body: String,
    val gifUrl: String,
    val likes: Long,
    val reports: Long,
    val createdAt: String,
    val hidden: Boolean,
    val username: String? = null,
    val userId: Long? = null,
    val reasons: List<String> = emptyList(),
)

data class StaffChatDto(val id: Long, val roomId: String, val body: String, val gifUrl: String, val createdAt: String, val hidden: Boolean)

data class AuditDto(
    val id: Long,
    val actor: String,
    val action: String,
    val targetUserId: Long?,
    val targetUsername: String?,
    val target: String,
    val detail: String,
    val createdAt: String,
)

data class AdminUserDetail(
    val user: AdminUserDto,
    val level: LevelDto,
    val roles: List<String>,
    val sanctions: List<SanctionDto>,
    val standing: StandingDto,
    val comments: List<StaffCommentDto>,
    val chat: List<StaffChatDto>,
    val audit: List<AuditDto>,
)

data class TableStatDto(val name: String, val rows: Long, val bytes: Long)

data class ApiErrorDto(val at: String, val method: String, val route: String, val status: Int, val note: String)

data class RouteStatDto(val route: String, val requests: Long, val errors: Long, val avgMs: Double)

data class AdminOverviewDto(
    val generatedAt: String,
    val db: JSONObject,
    val tables: List<TableStatDto>,
    val signups: List<Pair<String, Long>>,
    val api: JSONObject,
    val perMinute: List<Pair<Long, Long>>,
    val slowest: List<RouteStatDto>,
    val errors: List<ApiErrorDto>,
    val system: JSONObject,
    val backups: JSONObject?,
)

private inline fun <T> JSONArray?.mapObjects(f: (JSONObject) -> T?): List<T> {
    if (this == null) return emptyList()
    val out = ArrayList<T>(length())
    for (i in 0 until length()) optJSONObject(i)?.let(f)?.let(out::add)
    return out
}

private fun JSONObject.timeOrNull(key: String): String? =
    optStringOrNull(key)?.takeIf { !it.startsWith("0001-") }

internal fun parseSanction(o: JSONObject) = SanctionDto(
    id = o.optLong("id"),
    kind = o.optString("kind"),
    reason = o.optString("reason"),
    until = o.timeOrNull("until"),
    createdAt = o.optString("created_at"),
    createdBy = o.optStringOrNull("created_by"),
    revokedAt = o.timeOrNull("revoked_at"),
    seen = o.optBoolean("seen"),
)

internal fun parseStandingObject(o: JSONObject?, staffRole: String? = null) = StandingDto(
    banned = o?.optBoolean("banned") == true,
    banReason = o?.optStringOrNull("ban_reason"),
    timeoutUntil = o?.timeOrNull("timeout_until"),
    timeoutReason = o?.optStringOrNull("timeout_reason"),
    warnings = o?.optJSONArray("warnings").mapObjects(::parseSanction),
    staffRole = staffRole,
)

internal fun parseStanding(json: JSONObject) =
    parseStandingObject(json.optJSONObject("standing"), json.optStringOrNull("staff_role"))

internal fun parseAdminUser(o: JSONObject) = AdminUserDto(
    id = o.optLong("id"),
    username = o.optString("username"),
    emailMasked = o.optString("email_masked").ifBlank { "***" },
    avatarUrl = o.optString("avatar_url"),
    createdAt = o.optString("created_at"),
    lastSeenAt = o.optString("last_seen_at"),
    level = o.optInt("level", 1),
    xp = o.optLong("xp"),
    staffRole = o.optStringOrNull("staff_role"),
    banned = o.optBoolean("banned"),
    timedOut = o.optBoolean("timed_out"),
)

internal fun parseAdminUsers(json: JSONObject): List<AdminUserDto> = json.optJSONArray("users").mapObjects(::parseAdminUser)

internal fun parseStaffComment(o: JSONObject) = StaffCommentDto(
    id = o.optLong("id"),
    anilistId = o.optLong("anilist_id"),
    episode = if (o.has("episode") && !o.isNull("episode")) o.optInt("episode") else null,
    body = o.optString("body"),
    gifUrl = o.optString("gif_url"),
    likes = o.optLong("likes"),
    reports = o.optLong("reports"),
    createdAt = o.optString("created_at"),
    hidden = o.timeOrNull("deleted_at") != null,
    username = o.optStringOrNull("username"),
    userId = o.optLongOrNull("user_id"),
    reasons = buildList {
        val arr = o.optJSONArray("reasons") ?: return@buildList
        for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
    },
)

internal fun parseAudit(o: JSONObject) = AuditDto(
    id = o.optLong("id"),
    actor = o.optString("actor"),
    action = o.optString("action"),
    targetUserId = o.optLongOrNull("target_user_id"),
    targetUsername = o.optStringOrNull("target_username"),
    target = o.optString("target"),
    detail = o.optJSONObject("detail")?.let { d ->
        d.keys().asSequence().sorted().joinToString(" · ") { k -> "$k: ${d.opt(k)}" }
    }.orEmpty(),
    createdAt = o.optString("created_at"),
)

internal fun parseAuditList(json: JSONObject): List<AuditDto> = json.optJSONArray("entries").mapObjects(::parseAudit)

internal fun parseReports(json: JSONObject): List<StaffCommentDto> = json.optJSONArray("reports").mapObjects(::parseStaffComment)

internal fun parseAdminDetail(json: JSONObject) = AdminUserDetail(
    user = parseAdminUser(json.optJSONObject("user") ?: JSONObject()),
    level = parseLevel(json.optJSONObject("level") ?: JSONObject()),
    roles = buildList {
        val arr = json.optJSONArray("roles") ?: return@buildList
        for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
    },
    sanctions = json.optJSONArray("sanctions").mapObjects(::parseSanction),
    standing = parseStandingObject(json.optJSONObject("standing")),
    comments = json.optJSONArray("comments").mapObjects(::parseStaffComment),
    chat = json.optJSONArray("chat").mapObjects { o ->
        StaffChatDto(
            o.optLong("id"), o.optString("room_id"), o.optString("body"), o.optString("gif_url"),
            o.optString("created_at"), o.timeOrNull("hidden_at") != null,
        )
    },
    audit = json.optJSONArray("audit").mapObjects(::parseAudit),
)

internal fun parseAdminOverview(json: JSONObject): AdminOverviewDto {
    val db = json.optJSONObject("db") ?: JSONObject()
    val api = json.optJSONObject("api") ?: JSONObject()
    return AdminOverviewDto(
        generatedAt = json.optString("generated_at"),
        db = db,
        tables = db.optJSONArray("tables").mapObjects { TableStatDto(it.optString("name"), it.optLong("rows"), it.optLong("bytes")) },
        signups = db.optJSONArray("signups_30d").mapObjects { it.optString("day") to it.optLong("count") },
        api = api,
        perMinute = api.optJSONArray("per_minute").mapObjects { it.optLong("requests") to it.optLong("errors") },
        slowest = api.optJSONArray("slowest_routes").mapObjects {
            RouteStatDto(it.optString("route"), it.optLong("requests"), it.optLong("errors"), it.optDouble("avg_ms"))
        },
        errors = api.optJSONArray("recent_errors").mapObjects {
            ApiErrorDto(it.optString("at"), it.optString("method"), it.optString("route"), it.optInt("status"), it.optString("note"))
        },
        system = json.optJSONObject("system") ?: JSONObject(),
        backups = json.optJSONObject("backups"),
    )
}

/** "1.4 GB", "820 KB". */
internal fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var v = bytes / 1024.0
    var i = 0
    while (v >= 1024 && i < units.lastIndex) {
        v /= 1024
        i++
    }
    return if (v >= 100) "${v.toLong()} ${units[i]}" else "%.1f %s".format(java.util.Locale.ROOT, v, units[i])
}

/** "3d 4h", "2h 5m", "40s". */
internal fun formatUptime(seconds: Long): String = when {
    seconds >= 86_400 -> "${seconds / 86_400}d ${(seconds % 86_400) / 3600}h"
    seconds >= 3600 -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
    seconds >= 60 -> "${seconds / 60}m"
    else -> "${seconds}s"
}

/** Timeout presets offered in the staff sheet, in minutes. */
internal val TIMEOUT_PRESETS = listOf(10 to "10 min", 60 to "1 hour", 1440 to "24 hours", 10_080 to "7 days")
