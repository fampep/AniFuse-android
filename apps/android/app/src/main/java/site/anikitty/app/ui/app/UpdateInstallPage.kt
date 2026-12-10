// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import site.anikitty.app.BuildConfig
import site.anikitty.app.data.friendlyFailure
import site.anikitty.app.data.updates.AppReleaseClient
import site.anikitty.app.data.updates.BuildChannel
import site.anikitty.app.data.updates.BuildChannelStore
import site.anikitty.app.data.updates.PublishedBuild
import site.anikitty.app.data.updates.UpdateInstallResult
import site.anikitty.app.data.updates.appReleaseListCache
import site.anikitty.app.data.updates.availableUpdate
import site.anikitty.app.data.updates.channelBuild
import site.anikitty.app.data.updates.downloadAndInstall
import site.anikitty.app.data.updates.formatApkSize
import site.anikitty.app.data.updates.formatReleaseDate
import site.anikitty.app.data.updates.installedBuildChannel
import site.anikitty.app.data.updates.numberedReleases
import site.anikitty.app.data.updates.openDownload
import site.anikitty.app.data.updates.releaseChanges
import site.anikitty.app.data.updates.uninstallThisApp

import site.anikitty.app.ui.components.KittySwitch
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySurfaces
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LookState
import site.anikitty.app.ui.theme.kittyPageBrush

/**
 * One screen for the build on this phone, the next install, and the notes.
 * The channel follows the installed version. Dev phones see dev builds.
 * Stable phones see stable builds.
 */
@Composable
fun UpdateInstallPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    LookState.ensure(context)
    val store = remember { BuildChannelStore(context) }
    val client = remember { AppReleaseClient() }
    val scope = rememberCoroutineScope()
    val installed = BuildConfig.VERSION_NAME
    val channel = installedBuildChannel(installed)
    val channelName = if (channel == BuildChannel.Dev) "Dev" else "Stable"

    var releases by remember { mutableStateOf(appReleaseListCache.retained().orEmpty()) }
    var loading by remember { mutableStateOf(releases.isEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(-1) }
    var notice by remember { mutableStateOf<String?>(null) }
    var replaceUrl by remember { mutableStateOf<String?>(null) }
    var auto by remember { mutableStateOf(store.autoUpdate()) }
    var autoStarted by remember { mutableStateOf<String?>(null) }

    fun reload() {
        loading = releases.isEmpty()
        error = null
        scope.launch {
            val loaded = appReleaseListCache.load(force = true) { client.load() }
            if (loaded != null) releases = loaded
            else if (releases.isEmpty()) {
                error = friendlyFailure(appReleaseListCache.lastFailure() ?: "Couldn't load releases")
            }
            loading = false
        }
    }

    fun install(build: PublishedBuild) {
        if (busy || build.apkUrl.isBlank()) return
        busy = true
        progress = 0
        notice = null
        replaceUrl = null
        scope.launch {
            when (val result = downloadAndInstall(context, client, build) { progress = it }) {
                UpdateInstallResult.InstallerOpened -> notice = "The installer is open."
                UpdateInstallResult.AlreadyInstalled -> notice = "This build is already on the phone."
                UpdateInstallResult.NeedsPermission ->
                    notice = "Allow AniFuse to install builds, then tap Install again."
                is UpdateInstallResult.ReplaceFirst -> {
                    notice = result.reason
                    replaceUrl = result.downloadUrl
                }
                is UpdateInstallResult.Failed -> notice = result.message
            }
            busy = false
            progress = -1
        }
    }

    LaunchedEffect(Unit) { reload() }

    val offer = availableUpdate(installed, channel, releases)
    val latest = channelBuild(channel, releases)
    val notes = numberedReleases(releases)
        .filter { if (channel == BuildChannel.Dev) it.prerelease else !it.prerelease }
        .sortedByDescending { it.publishedAt }
        .take(6)

    LaunchedEffect(auto, offer?.versionName) {
        val build = offer ?: return@LaunchedEffect
        if (!auto || autoStarted == build.versionName || busy) return@LaunchedEffect
        autoStarted = build.versionName
        install(build)
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 720.dp)
                .background(kittyPageBrush(LookState.look != "amoled"))
                .windowInsetsPadding(WindowInsets.statusBars),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                SpacePageHeader(
                    title = "Install",
                    subtitle = "$installed · $channelName",
                    onBack = onBack,
                    trailing = {
                        SpaceHeaderChrome {
                            SpaceChromeAction(
                                label = if (loading) "…" else "Refresh",
                                enabled = !loading,
                                onClick = { reload() },
                            )
                        }
                    },
                )
            }
            item {
                InstallStatusCard(
                    installed = installed,
                    channelName = channelName,
                    latest = latest?.versionName,
                    ready = offer != null,
                    loading = loading,
                    error = error,
                )
            }
            item {
                InstallActionCard(
                    offer = offer,
                    busy = busy,
                    progress = progress,
                    notice = notice,
                    auto = auto,
                    onAuto = { on ->
                        auto = on
                        store.setAutoUpdate(on)
                        if (on) offer?.let { install(it) }
                    },
                    onInstall = { offer?.let { install(it) } },
                    onDownload = { replaceUrl?.let { openDownload(context, it) } },
                    onUninstall = { uninstallThisApp(context) },
                    showReplace = replaceUrl != null,
                )
            }
            item {
                Text(
                    "What changed",
                    color = KittyMono.White,
                    style = KittyType.section,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
                Text(
                    "$channelName builds only. This phone does not mix the other channel in.",
                    color = KittyMono.Ash,
                    style = KittyType.meta,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                )
            }
            if (notes.isEmpty() && !loading) {
                item {
                    Text(
                        "No $channelName notes yet.",
                        color = KittyMono.Silver,
                        style = KittyType.body,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            items(notes, key = { it.tag }) { build ->
                ChangeCard(
                    build = build,
                    current = build.versionName == installed,
                )
            }
        }
    }
}

@Composable
private fun InstallStatusCard(
    installed: String,
    channelName: String,
    latest: String?,
    ready: Boolean,
    loading: Boolean,
    error: String?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KittyRadius.md))
            .background(KittySurfaces.card)
            .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.md))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(channelName.uppercase(), color = KittyMono.Ash, style = KittyType.label)
        Text(installed, color = KittyMono.White, style = KittyType.heading)
        Text(
            when {
                loading && latest == null -> "Checking for a newer build…"
                error != null && latest == null -> error
                ready && latest != null -> "$latest is ready to install"
                latest == null -> "No $channelName build is published yet"
                else -> "This phone is on the latest $channelName build"
            },
            color = KittyMono.Silver,
            style = KittyType.body,
        )
        if (loading && latest == null) {
            CircularProgressIndicator(
                color = KittyMono.White,
                strokeWidth = 2.dp,
                modifier = Modifier.padding(top = 8.dp).size(18.dp),
            )
        }
    }
}

