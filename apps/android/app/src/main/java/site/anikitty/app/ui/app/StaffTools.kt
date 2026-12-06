// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import site.anikitty.app.ui.components.ButtonLeadingIcon
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AdminOverviewDto
import site.anikitty.app.data.account.AdminUserDetail
import site.anikitty.app.data.account.AdminUserDto
import site.anikitty.app.data.account.AuditDto
import site.anikitty.app.data.account.LevelRules
import site.anikitty.app.data.account.StaffCommentDto
import site.anikitty.app.data.account.TIMEOUT_PRESETS
import site.anikitty.app.data.account.formatBytes
import site.anikitty.app.data.account.formatUptime
import site.anikitty.app.data.account.parseAdminDetail
import site.anikitty.app.data.account.parseAdminOverview
import site.anikitty.app.data.account.parseAdminUsers
import site.anikitty.app.data.account.parseAuditList
import site.anikitty.app.data.account.parseReports
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType

// Staff tools: the admin page (dashboard, users, reports, audit) and the
// sheet that opens from a comment or chat message. The phone only shows
// these to staff; the server checks the role on every call regardless.

/** Who and what a moderation sheet acts on. */
internal data class StaffTarget(
    val userId: Long,
    val username: String,
    val commentId: Long? = null,
    val chatId: Long? = null,
)

internal fun isStaff(role: String?): Boolean = LevelRules.staffRank(role) > 0

@Composable
private fun StaffField(value: String, onValueChange: (String) -> Unit, placeholder: String, numeric: Boolean = false) {
    BasicTextField(
        value = value,
        onValueChange = { onValueChange(it.take(500)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text),
        textStyle = TextStyle(color = KittyMono.White, fontSize = 15.sp),
        cursorBrush = SolidColor(KittyMono.White),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(MonoCardShape)
                    .background(KittyMono.Coal)
                    .border(1.dp, KittyMono.Line, MonoCardShape)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
            ) {
                if (value.isEmpty()) Text(placeholder, color = KittyMono.Ash, fontSize = 15.sp)
                inner()
            }
        },
    )
}

@Composable
private fun SmallPill(label: String, onClick: () -> Unit, filled: Boolean = false, enabled: Boolean = true, icon: ImageVector? = null) {
    Box(
        Modifier
            .heightIn(min = 36.dp)
            .clip(MonoPillShape)
            .background(if (filled && enabled) KittyMono.White else KittyMono.Black)
            .border(1.dp, if (enabled) (if (filled) KittyMono.White else KittyMono.Ash) else KittyMono.Line, MonoPillShape)
            .spacePress { if (enabled) onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        val tint = when {
            !enabled -> KittyMono.Ash
            filled -> KittyMono.Black
            else -> KittyMono.White
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(label, style = KittyType.chip, color = tint)
        }
    }
}

/** A confirm step for actions that are hard to take back. */
@Composable
private fun ConfirmDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KittyMono.Coal,
        title = { Text(title, color = KittyMono.White, fontWeight = FontWeight.Bold) },
        text = { Text(body, color = KittyMono.Silver) },
        confirmButton = { TextButton(onClick = { onDismiss(); onConfirm() }) { ButtonLeadingIcon(Icons.Outlined.Check); Text(confirm, color = KittyMono.White) } },
        dismissButton = { TextButton(onClick = onDismiss) { ButtonLeadingIcon(Icons.Outlined.Close); Text("Cancel", color = KittyMono.Silver) } },
    )
}

