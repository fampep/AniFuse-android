// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import site.anikitty.app.BuildConfig
import site.anikitty.app.data.friendlyFailure
import site.anikitty.app.data.updates.AppReleaseClient
import site.anikitty.app.data.updates.BuildChannel
import site.anikitty.app.data.updates.BuildChannelStore
import site.anikitty.app.data.updates.ChangelogEntry
import site.anikitty.app.data.updates.PublishedBuild
import site.anikitty.app.data.updates.UpdateInstallResult
import site.anikitty.app.data.updates.appReleaseListCache
import site.anikitty.app.data.updates.availableUpdate
import site.anikitty.app.data.updates.changelogEntries
import site.anikitty.app.data.updates.downloadAndInstall
import site.anikitty.app.data.updates.formatApkSize
import site.anikitty.app.data.updates.formatReleaseDate
import site.anikitty.app.data.updates.openDownload
import site.anikitty.app.data.updates.selectedBuildChannel
import site.anikitty.app.data.updates.uninstallThisApp
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittySpring
import site.anikitty.app.ui.theme.KittySurfaces
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.prefersReducedMotion

private const val RELEASES_URL = "https://git.anikitty.moe/anifuse/anifuse-android/releases"

/** Everything the update card can say. One of these is on screen at a time. */
private sealed interface UpdateCardState {
    data object Loading : UpdateCardState
    data class Failed(val message: String) : UpdateCardState
    data class Available(val build: PublishedBuild) : UpdateCardState
    data class Postponed(val build: PublishedBuild) : UpdateCardState
    data object UpToDate : UpdateCardState
}

/**
 * Standalone Update and Changelog screen: what is installed, whether a newer
 * build exists on the user's channel, and what changed in recent releases.
 * Reads the same release feed, channel choice, download and install path as
 * App builds. It never touches the home banner's dismissal.
 */
@Composable
fun UpdateChangelogPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val client = remember { AppReleaseClient() }
    val store = remember { BuildChannelStore(context) }
    val installed = BuildConfig.VERSION_NAME
    val channel = selectedBuildChannel(store.get(), installed)

    var releases by remember { mutableStateOf(appReleaseListCache.retained().orEmpty()) }
    var loading by remember { mutableStateOf(releases.isEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var postponed by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(-1) }
    var notice by remember { mutableStateOf<String?>(null) }
    var replaceUrl by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(setOf<String>()) }

    fun reload(force: Boolean) {
        loading = true
        error = null
        scope.launch {
            val loaded = appReleaseListCache.load(force) { client.load() }
            if (loaded != null) {
                releases = loaded
            } else if (releases.isEmpty()) {
                error = friendlyFailure(appReleaseListCache.lastFailure() ?: "Couldn't load releases")
            }
            loading = false
        }
    }

    // Paint what is cached, then revalidate so a build published a minute ago shows.
    LaunchedEffect(Unit) { reload(force = true) }

    val offer = availableUpdate(installed, channel, releases)
    val entries = changelogEntries(releases, installed)
    val card = when {
        offer != null && offer.versionName == postponed -> UpdateCardState.Postponed(offer)
        offer != null -> UpdateCardState.Available(offer)
        loading && releases.isEmpty() -> UpdateCardState.Loading
        error != null && releases.isEmpty() -> UpdateCardState.Failed(error.orEmpty())
        else -> UpdateCardState.UpToDate
    }

    fun install(build: PublishedBuild) {
        if (busy) return
        busy = true
        progress = 0
        notice = null
        replaceUrl = null
        scope.launch {
            when (val result = downloadAndInstall(context, client, build) { progress = it }) {
                UpdateInstallResult.InstallerOpened -> Unit
                UpdateInstallResult.AlreadyInstalled -> notice = "This build is already installed."
                UpdateInstallResult.NeedsPermission ->
                    notice = "Allow AniFuse to install updates, then tap Update now again."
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KittySurfaces.page),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 640.dp)
                .windowInsetsPadding(WindowInsets.statusBars),
            contentPadding = PaddingValues(
                start = KittySpace.gutter,
                end = KittySpace.gutter,
                top = KittySpace.sm,
                bottom = KittySpace.xl,
            ),
            verticalArrangement = Arrangement.spacedBy(KittySpace.lg),
        ) {
            item { ChangelogHeader(onBack = onBack) }
            item {
                UpdateCard(
                    state = card,
                    installed = installed,
                    channel = channel,
                    busy = busy,
                    progress = progress,
                    notice = notice,
                    replaceUrl = replaceUrl,
                    onUpdate = { (card as? UpdateCardState.Available)?.let { install(it.build) } },
                    onLater = { (card as? UpdateCardState.Available)?.let { postponed = it.build.versionName } },
                    onShowAgain = { postponed = null },
                    onRetry = { reload(force = true) },
                    onCheckAgain = { reload(force = true) },
                    checking = loading,
                    onDownload = { url -> openDownload(context, url) },
                    onUninstall = { uninstallThisApp(context) },
                )
            }
            item {
                Text(
                    "What's new",
                    style = KittyType.section,
                    color = KittyMono.White,
                    modifier = Modifier.padding(horizontal = KittySpace.xs),
                )
            }
            when {
                loading && entries.isEmpty() -> item { ReleaseSkeleton() }
                error != null && entries.isEmpty() -> item {
                    Notice(
                        text = error.orEmpty(),
                        action = "Try again",
                        onAction = { reload(force = true) },
                    )
                }
                entries.isEmpty() -> item {
                    Notice(text = "No releases have been published yet.")
                }
                else -> {
                    items(entries, key = { it.tag }) { entry ->
                        val open = entry.tag in expanded
                        ReleaseRow(
                            entry = entry,
                            expanded = open,
                            onToggle = {
                                expanded = if (open) expanded - entry.tag else expanded + entry.tag
                            },
                        )
                    }
                    item { AllReleasesRow() }
                }
            }
            item { Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) }
        }
    }
}

