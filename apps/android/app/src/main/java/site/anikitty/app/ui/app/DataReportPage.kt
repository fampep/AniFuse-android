// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import site.anikitty.app.ui.components.ButtonLeadingIcon
import site.anikitty.app.ui.components.KittySwitch
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import site.anikitty.app.AnikittyApp
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.anifuse.AnifuseApiStore
import site.anikitty.app.data.anilist.AniListAuthStore
import site.anikitty.app.data.report.AppDataReport
import site.anikitty.app.data.report.SetupPreset
import site.anikitty.app.data.report.applySetupPreset
import site.anikitty.app.data.report.collectAppDataReport
import site.anikitty.app.data.report.exportSettingsJson
import site.anikitty.app.data.report.importSettingsJson
import site.anikitty.app.data.servers.ServerCatalog
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.userFailure

/**
 * Data report — one screen that shows everything the app actually stores
 * (account, sources, extension toggles, library counts, player defaults,
 * appearance) and lets the whole setup be copied, exported and restored in one
 * tap. No hunting through settings pages to configure the app again.
 */
@Composable
internal fun DataReportSettings(
    catalog: ServerCatalog,
    apiStore: AnifuseApiStore,
    homeLayout: HomeLayoutStore,
    accountStore: AccountStore?,
    aniListAuth: AniListAuthStore,
) {
    val context = LocalContext.current
    val palette = LocalKittyPalette.current
    val scope = rememberCoroutineScope()
    val database = remember(context) {
        (context.applicationContext as? AnikittyApp)?.database
    }
    var report by remember { mutableStateOf<AppDataReport?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(tick) {
        if (database == null) return@LaunchedEffect
        busy = true
        report = withContext(Dispatchers.IO) {
            runCatchingCancellable {
                collectAppDataReport(
                    context = context,
                    catalog = catalog,
                    database = database,
                    apiStore = apiStore,
                    homeLayout = homeLayout,
                    accountStore = accountStore,
                    aniListAuth = aniListAuth,
                )
            }.getOrNull()
        }
        busy = false
    }

    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val payload = withContext(Dispatchers.IO) {
                runCatching {
                    exportSettingsJson(context, catalog, apiStore, homeLayout)
                }.getOrNull()
            }
            if (payload == null) {
                note = "Couldn't build the settings export."
                return@launch
            }
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(payload.toByteArray())
                    } ?: error("no stream")
                }.isSuccess
            }
            note = if (ok) "Settings exported. Import it on a new phone to skip setup." else "Couldn't write that file."
        }
    }

    val importPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                        val out = StringBuilder()
                        val buffer = CharArray(8192)
                        while (out.length <= 2_000_000) {
                            val count = reader.read(buffer)
                            if (count < 0) break
                            out.append(buffer, 0, count)
                        }
                        out.toString()
                    }
                }.getOrNull()
            }
            if (text == null) {
                note = "Couldn't read that file."
                return@launch
            }
            note = withContext(Dispatchers.IO) {
                runCatching {
                    importSettingsJson(context, catalog, apiStore, homeLayout, text)
                }.getOrElse { "Import failed: ${userFailure(it, "unknown error")}" }
            }
            tick++
        }
    }

    fun copyReport() {
        val current = report ?: return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("AniFuse data report", current.toText()))
        note = "Report copied to the clipboard."
    }

    fun shareReport() {
        val current = report ?: return
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "AniFuse data report")
            putExtra(Intent.EXTRA_TEXT, current.toMarkdown())
        }
        runCatching {
            context.startActivity(
                Intent.createChooser(send, "Share report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        note = "Report ready to share."
    }

    Column(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Snapshot", color = palette.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Text(
            if (busy) "Reading the database…" else "Everything the app stores, in one place.",
            color = palette.muted,
            fontSize = 12.sp,
        )

        SpaceLabel("ONE-TAP SETUP")
        SetupPreset.entries.forEach { preset ->
            SpaceCard {
                Text(
                    preset.label,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
                Text(
                    preset.blurb,
                    color = palette.muted,
                    fontSize = 12.sp,
                )
                OutlinedButton(
                    onClick = {
                        applySetupPreset(context, homeLayout, preset)
                        note = "${preset.label} applied — player, look and Home rows updated."
                        tick++
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.hairline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
                ) {
                    ButtonLeadingIcon(Icons.Outlined.Tune)
                    Text("Apply ${preset.label}", fontWeight = FontWeight.Bold)
                }
            }
        }

        report?.let { data ->
            SpaceCard {
                ReportRow("AniFuse account", data.accountLabel ?: "Not signed in")
                ReportRow("MyAnimeList", data.aniListUser ?: "Not connected")
                ReportDivider()
                ReportRow("Selected source", data.selectedSource)
                ReportRow("Sources enabled", "${data.sourcesEnabled} of ${data.sourcesTotal}")
                ReportRow(
                    "Disabled sources",
                    if (data.disabledSources.isEmpty()) "None" else data.disabledSources.joinToString(", "),
                )
                ReportDivider()
                ReportRow("Installed extensions", data.extensions.size.toString())
                ReportRow("Watch history", "${data.historyCount} titles")
                ReportRow("Pending MyAnimeList pushes", data.pendingPush.toString())
                ReportRow("Saved episodes", data.downloadCount.toString())
                ReportRow("Home rows on", "${data.homeRows} of ${data.homeRowsTotal}")
                ReportDivider()
                ReportRow("Default audio", data.audio.replaceFirstChar { it.uppercase() })
                ReportRow("Playback speed", "${data.speed}x")
                ReportRow("Auto next", if (data.autoNext) "On" else "Off")
                ReportRow("Surface", if (data.look == "amoled") "True black" else "Soft black glass")
                ReportRow("Weekly goal", "${data.weekGoalMinutes} min")
                ReportDivider()
                ReportRow("Hosted API", data.apiBaseUrl)
                ReportRow("App version", data.version)
            }

            if (data.extensions.isNotEmpty()) {
                SpaceLabel("INSTALLED EXTENSIONS")
                data.extensions.forEach { ext ->
                    SpaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    ext.name,
                                    color = palette.text,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                )
                                Text(
                                    "v${ext.version}" +
                                        (ext.author.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                                    color = palette.muted,
                                    fontSize = 12.sp,
                                )
                            }
                            KittySwitch(
                                checked = ext.enabled,
                                onCheckedChange = { enabled ->
                                    catalog.extensions.setEnabled(ext.id, enabled)
                                    tick++
                                },
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    catalog.extensions.enableAll()
                    note = "Every source and extension is enabled again."
                    tick++
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                ),
            ) {
                ButtonLeadingIcon(Icons.Outlined.DoneAll)
                Text("Enable all sources", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { copyReport() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.hairline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
            ) {
                ButtonLeadingIcon(Icons.Outlined.ContentCopy)
                Text("Copy report", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { shareReport() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.hairline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
            ) {
                ButtonLeadingIcon(Icons.Outlined.Share)
                Text("Share report as Markdown", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { exportPicker.launch("anifuse-settings.json") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.hairline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
            ) {
                ButtonLeadingIcon(Icons.Outlined.FileUpload)
                Text("Export all settings", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = {
                    importPicker.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.hairline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
            ) {
                ButtonLeadingIcon(Icons.Outlined.FileDownload)
                Text("Import all settings", fontWeight = FontWeight.Bold)
            }
            if (!accountStore?.sessionToken.isNullOrBlank()) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val sync = (context.applicationContext as? AnikittyApp)?.accountSync
                            if (sync == null) {
                                note = "Account sync isn't ready yet."
                                return@launch
                            }
                            note = withContext(Dispatchers.IO) {
                                val payload = runCatching {
                                    exportSettingsJson(context, catalog, apiStore, homeLayout)
                                }.getOrNull()
                                if (payload == null) {
                                    "Couldn't build the settings export."
                                } else {
                                    runCatchingCancellable { sync.saveSetup(JSONObject(payload)) }
                                        .getOrElse { userFailure(it, "Save failed") }
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.hairline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
                ) {
                    ButtonLeadingIcon(Icons.Outlined.CloudUpload)
                    Text("Save setup to my account", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val sync = (context.applicationContext as? AnikittyApp)?.accountSync
                            if (sync == null) {
                                note = "Account sync isn't ready yet."
                                return@launch
                            }
                            note = withContext(Dispatchers.IO) {
                                val saved = runCatchingCancellable { sync.loadSetup() }.getOrNull()
                                if (saved == null) {
                                    "No setup saved on this account yet."
                                } else {
                                    runCatching {
                                        importSettingsJson(context, catalog, apiStore, homeLayout, saved.toString())
                                    }.getOrElse { userFailure(it, "Restore failed") }
                                }
                            }
                            tick++
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.hairline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
                ) {
                    ButtonLeadingIcon(Icons.Outlined.CloudDownload)
                    Text("Restore setup from my account", fontWeight = FontWeight.Bold)
                }
            } else {
                Text(
                    "Sign in with an AniFuse account to store this setup in the cloud and restore it on a new phone in one tap.",
                    color = palette.muted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
            Text(
                "The export holds sources, enabled/disabled state, installed extension manifests, " +
                    "player defaults, appearance, home layout and the API URL. It does not include " +
                    "your password, vault, or watch history files.",
                color = palette.muted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )

            note?.let { message ->
                SpaceStatusChip(message)
            }
        } ?: Text(
            "Report unavailable. The local database is still opening.",
            color = palette.muted,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun ReportRow(label: String, value: String) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            label,
            color = palette.muted,
            fontSize = 13.sp,
            modifier = Modifier.width(150.dp),
        )
        Spacer(Modifier.size(8.dp))
        Text(
            value,
            color = palette.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ReportDivider() {
    val palette = LocalKittyPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp)
            .height(1.dp)
            .background(palette.hairline),
    )
}