/**
 * Moderation sheet for one comment or chat message (or just a user):
 * hide it, warn, time out, or ban. Every action needs the server to agree.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun StaffActionSheet(
    target: StaffTarget,
    accountApi: AccountApi,
    token: String,
    onDismiss: () -> Unit,
    onHidden: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var reason by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmBan by remember { mutableStateOf(false) }
    fun act(label: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            status = runCatching { block(); label }.getOrElse { it.message ?: "Failed" }
            busy = false
        }
    }
    val userPath = "/v1/admin/users/${target.userId}"
    val why = { JSONObject().put("reason", reason.trim()) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = KittyMono.Black, dragHandle = null) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("MODERATE", style = KittyType.label, color = KittyMono.Ash)
            Text("@${target.username}", style = KittyType.heading, color = KittyMono.White)
            val hidePath = when {
                target.commentId != null -> "/v1/admin/comments/${target.commentId}"
                target.chatId != null -> "/v1/admin/chat/${target.chatId}"
                else -> null
            }
            if (hidePath != null) {
                MonoWhitePill(
                    if (target.commentId != null) "Hide this comment" else "Hide this message",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    icon = Icons.Outlined.VisibilityOff,
                ) {
                    act("Hidden") {
                        accountApi.staffDelete(token, hidePath + "?reason=" + java.net.URLEncoder.encode(reason.trim(), "UTF-8"))
                        onHidden()
                    }
                }
            }
            StaffField(reason, { reason = it }, "Reason (shown to them for warnings)")
            Text("Time out", style = KittyType.chip, color = KittyMono.Silver)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TIMEOUT_PRESETS.forEach { (minutes, label) ->
                    SmallPill(label, enabled = !busy, onClick = {
                        act("Timed out for $label") { accountApi.staffPost(token, "$userPath/timeout", why().put("minutes", minutes)) }
                    }, icon = Icons.Outlined.Timer)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallPill("Warn", enabled = !busy && reason.isNotBlank(), onClick = {
                    act("Warning sent") { accountApi.staffPost(token, "$userPath/warn", why()) }
                }, icon = Icons.Outlined.WarningAmber)
                SmallPill("Ban", enabled = !busy && reason.isNotBlank(), onClick = { confirmBan = true }, icon = Icons.Outlined.Block)
                SmallPill("Lift timeout / ban", enabled = !busy, onClick = {
                    act("Lifted") { accountApi.staffPost(token, "$userPath/lift", why()) }
                }, icon = Icons.Outlined.LockOpen)
            }
            if (reason.isBlank()) {
                Text("Warn and ban need a reason.", style = KittyType.meta, color = KittyMono.Ash)
            }
            status?.let { Text(it, style = KittyType.meta.copy(fontSize = 13.sp), color = KittyMono.White) }
            Text(
                "Every action is logged with your account. Open Admin in Settings for the full history.",
                style = KittyType.meta,
                color = KittyMono.Ash,
            )
        }
    }
    if (confirmBan) {
        ConfirmDialog(
            title = "Ban @${target.username}?",
            body = "They can still sign in and watch, but cannot comment, chat, create rooms or edit their profile until lifted.",
            confirm = "Ban",
            onConfirm = { act("Banned") { accountApi.staffPost(token, "$userPath/ban", why()) } },
            onDismiss = { confirmBan = false },
        )
    }
}

// ——— Admin page ———

private class PendingConfirm(val title: String, val body: String, val action: suspend () -> Unit)

private fun ago(iso: String): String {
    val t = runCatching { java.time.Instant.parse(iso) }.getOrNull() ?: return iso.take(16)
    val s = java.time.Duration.between(t, java.time.Instant.now()).seconds
    return when {
        s < 0 -> "in " + formatUptime(-s)
        s < 60 -> "just now"
        else -> formatUptime(s) + " ago"
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(MonoCardShape)
            .border(1.dp, KittyMono.Line, MonoCardShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(value, color = KittyMono.White, fontWeight = FontWeight.Black, fontSize = 18.sp, maxLines = 1)
        Text(label, style = KittyType.meta, color = KittyMono.Ash, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TileGrid(tiles: List<Pair<String, String>>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = 3,
    ) {
        tiles.forEach { (v, l) -> StatTile(v, l, Modifier.weight(1f)) }
    }
}

@Composable
private fun AdminSection(title: String, content: @Composable () -> Unit) {
    MonoCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title.uppercase(), style = KittyType.label, color = KittyMono.Ash, modifier = Modifier.sectionHeading())
            content()
        }
    }
}

/** White bars, one per value; the last one brighter. */
@Composable
private fun MiniBars(values: List<Long>, label: String) {
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            if (values.isEmpty()) return@Canvas
            val gap = 2.dp.toPx()
            val w = ((size.width - gap * (values.size - 1)) / values.size).coerceAtLeast(1f)
            values.forEachIndexed { i, v ->
                val h = (v.toFloat() / max) * size.height
                drawRect(
                    color = if (i == values.lastIndex) KittyMono.White else KittyMono.Silver.copy(alpha = 0.55f),
                    topLeft = Offset(i * (w + gap), size.height - h.coerceAtLeast(1f)),
                    size = Size(w, h.coerceAtLeast(1f)),
                )
            }
        }
        Text(label, style = KittyType.meta, color = KittyMono.Ash)
    }
}

