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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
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
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittySpring
import site.anikitty.app.ui.theme.KittySurfaces
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.prefersReducedMotion
import site.anikitty.app.ui.components.KittyErrorState
import site.anikitty.app.ui.components.KittyEmptyState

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
    // Reader controls: search the notes, or narrow the list to one version.
    var query by rememberSaveable { mutableStateOf("") }
    var onlyTag by rememberSaveable { mutableStateOf<String?>(null) }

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
    val needle = query.trim()
    val visibleEntries = entries.filter { entry ->
        (onlyTag == null || entry.tag == onlyTag) &&
            (
                needle.isEmpty() ||
                    entry.versionName.contains(needle, ignoreCase = true) ||
                    entry.changes.any { it.contains(needle, ignoreCase = true) }
                )
    }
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
            item {
                SpacePageHeader(
                    title = "Update & changelog",
                    subtitle = "On this phone · $installed",
                    onBack = onBack,
                    eyebrow = "UPDATES",
                )
            }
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
            if (entries.isNotEmpty()) {
                item(key = "notes-search") {
                    // LibraryFilterField brings its own 16dp gutter; this list
                    // already has one, so pull it back to the card edge.
                    LibraryFilterField(
                        query = query,
                        onQuery = { query = it },
                        modifier = Modifier.padding(horizontal = (-KittySpace.gutter)),
                        placeholder = "Search release notes",
                    )
                }
                item(key = "notes-versions") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
                    ) {
                        SpaceChip("All versions", selected = onlyTag == null) { onlyTag = null }
                        entries.forEach { entry ->
                            SpaceChip(
                                label = entry.versionName,
                                selected = onlyTag == entry.tag,
                            ) { onlyTag = if (onlyTag == entry.tag) null else entry.tag }
                        }
                    }
                }
            }
            when {
                loading && entries.isEmpty() -> item { ReleaseSkeleton() }
                error != null && entries.isEmpty() -> item {
                    KittyErrorState(
                        title = "Couldn't load releases",
                        body = error.orEmpty().ifBlank { "Check your connection and try again." },
                        onRetry = { reload(force = true) },
                    )
                }
                entries.isEmpty() -> item {
                    KittyEmptyState(title = "No releases yet", body = "No releases have been published yet.")
                }
                visibleEntries.isEmpty() -> item {
                    Text(
                        "No release matches that filter.",
                        style = KittyType.body,
                        color = KittyMono.Silver,
                        modifier = Modifier.padding(horizontal = KittySpace.xs),
                    )
                }
                else -> {
                    items(visibleEntries, key = { it.tag }) { entry ->
                        val open = entry.tag in expanded
                        ReleaseRow(
                            entry = entry,
                            expanded = open,
                            query = needle,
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
            if (status != null) {
                // Fresh state is the accent dot; the words themselves stay neutral.
                if (state is UpdateCardState.Available) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(RoundedCornerShape(KittyRadius.pill))
                            .background(KittyGreen),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    status,
                    style = KittyType.meta,
                    color = if (state is UpdateCardState.Available) KittyMono.Silver else KittyMono.Ash,
                )
            }
        }
        Text(installed, style = KittyType.title, color = KittyMono.White)
        Text(
            "Build ${BuildConfig.VERSION_CODE} · $channelLabel channel",
            style = KittyType.mono,
            color = KittyMono.Ash,
        )
        // Dividers inside a card are #1F1F1F, never the #292929 card edge.
        Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.LineSoft))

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
                // The prompt is no use without the notes: what this build changes
                // is the reason to install it.
                if (build.notes.isNotBlank()) {
                    ReleaseNotes(body = build.notes, modifier = Modifier.fillMaxWidth())
                } else {
                    Text(
                        "No release notes were published for this build.",
                        style = KittyType.meta,
                        color = KittyMono.Ash,
                    )
                }
                if (busy) DownloadBar(progress)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(KittySpace.smd, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedPill("Later", enabled = !busy, onClick = onLater)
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
private fun ReleaseRow(
    entry: ChangelogEntry,
    expanded: Boolean,
    /** Blank shows the release as it is; anything else keeps only matching lines. */
    query: String = "",
    onToggle: () -> Unit,
) {
    val reduced = prefersReducedMotion()
    val searching = query.isNotBlank()
    val notes = entry.notes(
        limit = if (expanded || searching) Int.MAX_VALUE else ChangelogEntry.PREVIEW_LINES,
    )
    val lines = if (searching) {
        notes.lines.filter { it.contains(query, ignoreCase = true) }
    } else {
        notes.lines
    }
    val canExpand = entry.changes.size > ChangelogEntry.PREVIEW_LINES && !searching
    val headline = lines.firstOrNull()
    val body = lines.drop(1)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .hairlineCard()
            .then(if (reduced) Modifier else Modifier.animateContentSize(animationSpec = KittySpring.layout()))
            .then(if (canExpand) Modifier.spacePress(onToggle) else Modifier)
            .padding(KittySpace.md),
        verticalArrangement = Arrangement.spacedBy(KittySpace.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Version kicker: the 9.5/700 label role.
            Text(entry.versionName, style = KittyType.label, color = KittyMono.Ash)
            if (entry.current) {
                Spacer(Modifier.width(KittySpace.sm))
                Tag("Current", filled = false)
            }
            Spacer(Modifier.weight(1f))
            Text(
                formatReleaseDate(entry.publishedAt),
                style = KittyType.meta,
                color = KittyMono.Ash,
                textAlign = TextAlign.End,
            )
        }
        if (lines.isEmpty()) {
            Text(
                if (searching) {
                    "Nothing in this release matches “$query”."
                } else {
                    "No release notes were published for this build."
                },
                style = KittyType.body,
                color = KittyMono.Ash,
            )
        } else {
            if (headline != null) {
                Text(headline, style = KittyType.button, color = KittyMono.White)
            }
            if (body.isNotEmpty()) {
                // Sections inside a card are split by #1F1F1F, never by the card edge.
                Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.LineSoft))
                body.forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(KittySpace.smd)) {
                        Text("•", style = KittyType.body, color = KittyMono.Ash)
                        Text(line, style = KittyType.body, color = KittyMono.Silver, modifier = Modifier.weight(1f))
                    }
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
private fun ReleaseSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(KittySpace.smd)) {
        repeat(3) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .hairlineCard()
                    .padding(KittySpace.md),
                verticalArrangement = Arrangement.spacedBy(KittySpace.sm),
            ) {
                SkeletonBar(widthFraction = 0.4f, height = 12.dp)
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
            .clip(RoundedCornerShape(KittyRadius.pill))
            .background(KittyMono.LineSoft),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth((progress.coerceIn(0, 100)) / 100f)
                .fillMaxHeight()
                .background(KittyGreen),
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
        style = KittyType.button,
        color = KittyMono.Black,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(KittyRadius.pill))
            .background(if (enabled) KittyMono.White else KittyMono.Silver)
            .then(if (enabled) Modifier.spacePress(onClick) else Modifier)
            .padding(horizontal = KittySpace.lg, vertical = KittySpace.smd),
    )
}

/** Outlined ghost: 1dp #292929, 12.5/650 Silver label. Every non-primary action. */
@Composable
private fun OutlinedPill(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(KittyRadius.pill)
    Text(
        label,
        style = KittyType.button,
        color = if (enabled) KittyMono.Silver else KittyMono.Ash,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .border(1.dp, KittyMono.Line, shape)
            .then(if (enabled) Modifier.spacePress(onClick) else Modifier)
            .padding(horizontal = KittySpace.md, vertical = KittySpace.smd),
    )
}

/** UI v3 card: 12dp corners, #101010 surface, #292929 edge. Flat, no shadow. */
private fun Modifier.hairlineCard(): Modifier {
    val shape = RoundedCornerShape(KittyRadius.sm)
    return this
        .clip(shape)
        .background(KittySurfaces.card)
        .border(1.dp, KittyMono.Line, shape)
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