@Composable
private fun ChangelogHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = KittySpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(KittyRadius.pill))
                .border(1.dp, KittySurfaces.hairline, RoundedCornerShape(KittyRadius.pill))
                .spacePress(onBack)
                .semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = KittyMono.White,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(KittySpace.smd))
        Column {
            Text("UPDATES", style = KittyType.label, color = KittyMono.Ash)
            Text("Update & changelog", style = KittyType.heading, color = KittyMono.White)
        }
    }
}

@Composable
private fun UpdateCard(
    state: UpdateCardState,
    installed: String,
    channel: BuildChannel,
    busy: Boolean,
    progress: Int,
    notice: String?,
    replaceUrl: String?,
    checking: Boolean,
    onUpdate: () -> Unit,
    onLater: () -> Unit,
    onShowAgain: () -> Unit,
    onRetry: () -> Unit,
    onCheckAgain: () -> Unit,
    onDownload: (String) -> Unit,
    onUninstall: () -> Unit,
) {
    val reduced = prefersReducedMotion()
    val channelLabel = if (channel == BuildChannel.Dev) "dev" else "stable"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .hairlineCard()
            .then(if (reduced) Modifier else Modifier.animateContentSize(animationSpec = KittySpring.layout()))
            .padding(KittySpace.md),
        verticalArrangement = Arrangement.spacedBy(KittySpace.smd),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("INSTALLED", style = KittyType.label, color = KittyMono.Ash, modifier = Modifier.weight(1f))
            val status = when (state) {
                is UpdateCardState.Available, is UpdateCardState.Postponed -> "Update available"
                UpdateCardState.UpToDate -> "Up to date"
                else -> null
            }
            if (status != null) Tag(status, filled = state is UpdateCardState.Available)
        }
        Text(installed, style = KittyType.title, color = KittyMono.White)
        Text(
            "Build ${BuildConfig.VERSION_CODE} · $channelLabel channel",
            style = KittyType.mono,
            color = KittyMono.Ash,
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(KittySurfaces.hairline))

        when (state) {
            UpdateCardState.Loading -> {
                SkeletonBar(widthFraction = 0.5f, height = 18.dp)
                SkeletonBar(widthFraction = 0.35f, height = 12.dp)
                SkeletonBar(widthFraction = 1f, height = 44.dp, radius = KittyRadius.pill)
            }
            is UpdateCardState.Failed -> {
                Text(state.message, style = KittyType.body, color = KittyMono.Silver)
                OutlinedPill("Try again", onClick = onRetry)
            }
            is UpdateCardState.Available -> {
                val build = state.build
                Text("AniFuse ${build.versionName}", style = KittyType.heading, color = KittyMono.White)
                Text(
                    listOfNotNull(
                        formatApkSize(build.apkSizeBytes)?.let { "Size $it" },
                        formatReleaseDate(build.publishedAt).takeIf { it.isNotEmpty() },
                    ).joinToString(" · ").ifEmpty { "Newer $channelLabel build" },
                    style = KittyType.meta,
                    color = KittyMono.Silver,
                )
                if (busy) DownloadBar(progress)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(KittySpace.smd, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GreyAction("Later", enabled = !busy, onClick = onLater)
                    WhitePill(
                        label = if (busy) {
                            if (progress > 0) "Downloading $progress%" else "Starting…"
                        } else {
                            "Update now"
                        },
                        enabled = !busy,
                        onClick = onUpdate,
                    )
                }
                if (!notice.isNullOrBlank()) {
                    Text(notice, style = KittyType.meta, color = KittyMono.Silver)
                }
                if (replaceUrl != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(KittySpace.sm)) {
                        OutlinedPill("Download", onClick = { onDownload(replaceUrl) })
                        OutlinedPill("Uninstall", onClick = onUninstall)
                    }
                }
            }
            is UpdateCardState.Postponed -> {
                Text(
                    "${state.build.versionName} is ready whenever you are.",
                    style = KittyType.body,
                    color = KittyMono.Silver,
                )
                OutlinedPill("Show update", onClick = onShowAgain)
            }
            UpdateCardState.UpToDate -> {
                Text(
                    "You're on the latest $channelLabel build.",
                    style = KittyType.body,
                    color = KittyMono.Silver,
                )
                OutlinedPill(if (checking) "Checking…" else "Check again", enabled = !checking, onClick = onCheckAgain)
            }
        }
    }
}