@Composable
private fun InstallActionCard(
    offer: PublishedBuild?,
    busy: Boolean,
    progress: Int,
    notice: String?,
    auto: Boolean,
    onAuto: (Boolean) -> Unit,
    onInstall: () -> Unit,
    onDownload: () -> Unit,
    onUninstall: () -> Unit,
    showReplace: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KittyRadius.md))
            .background(KittySurfaces.card)
            .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.md))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (offer == null) {
            Text("Nothing to install", color = KittyMono.White, style = KittyType.button)
            Text(
                "When a newer build is published, it shows up here.",
                color = KittyMono.Silver,
                style = KittyType.body,
            )
        } else {
            Text(offer.versionName, color = KittyMono.White, style = KittyType.heading)
            Text(
                listOfNotNull(
                    formatReleaseDate(offer.publishedAt).ifBlank { null },
                    formatApkSize(offer.apkSizeBytes),
                ).joinToString(" · ").ifBlank { "Ready to download" },
                color = KittyMono.Ash,
                style = KittyType.meta,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(KittyRadius.pill))
                    .background(if (busy) KittyMono.Graphite else KittyMono.White)
                    .spacePress { if (!busy) onInstall() },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    when {
                        busy && progress > 0 -> "Downloading $progress%"
                        busy -> "Starting…"
                        else -> "Install"
                    },
                    color = if (busy) KittyMono.Ash else KittyMono.Black,
                    style = KittyType.button,
                )
            }
            if (busy && progress >= 0) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(KittyRadius.pill))
                        .background(KittyMono.Line),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(progress.coerceIn(0, 100) / 100f)
                            .fillMaxHeight()
                            .background(KittyGreen),
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Auto-update", color = KittyMono.White, style = KittyType.button)
                Text(
                    "Download the next build and open the installer.",
                    color = KittyMono.Ash,
                    style = KittyType.meta,
                )
            }
            KittySwitch(checked = auto, onCheckedChange = onAuto)
        }
        notice?.let {
            Text(it, color = KittyMono.Silver, style = KittyType.body)
        }
        if (showReplace) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Download",
                    color = KittyMono.White,
                    style = KittyType.button,
                    modifier = Modifier.spacePress(onDownload).padding(vertical = 8.dp),
                )
                Text(
                    "Uninstall",
                    color = KittyMono.Silver,
                    style = KittyType.button,
                    modifier = Modifier.spacePress(onUninstall).padding(vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun ChangeCard(build: PublishedBuild, current: Boolean) {
    val changes = releaseChanges(build.notes).take(4)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KittyRadius.sm))
            .background(KittySurfaces.card)
            .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.sm))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                build.versionName,
                color = KittyMono.White,
                style = KittyType.button,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (current) "This phone" else formatReleaseDate(build.publishedAt),
                color = if (current) KittyGreen else KittyMono.Ash,
                style = KittyType.meta,
            )
        }
        if (changes.isEmpty()) {
            Text("No notes for this build.", color = KittyMono.Ash, style = KittyType.meta)
        } else {
            changes.forEach { line ->
                Text(
                    line,
                    color = KittyMono.Silver,
                    style = KittyType.body,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