@Composable
private fun Sparkline(values: List<Long>, label: String) {
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            if (values.size < 2) return@Canvas
            val step = size.width / (values.size - 1)
            val path = Path()
            values.forEachIndexed { i, v ->
                val x = i * step
                val y = size.height - (v.toFloat() / max) * size.height
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, KittyMono.White, style = Stroke(1.5.dp.toPx()))
        }
        Text(label, style = KittyType.meta, color = KittyMono.Ash)
    }
}

@Composable
private fun KeyRow(key: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(key, style = KittyType.meta.copy(fontSize = 13.sp), color = KittyMono.Silver, modifier = Modifier.weight(1f))
        Text(value, style = KittyType.meta.copy(fontSize = 13.sp, fontFamily = FontFamily.Monospace), color = KittyMono.White)
    }
}

private fun JSONObject.n(key: String): Long = optLong(key)
private fun JSONObject.d(key: String): Double = optDouble(key, 0.0)
private fun ms(v: Double) = if (v >= 100) "${v.toLong()} ms" else "%.1f ms".format(java.util.Locale.ROOT, v)
private fun pct(v: Double) = "%.2f%%".format(java.util.Locale.ROOT, v * 100)

@Composable
private fun OverviewTab(o: AdminOverviewDto) {
    val db = o.db
    val api = o.api
    val sys = o.system
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AdminSection("Health") {
            TileGrid(
                listOf(
                    ms(db.d("db_ping_ms")) to "DB ping",
                    ms(api.d("latency_p95_ms")) to "API p95",
                    pct(api.d("error_rate_1h")) to "5xx, 1 h",
                    formatUptime(api.n("uptime_s")) to "uptime",
                    "${api.n("requests_5m")}" to "requests, 5 min",
                    "${api.n("requests_1h")}" to "requests, 1 h",
                ),
            )
            Sparkline(o.perMinute.map { it.first }, "Requests per minute, last hour")
            KeyRow("Latency p50 / p99 / avg", "${ms(api.d("latency_p50_ms"))} · ${ms(api.d("latency_p99_ms"))} · ${ms(api.d("latency_avg_ms"))}")
            KeyRow("4xx / 5xx, 1 h", "${api.n("errors_4xx_1h")} / ${api.n("errors_5xx_1h")}")
        }
        AdminSection("Users") {
            TileGrid(
                listOf(
                    "${db.n("users_total")}" to "accounts",
                    "${db.n("users_active_24h")}" to "active 24 h",
                    "${db.n("users_active_7d")}" to "active 7 d",
                    "${db.n("users_new_24h")}" to "new 24 h",
                    "${db.n("users_new_7d")}" to "new 7 d",
                    "${db.n("users_new_30d")}" to "new 30 d",
                    "${db.n("users_2fa")}" to "with 2FA",
                    "${db.n("sessions_active")}" to "sessions",
                    "${db.n("installs_active_24h")}/${db.n("installs_total")}" to "installs 24 h",
                ),
            )
            MiniBars(o.signups.map { it.second }, "Sign-ups per day, last 30 days (UTC)")
        }
        AdminSection("Community") {
            TileGrid(
                listOf(
                    "${db.n("comments_24h")}" to "comments 24 h",
                    "${db.n("chat_24h")}" to "chat 24 h",
                    "${db.n("reports_open")}" to "open reports",
                    "${db.n("bans_active")}" to "banned",
                    "${db.n("timeouts_active")}" to "timed out",
                    "${db.n("xp_events_24h")}" to "XP events 24 h",
                ),
            )
        }
        AdminSection("Pairing and push") {
            KeyRow("TV pairings pending", "${db.n("pairings_pending")}")
            KeyRow("Approved, 7 days", "${db.n("pairings_approved_7d")}")
            KeyRow("All pairings", "${db.n("pairings_total")}")
            KeyRow("Push endpoints", "${db.n("push_tokens")}")
            KeyRow("Push sent, 24 h", "${db.n("push_sent_24h")}")
            KeyRow("Server push", if (sys.optBoolean("push_enabled")) "on" else "off")
            KeyRow("ntfy server", if (sys.optBoolean("ntfy_configured")) "configured" else "not set")
            KeyRow("GIF search", if (sys.optBoolean("gifs_enabled")) "on" else "off")
        }
        AdminSection("Database") {
            KeyRow("Size", formatBytes(db.n("db_bytes")))
            KeyRow("Pool in use / idle / total", "${db.n("pool_in_use")} / ${db.n("pool_idle")} / ${db.n("pool_total")}")
            o.tables.take(20).forEach { t -> KeyRow(t.name, "${"%,d".format(t.rows)} · ${formatBytes(t.bytes)}") }
        }
        AdminSection("Service") {
            KeyRow("Heap / reserved", "${formatBytes(sys.n("heap_bytes"))} / ${formatBytes(sys.n("sys_bytes"))}")
            KeyRow("Goroutines", "${sys.n("goroutines")}")
            KeyRow("Live chat sockets", "${sys.n("chat_clients")}")
            KeyRow("Disk free", "${formatBytes(sys.n("disk_free_bytes"))} of ${formatBytes(sys.n("disk_total_bytes"))}")
            if (sys.has("backup_disk_free_bytes")) KeyRow("Backup disk free", formatBytes(sys.n("backup_disk_free_bytes")))
            KeyRow("Runtime", "${sys.optString("go_version")} · ${sys.n("cpus")} CPU")
        }
        o.backups?.let { b ->
            AdminSection("Backups") {
                b.keys().asSequence().sorted().forEach { k ->
                    val v = b.opt(k)
                    if (v !is JSONObject && v !is org.json.JSONArray) KeyRow(k.replace('_', ' '), v?.toString().orEmpty().take(40))
                }
            }
        }
        if (o.slowest.isNotEmpty()) {
            AdminSection("Slowest routes") {
                o.slowest.forEach { r -> KeyRow(r.route, "${ms(r.avgMs)} · ${r.requests}× · ${r.errors} err") }
            }
        }
        AdminSection("Recent server errors") {
            if (o.errors.isEmpty()) {
                Text("None since the last restart.", style = KittyType.meta, color = KittyMono.Silver)
            }
            o.errors.take(15).forEach { e ->
                KeyRow("${e.method} ${e.route}", "${e.status}${if (e.note.isNotBlank()) " ${e.note}" else ""} · ${ago(e.at)}")
            }
        }
        Text("Updated ${ago(o.generatedAt)} · refreshes every 30 s", style = KittyType.meta, color = KittyMono.Ash)
    }
}

