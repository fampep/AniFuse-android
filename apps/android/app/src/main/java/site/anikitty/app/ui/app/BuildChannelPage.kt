// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import site.anikitty.app.BuildConfig
import site.anikitty.app.data.friendlyFailure
import site.anikitty.app.data.updates.AppReleaseClient
import site.anikitty.app.data.updates.appReleaseListCache
import site.anikitty.app.data.updates.BuildChannel
import site.anikitty.app.data.updates.BuildChannelStore
import site.anikitty.app.data.updates.ForgePulse
import site.anikitty.app.data.updates.InstallDecision
import site.anikitty.app.data.updates.PullRequestChange
import site.anikitty.app.data.updates.canRequestInstall
import site.anikitty.app.data.updates.channelBuild
import site.anikitty.app.data.updates.decideInstall
import site.anikitty.app.data.updates.devBuildsSinceStable
import site.anikitty.app.data.updates.installedBuildChannel
import site.anikitty.app.data.updates.numberedReleases
import site.anikitty.app.data.diagnostics.AppLog
import site.anikitty.app.data.diagnostics.LogCategory
import site.anikitty.app.data.updates.selectedBuildChannel
import site.anikitty.app.data.updates.sideloadUpdate
import site.anikitty.app.data.updates.installApk
import site.anikitty.app.data.updates.isNewerAppBuild
import site.anikitty.app.data.updates.openDownload
import site.anikitty.app.data.updates.openInstallPermission
import site.anikitty.app.data.updates.uninstallThisApp
import site.anikitty.app.ui.icons.V3Icons
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySurfaces
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.LookState
import site.anikitty.app.ui.theme.kittyPageBrush
import java.io.File
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.userFailure
import site.anikitty.app.ui.components.KittyErrorState
import site.anikitty.app.ui.components.KittyEmptyState

/**
 * Home notice when the user's channel has a newer sideload build.
 * Uses the same channel split as [BuildChannelPage], and the shared release list
 * so leaving home or scrolling the row away does not fetch GitHub again.
 */
@Composable
fun SideloadUpdateBanner(onOpen: () -> Unit) {
    val context = LocalContext.current
    val store = remember { BuildChannelStore(context) }
    val client = remember { AppReleaseClient() }
    val installed = BuildConfig.VERSION_NAME
    var hiddenVersion by remember { mutableStateOf<String?>(null) }
    var releases by remember { mutableStateOf(appReleaseListCache.peek()) }
    val channel = selectedBuildChannel(store.get(), installed)
    val offer = releases?.let {
        sideloadUpdate(installed, channel, it, hiddenVersion ?: store.dismissedUpdate())
    }
    LaunchedEffect(Unit) {
        if (releases != null) return@LaunchedEffect
        releases = appReleaseListCache.load { client.load() } ?: return@LaunchedEffect
    }
    val build = offer ?: return
    val label = if (channel == BuildChannel.Dev) "dev" else "stable"
    val meta = listOfNotNull(
        formatBuildDate(build.publishedAt),
        build.apkSizeBytes?.takeIf { it > 0 }?.let(::formatBuildSize),
        "$label build",
    ).joinToString(" · ")
    // UI v3: a compact 12dp card on a #292929 edge. "New" is the accent dot,
    // never accent text, and the action is an outlined ghost, never a fill.
    val cardShape = RoundedCornerShape(KittyRadius.sm)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .defaultMinSize(minHeight = 48.dp)
            .clip(cardShape)
            .background(KittySurfaces.card)
            .border(1.dp, KittyMono.Line, cardShape)
            .clickable(onClick = onOpen)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(KittyRadius.xs))
                .background(Color.White.copy(alpha = 0.05f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                V3Icons.Download,
                contentDescription = null,
                tint = KittyMono.Silver,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.size(10.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(RoundedCornerShape(KittyRadius.pill))
                        .background(KittyGreen),
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    "${build.versionName} is ready",
                    color = KittyMono.White,
                    style = KittyType.button,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                meta,
                color = KittyMono.Ash,
                style = KittyType.meta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.size(8.dp))
        Text(
            "Update",
            color = KittyMono.Silver,
            style = KittyType.button,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(KittyRadius.pill))
                .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.pill))
                .padding(horizontal = 12.dp, vertical = 7.dp),
        )
        IconButton(
            onClick = {
                store.dismissUpdate(build.versionName)
                hiddenVersion = build.versionName
            },
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Dismiss update", tint = KittyMono.Ash)
        }
    }
}

