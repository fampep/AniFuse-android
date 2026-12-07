// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import site.anikitty.app.BuildConfig
import site.anikitty.app.data.friendlyFailure
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.updates.AppReleaseClient
import site.anikitty.app.data.updates.BuildChannel
import site.anikitty.app.data.updates.BuildChannelStore
import site.anikitty.app.data.updates.InstallDecision
import site.anikitty.app.data.updates.PublishedBuild
import site.anikitty.app.data.updates.appReleaseListCache
import site.anikitty.app.data.updates.canRequestInstall
import site.anikitty.app.data.updates.decideInstall
import site.anikitty.app.data.updates.devBuildsSinceStable
import site.anikitty.app.data.updates.installApk
import site.anikitty.app.data.updates.installedBuildChannel
import site.anikitty.app.data.updates.isNewerAppBuild
import site.anikitty.app.data.updates.numberedReleases
import site.anikitty.app.data.updates.openDownload
import site.anikitty.app.data.updates.openInstallPermission
import site.anikitty.app.data.updates.selectedBuildChannel
import site.anikitty.app.data.updates.sideloadUpdate
import site.anikitty.app.data.updates.uninstallThisApp
import site.anikitty.app.ui.components.KittyErrorState
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.LookState
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyPageBrush
import java.io.File
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import site.anikitty.app.data.userFailure

/** The community invite. Shown on the update feed, opened in the browser/app. */
internal const val ANIFUSE_FLUXER_URL = "https://fluxer.gg/VqHYqMWy"

/**
 * One feed for everything about builds: the update banner, work in development,
 * the changelog and the community invite. Replaces the separate changelog page;
 * the App builds screen still owns the channel picker and the full PR list.
 */