@Composable
private fun UserRow(u: AdminUserDto, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MonoCardShape)
            .border(1.dp, KittyMono.Line, MonoCardShape)
            .spacePress(onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfileMark(imageUrl = u.avatarUrl, size = 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(u.username, color = KittyMono.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(6.dp))
                RoleTags(u.level, u.staffRole)
            }
            Text(
                listOfNotNull(
                    "#${u.id}", u.emailMasked, "seen ${ago(u.lastSeenAt)}",
                    "banned".takeIf { u.banned }, "timed out".takeIf { u.timedOut },
                ).joinToString(" · "),
                style = KittyType.meta,
                color = if (u.banned || u.timedOut) KittyMono.White else KittyMono.Ash,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserDetail(
    detail: AdminUserDetail,
    myRole: String?,
    accountApi: AccountApi,
    token: String,
    onChanged: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val u = detail.user
    val admin = myRole == "admin"
    var reason by remember(u.id) { mutableStateOf("") }
    var xpText by remember(u.id) { mutableStateOf("") }
    var status by remember(u.id) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<PendingConfirm?>(null) }
    val path = "/v1/admin/users/${u.id}"
    fun act(label: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            status = runCatching { block(); onChanged(); label }.getOrElse { it.message ?: "Failed" }
            busy = false
        }
    }
    val why = { JSONObject().put("reason", reason.trim()) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SmallPill("All users", onClick = onBack, icon = Icons.AutoMirrored.Outlined.ArrowBack)
        MonoCard {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProfileMark(imageUrl = u.avatarUrl, size = 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(u.username, style = KittyType.heading, color = KittyMono.White)
                        RoleTags(u.level, u.staffRole, showName = true)
                    }
                }
                KeyRow("Account", "#${u.id}")
                KeyRow("Email", u.emailMasked)
                KeyRow("Joined", u.createdAt.take(10))
                KeyRow("Last seen", ago(u.lastSeenAt))
                KeyRow("XP / level", "${"%,d".format(detail.level.xp)} · ${detail.level.level}")
                KeyRow("Episodes / series / comments", "${detail.level.episodes} / ${detail.level.completed} / ${detail.level.comments}")
                KeyRow("Roles", detail.roles.joinToString().ifBlank { "none" })
                val st = detail.standing
                KeyRow(
                    "Standing",
                    when {
                        st.banned -> "banned · ${st.banReason.orEmpty()}"
                        st.timeoutUntil != null -> "timed out until ${st.timeoutUntil.take(16).replace('T', ' ')} UTC"
                        else -> "clear"
                    },
                )
            }
        }
        val staffTarget = LevelRules.staffRank(u.staffRole) >= LevelRules.staffRank(myRole)
        AdminSection("Moderate") {
            if (staffTarget) {
                Text("Staff of your rank or higher cannot be moderated here.", style = KittyType.meta, color = KittyMono.Silver)
            }
            StaffField(reason, { reason = it }, "Reason")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TIMEOUT_PRESETS.forEach { (minutes, label) ->
                    SmallPill("Time out $label", enabled = !busy && !staffTarget, onClick = {
                        act("Timed out for $label") { accountApi.staffPost(token, "$path/timeout", why().put("minutes", minutes)) }
                    }, icon = Icons.Outlined.Timer)
                }
                SmallPill("Warn", enabled = !busy && !staffTarget && reason.isNotBlank(), onClick = {
                    act("Warning sent") { accountApi.staffPost(token, "$path/warn", why()) }
                }, icon = Icons.Outlined.WarningAmber)
                SmallPill("Ban", enabled = !busy && !staffTarget && reason.isNotBlank(), onClick = {
                    confirm = PendingConfirm(
                        title = "Ban ${u.username}?",
                        body = "Posting, chat, rooms and profile edits stop until lifted.",
                        action = { accountApi.staffPost(token, "$path/ban", why()) },
                    )
                }, icon = Icons.Outlined.Block)
                SmallPill("Lift timeout / ban", filled = true, enabled = !busy && (detail.standing.limited), onClick = {
                    act("Lifted") { accountApi.staffPost(token, "$path/lift", why()) }
                }, icon = Icons.Outlined.LockOpen)
            }
        }
        if (admin) {
            AdminSection("XP and roles") {
                StaffField(xpText, { v -> xpText = v.filter { it.isDigit() || it == '-' }.take(8) }, "XP change, e.g. 500 or -200", numeric = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val delta = xpText.toLongOrNull()
                    SmallPill("Apply XP", enabled = !busy && delta != null && delta != 0L && reason.isNotBlank(), onClick = {
                        act("XP changed") { accountApi.staffPost(token, "$path/xp", why().put("delta", delta ?: 0L)) }
                    }, icon = Icons.Outlined.Bolt)
                    SmallPill("Reset XP", enabled = !busy && reason.isNotBlank(), onClick = {
                        confirm = PendingConfirm(
                            title = "Reset ${u.username}'s XP?",
                            body = "XP goes to 0 and level badges are removed. Activity counts stay.",
                            action = { accountApi.staffPost(token, "$path/xp", why().put("reset", true)) },
                        )
                    }, icon = Icons.Outlined.RestartAlt)
                    // Moderator only: the admin role is fixed to one account on the server.
                    if ("admin" !in detail.roles) {
                        val has = "moderator" in detail.roles
                        SmallPill(if (has) "Remove moderator" else "Make moderator", enabled = !busy, onClick = {
                            confirm = PendingConfirm(
                                title = if (has) "Remove moderator from ${u.username}?" else "Make ${u.username} moderator?",
                                body = "Moderators can warn, time out, ban and hide posts.",
                                action = { accountApi.staffPost(token, "$path/roles", why().put("role", "moderator").put("grant", !has)) },
                            )
                        }, icon = if (has) Icons.Outlined.PersonRemove else Icons.Outlined.PersonAdd)
                    }
                }
                Text("XP changes need a reason and are written to the XP ledger and the audit log.", style = KittyType.meta, color = KittyMono.Ash)
            }
        }
        status?.let { Text(it, style = KittyType.meta.copy(fontSize = 13.sp), color = KittyMono.White) }
        AdminSection("Sanctions · ${detail.sanctions.size}") {
            if (detail.sanctions.isEmpty()) Text("None.", style = KittyType.meta, color = KittyMono.Silver)
            detail.sanctions.forEach { x ->
                KeyRow(
                    "${x.kind}${if (x.revokedAt != null) " (lifted)" else ""} · ${x.reason.take(40)}",
                    "${x.createdBy ?: "?"} · ${ago(x.createdAt)}",
                )
            }
        }
        AdminSection("Recent comments") {
            if (detail.comments.isEmpty()) Text("None.", style = KittyType.meta, color = KittyMono.Silver)
            detail.comments.forEach { c ->
                StaffCommentRow(c, busy) { hide ->
                    act(if (hide) "Comment hidden" else "Comment restored") {
                        if (hide) accountApi.staffDelete(token, "/v1/admin/comments/${c.id}")
                        else accountApi.staffPost(token, "/v1/admin/comments/${c.id}/restore")
                    }
                }
            }
        }
        AdminSection("Recent chat") {
            if (detail.chat.isEmpty()) Text("None.", style = KittyType.meta, color = KittyMono.Silver)
            detail.chat.forEach { m ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(m.body.ifBlank { "GIF" }, color = if (m.hidden) KittyMono.Ash else KittyMono.White, fontSize = 13.sp, maxLines = 3)
                        Text("${m.roomId} · ${ago(m.createdAt)}${if (m.hidden) " · hidden" else ""}", style = KittyType.meta, color = KittyMono.Ash)
                    }
                    if (!m.hidden) SmallPill("Hide", enabled = !busy, onClick = {
                        act("Message hidden") { accountApi.staffDelete(token, "/v1/admin/chat/${m.id}") }
                    }, icon = Icons.Outlined.VisibilityOff)
                }
            }
        }
        if (detail.audit.isNotEmpty()) {
            AdminSection("Staff history") { detail.audit.forEach { AuditRow(it) } }
        }
    }
    confirm?.let { c ->
        ConfirmDialog(c.title, c.body, "Confirm", onConfirm = { act("Done") { c.action() } }, onDismiss = { confirm = null })
    }
}