@Composable
private fun ReleaseRow(entry: ChangelogEntry, expanded: Boolean, onToggle: () -> Unit) {
    val reduced = prefersReducedMotion()
    val notes = entry.notes(limit = if (expanded) Int.MAX_VALUE else ChangelogEntry.PREVIEW_LINES)
    val canExpand = entry.changes.size > ChangelogEntry.PREVIEW_LINES
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (reduced) Modifier else Modifier.animateContentSize(animationSpec = KittySpring.layout()))
            .then(if (canExpand) Modifier.spacePress(onToggle) else Modifier)
            .padding(horizontal = KittySpace.xs),
        verticalArrangement = Arrangement.spacedBy(KittySpace.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(entry.versionName, style = KittyType.heading, color = KittyMono.White)
            if (entry.current) {
                Spacer(Modifier.width(KittySpace.sm))
                Tag("Current", filled = false)
            }
            Spacer(Modifier.weight(1f))
            Text(
                formatReleaseDate(entry.publishedAt),
                style = KittyType.meta,
                color = KittyMono.Silver,
                textAlign = TextAlign.End,
            )
        }
        if (notes.isEmpty) {
            Text(
                "No release notes were published for this build.",
                style = KittyType.meta,
                color = KittyMono.Ash,
            )
        } else {
            notes.lines.forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(KittySpace.smd)) {
                    Text("•", style = KittyType.body, color = KittyMono.Ash)
                    Text(line, style = KittyType.body, color = KittyMono.White, modifier = Modifier.weight(1f))
                }
            }
            if (canExpand) {
                Text(
                    if (expanded) "Show less" else "+${notes.more} more changes",
                    style = KittyType.chip,
                    color = KittyMono.Silver,
                )
            }
        }
        Spacer(Modifier.height(KittySpace.xs))
        Box(Modifier.fillMaxWidth().height(1.dp).background(KittySurfaces.hairline))
    }
}

@Composable
private fun AllReleasesRow() {
    val uriHandler = LocalUriHandler.current
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        OutlinedPill("All releases on Forgejo", onClick = { runCatching { uriHandler.openUri(RELEASES_URL) } })
    }
}

