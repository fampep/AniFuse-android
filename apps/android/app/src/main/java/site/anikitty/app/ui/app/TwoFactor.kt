// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import kotlinx.coroutines.launch
import site.anikitty.app.R
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.AccountUser
import site.anikitty.app.data.account.TwoFactorSetupDto
import site.anikitty.app.data.account.TwoFactorStatusDto
import site.anikitty.app.data.account.groupSetupKey
import site.anikitty.app.data.account.otpDigits
import site.anikitty.app.ui.components.KittySwitch
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.kittySheetIn
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.userFailure

// Two-factor screens: strict black and white on #080808, #292929 hairlines
// with 6dp corners, white pills. The QR code is drawn on the phone from the
// otpauth URI with ZXing; nothing leaves the device except the API calls.

private val Hairline6 = RoundedCornerShape(6.dp)
private val PillShape = RoundedCornerShape(999.dp)

// ── pure helpers (unit tested) ──

/** QR modules for [text] (true = dark), error correction M, no quiet zone. */
internal fun qrModules(text: String): Array<BooleanArray> {
    val matrix = Encoder.encode(text, ErrorCorrectionLevel.M, mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")).matrix
    return Array(matrix.height) { y -> BooleanArray(matrix.width) { x -> matrix.get(x, y).toInt() == 1 } }
}

/** The text file "Save" writes: header plus one code per line. */
internal fun backupCodesText(codes: List<String>, account: String?): String = buildString {
    append("AniFuse backup codes")
    if (!account.isNullOrBlank()) append(" for ").append(account)
    append("\nEach code works once. Store them somewhere safe.\n\n")
    codes.forEach { append(it).append('\n') }
}

// ── building blocks ──

@Composable
private fun WhitePill(label: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(PillShape)
            .background(if (enabled) KittyMono.White else KittyMono.Graphite)
            .spacePress { if (enabled) onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (enabled) KittyMono.Black else KittyMono.Ash, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun OutlinePill(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(PillShape)
            .border(1.dp, KittyMono.Ash, PillShape)
            .spacePress(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = KittyMono.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun GreyLink(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = KittyMono.Silver,
        fontSize = 14.sp,
        modifier = Modifier
            .clip(PillShape)
            .spacePress(onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

@Composable
private fun SubHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier.size(48.dp).clip(PillShape).spacePress(onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = KittyMono.White)
        }
        Text(title, color = KittyMono.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Six code boxes over one hidden field, so typing, paste and keyboard
 * suggestions all land here. Filled boxes are white with black digits; the
 * next box shows a white cursor.
 */
@Composable
internal fun OtpBoxes(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    length: Int = 6,
    autoFocus: Boolean = true,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(autoFocus) { if (autoFocus) runCatching { focus.requestFocus() } }
    BasicTextField(
        value = value,
        onValueChange = { onValueChange(otpDigits(it, length)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        textStyle = TextStyle(color = Color.Transparent),
        cursorBrush = SolidColor(Color.Transparent),
        modifier = modifier.focusRequester(focus),
        decorationBox = { inner ->
            Box {
                Box(Modifier.size(1.dp)) { inner() }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(length) { i ->
                        val digit = value.getOrNull(i)
                        val current = i == value.length
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(52.dp)
                                .clip(Hairline6)
                                .background(if (digit != null) KittyMono.White else KittyMono.Coal)
                                .border(1.dp, if (digit != null) KittyMono.White else KittyMono.Line, Hairline6),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                digit != null -> Text(digit.toString(), color = KittyMono.Black, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                                current -> Box(Modifier.width(2.dp).height(24.dp).background(KittyMono.White))
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun HairlineField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    password: Boolean = false,
    mono: Boolean = false,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else KeyboardType.Ascii),
        textStyle = TextStyle(color = KittyMono.White, fontSize = 16.sp, fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default),
        cursorBrush = SolidColor(KittyMono.White),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(Hairline6)
                    .background(KittyMono.Coal)
                    .border(1.dp, KittyMono.Line, Hairline6)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
            ) {
                if (value.isEmpty()) Text(placeholder, color = KittyMono.Ash, fontSize = 16.sp)
                inner()
            }
        },
    )
}

@Composable
private fun QrSquare(uri: String) {
    val modules = remember(uri) { runCatching { qrModules(uri) }.getOrNull() }
    Box(
        modifier = Modifier
            .size(212.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .padding(16.dp),
    ) {
        if (modules != null) {
            Canvas(Modifier.fillMaxSize()) {
                val n = modules.size
                val cell = size.minDimension / n
                for (y in 0 until n) for (x in 0 until n) {
                    if (modules[y][x]) {
                        drawRect(Color.Black, topLeft = Offset(x * cell, y * cell), size = Size(cell + 0.5f, cell + 0.5f))
                    }
                }
            }
        }
    }
}

// ── 3. sign-in code ──

/**
 * Second sign-in step for accounts with two-factor on. Full screen over
 * whatever started the sign-in; [onSignedIn] gets the new session.
 */
@Composable
internal fun TwoFactorLoginDialog(
    accountApi: AccountApi,
    challengeToken: String,
    onSignedIn: suspend (token: String, user: AccountUser) -> Unit,
    onCancel: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var backupMode by remember { mutableStateOf(false) }
    var backup by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun submit() {
        val value = if (backupMode) backup.trim() else code
        if (busy || (!backupMode && value.length < 6) || (backupMode && value.length < 8)) return
        busy = true
        error = null
        scope.launch {
            runCatchingCancellable {
                val (token, user) = accountApi.loginTwoFactor(challengeToken, value, backup = backupMode)
                onSignedIn(token, user)
            }.onFailure {
                error = userFailure(it, "Sign-in failed")
                code = ""
            }
            busy = false
        }
    }
    LaunchedEffect(code) { if (!backupMode && code.length == 6) submit() }
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .kittySheetIn()
                .fillMaxSize()
                .background(KittyMono.Black)
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth()) { SubHeader("", onCancel) }
            Spacer(Modifier.height(40.dp))
            Icon(
                painterResource(R.drawable.ic_launcher_monochrome),
                contentDescription = "AniFuse",
                tint = KittyMono.White,
                modifier = Modifier.size(96.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                if (backupMode) "Enter a backup code" else "Enter your code",
                color = KittyMono.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (backupMode) "Each backup code works once." else "Open your authenticator app.",
                color = KittyMono.Silver,
                fontSize = 15.sp,
            )
            Spacer(Modifier.height(28.dp))
            if (backupMode) {
                HairlineField(backup, { backup = it.take(24) }, "xxxxx-xxxxx", mono = true)
            } else {
                OtpBoxes(code, { code = it })
            }
            error?.let {
                Spacer(Modifier.height(14.dp))
                Text(it, color = KittyMono.Silver, style = KittyType.caption, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.weight(1f))
            WhitePill(
                if (busy) "Checking…" else "Continue",
                enabled = !busy && if (backupMode) backup.trim().length >= 8 else code.length == 6,
                modifier = Modifier.fillMaxWidth(),
            ) { submit() }
            Spacer(Modifier.height(8.dp))
            GreyLink(if (backupMode) "Use your authenticator app" else "Use a backup code") {
                backupMode = !backupMode
                error = null
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ── 1. account security, 2. setup, 4. backup codes ──

private enum class SecurityFlow { Home, Setup, Backup, Disable, NewCodes, Password }

/**
 * Settings → Account security: the anime banner (the page's only colour),
 * then one hairline card with Two-factor authentication, Password, Devices.
 */
@Composable
internal fun AccountSecurityPage(
    accountStore: AccountStore,
    accountApi: AccountApi,
    bannerUrl: String?,
    onOpenDevices: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var status by remember { mutableStateOf<TwoFactorStatusDto?>(null) }
    var flow by remember { mutableStateOf(SecurityFlow.Home) }
    var setup by remember { mutableStateOf<TwoFactorSetupDto?>(null) }
    var codes by remember { mutableStateOf<List<String>>(emptyList()) }
    var note by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    val token = accountStore.sessionToken
    LaunchedEffect(token, reload) {
        if (token.isNullOrBlank()) return@LaunchedEffect
        status = runCatchingCancellable { accountApi.twoFactorStatus(token) }.getOrNull()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when (flow) {
            SecurityFlow.Home -> {
                SubHeader("Account security", onBack)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(2.4f)
                        .clip(Hairline6)
                        .background(KittyMono.Coal),
                ) {
                    if (!bannerUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = bannerUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(Hairline6)
                        .border(1.dp, KittyMono.Line, Hairline6),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Two-factor authentication", color = KittyMono.White, fontSize = 16.sp)
                            Text(
                                status?.let { s ->
                                    if (s.enabled) "On, authenticator app" else "Use any authenticator app"
                                } ?: "Use any authenticator app",
                                color = KittyMono.Silver,
                                style = KittyType.caption,
                            )
                        }
                        KittySwitch(
                            checked = status?.enabled == true,
                            enabled = status != null && !token.isNullOrBlank(),
                            onCheckedChange = { on ->
                                val t = token ?: return@KittySwitch
                                note = null
                                if (on) {
                                    scope.launch {
                                        runCatchingCancellable { accountApi.setupTwoFactor(t) }
                                            .onSuccess { setup = it; flow = SecurityFlow.Setup }
                                            .onFailure { note = userFailure(it, "Could not start setup") }
                                    }
                                } else {
                                    flow = SecurityFlow.Disable
                                }
                            },
                        )
                    }
                    if (status?.enabled == true) {
                        SecurityRow("Backup codes", "${status?.backupCodesLeft ?: 0} of 10 left") { flow = SecurityFlow.NewCodes }
                    }
                    SecurityRow("Password", null) { flow = SecurityFlow.Password }
                    SecurityRow("Devices", null, onOpenDevices)
                }
                note?.let { Text(it, color = KittyMono.Silver, style = KittyType.caption) }
                CrashReportsCard()
            }
            SecurityFlow.Setup -> {
                val s = setup
                if (s == null) {
                    LaunchedEffect(Unit) { flow = SecurityFlow.Home }
                } else {
                    var code by remember { mutableStateOf("") }
                    var busy by remember { mutableStateOf(false) }
                    var error by remember { mutableStateOf<String?>(null) }
                    val clipboard = LocalClipboardManager.current
                    SubHeader("Scan with your authenticator") { flow = SecurityFlow.Home }
                    Text(
                        "Works with Proton Authenticator, Aegis or any TOTP app.",
                        color = KittyMono.Silver,
                        style = KittyType.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { QrSquare(s.otpauthUri) }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(Hairline6)
                            .border(1.dp, KittyMono.Line, Hairline6)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Setup key", color = KittyMono.Silver, style = KittyType.caption)
                            Text(groupSetupKey(s.secret), color = KittyMono.White, fontSize = 15.sp, fontFamily = FontFamily.Monospace)
                        }
                        Box(
                            Modifier.size(48.dp).clip(PillShape).spacePress {
                                clipboard.setText(AnnotatedString(s.secret))
                                error = "Setup key copied"
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy setup key", tint = KittyMono.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { OtpBoxes(code, { code = it }) }
                    error?.let { Text(it, color = KittyMono.Silver, style = KittyType.caption) }
                    WhitePill(if (busy) "Checking…" else "Verify", enabled = code.length == 6 && !busy, modifier = Modifier.fillMaxWidth()) {
                        val t = token ?: return@WhitePill
                        busy = true
                        scope.launch {
                            runCatchingCancellable { accountApi.confirmTwoFactor(t, code) }
                                .onSuccess { codes = it; setup = null; flow = SecurityFlow.Backup }
                                .onFailure { error = userFailure(it, "That code did not match"); code = "" }
                            busy = false
                        }
                    }
                }
            }
            SecurityFlow.Backup -> BackupCodesView(context, codes, accountStore.username) {
                codes = emptyList()
                flow = SecurityFlow.Home
                reload++
            }
            SecurityFlow.Disable, SecurityFlow.NewCodes -> {
                val disabling = flow == SecurityFlow.Disable
                var password by remember { mutableStateOf("") }
                var code by remember { mutableStateOf("") }
                var busy by remember { mutableStateOf(false) }
                var error by remember { mutableStateOf<String?>(null) }
                SubHeader(if (disabling) "Turn off two-factor" else "New backup codes") { flow = SecurityFlow.Home }
                Text(
                    if (disabling) "Enter your password and a code from your authenticator app or a backup code."
                    else "Enter a code from your authenticator app. Your old backup codes stop working.",
                    color = KittyMono.Silver,
                    style = KittyType.bodySmall,
                )
                if (disabling) HairlineField(password, { password = it }, "Password", password = true)
                HairlineField(code, { code = it.take(24) }, "6-digit code or backup code", mono = true)
                error?.let { Text(it, color = KittyMono.Silver, style = KittyType.caption) }
                WhitePill(
                    when {
                        busy -> "Checking…"
                        disabling -> "Turn off"
                        else -> "Make new codes"
                    },
                    enabled = !busy && code.isNotBlank() && (!disabling || password.isNotEmpty()),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val t = token ?: return@WhitePill
                    busy = true
                    scope.launch {
                        runCatchingCancellable {
                            if (disabling) {
                                accountApi.disableTwoFactor(t, password, code)
                                flow = SecurityFlow.Home
                                note = "Two-factor is off"
                                reload++
                            } else {
                                codes = accountApi.regenerateBackupCodes(t, code)
                                flow = SecurityFlow.Backup
                            }
                        }.onFailure { error = userFailure(it, "That did not work") }
                        busy = false
                    }
                }
            }
            SecurityFlow.Password -> {
                var current by remember { mutableStateOf("") }
                var next by remember { mutableStateOf("") }
                var busy by remember { mutableStateOf(false) }
                var error by remember { mutableStateOf<String?>(null) }
                SubHeader("Password") { flow = SecurityFlow.Home }
                Text(
                    "Changing it signs every other device out. Two-factor stays on.",
                    color = KittyMono.Silver,
                    style = KittyType.bodySmall,
                )
                HairlineField(current, { current = it }, "Current password", password = true)
                HairlineField(next, { next = it }, "New password (10+ characters)", password = true)
                error?.let { Text(it, color = KittyMono.Silver, style = KittyType.caption) }
                WhitePill(if (busy) "Saving…" else "Change password", enabled = !busy && current.isNotEmpty() && next.length >= 10, modifier = Modifier.fillMaxWidth()) {
                    val t = token ?: return@WhitePill
                    busy = true
                    scope.launch {
                        runCatchingCancellable {
                            val (fresh, user) = accountApi.changePassword(t, current, next)
                            // The server rotated the session; keep this device signed in.
                            accountStore.saveSession(fresh, user)
                        }.onSuccess {
                            flow = SecurityFlow.Home
                            note = "Password changed. Other devices were signed out."
                        }.onFailure { error = userFailure(it, "Could not change the password") }
                        busy = false
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SecurityRow(title: String, subtitle: String?, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.Line))
        Column(
            Modifier
                .fillMaxWidth()
                .spacePress(onClick)
                .padding(horizontal = 14.dp, vertical = 16.dp),
        ) {
            Text(title, color = KittyMono.White, fontSize = 16.sp)
            if (subtitle != null) Text(subtitle, color = KittyMono.Silver, style = KittyType.caption)
        }
    }
}

@Composable
private fun BackupCodesView(context: Context, codes: List<String>, account: String?, onDone: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var note by remember { mutableStateOf<String?>(null) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        note = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(backupCodesText(codes, account).toByteArray()) }
            "Saved"
        }.getOrElse { "Could not save the file" }
    }
    SubHeader("Backup codes", onDone)
    Text("Each code works once. Store them somewhere safe.", color = KittyMono.Silver, style = KittyType.bodySmall)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(Hairline6)
            .border(1.dp, KittyMono.Line, Hairline6)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        codes.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth()) {
                pair.forEach { c ->
                    Text(c, color = KittyMono.White, fontSize = 16.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinePill("Copy", Modifier.weight(1f)) {
                clipboard.setText(AnnotatedString(codes.joinToString("\n")))
                note = "Copied"
            }
            WhitePill("Save", modifier = Modifier.weight(1f).height(44.dp)) { saver.launch("anifuse-backup-codes.txt") }
        }
    }
    note?.let { Text(it, color = KittyMono.Silver, style = KittyType.caption) }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { GreyLink("Done", onDone) }
}