@Composable
private fun StaffCommentRow(c: StaffCommentDto, busy: Boolean, onToggle: (hide: Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(c.body.ifBlank { "GIF" }, color = if (c.hidden) KittyMono.Ash else KittyMono.White, fontSize = 13.sp, maxLines = 4)
            Text(
                listOfNotNull(
                    c.username?.let { "@$it" },
                    "title ${c.anilistId}" + (c.episode?.let { " · ep $it" } ?: ""),
                    "${c.likes} likes",
                    "${c.reports} reports".takeIf { c.reports > 0 },
                    c.reasons.takeIf { it.isNotEmpty() }?.joinToString("/"),
                    ago(c.createdAt),
                    "hidden".takeIf { c.hidden },
                ).joinToString(" · "),
                style = KittyType.meta,
                color = KittyMono.Ash,
            )
        }
        Spacer(Modifier.width(8.dp))
        SmallPill(if (c.hidden) "Restore" else "Hide", enabled = !busy, onClick = { onToggle(!c.hidden) }, icon = if (c.hidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff)
    }
}

@Composable
private fun AuditRow(e: AuditDto) {
    Column(Modifier.padding(vertical = 2.dp)) {
        Text(
            "${e.actor} · ${e.action.replace('_', ' ')}" + (e.targetUsername ?: e.target.takeIf { it.isNotBlank() })?.let { " · $it" }.orEmpty(),
            color = KittyMono.White,
            fontSize = 13.sp,
        )
        Text(
            listOf(ago(e.createdAt), e.detail).filter { it.isNotBlank() }.joinToString(" · "),
            style = KittyType.meta,
            color = KittyMono.Ash,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Admin page in Settings. Tabs depend on the role the server reports:
 * moderators get Users and Reports; admins also get Overview and Audit.
 */
@Composable
internal fun AdminPage(accountApi: AccountApi, token: String, myRole: String?, onBack: () -> Unit) {
    val admin = myRole == "admin"
    val tabs = buildList {
        if (admin) add("Overview")
        add("Users")
        add("Reports")
        if (admin) add("Audit")
    }
    var tab by rememberSaveable { mutableStateOf(tabs.first()) }
    var error by remember { mutableStateOf<String?>(null) }
    var overview by remember { mutableStateOf<AdminOverviewDto?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var users by remember { mutableStateOf<List<AdminUserDto>>(emptyList()) }
    var openUser by remember { mutableStateOf<Long?>(null) }
    var detail by remember { mutableStateOf<AdminUserDetail?>(null) }
    var reports by remember { mutableStateOf<List<StaffCommentDto>>(emptyList()) }
    var audit by remember { mutableStateOf<List<AuditDto>>(emptyList()) }
    var tick by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    suspend fun <T> load(block: suspend () -> T): T? =
        runCatching { block() }.onSuccess { error = null }.onFailure { error = it.message ?: "Failed" }.getOrNull()

    LaunchedEffect(tab, tick) {
        when (tab) {
            "Overview" -> {
                while (true) {
                    load { parseAdminOverview(accountApi.staffGet(token, "/v1/admin/overview")) }?.let { overview = it }
                    delay(30_000)
                }
            }
            "Reports" -> {
                load { parseReports(accountApi.staffGet(token, "/v1/admin/reports")) }?.let { reports = it }
            }
            "Audit" -> {
                load { parseAuditList(accountApi.staffGet(token, "/v1/admin/audit")) }?.let { audit = it }
            }
            else -> Unit
        }
    }
    LaunchedEffect(query, tab) {
        if (tab != "Users") return@LaunchedEffect
        delay(350)
        val q = java.net.URLEncoder.encode(query.trim(), "UTF-8")
        load { parseAdminUsers(accountApi.staffGet(token, "/v1/admin/users?q=$q")) }?.let { users = it }
    }
    LaunchedEffect(openUser, tick) {
        val id = openUser ?: return@LaunchedEffect
        load { parseAdminDetail(accountApi.staffGet(token, "/v1/admin/users/$id")) }?.let { detail = it }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SpacePageHeader(
            title = "Admin",
            subtitle = if (admin) "Health, users and moderation. Every action is logged." else "Moderation. Every action is logged.",
            onBack = onBack,
            eyebrow = LevelRules.staffFor(myRole)?.name?.uppercase() ?: "STAFF",
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tabs.forEach { t ->
                SpaceChip(t, selected = t == tab) {
                    tab = t
                    if (t != "Users") openUser = null
                }
            }
            SpaceChip("Refresh", selected = false) { tick++ }
        }
        error?.let { Text(it, style = KittyType.meta.copy(fontSize = 13.sp), color = KittyMono.White) }
        when (tab) {
            "Overview" -> {
                val o = overview
                if (o != null) OverviewTab(o) else Text("Loading…", color = KittyMono.Silver)
            }
            "Users" -> {
                val d = detail
                if (openUser != null && d != null && d.user.id == openUser) {
                    UserDetail(d, myRole, accountApi, token, onChanged = { tick++ }, onBack = { openUser = null; detail = null })
                } else {
                    StaffField(query, { query = it }, "Username, #id or exact email")
                    if (users.isEmpty()) {
                        Text(
                            if (query.isBlank()) {
                                "No users found."
                            } else {
                                "No users match \"${query.trim()}\"."
                            },
                            style = KittyType.meta,
                            color = KittyMono.Silver,
                        )
                    }
                    users.forEach { u -> UserRow(u) { openUser = u.id } }
                }
            }
            "Reports" -> {
                if (reports.isEmpty()) Text("No open reports.", style = KittyType.meta, color = KittyMono.Silver)
                reports.forEach { c ->
                    MonoCard {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            StaffCommentRow(c, busy = false) { hide ->
                                scope.launch {
                                    load {
                                        if (hide) accountApi.staffDelete(token, "/v1/admin/comments/${c.id}")
                                        else accountApi.staffPost(token, "/v1/admin/comments/${c.id}/restore")
                                    }
                                    tick++
                                }
                            }
                            c.userId?.let { uid ->
                                SmallPill("Open @${c.username ?: uid}", onClick = {
                                    tab = "Users"
                                    openUser = uid
                                }, icon = Icons.Outlined.Person)
                            }
                        }
                    }
                }
            }
            "Audit" -> {
                if (audit.isEmpty()) Text("Nothing logged yet.", style = KittyType.meta, color = KittyMono.Silver)
                MonoCard { Column(Modifier.padding(12.dp)) { audit.forEach { AuditRow(it) } } }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
