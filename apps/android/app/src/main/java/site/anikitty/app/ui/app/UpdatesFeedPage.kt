// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import site.anikitty.app.R
import androidx.compose.ui.text.style.TextAlign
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
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySurfaces
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LookState
import site.anikitty.app.ui.theme.kittyPageBrush
import java.io.File
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import site.anikitty.app.data.userFailure

/** The community invite. Shown on the update feed, opened in the browser/app. */
internal const val ANIFUSE_DISCORD_URL = "https://discord.gg/2uvQgF9ych"

/**
 * One feed for everything about builds: the update banner, work in development,
 * the changelog and the community invite. Replaces the separate changelog page;
 * the App builds screen still owns the channel picker and the full PR list.
 */
@Composable
fun UpdatesFeedPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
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
                        loading -> KittyMono.Ash
                        error == null -> KittyGreen
                        else -> KittyMono.Silver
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
                    color = KittyMono.Silver,
                    style = KittyType.meta,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "on $channelLabel",
                    color = KittyMono.Ash,
                    style = KittyType.meta,
                )
            }
        }

        when {
            loading -> item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .feedCardSurface()
                        .padding(vertical = 28.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(color = KittyMono.White, modifier = Modifier.size(28.dp))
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
                                color = KittyMono.White,
                                style = KittyType.button,
                            )
                            Text(
                                "$installed Â· ${if (installedChannel == BuildChannel.Dev) "dev" else "stable"}",
                                color = KittyMono.Ash,
                                style = KittyType.meta,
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
                            color = KittyMono.Ash,
                            style = KittyType.label,
                        )
                        Spacer(Modifier.size(8.dp))
                        Text("DEV", color = KittyMono.Silver, style = KittyType.label)
                        Spacer(Modifier.weight(1f))
                        Text(
                            formatBuildDate(dev.publishedAt),
                            color = KittyMono.Ash,
                            style = KittyType.meta,
                        )
                    }
                    releaseHeadline(dev.notes)?.let { line ->
                        Text(
                            line,
                            color = KittyMono.White,
                            style = KittyType.button,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        "Newer than your build Â· switch to Dev in App builds to install.",
                        color = KittyMono.Ash,
                        style = KittyType.meta,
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(KittyRadius.xs))
                            .background(Color.White.copy(alpha = 0.05f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_discord),
                            contentDescription = null,
                            tint = KittyMono.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            "AniFuse Discord",
                            color = KittyMono.White,
                            style = KittyType.button,
                        )
                        Text(
                            "Releases, help, and status.",
                            color = KittyMono.Silver,
                            style = KittyType.body,
                        )
                    }
                }
                Row(modifier = Modifier.padding(top = 4.dp)) {
                    AccentPill(
                        label = "Join Discord",
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(ANIFUSE_DISCORD_URL)),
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
                color = KittyMono.Ash,
                style = KittyType.meta,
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
    val context = LocalContext.current
    val headline = releaseHeadline(build.notes) ?: "New $channelLabel build is ready"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .feedCardSurface()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Fresh state is the accent dot; the kicker text itself stays neutral.
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(RoundedCornerShape(KittyRadius.pill))
                    .background(KittyGreen),
            )
            Spacer(Modifier.size(6.dp))
            Text(
                build.versionName,
                color = KittyMono.Ash,
                style = KittyType.label,
            )
            Spacer(Modifier.weight(1f))
            Text(
                formatBuildDate(build.publishedAt),
                color = KittyMono.Ash,
                style = KittyType.meta,
            )
        }
        Text(
            headline,
            color = KittyMono.White,
            style = KittyType.button,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            listOfNotNull(
                build.apkSizeBytes?.takeIf { it > 0 }?.let(::formatBuildSize),
                "stable/dev feed",
            ).joinToString(" Â· "),
            color = KittyMono.Ash,
            style = KittyType.meta,
        )
        build.virustotalUrl?.let { vt ->
            Text(
                "Scanned on VirusTotal · view results",
                color = KittyMono.Silver,
                style = KittyType.meta,
                modifier = Modifier.spacePress { openDownload(context, vt) },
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
            GhostPill("Later", enabled = !busy) { onLater() }
        }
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
        if (!notice.isNullOrBlank()) {
            Text(notice, color = KittyMono.Silver, style = KittyType.body)
        }
        if (replaceUrl != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostPill("Download") { onDownloadReplacement() }
                GhostPill("Uninstall") { onUninstall() }
            }
        }
    }
}

@Composable
private fun ChangelogCard(release: PublishedBuild) {
    var open by rememberSaveable(release.tag) { mutableStateOf(false) }
    FeedCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                // Version kicker: the 9.5/700 label role.
                Text(
                    release.versionName,
                    color = KittyMono.Ash,
                    style = KittyType.label,
                )
                Text(
                    formatBuildDate(release.publishedAt),
                    color = KittyMono.Ash,
                    style = KittyType.meta,
                )
            }
            if (release.prerelease) {
                Text("DEV", color = KittyMono.Silver, style = KittyType.label)
            }
            if (release.notes.isNotBlank()) {
                Spacer(Modifier.size(8.dp))
                GhostPill(if (open) "Hide" else "Read") { open = !open }
            }
        }
        if (release.notes.isBlank()) {
            Text("No notes for this build.", color = KittyMono.Ash, style = KittyType.body)
        } else if (open) {
            // Notes at 13sp, with #1F1F1F dividers between sections.
            ReleaseNotes(release.notes, modifier = Modifier.fillMaxWidth())
        } else {
            releaseHeadline(release.notes)?.let { line ->
                Text(
                    line,
                    color = KittyMono.White,
                    style = KittyType.button,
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
        color = KittyMono.Ash,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp),
    )
}

/** UI v3 card: 12dp corners, #101010 fill, 1dp #292929 edge. Flat, no shadow. */
private fun Modifier.feedCardSurface(): Modifier {
    val shape = RoundedCornerShape(KittyRadius.sm)
    return this
        .clip(shape)
        .background(KittySurfaces.card)
        .border(1.dp, KittyMono.Line, shape)
}

@Composable
private fun FeedCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .feedCardSurface()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

/** The one solid white pill on the screen. */
@Composable
private fun AccentPill(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Text(
        label,
        color = if (enabled) KittyMono.Black else KittyMono.Ash,
        style = KittyType.button,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(KittyRadius.pill))
            .background(if (enabled) KittyMono.White else KittyMono.Graphite)
            .then(if (enabled) Modifier.spacePress(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

/** Outlined ghost: 1dp #292929, 12.5/650 Silver label. Every other action. */
@Composable
private fun GhostPill(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(KittyRadius.pill)
    Text(
        label,
        color = if (enabled) KittyMono.Silver else KittyMono.Ash,
        style = KittyType.button,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .border(1.dp, KittyMono.Line, shape)
            .then(if (enabled) Modifier.spacePress(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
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