@Composable
fun AppBuildsRow(onClick: () -> Unit) {
    SpaceCard(onClick = onClick) {
        Text("App builds", color = LocalKittyPalette.current.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "Choose dev or stable, and read the pull requests in each.",
            color = LocalKittyPalette.current.muted,
            style = KittyType.caption,
        )
    }
}

@Composable
fun BuildChannelPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    LookState.ensure(context)
    val store = remember { BuildChannelStore(context) }
    val client = remember { AppReleaseClient() }
    val scope = rememberCoroutineScope()
    val installed = BuildConfig.VERSION_NAME
    val installedChannel = installedBuildChannel(installed)
    var channel by remember {
        mutableStateOf(selectedBuildChannel(store.get(), installed))
    }
    var releases by remember { mutableStateOf(appReleaseListCache.retained().orEmpty()) }
    var loading by remember { mutableStateOf(releases.isEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(-1) }
    var notice by remember { mutableStateOf<String?>(null) }
    var replaceUrl by remember { mutableStateOf<String?>(null) }
    var forge by remember { mutableStateOf<ForgePulse?>(null) }
    var checkedAt by remember { mutableStateOf<Long?>(null) }
    // Reader controls for the notes: search them, or narrow to one version.
    var notesQuery by rememberSaveable { mutableStateOf("") }
    var onlyTag by rememberSaveable { mutableStateOf<String?>(null) }

    fun reload(force: Boolean = false) {
        loading = force || releases.isEmpty()
        error = null
        scope.launch {
            val loaded = appReleaseListCache.load(force) { client.load() }
            if (loaded != null) {
                releases = loaded
                checkedAt = System.currentTimeMillis()
            } else if (releases.isEmpty()) {
                error = friendlyFailure(appReleaseListCache.lastFailure() ?: "Couldn't load releases")
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        // Paint the retained list, then revalidate so a build published while
        // the app was open appears without waiting for the reuse window.
        reload(force = true)
    }
    WhileStarted {
        while (true) {
            runCatchingCancellable { client.loadForgePulse() }.getOrNull()?.let { forge = it }
            delay(60_000L)
        }
    }

    val stable = channelBuild(BuildChannel.Stable, releases)
    val devs = devBuildsSinceStable(numberedReleases(releases))
    val selectedBuild = if (channel == BuildChannel.Dev) devs.firstOrNull() else stable
    val newerDev = devs.firstOrNull()?.takeIf { isNewerAppBuild(it.versionName, installed) }
    val groups = if (channel == BuildChannel.Dev) devs else listOfNotNull(stable)
    val channelLabel = if (channel == BuildChannel.Dev) "Dev" else "Stable"
    val needle = notesQuery.trim()
    val shownGroups = groups.filter { build ->
        (onlyTag == null || build.tag == onlyTag) &&
            (
                needle.isEmpty() ||
                    build.versionName.contains(needle, ignoreCase = true) ||
                    build.notes.contains(needle, ignoreCase = true) ||
                    build.pullRequests.any { it.title.contains(needle, ignoreCase = true) }
                )
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = 1000.dp)
            .background(kittyPageBrush(LookState.look != "amoled"))
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SpacePageHeader(
                title = "App builds",
                subtitle = "On this phone · $installed",
                onBack = onBack,
                eyebrow = "UPDATES / CHANNEL",
                trailing = {
                    SpaceHeaderChrome {
                        SpaceChromeAction(channelLabel, selected = true)
                        SpaceChromeAction(
                            label = if (loading) "…" else "Refresh",
                            enabled = !loading,
                            onClick = { reload(force = true) },
                        )
                    }
                },
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ChannelCard(
                    title = "Stable",
                    subtitle = "Everyday build",
                    selected = channel == BuildChannel.Stable,
                    onThisPhone = installedChannel == BuildChannel.Stable,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        channel = BuildChannel.Stable
                        store.set(BuildChannel.Stable)
                        notice = null
                        replaceUrl = null
                    },
                )
                ChannelCard(
                    title = "Dev",
                    subtitle = "Newest changes",
                    selected = channel == BuildChannel.Dev,
                    onThisPhone = installedChannel == BuildChannel.Dev,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        channel = BuildChannel.Dev
                        store.set(BuildChannel.Dev)
                        notice = null
                        replaceUrl = null
                    },
                )
            }
        }
        item {
            Text(
                if (channel == BuildChannel.Dev) {
                    "Dev builds are named like 1.2.13b0. A new one is published when code is merged. These pull requests are the changes since the stable build."
                } else {
                    "Stable builds are named like 1.2.13. This is the version for everyday watching. These pull requests are what shipped in it."
                },
                color = KittyMono.Silver,
                style = KittyType.body,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        item {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val healthy = error == null
                // Live dot: the one accent, and nothing else on this row uses it.
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(RoundedCornerShape(KittyRadius.pill))
                        .background(
                            when {
                                loading -> KittyMono.Ash
                                healthy -> KittyGreen
                                else -> KittyMono.Silver
                            },
                        ),
                )
                Spacer(Modifier.size(7.dp))
                Text(
                    when {
                        loading -> "Checking the release feed…"
                        error != null -> "Showing the last saved list"
                        checkedAt != null -> "Live · checked ${clockLabel(checkedAt!!)}"
                        else -> "Live release feed"
                    },
                    color = KittyMono.Silver,
                    style = KittyType.meta,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (devs.isEmpty()) "stable" else "1 stable · ${devs.size} dev",
                    color = KittyMono.Ash,
                    style = KittyType.meta,
                )
            }
        }
        if (groups.size > 1 || groups.any { it.notes.isNotBlank() }) {
            item(key = "notes-search") {
                // LibraryFilterField brings its own 16dp gutter; this list
                // already has one, so pull it back to the card edge.
                LibraryFilterField(
                    query = notesQuery,
                    onQuery = { notesQuery = it },
                    modifier = Modifier.padding(horizontal = (-16).dp),
                    placeholder = "Search release notes",
                )
            }
        }
        if (groups.size > 1) {
            item(key = "notes-versions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SpaceChip("All versions", selected = onlyTag == null) { onlyTag = null }
                    groups.forEach { build ->
                        SpaceChip(
                            label = build.versionName,
                            selected = onlyTag == build.tag,
                        ) { onlyTag = if (onlyTag == build.tag) null else build.tag }
                    }
                }
            }
        }
        forge?.let { pulse ->
            val active = pulse.building?.let { building ->
                pulse.runs.firstOrNull { it.sha == building.sha } ?: building
            } ?: pulse.runs.firstOrNull()
            if (active != null) {
                item {
                    val buildingNow = pulse.building != null
                    val dotColor = when {
                        buildingNow -> KittyGreen
                        active.status == "success" -> KittyMono.White
                        active.status == "failure" || active.status == "cancelled" -> KittyMono.Ash
                        else -> KittyMono.Silver
                    }
                    val activeTitle = active.title.ifBlank {
                        pulse.commits.firstOrNull { it.short == active.sha }?.message.orEmpty()
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .buildCard()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(RoundedCornerShape(KittyRadius.pill))
                                    .background(dotColor),
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                if (buildingNow) {
                                    "Building now"
                                } else {
                                    "Last build ${forgeStatusWord(active.status)}"
                                },
                                color = KittyMono.White,
                                style = KittyType.button,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(active.sha, color = KittyMono.Ash, style = KittyType.meta)
                        }
                        Text(
                            activeTitle.ifBlank { "Fresh commits are on the bench." },
                            color = KittyMono.Silver,
                            style = KittyType.body,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "Updated ${forgeAge(active.updated.ifBlank { active.started })}",
                            color = KittyMono.Ash,
                            style = KittyType.meta,
                        )
                        pulse.commits.take(3).forEach { commit ->
                            Row(
                                modifier = Modifier.padding(top = 2.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    commit.short,
                                    color = KittyMono.Silver,
                                    style = KittyType.meta,
                                )
                                Spacer(Modifier.size(8.dp))
                                Text(
                                    commit.message,
                                    color = KittyMono.White,
                                    style = KittyType.body,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    forgeAge(commit.date),
                                    color = KittyMono.Ash,
                                    style = KittyType.meta,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        when {
            loading -> item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .buildCard()
                        .padding(vertical = 28.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(color = KittyMono.White, modifier = Modifier.size(28.dp))
                }
            }
            error != null -> item {
                KittyErrorState(
                    title = "Couldn't load releases",
                    body = error ?: "Check your connection and try again.",
                    onRetry = { reload(force = true) },
                )
            }
            selectedBuild == null -> item {
                KittyEmptyState(
                    title = "No build yet",
                    body = if (channel == BuildChannel.Dev) "No dev build has been published yet."
                    else "No stable build has been published yet.",
                )
            }
            else -> {
                item {
                    val build = selectedBuild
                    val installedThis = build.versionName == installed
                    val olderThanPhone = !installedThis &&
                        !isNewerAppBuild(build.versionName, installed)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .buildCard()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassRailAction(
                            label = when {
                                busy && progress >= 0 -> "Downloading $progress%"
                                installedThis -> "Installed"
                                olderThanPhone -> "Older than this phone"
                                else -> "Install ${build.versionName}"
                            },
                            onClick = {
                                if (installedThis || busy) return@GlassRailAction
                                if (olderThanPhone) {
                                    notice = "This build is older than the one installed. " +
                                        "Pick a newer build above."
                                    return@GlassRailAction
                                }
                                if (!canRequestInstall(context)) {
                                    AppLog.warn(
                                        LogCategory.UPDATES,
                                        "Install permission missing for ${build.versionName}",
                                    )
                                    notice = "Allow AniFuse to install builds, then try again."
                                    openInstallPermission(context)
                                    return@GlassRailAction
                                }
                                AppLog.info(LogCategory.UPDATES, "Downloading ${build.versionName}")
                                busy = true
                                progress = 0
                                notice = null
                                replaceUrl = null
                                scope.launch {
                                    runCatchingCancellable {
                                        val dest = File(context.cacheDir, "updates/${build.versionName}.apk")
                                        client.download(build.apkUrl, dest) { progress = it }
                                        decideInstall(context, dest, build.versionName)
                                    }.onSuccess { decision ->
                                        when (decision) {
                                            InstallDecision.AlreadyInstalled -> {
                                                AppLog.warn(
                                                    LogCategory.UPDATES,
                                                    "${build.versionName} was already installed",
                                                )
                                                notice = "This build is already installed."
                                            }
                                            is InstallDecision.Install -> {
                                                AppLog.info(
                                                    LogCategory.UPDATES,
                                                    "Opening installer for ${build.versionName}",
                                                )
                                                installApk(context, decision.apk)
                                            }
                                            is InstallDecision.ReplaceFirst -> {
                                                AppLog.warn(
                                                    LogCategory.UPDATES,
                                                    "Android refused ${build.versionName}: ${decision.reason}",
                                                )
                                                notice = decision.reason
                                                replaceUrl = build.apkUrl
                                            }
                                        }
                                    }.onFailure {
                                        AppLog.error(
                                            LogCategory.UPDATES,
                                            "Download failed for ${build.versionName}",
                                            it,
                                        )
                                        notice = userFailure(it, "Couldn't download that build")
                                    }
                                    busy = false
                                    progress = -1
                                }
                            },
                            enabled = !installedThis && !busy && !olderThanPhone,
                            selected = !installedThis && !busy && !olderThanPhone,
                            fill = true,
                        )
                        if (busy && progress >= 0) {
                            // Progress is the only thing on this page that wears the accent.
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .clip(RoundedCornerShape(KittyRadius.pill))
                                    .background(KittyMono.LineSoft),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progress.coerceIn(0, 100) / 100f)
                                        .fillMaxHeight()
                                        .background(KittyGreen),
                                )
                            }
                        }
                        if (installedThis) {
                            Text(
                                "You're on the latest $channelLabel build.",
                                color = KittyMono.Ash,
                                style = KittyType.meta,
                            )
                        }
                        if (channel == BuildChannel.Stable && newerDev != null) {
                            Text(
                                "A newer dev build (${newerDev.versionName}) is on the Dev channel.",
                                color = KittyMono.Ash,
                                style = KittyType.meta,
                            )
                        }
                        if (!notice.isNullOrBlank()) {
                            Text(
                                notice ?: "",
                                color = KittyMono.Silver,
                                style = KittyType.body,
                            )
                        }
                        if (replaceUrl != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassRailAction(
                                    label = "Download",
                                    onClick = { openDownload(context, replaceUrl!!) },
                                    selected = false,
                                    modifier = Modifier.weight(1f),
                                )
                                GlassRailAction(
                                    label = "Uninstall",
                                    onClick = { uninstallThisApp(context) },
                                    selected = false,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                if (shownGroups.isEmpty()) {
                    item(key = "notes-no-match") {
                        Text(
                            "No build matches that filter.",
                            color = KittyMono.Silver,
                            style = KittyType.body,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
                shownGroups.forEach { build ->
                    item(key = build.tag) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .buildCard()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                build.versionName,
                                color = KittyMono.White,
                                style = KittyType.button,
                            )
                            Text(
                                formatReleaseDate(build.publishedAt),
                                color = KittyMono.Ash,
                                style = KittyType.meta,
                            )
                        }
                    }
                    if (build.notes.isNotBlank()) {
                        item(key = "${build.tag}-notes") {
                            ReleaseNotes(
                                body = build.notes,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .buildCard()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                query = needle,
                            )
                        }
                    }
                    val changes = if (needle.isEmpty()) {
                        build.pullRequests
                    } else {
                        build.pullRequests.filter { it.title.contains(needle, ignoreCase = true) }
                    }
                    if (changes.isNotEmpty()) {
                        if (build.notes.isNotBlank()) {
                            item(key = "${build.tag}-changes") {
                                Text(
                                    "SHIPPED IN THIS BUILD",
                                    style = KittyType.label,
                                    color = KittyMono.Ash,
                                    modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                                )
                            }
                        }
                        items(changes, key = { "${build.tag}-${it.number}" }) { change ->
                            PullRequestRow(change)
                        }
                    } else if (build.notes.isBlank()) {
                        item(key = "${build.tag}-empty") {
                            Text(
                                "No notes for this build.",
                                color = KittyMono.Ash,
                                style = KittyType.meta,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun ChannelCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onThisPhone: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    // UI v3: every channel row is a 12dp card on a #292929 edge. The active
    // channel is marked with a white pill, never with the accent.
    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .buildCard()
            .spacePress(onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                color = KittyMono.White,
                style = KittyType.button,
            )
            Spacer(Modifier.weight(1f))
            if (selected) {
                Text(
                    "Active",
                    color = KittyMono.Black,
                    style = KittyType.chip,
                    modifier = Modifier
                        .clip(RoundedCornerShape(KittyRadius.pill))
                        .background(KittyMono.White)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
        }
        Text(
            subtitle,
            color = KittyMono.Ash,
            style = KittyType.meta,
        )
        if (onThisPhone) {
            Text(
                "On this phone",
                color = KittyMono.Silver,
                style = KittyType.meta,
            )
        }
    }
}

/**
 * UI v3 action: the solid white pill for the one primary action, an outlined
 * ghost (1dp #292929, 12.5/650 Silver) for everything else. Keeps install and
 * replace flows as 48dp tap targets without Material Button chrome.
 */
@Composable
private fun GlassRailAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    fill: Boolean = false,
) {
    val shape = RoundedCornerShape(KittyRadius.pill)
    Text(
        label,
        color = when {
            !enabled -> KittyMono.Ash
            selected -> KittyMono.Black
            else -> KittyMono.Silver
        },
        style = KittyType.button,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .defaultMinSize(minHeight = 48.dp)
            .then(
                if (selected && enabled) {
                    Modifier
                        .clip(shape)
                        .background(KittyMono.White)
                } else {
                    Modifier
                        .clip(shape)
                        .border(1.dp, KittyMono.Line, shape)
                },
            )
            .then(
                if (enabled) Modifier.spacePress(onClick) else Modifier,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
    )
}

@Composable
private fun PullRequestRow(change: PullRequestChange) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .buildCard()
            .spacePress {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(change.url)))
            }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "#${change.number}",
            modifier = Modifier
                .clip(RoundedCornerShape(KittyRadius.xs))
                .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.xs))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            color = KittyMono.Silver,
            style = KittyType.chip,
        )
        Text(
            change.title,
            color = KittyMono.White,
            style = KittyType.body,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** UI v3 card: 12dp corners, #101010 fill, 1dp #292929 edge, flat. */
private fun Modifier.buildCard(): Modifier {
    val shape = RoundedCornerShape(KittyRadius.sm)
    return this
        .clip(shape)
        .background(KittySurfaces.card)
        .border(1.dp, KittyMono.Line, shape)
}

private fun formatReleaseDate(raw: String): String {
    return runCatching {
        val zoned = OffsetDateTime.parse(raw).atZoneSameInstant(ZoneId.systemDefault())
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()).format(zoned)
    }.getOrDefault(raw.take(10))
}

private fun forgeStatusWord(status: String): String = when (status.lowercase()) {
    "running" -> "running"
    "queued", "waiting" -> "queued"
    "success" -> "succeeded"
    "failure" -> "failed"
    "cancelled" -> "cancelled"
    else -> status.ifBlank { "updated" }
}

private fun forgeAge(raw: String): String {
    if (raw.isBlank()) return "just now"
    val parsed = runCatching { OffsetDateTime.parse(raw) }.getOrNull() ?: return ""
    val minutes = java.time.Duration.between(parsed, OffsetDateTime.now()).toMinutes()
    return when {
        minutes <= 0 -> "just now"
        minutes < 60 -> "${minutes}m ago"
        minutes < 24 * 60 -> "${minutes / 60}h ago"
        else -> "${minutes / (24 * 60)}d ago"
    }
}

/** `checkedAt` as a local wall clock, so "live" is verifiable at a glance. */
private fun clockLabel(epochMs: Long): String = runCatching {
    java.time.Instant.ofEpochMilli(epochMs)
        .atZone(java.time.ZoneId.systemDefault())
        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
}.getOrDefault("now")