@Composable
fun UpdatesFeedPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val palette = LocalKittyPalette.current
    LookState.ensure(context)
    val store = remember { BuildChannelStore(context) }
    val client = remember { AppReleaseClient() }
    val scope = rememberCoroutineScope()
    val installed = BuildConfig.VERSION_NAME
    val installedChannel = installedBuildChannel(installed)
    var releases by remember { mutableStateOf(appReleaseListCache.retained().orEmpty()) }
    var loading by remember { mutableStateOf(releases.isEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(-1) }
    var notice by remember { mutableStateOf<String?>(null) }
    var replaceUrl by remember { mutableStateOf<String?>(null) }
    var dismissed by remember { mutableStateOf(store.dismissedUpdate()) }
    var checkedAt by remember { mutableStateOf<Long?>(null) }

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

    LaunchedEffect(Unit) { reload(force = true) }

    fun install(build: PublishedBuild) {
        if (busy) return
        if (!canRequestInstall(context)) {
            notice = "Allow AniFuse to install builds, then try again."
            openInstallPermission(context)
            return
        }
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
                    InstallDecision.AlreadyInstalled -> notice = "This build is already installed."
                    is InstallDecision.Install -> installApk(context, decision.apk)
                    is InstallDecision.ReplaceFirst -> {
                        notice = decision.reason
                        replaceUrl = build.apkUrl
                    }
                }
            }.onFailure {
                notice = userFailure(it, "Couldn't download that build")
            }
            busy = false
            progress = -1
        }
    }

    val channel = selectedBuildChannel(store.get(), installed)
    val channelLabel = if (channel == BuildChannel.Dev) "dev" else "stable"
    val offer = sideloadUpdate(installed, channel, releases, dismissed)
    val numbered = numberedReleases(releases)
    val changelog = numbered.sortedByDescending { it.publishedAt }.take(20)
    val inDevelopment = devBuildsSinceStable(numbered)
        .filter { isNewerAppBuild(it.versionName, installed) }
        .take(4)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(kittyPageBrush(LookState.look != "amoled"))
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SpacePageHeader(
                title = "Updates",
                subtitle = "On this phone Â· $installed",
                onBack = onBack,
                eyebrow = "UPDATES / FEED",
                trailing = {
                    SpaceHeaderChrome {
                        SpaceChromeAction(
                            label = if (loading) "â€¦" else "Refresh",
                            enabled = !loading,
                            onClick = { reload(force = true) },
                        )
                    }
                },
            )
        }
        item {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "â—",
                    color = when {
                        loading -> palette.faint
                        error == null -> Color.White
                        else -> Color(0xFFA1A1A1)
                    },
                    fontSize = 9.sp,
                )
                Spacer(Modifier.size(7.dp))
                Text(
                    when {
                        loading -> "Checking the release feedâ€¦"
                        error != null -> "Showing the last saved list"
                        checkedAt != null -> "Live Â· checked ${feedClock(checkedAt!!)}"
                        else -> "Live release feed"
                    },
                    color = palette.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "on $channelLabel",
                    color = palette.faint,
                    fontSize = 12.sp,
                )
            }
        }

        when {
            loading -> item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .kittyFloatingChrome(shape = RoundedCornerShape(18.dp), elevation = 10.dp)
                        .padding(vertical = 28.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(color = palette.text, modifier = Modifier.size(28.dp))
                }
            }
            error != null && releases.isEmpty() -> item {
                KittyErrorState(
                    title = "Couldn't load releases",
                    body = error ?: "Check your connection and try again.",
                    onRetry = { reload(force = true) },
                )
            }
            else -> {
                val build = offer
                if (build == null) {
                    item {
                        FeedCard {
                            Text(
                                "You're on the newest $channelLabel build",
                                color = palette.text,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                            )
                            Text(
                                "$installed Â· ${if (installedChannel == BuildChannel.Dev) "dev" else "stable"}",
                                color = palette.muted,
                                fontSize = 13.sp,
                            )
                        }
                    }
                } else {
                    item {
                        UpdateOfferCard(
                            build = build,
                            channelLabel = channelLabel,
                            busy = busy,
                            progress = progress,
                            notice = notice,
                            replaceUrl = replaceUrl,
                            onInstall = { install(build) },
                            onLater = {
                                store.dismissUpdate(build.versionName)
                                dismissed = build.versionName
                            },
                            onDownloadReplacement = { replaceUrl?.let { openDownload(context, it) } },
                            onUninstall = { uninstallThisApp(context) },
                        )
                    }
                }
            }
        }

        if (inDevelopment.isNotEmpty()) {
            item { FeedLabel("IN DEVELOPMENT") }
            items(inDevelopment.distinctBy { it.tag }, key = { "dev-${it.tag}" }) { dev ->
                FeedCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            dev.versionName,
                            color = palette.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                        )
                        Spacer(Modifier.size(8.dp))
                        Text("DEV", color = palette.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text(
                            formatBuildDate(dev.publishedAt),
                            color = palette.faint,
                            fontSize = 12.sp,
                        )
                    }
                    releaseHeadline(dev.notes)?.let { line ->
                        Text(
                            line,
                            color = palette.muted,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        "Newer than your build Â· switch to Dev in App builds to install.",
                        color = palette.faint,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        if (changelog.isNotEmpty()) {
            item { FeedLabel("CHANGELOG") }
            items(changelog.distinctBy { it.tag }, key = { "log-${it.tag}" }) { release ->
                ChangelogCard(release)
            }
        }

        item { FeedLabel("COMMUNITY") }
        item {
            FeedCard {
                Text(
                    "Talk with other watchers",
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                )
                Text(
                    "Release talk, clips and help â€” the AniFuse community is on Fluxer.",
                    color = palette.muted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                Row(modifier = Modifier.padding(top = 4.dp)) {
                    AccentPill(
                        label = "Open Fluxer",
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(ANIFUSE_FLUXER_URL)),
                                )
                            }
                        },
                    )
                }
            }
        }
        item {
            Text(
                "Builds are published from git.anikitty.moe; missing notes mean the build shipped without them.",
                color = palette.faint,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun UpdateOfferCard(
    build: PublishedBuild,
    channelLabel: String,
    busy: Boolean,
    progress: Int,
    notice: String?,
    replaceUrl: String?,
    onInstall: () -> Unit,
    onLater: () -> Unit,
    onDownloadReplacement: () -> Unit,
    onUninstall: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    val context = LocalContext.current
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        palette.accent.copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                ),
            )
            .border(1.dp, palette.accent.copy(alpha = 0.42f), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "NEW $channelLabel BUILD",
                color = palette.accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
            Spacer(Modifier.weight(1f))
            Text(formatBuildDate(build.publishedAt), color = palette.muted, fontSize = 12.sp)
        }
        Text(
            build.versionName,
            color = palette.text,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
        )
        Text(
            listOfNotNull(
                build.apkSizeBytes?.takeIf { it > 0 }?.let(::formatBuildSize),
                "stable/dev feed",
            ).joinToString(" Â· "),
            color = palette.muted,
            fontSize = 12.sp,
        )
        build.virustotalUrl?.let { vt ->
            Text(
                "Scanned on VirusTotal · view results",
                color = palette.muted,
                fontSize = 12.sp,
                modifier = Modifier.spacePress { openDownload(context, vt) },
            )
        }
        releaseHeadline(build.notes)?.let { line ->
            Text(
                line,
                color = palette.text,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier.padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AccentPill(
                label = when {
                    busy && progress >= 0 -> "Downloading $progress%"
                    else -> "Update to ${build.versionName}"
                },
                enabled = !busy,
                onClick = onInstall,
            )
            SpaceChip("Later", selected = false) { if (!busy) onLater() }
        }
        if (!notice.isNullOrBlank()) {
            Text(notice, color = palette.muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        if (replaceUrl != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpaceChip("Download", selected = false) { onDownloadReplacement() }
                SpaceChip("Uninstall", selected = false) { onUninstall() }
            }
        }
    }
}

@Composable
private fun ChangelogCard(release: PublishedBuild) {
    val palette = LocalKittyPalette.current
    var open by rememberSaveable(release.tag) { mutableStateOf(false) }
    FeedCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    release.versionName,
                    color = palette.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
                Text(formatBuildDate(release.publishedAt), color = palette.faint, fontSize = 12.sp)
            }
            if (release.prerelease) {
                Text("DEV", color = palette.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            if (release.notes.isNotBlank()) {
                Spacer(Modifier.size(8.dp))
                SpaceChip(if (open) "Hide" else "Read", selected = open) { open = !open }
            }
        }
        if (release.notes.isBlank()) {
            Text("No notes for this build.", color = palette.muted, fontSize = 13.sp)
        } else if (open) {
            ReleaseNotes(release.notes, modifier = Modifier.fillMaxWidth())
        } else {
            releaseHeadline(release.notes)?.let { line ->
                Text(
                    line,
                    color = palette.muted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FeedLabel(text: String) {
    Text(
        text,
        style = KittyType.label,
        color = LocalKittyPalette.current.muted,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp),
    )
}

@Composable
private fun FeedCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .kittyFloatingChrome(shape = RoundedCornerShape(18.dp), elevation = 10.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
private fun AccentPill(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Text(
        label,
        color = if (enabled) Color.White else palette.faint,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (enabled) palette.accent else palette.accent.copy(alpha = 0.35f))
            .padding(horizontal = 14.dp, vertical = 7.dp)
            .then(if (enabled) Modifier.spacePress(onClick = onClick) else Modifier),
    )
}

internal fun formatBuildDate(raw: String): String {
    val parsed = runCatching { OffsetDateTime.parse(raw).atZoneSameInstant(ZoneId.systemDefault()) }.getOrNull()
        ?: return raw.take(10)
    return parsed.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
}

internal fun formatBuildSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format(Locale.US, "%.0f MB", mb) else "${bytes / 1024} KB"
}

/** First readable line of release notes, for the feed card. */
internal fun releaseHeadline(notes: String): String? = notes
    .lineSequence()
    .map { it.trim() }
    .map { line ->
        line.removePrefix("#").removePrefix("-").removePrefix("*").trim()
            .replace("**", "")
            .replace("`", "")
    }
    .firstOrNull { it.length >= 12 && it.any { ch -> ch.isLetter() } }

private fun feedClock(at: Long): String =
    java.time.Instant.ofEpochMilli(at)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH))