@Composable
private fun Notice(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        modifier = Modifier.fillMaxWidth().hairlineCard().padding(KittySpace.md),
        verticalArrangement = Arrangement.spacedBy(KittySpace.smd),
    ) {
        Text(text, style = KittyType.body, color = KittyMono.Silver)
        if (action != null) OutlinedPill(action, onClick = onAction)
    }
}

@Composable
private fun ReleaseSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(KittySpace.lg)) {
        repeat(3) {
            Column(
                modifier = Modifier.padding(horizontal = KittySpace.xs),
                verticalArrangement = Arrangement.spacedBy(KittySpace.sm),
            ) {
                SkeletonBar(widthFraction = 0.4f, height = 20.dp)
                SkeletonBar(widthFraction = 0.9f, height = 14.dp)
                SkeletonBar(widthFraction = 0.7f, height = 14.dp)
            }
        }
    }
}

@Composable
private fun SkeletonBar(widthFraction: Float, height: androidx.compose.ui.unit.Dp, radius: androidx.compose.ui.unit.Dp = KittyRadius.xs) {
    val reduced = prefersReducedMotion()
    val pulse = if (reduced) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "skeleton")
        val value by transition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "skeletonPulse",
        )
        value
    }
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .alpha(pulse)
            .clip(RoundedCornerShape(radius))
            .background(KittySurfaces.pressed),
    )
}

@Composable
private fun DownloadBar(progress: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(KittySurfaces.hairline),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth((progress.coerceIn(0, 100)) / 100f)
                .fillMaxHeight()
                .background(KittyMono.White),
        )
    }
}

@Composable
private fun Tag(label: String, filled: Boolean) {
    val shape = RoundedCornerShape(KittyRadius.xs)
    Text(
        label,
        style = KittyType.meta,
        color = if (filled) KittyMono.Black else KittyMono.Silver,
        modifier = Modifier
            .clip(shape)
            .then(
                if (filled) Modifier.background(KittyMono.White)
                else Modifier.border(1.dp, KittySurfaces.hairline, shape),
            )
            .padding(horizontal = KittySpace.sm, vertical = KittySpace.xs),
    )
}

/** Solid white pill, the one primary action of the card. */
@Composable
private fun WhitePill(label: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        label,
        style = KittyType.chip,
        color = KittyMono.Black,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(RoundedCornerShape(KittyRadius.pill))
            .background(if (enabled) KittyMono.White else KittyMono.Silver)
            .then(if (enabled) Modifier.spacePress(onClick) else Modifier)
            .padding(horizontal = KittySpace.lg, vertical = KittySpace.smd),
    )
}

/** Outlined grey secondary action. */
@Composable
private fun OutlinedPill(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(KittyRadius.pill)
    Text(
        label,
        style = KittyType.chip,
        color = if (enabled) KittyMono.Silver else KittyMono.Ash,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(shape)
            .border(1.dp, KittySurfaces.hairline, shape)
            .then(if (enabled) Modifier.spacePress(onClick) else Modifier)
            .padding(horizontal = KittySpace.md, vertical = KittySpace.smd),
    )
}

/** Plain grey text action, such as Later. */
@Composable
private fun GreyAction(label: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        label,
        style = KittyType.chip,
        color = if (enabled) KittyMono.Silver else KittyMono.Ash,
        modifier = Modifier
            .defaultMinSize(minHeight = 44.dp)
            .then(if (enabled) Modifier.spacePress(onClick) else Modifier)
            .padding(horizontal = KittySpace.smd, vertical = KittySpace.smd),
    )
}

/** Hairline card: #101010 surface, 6dp corners, #292929 edge. Flat, no shadow. */
private fun Modifier.hairlineCard(): Modifier {
    val shape = RoundedCornerShape(KittyRadius.xs)
    return this
        .clip(shape)
        .background(KittySurfaces.card)
        .border(1.dp, KittySurfaces.hairline, shape)
}

/** Settings row that opens the screen. */
@Composable
fun UpdateChangelogRow(onClick: () -> Unit) {
    SpaceCard(onClick = onClick) {
        Text("Update & changelog", style = KittyType.heading, color = KittyMono.White)
        Spacer(Modifier.height(KittySpace.xs))
        Text(
            "Check for a new build and read what changed in recent releases.",
            style = KittyType.meta,
            color = KittyMono.Silver,
        )
    }
}
