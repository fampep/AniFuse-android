// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.MilitaryTech
import androidx.compose.material.icons.outlined.ManageAccounts
import site.anikitty.app.ui.components.IconTextAction
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Wifi
import site.anikitty.app.ui.components.ButtonLeadingIcon
import site.anikitty.app.ui.components.KittySwitch
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import site.anikitty.app.data.alerts.AiringAlerts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ToggleOff
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Home
import site.anikitty.app.ui.icons.FluentuiSystemIconsAlertOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsArrowSync
import site.anikitty.app.ui.icons.FluentuiSystemIconsArrowTrending
import site.anikitty.app.ui.icons.FluentuiSystemIconsMoviesAndTvOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsPlayFilled
import site.anikitty.app.ui.icons.FluentuiSystemIconsShareOutline
import site.anikitty.app.ui.icons.V3Icons
import site.anikitty.app.ui.theme.KittyGlass
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassSoft
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Check
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.player.PlayerUpscale
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittySurfaces
import site.anikitty.app.ui.theme.KittyType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.annotation.ExperimentalCoilApi
import coil.compose.AsyncImage
import coil.imageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import site.anikitty.app.BuildConfig
import site.anikitty.app.data.diagnostics.AppLog
import site.anikitty.app.data.diagnostics.LogCategory
import site.anikitty.app.data.diagnostics.LogLevel
import site.anikitty.app.data.download.DownloadSettings
import site.anikitty.app.data.anifuse.AnifuseApi
import site.anikitty.app.data.anifuse.AnifuseApiStore
import site.anikitty.app.data.anifuse.AnifuseHealth
import site.anikitty.app.data.anilist.AniListAuthStore
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.friendlyFailure
import site.anikitty.app.data.anilist.AniListCodeExchange
import site.anikitty.app.data.anilist.AniListOAuth
import site.anikitty.app.data.anilist.AniListSync
import site.anikitty.app.data.anilist.AniListSyncPhase
import site.anikitty.app.data.anilist.aniListSyncResultLabel
import site.anikitty.app.data.anilist.anilistShouldStampSyncFailure
import site.anikitty.app.data.servers.ServerCatalog
import site.anikitty.app.data.servers.sourcesPageSubtitle
import site.anikitty.app.data.extensions.HttpExtensionResolver
import site.anikitty.app.data.extensions.ProviderIcons
import site.anikitty.app.ui.components.ExtensionIcon
import site.anikitty.app.ui.icons.FluentuiSystemIconsBookmarkOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsHomeOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsPersonOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsSettingsOutline
import site.anikitty.app.ui.player.speedLabel
import site.anikitty.app.ui.tv.TvFocusMemory
import site.anikitty.app.ui.tv.isTelevision
import site.anikitty.app.ui.tv.rememberTvRowFocus
import site.anikitty.app.ui.theme.KittyAccent
import site.anikitty.app.ui.theme.KittyOnAccent
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.LookState
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.updates.AppReleaseClient
import site.anikitty.app.data.updates.BuildChannel
import site.anikitty.app.data.updates.BuildChannelStore
import site.anikitty.app.data.updates.PublishedBuild
import site.anikitty.app.data.updates.UpdateInstallResult
import site.anikitty.app.data.updates.appReleaseListCache
import site.anikitty.app.data.updates.availableUpdate
import site.anikitty.app.data.updates.downloadAndInstall
import site.anikitty.app.data.updates.exportAppSettings
import site.anikitty.app.data.updates.formatApkSize
import site.anikitty.app.data.updates.formatReleaseDate
import site.anikitty.app.data.updates.installedBuildChannel
import site.anikitty.app.data.updates.importAppSettings
import site.anikitty.app.data.updates.openDownload
import site.anikitty.app.data.updates.uninstallThisApp

@Composable
internal fun LookSettings(
    onExport: () -> Unit,
    onPickImport: () -> Unit,
    importNote: String?,
) {
    val context = LocalContext.current
    val palette = LocalKittyPalette.current
    val goal = LookState.weekGoalMinutes
    // Three hairline cards (look, habits, backup) instead of one loose column on the page.
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SpaceCard {
            Text("Appearance", color = palette.text, style = KittyType.heading)
            Text(
                "AniFuse stays black and white. Artwork is the only colour.",
                color = palette.muted,
                style = KittyType.caption,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                "SURFACE",
                color = palette.muted,
                style = KittyType.label,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeModeChip(
                    label = "Soft black",
                    detail = "Lifted surfaces",
                    selected = LookState.look != "amoled",
                    onClick = { LookState.setLook(context, "glass") },
                    modifier = Modifier.weight(1f),
                )
                ThemeModeChip(
                    label = "True black",
                    detail = "Flat #080808",
                    selected = LookState.look == "amoled",
                    onClick = { LookState.setLook(context, "amoled") },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        SpaceCard {
            Row(
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Remind me about shows I left",
                    color = palette.text,
                    style = KittyType.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                KittySwitch(
                    checked = LookState.abandonedReminders,
                    onCheckedChange = { LookState.setAbandonedReminders(context, it) },
                )
            }
            Box(
                Modifier
                    .padding(vertical = 8.dp)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(KittyMono.Line),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Weekly goal", color = palette.text, style = KittyType.bodySmall)
                    Text(
                        "$goal min · steps of 15",
                        color = palette.muted,
                        style = KittyType.caption,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                GoalStepButton(
                    symbol = "−",
                    description = "Lower weekly goal by 15 minutes",
                    enabled = goal > WEEK_GOAL_MIN,
                    onClick = { LookState.setWeekGoal(context, goal - 15) },
                )
                GoalStepButton(
                    symbol = "+",
                    description = "Raise weekly goal by 15 minutes",
                    enabled = goal < WEEK_GOAL_MAX,
                    onClick = { LookState.setWeekGoal(context, goal + 15) },
                )
            }
        }
        SpaceCard {
            Text("Watch progress backup", color = palette.text, style = KittyType.cardTitle)
            Text(
                "A newer save on this phone stays. This does not change MyAnimeList.",
                color = palette.muted,
                style = KittyType.caption,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
            )
            // One primary action: export is the solid white pill, import is the hairline pill.
            Button(
                onClick = onExport,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(KittyRadius.pill),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                ),
            ) {
                ButtonLeadingIcon(Icons.Outlined.FileUpload)
                Text("Export watch progress", style = KittyType.button)
            }
            OutlinedButton(
                onClick = onPickImport,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(KittyRadius.pill),
                border = BorderStroke(1.dp, palette.hairline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
            ) {
                ButtonLeadingIcon(Icons.Outlined.FileDownload)
                Text("Import watch progress", style = KittyType.button)
            }
            importNote?.let { note ->
                Text(
                    note,
                    color = palette.text,
                    style = KittyType.caption,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        SpaceCard {
            val accountSync = remember(context) {
                (context.applicationContext as? site.anikitty.app.AnikittyApp)?.accountSync
            }
            var introDbKey by remember {
                mutableStateOf(site.anikitty.app.data.skip.IntroDbKeys.userKey(context))
            }
            Text("TheIntroDB", color = palette.text, style = KittyType.cardTitle)
            Text(
                "Personal key for skip contributions. Syncs with your AniFuse account and can be sent to the TV over Wi-Fi.",
                color = palette.muted,
                style = KittyType.caption,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
            )
            OutlinedTextField(
                value = introDbKey,
                onValueChange = {
                    introDbKey = it
                    site.anikitty.app.data.skip.IntroDbKeys.save(context, it)
                    accountSync?.scheduleIntroDbKeySync(it)
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("TheIntroDB API key") },
                supportingText = {
                    Text(
                        if (introDbKey.isBlank()) {
                            "Create a key at theintrodb.org"
                        } else {
                            "Saved ${site.anikitty.app.data.skip.IntroDbKeys.mask(introDbKey)} · syncs with your account"
                        },
                        color = palette.muted,
                        style = KittyType.caption,
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.text,
                    unfocusedTextColor = palette.text,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.hairline,
                    focusedLabelColor = palette.muted,
                    unfocusedLabelColor = palette.muted,
                ),
            )
            IntroDbSendToTvRow(introDbKey = introDbKey)
        }
    }
}

/** Phone → TV TheIntroDB key over Wi-Fi (paired peer or receive code). */
@Composable
private fun IntroDbSendToTvRow(introDbKey: String) {
    val context = LocalContext.current
    val palette = LocalKittyPalette.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { site.anikitty.app.data.pair.PairedDeviceStore(context) }
    var note by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
        Text(
            "Send to TV — paste the key here, never on the remote.",
            color = palette.muted,
            style = KittyType.caption,
        )
        OutlinedTextField(
            value = code,
            onValueChange = { code = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(6) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("TV receive code (if not paired)") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = palette.text,
                unfocusedTextColor = palette.text,
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = palette.hairline,
                focusedLabelColor = palette.muted,
                unfocusedLabelColor = palette.muted,
            ),
        )
        OutlinedButton(
            onClick = {
                if (busy) return@OutlinedButton
                val key = site.anikitty.app.data.skip.IntroDbKeys.sanitize(introDbKey)
                if (key.isEmpty()) {
                    note = "Paste your TheIntroDB key above first."
                    return@OutlinedButton
                }
                busy = true
                note = "Sending to TV…"
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        sendIntroDbKeyToTv(context, store, key, code)
                    }
                    busy = false
                    note = result
                }
            },
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
            enabled = !busy,
            shape = RoundedCornerShape(KittyRadius.pill),
            border = BorderStroke(1.dp, palette.hairline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
        ) {
            Text(if (busy) "Sending…" else "Send key to TV", style = KittyType.button)
        }
        note?.let { Text(it, color = palette.text, style = KittyType.caption) }
    }
}

private fun sendIntroDbKeyToTv(
    context: android.content.Context,
    store: site.anikitty.app.data.pair.PairedDeviceStore,
    key: String,
    receiveCode: String,
): String {
    val deviceName = site.anikitty.app.data.pair.thisDeviceName(context)
    val peers = store.peers()
    if (peers.isNotEmpty()) {
        for (peer in peers) {
            val reply = site.anikitty.app.data.pair.postIntroDbKey(
                peer.host,
                peer.port,
                site.anikitty.app.data.pair.IntroDbKeyHandoff(
                    key = key,
                    deviceName = deviceName,
                    secret = peer.secret,
                ),
            )
            if (reply.ok) {
                return "Sent to ${peer.name}" + (reply.masked?.let { " · $it" } ?: "")
            }
        }
    }
    val code = receiveCode.trim().uppercase()
    if (!site.anikitty.app.data.pair.isPairCode(code)) {
        return if (peers.isEmpty()) {
            "On the TV: Contribute → Receive, or Account → Receive from phone, then type that code here."
        } else {
            "TV unreachable. Open Receive from phone on the TV and enter the code."
        }
    }
    val tvs = site.anikitty.app.data.pair.discoverTvs(context)
    if (tvs.isEmpty()) return "No TV found on this Wi-Fi."
    var lastError = "Could not send"
    for (tv in tvs) {
        val reply = site.anikitty.app.data.pair.postIntroDbKey(
            tv.host,
            tv.port,
            site.anikitty.app.data.pair.IntroDbKeyHandoff(
                key = key,
                deviceName = deviceName,
                code = code,
            ),
        )
        if (reply.ok) {
            return "Sent to ${tv.name}" + (reply.masked?.let { " · $it" } ?: "")
        }
        lastError = reply.error ?: lastError
    }
    return lastError
}

// Mirrors the clamp in LookState.setWeekGoal so the steppers dim at the ends.
private const val WEEK_GOAL_MIN = 15
private const val WEEK_GOAL_MAX = 600

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AniListProfileCard(
    auth: AniListAuthStore,
    fallbackName: String,
    syncLabel: String?,
    pendingPushCount: Int = 0,
    onOpenList: (String) -> Unit = {},
    onSignOut: () -> Unit = {},
    /** Viewer favourites from AniList; null hides the row. */
    loadFavourites: (suspend () -> List<site.anikitty.app.data.anilist.AnimeSummary>)? = null,
    onOpenAnime: (site.anikitty.app.data.anilist.AnimeSummary) -> Unit = {},
) {
    val palette = LocalKittyPalette.current
    val name = auth.username?.takeIf { it.isNotBlank() } ?: fallbackName
    val days = auth.minutesWatched / 1440
    val score = if (auth.meanScore <= 0f) "—" else auth.meanScore.toInt().toString()
    val glassSyncLabel = cloudSyncStatusLabel(syncLabel, pendingPushCount)
    // Phase busy only — SYNC · N must not disable the Sync control.
    val syncing = cloudSyncIsBusy(syncLabel)
    val mean = if (auth.meanScore <= 0f) "—" else "%.1f".format(java.util.Locale.US, auth.meanScore / 10f)
    // Spec profile header: artwork banner, avatar ring overlapping it, big
    // name, "@name · AniList connected" with the green check, then four stat
    // cards. Only AniList's own numbers are shown.
    // profile.jpg (720px = 360dp): 86dp banner, 72dp avatar with a 2dp white
    // ring overlapping its bottom edge, 28sp Bold name, 15sp handle line,
    // 42dp stat cards 6dp apart, then Favourites as 77x94dp art tiles.
    var favourites by remember { mutableStateOf<List<site.anikitty.app.data.anilist.AnimeSummary>>(emptyList()) }
    val favouritesLoader by androidx.compose.runtime.rememberUpdatedState(loadFavourites)
    LaunchedEffect(auth.userId, loadFavourites != null) {
        val load = favouritesLoader ?: return@LaunchedEffect
        favourites = runCatchingCancellable { load() }.getOrDefault(emptyList())
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(modifier = Modifier.fillMaxWidth().height(122.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .background(KittySurfaces.raised),
            ) {
                if (!auth.bannerUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = auth.bannerUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0.5f to Color.Transparent,
                                1f to KittySurfaces.page,
                            ),
                        ),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 14.dp)
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(KittySurfaces.page)
                    .border(2.dp, Color.White, CircleShape)
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(KittySurfaces.raised),
                contentAlignment = Alignment.Center,
            ) {
                if (!auth.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = auth.avatarUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Text(
                        name.take(1).uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                    )
                }
            }
        }
        Column(modifier = Modifier.padding(horizontal = 14.dp)) {
            Text(
                text = name,
                color = palette.text,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                lineHeight = 34.sp,
                letterSpacing = (-0.5).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "@$name · AniList connected",
                    color = KittyMono.Silver,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(KittyGreen),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        tint = KittyMono.Black,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            // Spec shows no status line; only surface sync while it matters.
            if (syncing || glassSyncLabel != "Connected") {
                Text(
                    text = glassSyncLabel,
                    color = if (syncing) palette.text else palette.faint,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ProfileStatCard(peopleCount(auth.animeCount), "Anime")
            ProfileStatCard(peopleCount(auth.episodesWatched), "Episodes")
            ProfileStatCard(if (auth.minutesWatched > 0) days.toString() else "—", "Days")
            ProfileStatCard(mean, "Mean")
        }
        val aboutPlain = remember(auth.about) { stripAniListAbout(auth.about) }
        if (aboutPlain.isNotBlank()) {
            Text(
                aboutPlain,
                color = palette.muted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
        }
        if (favourites.isNotEmpty()) {
            ProfileSectionHeading("Favourites", onMore = { onOpenList("favourites") })
            androidx.compose.foundation.lazy.LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(favourites.size, key = { favourites[it].id }) { index ->
                    val anime = favourites[index]
                    Box(
                        modifier = Modifier
                            .size(width = 77.dp, height = 94.dp)
                            .spacePress { onOpenAnime(anime) }
                            .clip(RoundedCornerShape(5.dp))
                            .background(KittySurfaces.raised)
                            .border(1.dp, KittySurfaces.hairline, RoundedCornerShape(5.dp)),
                    ) {
                        AsyncImage(
                            model = anime.coverImageUrl,
                            contentDescription = anime.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
            }
        }
        ProfileSectionHeading("Lists")
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LibraryTabPill("Watching ${auth.watchingCount}", selected = false) { onOpenList("watching") }
            LibraryTabPill("Completed ${auth.completedCount}", selected = false) { onOpenList("done") }
            LibraryTabPill("Planning ${auth.planningCount}", selected = false) { onOpenList("plan") }
            LibraryTabPill("Paused ${auth.pausedCount}", selected = false) { onOpenList("paused") }
            LibraryTabPill("Dropped ${auth.droppedCount}", selected = false) { onOpenList("dropped") }
        }
        if (!syncLabel.isNullOrBlank() && !syncing) {
            Text(
                syncLabel,
                color = palette.muted,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
        }
    }
}

/** UI v3 section heading: 16sp/750/-0.35 with a chevron when it opens. */
@Composable
private fun ProfileSectionHeading(title: String, onMore: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onMore != null) Modifier.spacePress(onMore) else Modifier)
            .padding(horizontal = 14.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = KittyType.section,
            color = KittyMono.White,
            modifier = Modifier.weight(1f).sectionHeading(),
        )
        if (onMore != null) {
            Icon(
                V3Icons.ChevronRight,
                contentDescription = "Open $title",
                tint = KittyMono.Ash,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** UI v3 stat tile: 12dp radius on #101010, #1F1F1F edge, 17/800 value over a caps label. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.ProfileStatCard(value: String, label: String) {
    val shape = RoundedCornerShape(KittyRadius.sm)
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.LineSoft, shape)
            .padding(vertical = 11.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            value,
            color = KittyMono.White,
            fontSize = 17.sp,
            fontWeight = FontWeight(800),
            letterSpacing = (-0.6).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            label.uppercase(),
            color = KittyMono.Ash,
            fontSize = 9.5.sp,
            fontWeight = FontWeight(700),
            letterSpacing = 0.2.sp,
            maxLines = 1,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.StatDivider() {
    Box(
        Modifier
            .width(1.dp)
            .height(60.dp)
            .background(KittyMono.Line),
    )
}

@Composable
internal fun androidx.compose.foundation.layout.RowScope.ProfileStat(
    value: String,
    label: String,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val palette = LocalKittyPalette.current
        Text(
            value,
            color = palette.text,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
        )
        Text(
            label,
            color = palette.muted,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
        )
    }
}

@Composable
internal fun SettingsFeed(
    demo: Boolean = false,
    catalog: ServerCatalog,
    aniList: AniListClient,
    aniListAuth: AniListAuthStore,
    aniListSync: AniListSync,
    anifuseApi: AnifuseApi,
    anifuseStore: AnifuseApiStore,
    accountLabel: String,
    syncLabel: String?,
    pendingPushCount: Int = 0,
    onSyncLabel: (String?) -> Unit,
    linkStatus: String?,
    onLinkStatus: (String?) -> Unit,
    linkTick: Int,
    onLinkTick: () -> Unit,
    onAccountReady: () -> Unit = {},
    onSignOut: () -> Unit,
    onOpenStore: () -> Unit,
    onClose: () -> Unit = {},
    onOpenBuilds: () -> Unit,
    onOpenChangelog: (() -> Unit)? = null,
    onOpenDiagnostics: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenSnapshots: () -> Unit = {},
    onOpenProviders: () -> Unit = {},
    onOpenLibrary: (String) -> Unit = {},
    onOpenInbox: () -> Unit = {},
    onOpenForum: () -> Unit = {},
    onOpenChat: () -> Unit = {},
    homeLayout: HomeLayoutStore,
    openAccountTick: Int = 0,
    onExportProgress: () -> Unit = {},
    onImportProgress: suspend (String) -> String = { "Import isn't available" },
    accountStore: site.anikitty.app.data.account.AccountStore? = null,
    accountApi: site.anikitty.app.data.account.AccountApi? = null,
    accountSync: site.anikitty.app.data.account.AccountSync? = null,
    onAccountSignOut: () -> Unit = {},
    aniListAutoSync: Boolean = true,
    onAniListAutoSync: (Boolean) -> Unit = {},
    history: List<site.anikitty.app.data.local.WatchHistoryEntity> = emptyList(),
    onResume: (site.anikitty.app.data.local.WatchHistoryEntity) -> Unit = {},
    onOpenReminders: (() -> Unit)? = null,
    onOpenManga: (() -> Unit)? = null,
    onOpenMangaSources: (() -> Unit)? = null,
    onOpenMangaLibrary: (() -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    // Update & changelog and the tips sheet open over the feed rather than as a
    // settings page: both bring their own scroll and their own back handling.
    var showUpdatesPage by remember { mutableStateOf(false) }
    var showTips by remember { mutableStateOf(false) }
    if (showUpdatesPage) {
        UpdateInstallPage(onBack = { showUpdatesPage = false })
        return
    }
    val selectedId by catalog.selectedId.collectAsStateWithLifecycle()
    val resolvers by catalog.resolvers.collectAsStateWithLifecycle()
    val installedExt by catalog.extensions.installed.collectAsStateWithLifecycle()
    val accountProfile by remember(accountSync) {
        accountSync?.profile
            ?: MutableStateFlow<site.anikitty.app.data.account.AccountUser?>(null)
    }.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var extensionStatus by remember { mutableStateOf<String?>(null) }
    val importProgress by rememberUpdatedState(onImportProgress)
    var importNote by remember { mutableStateOf<String?>(null) }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader().use { reader ->
                            val out = StringBuilder()
                            val buf = CharArray(8192)
                            while (out.length <= 2_000_000) {
                                val count = reader.read(buf)
                                if (count < 0) break
                                val room = 2_000_001 - out.length
                                out.append(buf, 0, minOf(count, room))
                                if (count > room) break
                            }
                            out.toString()
                        }
                    }
                }.getOrNull()
            }
            importNote = withContext(Dispatchers.IO) {
                if (text == null) {
                    "Couldn't read that file"
                } else {
                    importProgress(text)
                }
            }
        }
    }

    // linkTick bumps after save/clear so Compose re-reads prefs-backed isLinked.
    // AniList sign-in is retired, so this stays false; MyAnimeList is the list sync.
    val isLinked = linkTick.let { aniListAuth.isLinked }
    val malState by site.anikitty.app.data.mal.MalAccount.state.collectAsStateWithLifecycle()
    val malDetail = when {
        demo -> "Demo library"
        !site.anikitty.app.data.mal.MalAccount.isConfigured() -> "Not available in this build"
        malState.connected -> malState.name?.takeIf { it.isNotBlank() }?.let { "Connected as @$it" } ?: "Connected"
        else -> "Not connected"
    }
    val television = isTelevision()
    // Phone Profile tab: the profile is the root and Settings opens from its gear.
    val splitProfile = !television && onOpenReminders != null
    val rootPage = settingsRoot(splitProfile)
    var page by rememberSaveable { mutableStateOf(rootPage) }
    var pageTrail by rememberSaveable { mutableStateOf("") }
    var navBack by remember { mutableStateOf(false) }
    fun go(next: String) {
        if (next == page) return
        pageTrail = settingsPush(pageTrail, page)
        navBack = false
        page = next
    }
    fun back() {
        val (prev, rest) = settingsPop(pageTrail, rootPage)
        pageTrail = rest
        navBack = true
        page = prev
    }
    val myLevel = rememberLevel()
    val reducedPages = site.anikitty.app.ui.theme.prefersReducedMotion()
    LaunchedEffect(accountStore?.sessionToken) {
        if (accountStore?.signedIn == true) site.anikitty.app.data.account.AccountLevels.syncNow()
    }
    // Week rank for the level card's leaderboard row, and unread team news.
    var weekRank by remember { mutableStateOf<String?>(null) }
    var newsUnread by remember { mutableIntStateOf(0) }
    LaunchedEffect(accountStore?.sessionToken, page) {
        val api = accountApi ?: return@LaunchedEffect
        val token = accountStore?.takeIf { it.signedIn }?.sessionToken
        if (page != "hub" && page != "profile") return@LaunchedEffect
        if (token != null) {
            weekRank = runCatchingCancellable { api.leaderboard("week", token, limit = 1) }.getOrNull()
                ?.myRank?.takeIf { it > 0 }?.let { "#$it" }
        }
        newsUnread = runCatchingCancellable { api.announcements(token, limit = 1) }.getOrNull()?.unread ?: 0
    }
    LaunchedEffect(openAccountTick) {
        if (openAccountTick > 0) go("account")
    }
    BackHandler {
        if (page != rootPage) back() else onClose()
    }
    val selectedName = resolvers.firstOrNull { it.server.id == selectedId }?.server?.name ?: "None selected"
    val homeShown = homeLayout.sections().count { it.enabled }
    val apiEndpoint by anifuseStore.baseUrl.collectAsStateWithLifecycle()
    val disabledExtIds by catalog.extensions.disabled.collectAsStateWithLifecycle()
    var healthTick by remember { mutableIntStateOf(0) }
    WhileStarted {
        while (true) {
            delay(2_400)
            healthTick++
        }
    }
    // Refresh cooled soft-blocks on the same cadence as the Race dock.
    val coldKeys = remember(resolvers, selectedId, disabledExtIds, healthTick) {
        catalog.coldProviderKeys()
    }
    // Disabled extensions leave the failover chain but stay listed on the
    // sources page so they can be re-enabled.
    val sourceRows = remember(resolvers, installedExt, disabledExtIds) {
        val enabledIds = resolvers.map { it.server.id }.toSet()
        buildList {
            // Live sites first (including ones the user toggled off).
            catalog.bundledServers.forEach { add(it) }
            resolvers.forEach { resolver ->
                if (resolver.server.id !in catalog.bundledSiteIds) add(resolver.server)
            }
            installedExt.forEach { manifest ->
                if (manifest.id !in enabledIds && manifest.id !in catalog.bundledSiteIds) {
                    add(HttpExtensionResolver(manifest).server)
                }
            }
        }.distinctBy { it.id }
    }
    // Lookup order. Until the user drags something, today's implicit order shows.
    val savedOrder by catalog.extensions.order.collectAsStateWithLifecycle()
    val customOrder by catalog.extensions.customOrder.collectAsStateWithLifecycle()
    val reorderRows = remember(sourceRows) { sourceRows.filter { it.id != catalog.anifuseExtensionId } }
    val fallbackRow = remember(sourceRows) { sourceRows.firstOrNull { it.id == catalog.anifuseExtensionId } }
    val rowById = remember(reorderRows) { reorderRows.associateBy { it.id } }
    val baseIds = remember(reorderRows, savedOrder, customOrder) {
        site.anikitty.app.data.extensions.mergeSourceOrder(
            if (customOrder) savedOrder else emptyList(),
            reorderRows.map { it.id },
        )
    }
    // Live order while a drag is in flight; cleared once the saved order catches up.
    var dragIds by remember { mutableStateOf<List<String>?>(null) }
    val shownIds = dragIds ?: baseIds
    LaunchedEffect(baseIds) { if (dragIds == baseIds) dragIds = null }
    // Extensions page: one health rule for the rows, the summary card and the subtitle.
    fun extHealth(id: String, name: String): ExtensionHealth = when {
        !catalog.extensions.isEnabled(id) -> ExtensionHealth.Off
        id.lowercase() in coldKeys || name.trim().lowercase() in coldKeys -> ExtensionHealth.Unreachable
        else -> ExtensionHealth.Healthy
    }
    val extCounts = remember(shownIds, rowById, coldKeys, disabledExtIds) {
        val states = shownIds.mapNotNull { id -> rowById[id]?.let { extHealth(id, it.name) } }
        ExtensionCounts(
            total = states.size,
            healthy = states.count { it == ExtensionHealth.Healthy },
            unreachable = states.count { it == ExtensionHealth.Unreachable },
            off = states.count { it == ExtensionHealth.Off },
        )
    }
    var extQuery by rememberSaveable { mutableStateOf("") }
    val extNeedle = extQuery.trim()
    val extFiltering = extNeedle.isNotEmpty()
    val visibleExtIds = if (!extFiltering) {
        shownIds
    } else {
        shownIds.filter { id -> rowById[id]?.name?.contains(extNeedle, ignoreCase = true) == true }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalKittyPalette.current.page)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(bottom = if (television) 24.dp else 100.dp),
    ) {
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val backward = navBack || targetState == rootPage
                site.anikitty.app.ui.theme.KittyTransition.page(
                    forward = !backward,
                    reduced = reducedPages,
                )
            },
            label = "settingsPage",
        ) { current ->
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        val extDrag = rememberExtensionDragState(
            listState = listState,
            onSwap = { dragged, target ->
                val cur = dragIds ?: baseIds
                val from = cur.indexOf(dragged)
                val to = cur.indexOf(target)
                if (from >= 0 && to >= 0) {
                    dragIds = site.anikitty.app.data.extensions.moveSource(cur, from, to)
                }
            },
            onCommit = {
                val next = dragIds
                if (next != null && next != baseIds) {
                    catalog.setSourceOrder(next)
                    val lead = next.firstOrNull { catalog.extensions.isEnabled(it) }
                    extensionStatus = lead?.let { id ->
                        "${rowById[id]?.name ?: id} is checked first"
                    }
                } else {
                    dragIds = null
                }
            },
        )
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
        LazyColumn(
            state = listState,
            modifier = if (television && current != "hub") {
                Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxHeight()
            } else {
                Modifier.fillMaxSize()
            },
            contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (current) {
                "profile" -> {
                        item(key = "profile-overview") {
                            ProfileOverview(
                                level = if (accountStore?.signedIn == true) myLevel else null,
                                user = accountProfile ?: accountStore?.takeIf { it.signedIn }?.snapshot(),
                                fallbackName = accountLabel,
                                history = history,
                                loadXpHistory = run {
                                    val token = accountStore?.takeIf { it.signedIn }?.sessionToken?.takeIf { it.isNotBlank() }
                                    val api = accountApi
                                    val load: (suspend () -> List<site.anikitty.app.data.account.XpHistoryDto>)? =
                                        if (token != null && api != null) {
                                            suspend { api.xpHistory(token, limit = 6) }
                                        } else {
                                            null
                                        }
                                    load
                                },
                                onSettings = { go("hub") },
                                onResume = onResume,
                                onOpenReminders = { onOpenReminders?.invoke() },
                                onOpenList = { onOpenLibrary(it) },
                            )
                        }
                    item(key = "profile-more") {
                        SettingsGroup(title = "More") {
                            SettingsHubRow(
                                icon = Icons.Outlined.ManageAccounts,
                                title = "AniFuse account",
                                detail = if (accountStore?.signedIn == true) {
                                    "Profile, security, devices and data"
                                } else {
                                    "Sign in or create an account"
                                },
                                onClick = { go("anifuseaccount") },
                            )
                            if (accountStore?.signedIn == true) {
                                SettingsDivider()
                                SettingsHubRow(
                                    icon = Icons.Outlined.MilitaryTech,
                                    title = "Level & badges",
                                    detail = weekRank?.let { "XP, roles and the weekly board · $it" } ?: "XP, roles and the weekly board",
                                    onClick = { go("level") },
                                )
                            }
                            if (isLinked && !demo) {
                                SettingsDivider()
                                SettingsHubRow(
                                    icon = Icons.Outlined.Person,
                                    title = "AniList profile",
                                    detail = "Favourites, lists and sync",
                                    onClick = { go("anilistprofile") },
                                )
                            }
                            if (!demo && site.anikitty.app.data.mal.MalAccount.isConfigured()) {
                                val mal by site.anikitty.app.data.mal.MalAccount.state.collectAsStateWithLifecycle()
                                SettingsDivider()
                                SettingsHubRow(
                                    icon = Icons.Outlined.Person,
                                    title = "MyAnimeList",
                                    detail = if (mal.connected) "@${mal.name ?: "connected"} · list sync" else "Connect to sync your list",
                                    onClick = { go("mal") },
                                    avatarUrl = mal.picture,
                                    useAvatar = mal.connected && mal.picture != null,
                                )
                            }
                            if (accountStore != null && accountApi != null) {
                                SettingsDivider()
                                SettingsHubRow(
                                    icon = Icons.Outlined.Forum,
                                    title = "Community",
                                    detail = "Live room, your people and site pulse",
                                    onClick = { go("community") },
                                )
                            }
                        }
                    }
                }
                "level" -> {
                    item(key = "level-header") {
                        SpacePageHeader(
                            title = "Level & badges",
                            subtitle = "Your XP, role and badges, and the weekly board.",
                            onBack = { back() },
                            eyebrow = "PROFILE",
                        )
                    }
                    if (accountStore != null && accountApi != null && accountStore.signedIn) {
                        item(key = "profile-level") {
                            ProfileLevelCard(
                                myLevel,
                                modifier = Modifier.padding(bottom = 8.dp),
                                onLeaderboard = { go("leaderboard") },
                                rankLabel = weekRank,
                                loadXpHistory = accountStore.sessionToken?.takeIf { it.isNotBlank() }?.let { t ->
                                    suspend { accountApi.xpHistory(t) }
                                },
                            )
                        }
                    }
                }
                "anilistprofile" -> {
                    item(key = "anilist-profile-header") {
                        SpacePageHeader(
                            title = "AniList profile",
                            subtitle = "Favourites and lists from your linked AniList account.",
                            onBack = { back() },
                            eyebrow = "PROFILE",
                        )
                    }
                    if (isLinked && !demo) {
                        item(key = "profile-header") {
                            AniListProfileCard(
                                auth = aniListAuth,
                                fallbackName = accountLabel,
                                syncLabel = syncLabel,
                                pendingPushCount = pendingPushCount,
                                onOpenList = { onOpenLibrary(it) },
                                loadFavourites = aniListAuth.accessToken?.takeIf { it.isNotBlank() }?.let { token ->
                                    suspend { aniList.favourites(token, aniListAuth.userId) }
                                },
                            )
                        }
                    }
                }
                "mal" -> {
                    item(key = "mal-header") {
                        SpacePageHeader(
                            title = "MyAnimeList",
                            subtitle = "Your list sync. Progress, status and scores go to MyAnimeList.",
                            onBack = { back() },
                            eyebrow = "SYNC",
                        )
                    }
                    item(key = "mal-card") { MalAccountCard(accountStore = accountStore, accountSync = accountSync) }
                }
                "community" -> {
                    item(key = "community-header") {
                        SpacePageHeader(
                            title = "Community",
                            subtitle = "People you follow and what's happening on AniFuse.",
                            onBack = { back() },
                            eyebrow = "PROFILE",
                        )
                    }
                    if (accountStore != null && accountApi != null) {
                        if (accountStore.signedIn) {
                            item(key = "profile-community") {
                                ProfileCommunityCard(
                                    accountStore = accountStore,
                                    accountApi = accountApi,
                                    loadGenres = aniListAuth.accessToken?.takeIf { it.isNotBlank() && isLinked && !demo }
                                        ?.let { token -> suspend { aniList.viewerTopGenres(token) } },
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            }
                        }
                        item(key = "community-pulse") {
                            AccountPulseCard(
                                accountApi = accountApi,
                                accountSync = accountSync,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                    }
                }
                "anifuseaccount" -> {
                    val signedIn = accountStore?.signedIn == true
                    item(key = "anifuse-account-header") {
                        SpacePageHeader(
                            title = "AniFuse account",
                            subtitle = if (signedIn) {
                                "Profile, security, devices and data in one place."
                            } else {
                                "Sign in to sync your library, level and devices."
                            },
                            onBack = { back() },
                            eyebrow = "ACCOUNT",
                        )
                    }
                    if (accountStore != null && accountApi != null && accountSync != null) {
                        item(key = "anifuse-account-card") {
                            AniFuseAccountCard(
                                accountStore = accountStore,
                                accountApi = accountApi,
                                accountSync = accountSync,
                                aniListLinked = isLinked && !demo,
                                modifier = Modifier.padding(bottom = 8.dp),
                                onSignOut = onAccountSignOut,
                            )
                        }
                    }
                    // Security and Devices were two single-row groups back to back;
                    // one "Account" group reads as a block instead of two slivers.
                    item(key = "anifuse-account-security-devices") {
                        SettingsGroup(title = "Account") {
                            if (signedIn) {
                                SettingsHubRow(
                                    icon = Icons.Outlined.Security,
                                    title = "Password & two-factor",
                                    detail = "Password, authenticator and backup codes",
                                    onClick = { go("security") },
                                )
                                SettingsDivider()
                            }
                            SettingsHubRow(
                                icon = Icons.Outlined.Devices,
                                title = "Devices",
                                detail = if (demo) "Not available in the demo" else "This phone, other devices and TV pairing",
                                onClick = { go("devices") },
                            )
                        }
                    }
                    item(key = "anifuse-account-connections") {
                        SettingsGroup(title = "Connections & data") {
                            SettingsHubRow(
                                icon = Icons.Outlined.Sync,
                                title = "MyAnimeList",
                                detail = malDetail,
                                onClick = { go("mal") },
                            )
                            SettingsDivider()
                            SettingsHubRow(
                                icon = Icons.Outlined.Assessment,
                                title = "Data report",
                                detail = "What AniFuse keeps on this phone",
                                onClick = { go("data") },
                            )
                            if (accountApi != null) {
                                SettingsDivider()
                                SettingsHubRow(
                                    icon = Icons.Outlined.Storage,
                                    title = "Account & data",
                                    detail = "Export your data or delete the account",
                                    onClick = { go("accountdata") },
                                )
                            }
                        }
                    }
                    if (signedIn && isStaff(myLevel?.staffRole)) {
                        item(key = "anifuse-account-admin") {
                            SettingsGroup(title = "Staff") {
                                SettingsHubRow(
                                    icon = Icons.Outlined.AdminPanelSettings,
                                    title = "Admin",
                                    detail = "Roles, reports and announcements",
                                    onClick = { go("admin") },
                                )
                            }
                        }
                    }
                }
                "hub" -> {
                    if (splitProfile) {
                        item(key = "settings-header") {
                            SpacePageHeader(
                                title = "Settings",
                                subtitle = if (demo) "Sample library. Nothing is linked." else "",
                                onBack = { back() },
                            )
                        }
                    } else {
                        if (isLinked && !demo) {
                            item(key = "profile-header") {
                                AniListProfileCard(
                                    auth = aniListAuth,
                                    fallbackName = accountLabel,
                                    syncLabel = syncLabel,
                                    pendingPushCount = pendingPushCount,
                                    onOpenList = { onOpenLibrary(it) },
                                    loadFavourites = aniListAuth.accessToken?.takeIf { it.isNotBlank() }?.let { token ->
                                        suspend { aniList.favourites(token, aniListAuth.userId) }
                                    },
                                )
                            }
                        }
                        item {
                            // settings.jpg: a bare 32sp Bold title at the 14dp gutter.
                            Text(
                                "Settings",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 32.sp,
                                lineHeight = 38.sp,
                                letterSpacing = (-0.6).sp,
                                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 6.dp),
                            )
                            if (demo) {
                                Text(
                                    "Sample library. Nothing is linked.",
                                    color = KittyMono.Silver,
                                    fontSize = 15.sp,
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                )
                            }
                        }
                        if (accountStore != null && accountApi != null && accountSync != null) {
                            item {
                                AniFuseAccountCard(
                                    accountStore = accountStore,
                                    accountApi = accountApi,
                                    accountSync = accountSync,
                                    aniListLinked = isLinked && !demo,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                    onSignOut = onAccountSignOut,
                                )
                            }
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(androidx.compose.foundation.rememberScrollState())
                                        .padding(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    SpaceChip("MyAnimeList", selected = false, icon = Icons.Outlined.Sync) { go("mal") }
                                    SpaceChip("Security", selected = false, icon = Icons.Outlined.Security) { go("security") }
                                    SpaceChip("Account & data", selected = false, icon = Icons.Outlined.Storage) { go("accountdata") }
                                    SpaceChip("Devices", selected = false, icon = Icons.Outlined.Devices) { go("devices") }
                                    SpaceChip("Leaderboard", selected = false, icon = Icons.Outlined.EmojiEvents) { go("leaderboard") }
                                    SpaceChip(if (newsUnread > 0) "Team news · $newsUnread" else "Team news", selected = false, icon = Icons.Outlined.Campaign) { go("news") }
                                    SpaceChip("Data report", selected = false, icon = Icons.Outlined.Assessment) { go("data") }
                                    if (accountStore.signedIn && isStaff(myLevel?.staffRole)) {
                                        SpaceChip("Admin", selected = false, icon = Icons.Outlined.AdminPanelSettings) { go("admin") }
                                    }
                                }
                            }
                            if (accountStore.signedIn) {
                                item(key = "profile-level") {
                                    ProfileLevelCard(
                                        myLevel,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                        onLeaderboard = { go("leaderboard") },
                                        rankLabel = weekRank,
                                        loadXpHistory = accountStore.sessionToken?.takeIf { it.isNotBlank() }?.let { t ->
                                            suspend { accountApi.xpHistory(t) }
                                        },
                                    )
                                }
                            }
                            item {
                                AccountPulseCard(
                                    accountApi = accountApi,
                                    accountSync = accountSync,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            }
                            if (accountStore.signedIn) {
                                item(key = "profile-community") {
                                    ProfileCommunityCard(
                                        accountStore = accountStore,
                                        accountApi = accountApi,
                                        loadGenres = aniListAuth.accessToken?.takeIf { it.isNotBlank() && isLinked && !demo }
                                            ?.let { token -> suspend { aniList.viewerTopGenres(token) } },
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                    item {
                        SettingsHubBody(
                            wide = television,
                            demo = demo,
                            aniListDetail = "MyAnimeList · $malDetail",
                            homeShown = homeShown,
                            sourceName = selectedName,
                            apiEndpoint = apiEndpoint,
                            playerSummary = run {
                                val prefs = context.getSharedPreferences("anikitty_player", 0)
                                val next = prefs.getBoolean("auto_next", true)
                                val speed = prefs.getFloat("playback_speed", 1f).coerceIn(0.25f, 3f)
                                val cap = prefs.getInt("quality_ceiling", 0)
                                listOf(
                                    if (next) "Autoplay on" else "Autoplay off",
                                    speedLabel(speed),
                                    qualityLabel(cap),
                                ).joinToString(" · ")
                            },
                            onOpen = { go(it) },
                            onOpenInbox = onOpenInbox,
                            onOpenDownloads = { onOpenLibrary("downloads") },
                            onOpenForum = onOpenForum,
                            onOpenBuilds = onOpenBuilds,
                            onOpenChangelog = onOpenChangelog,
                            onOpenDiagnostics = onOpenDiagnostics,
                            onOpenStats = onOpenStats,
                            onOpenSnapshots = onOpenSnapshots,
                            onOpenAccountPage = if (splitProfile) {
                                { go("anifuseaccount") }
                            } else {
                                null
                            },
                            accountDetail = when {
                                accountStore?.signedIn == true -> accountStore?.username?.takeIf { it.isNotBlank() }
                                    ?.let { "@$it · security, devices, data" } ?: "Security, devices, data"
                                else -> "Sign in or create an account"
                            },
                            onOpenReminders = if (splitProfile) onOpenReminders else null,
                            onOpenManga = onOpenManga,
                            onOpenMangaSources = onOpenMangaSources,
                            onOpenMangaLibrary = onOpenMangaLibrary,
                            newsUnread = newsUnread,
                            onOpenUpdatesPage = { showUpdatesPage = true },
                            onOpenTips = { showTips = true },
                        )
                    }
                }
                "security" -> {
                    if (accountStore != null && accountApi != null) {
                        item(key = "account-security") {
                            AccountSecurityPage(
                                accountStore = accountStore,
                                accountApi = accountApi,
                                bannerUrl = aniListAuth.bannerUrl,
                                onOpenDevices = { go("devices") },
                                onBack = { back() },
                            )
                        }
                    }
                }
                "accountdata" -> {
                    if (accountApi != null) {
                        item(key = "account-data") {
                            AccountDataPage(
                                accountApi = accountApi,
                                accountSync = accountSync,
                                signedIn = !accountStore?.sessionToken.isNullOrBlank(),
                                bannerUrl = aniListAuth.bannerUrl,
                                onExport = { go("data") },
                                onBack = { back() },
                            )
                        }
                    }
                }
                "leaderboard" -> {
                    if (accountApi != null) {
                        item(key = "leaderboard") {
                            LeaderboardPage(
                                accountApi = accountApi,
                                token = accountStore?.takeIf { it.signedIn }?.sessionToken,
                                myUsername = accountStore?.takeIf { it.signedIn }?.username,
                                onBack = { back() },
                                myAvatarUrl = accountStore?.takeIf { it.signedIn }?.avatarUrl,
                                myLevel = myLevel?.level,
                                myStaffRole = myLevel?.staffRole,
                            )
                        }
                    }
                }
                "applock" -> {
                    item(key = "applock") {
                        Column {
                            SpacePageHeader(
                                title = "App lock",
                                subtitle = "Ask for your fingerprint, face or screen lock when AniFuse opens.",
                                onBack = { back() },
                                eyebrow = "PRIVACY",
                            )
                            AppLockSettings(Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                        }
                    }
                }
                "news" -> {
                    if (accountApi != null) {
                        item(key = "news") {
                            AnnouncementsPage(
                                accountApi = accountApi,
                                token = accountStore?.takeIf { it.signedIn }?.sessionToken,
                                isAdmin = accountStore?.signedIn == true && myLevel?.staffRole == "admin",
                                onBack = { back() },
                                onUnreadCleared = { newsUnread = 0 },
                            )
                        }
                    }
                }
                "admin" -> {
                    val token = accountStore?.sessionToken
                    if (accountApi != null && !token.isNullOrBlank() && isStaff(myLevel?.staffRole)) {
                        item(key = "admin") {
                            AdminPage(
                                accountApi = accountApi,
                                token = token,
                                myRole = myLevel?.staffRole,
                                onBack = { back() },
                            )
                        }
                    }
                }
                "devices" -> {
                    item {
                        SpacePageHeader(
                            title = "Devices",
                            subtitle = "Every signed-in device, its IP, and the TV pairing code.",
                            onBack = { back() },
                            eyebrow = "PAIR",
                            trailing = {
                                SpaceHeaderChrome {
                                    when {
                                        demo -> SpaceChromeAction("Demo")
                                        malState.connected -> SpaceChromeAction("Synced")
                                        site.anikitty.app.data.mal.MalAccount.isConfigured() -> SpaceChromeAction(
                                            "Connect",
                                            onClick = { site.anikitty.app.data.mal.MalAccount.connect(context) },
                                        )
                                        else -> SpaceChromeAction("Local")
                                    }
                                }
                            },
                        )
                    }
                    item {
                        DevicePairingPage(
                            demo = demo,
                            linked = malState.connected,
                            accountLabel = when {
                                demo -> "Demo library"
                                malState.connected -> malState.name?.takeIf { it.isNotBlank() }?.let { "@$it" }
                                    ?: accountLabel.ifBlank { "Signed in" }
                                else -> "Not signed in"
                            },
                            onSignIn = { site.anikitty.app.data.mal.MalAccount.connect(context) },
                            onSignOut = { if (demo) onSignOut() else site.anikitty.app.data.mal.MalAccount.disconnect() },
                        )
                    }
                    if (accountStore != null && accountApi != null && accountSync != null) {
                        item {
                            AccountDevicesCard(
                                accountStore = accountStore,
                                accountApi = accountApi,
                                accountSync = accountSync,
                                onSignedOut = onAccountSignOut,
                            )
                        }
                    }
                }
                // Old "AniList link" page key: list sync is MyAnimeList now.
                "account" -> {
                    item {
                        SpacePageHeader(
                            title = "MyAnimeList",
                            subtitle = if (demo) {
                                "Sample library. Nothing is linked."
                            } else {
                                "Lists and progress sync. Your AniFuse profile stays separate."
                            },
                            onBack = { back() },
                            eyebrow = "SYNC",
                            trailing = if (demo) {
                                { SpaceHeaderChrome { SpaceChromeAction("Leave demo", onClick = onSignOut) } }
                            } else {
                                null
                            },
                        )
                    }
                    if (!demo) {
                        item(key = "account-mal") { MalAccountCard(accountStore = accountStore, accountSync = accountSync) }
                    }
                }
                "home" -> {
                    item {
                        SpacePageHeader(
                            title = "Home",
                            subtitle = "Turn rows on or off, and move them.",
                            onBack = { back() },
                            eyebrow = "LAYOUT",
                            trailing = {
                                SpaceHeaderChrome {
                                    SpaceChromeAction("$homeShown on")
                                }
                            },
                        )
                    }
                    item { HomeLayoutSettings(homeLayout) }
                }
                "sources" -> {
                    // extensions.jpg concept: numbered hairline rows the user drags into
                    // lookup order. Top is checked first. Status comes from real provider
                    // health; there is no per-title availability on this page.
                    item(key = "ext-header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 4.dp, end = 14.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .spacePress { back() }
                                    .semantics { contentDescription = "Back" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Column(Modifier.padding(start = 2.dp, top = 4.dp)) {
                                Text("Extensions", color = Color.White, style = KittyType.title)
                                Text(
                                    buildString {
                                        append("${extCounts.total} sources · ${extCounts.healthy} healthy")
                                        if (extCounts.unreachable > 0) append(" · ${extCounts.unreachable} unreachable")
                                    },
                                    color = KittyMono.Silver,
                                    style = KittyType.caption,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                    if (shownIds.isNotEmpty()) {
                        item(key = "ext-summary") {
                            ExtensionSummaryCard(
                                total = extCounts.total,
                                healthy = extCounts.healthy,
                                unreachable = extCounts.unreachable,
                                off = extCounts.off,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }
                    }
                    if (shownIds.size > EXT_SEARCH_MIN) {
                        item(key = "ext-search") {
                            LibraryFilterField(
                                query = extQuery,
                                onQuery = { extQuery = it },
                                placeholder = "Search extensions",
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }
                    }
                    item(key = "ext-intro") {
                        Text(
                            if (extFiltering) {
                                "Clear the search to drag and reorder."
                            } else {
                                "Drag to set lookup order. Top is checked first."
                            },
                            color = KittyMono.Silver,
                            style = KittyType.bodySmall,
                            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp),
                        )
                    }
                    if (extensionStatus != null) {
                        item(key = "ext-status") {
                            SpaceStatusChip(extensionStatus!!)
                        }
                    }
                    if (shownIds.isEmpty()) {
                        item(key = "ext-empty") {
                            site.anikitty.app.ui.components.KittyEmptyState(
                                title = "No extensions yet",
                                body = "Installed extensions and live sites show up here.",
                                modifier = Modifier.padding(horizontal = 16.dp),
                                actionLabel = "Open the store",
                                onAction = onOpenStore,
                            )
                        }
                    }
                    if (extFiltering && visibleExtIds.isEmpty()) {
                        item(key = "ext-no-match") {
                            Text(
                                "No extensions match “${extQuery.trim()}”.",
                                color = palette.muted,
                                style = KittyType.bodySmall,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                            )
                        }
                    }
                    lazyItems(visibleExtIds, key = { id -> extensionRowKey(id) }) { id ->
                        // Position and moves always use the full order, even while filtered.
                        val index = shownIds.indexOf(id)
                        val server = rowById[id] ?: return@lazyItems
                        val manifest = installedExt.firstOrNull { it.id == id }
                        val isBundled = id in catalog.bundledSiteIds
                        val health = extHealth(id, server.name)
                        fun moveTo(target: Int) {
                            catalog.setSourceOrder(
                                site.anikitty.app.data.extensions.moveSource(shownIds, index, target),
                            )
                            extensionStatus = "${server.name} moved to position ${target + 1}"
                        }
                        ExtensionOrderRow(
                            id = id,
                            name = server.name,
                            iconUrl = ProviderIcons.prefer(id, server.iconUrl),
                            kind = when {
                                isBundled -> "Live site"
                                manifest != null -> "Extension"
                                else -> "Source"
                            },
                            version = manifest?.version,
                            position = index + 1,
                            count = shownIds.size,
                            health = health,
                            drag = extDrag,
                            // A filtered list has gaps, so dragging would reorder against hidden rows.
                            dragEnabled = shownIds.size > 1 && !extFiltering,
                            onRetry = if (health == ExtensionHealth.Unreachable) {
                                {
                                    catalog.reviveProviderHealth(id, server.name)
                                    healthTick++
                                    extensionStatus = "${server.name} will be tried again on the next lookup"
                                }
                            } else {
                                null
                            },
                            onToggle = { enabled ->
                                catalog.extensions.setEnabled(id, enabled)
                                extensionStatus = if (enabled) {
                                    "${server.name} is back in the lookup"
                                } else {
                                    "${server.name} won't be checked until you enable it again"
                                }
                            },
                            onMoveUp = if (index > 0) ({ moveTo(index - 1) }) else null,
                            onMoveDown = if (index < shownIds.lastIndex) ({ moveTo(index + 1) }) else null,
                            onUninstall = if (manifest != null) {
                                {
                                    catalog.uninstallExtension(id)
                                    extensionStatus = "Removed ${server.name}"
                                }
                            } else {
                                null
                            },
                            modifier = if (extDrag.draggingId == id) Modifier else Modifier.animateItem(),
                        )
                    }
                    if (fallbackRow != null) {
                        item(key = "ext-fallback") {
                            ExtensionFallbackRow(
                                name = fallbackRow.name,
                                iconUrl = ProviderIcons.prefer(fallbackRow.id, fallbackRow.iconUrl),
                            )
                        }
                    }
                    item(key = "ext-footer") {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AddExtensionPill(onClick = onOpenStore)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExtensionTextAction("Enable all", icon = Icons.Outlined.DoneAll) {
                                    catalog.extensions.enableAll()
                                    extensionStatus = "All live sites and extensions enabled"
                                }
                                if (customOrder) {
                                    ExtensionTextAction("Reset order", icon = Icons.Outlined.RestartAlt) {
                                        catalog.extensions.resetOrder()
                                        dragIds = null
                                        extensionStatus = "Lookup order is back to the default"
                                    }
                                }
                            }
                        }
                    }
                }
                "data" -> {
                    item {
                        SpacePageHeader(
                            title = "Data report",
                            subtitle = "Everything stored on this phone — copy it, export it, restore it.",
                            onBack = { back() },
                            eyebrow = "LOCAL",
                            trailing = {
                                SpaceHeaderChrome {
                                    SpaceChromeAction("v${BuildConfig.VERSION_NAME}")
                                }
                            },
                        )
                    }
                    item {
                        DataReportSettings(
                            catalog = catalog,
                            apiStore = anifuseStore,
                            homeLayout = homeLayout,
                            accountStore = accountStore,
                            aniListAuth = aniListAuth,
                        )
                    }
                }
                "player" -> {
                    item {
                        val defaultAudio = context.getSharedPreferences("anikitty_watch", 0)
                            .getString("audio", "sub")
                            ?.takeIf { it == "dub" } ?: "sub"
                        SpacePageHeader(
                            title = "Player",
                            subtitle = "Speed, subtitles, and picture. A change applies the next time you play.",
                            onBack = { back() },
                            eyebrow = "PLAYBACK",
                            trailing = {
                                SpaceHeaderChrome {
                                    SpaceChromeAction(if (defaultAudio == "dub") "Dub" else "Sub")
                                }
                            },
                        )
                    }
                    item { PlayerSettingsCard() }
                }
                "anifuse" -> {
                    item {
                        val hostChip = runCatching {
                            java.net.URI(apiEndpoint).host?.takeIf { it.isNotBlank() }
                        }.getOrNull() ?: "API"
                        SpacePageHeader(
                            title = "AniFuse API (optional)",
                            subtitle = "Playback uses live site extensions on this phone. This hosted API is optional for self-hosters only.",
                            onBack = { back() },
                            eyebrow = "HOSTED",
                            trailing = {
                                SpaceHeaderChrome {
                                    SpaceChromeAction(
                                        hostChip,
                                        onClick = onOpenProviders,
                                    )
                                }
                            },
                        )
                    }
                    item {
                        AnifuseApiSettingsCard(
                            api = anifuseApi,
                            store = anifuseStore,
                            onOpenProviders = onOpenProviders,
                        )
                    }
                }
                else -> {
                    item {
                        SpacePageHeader(
                            title = "App",
                            subtitle = "Version ${BuildConfig.VERSION_NAME}",
                            onBack = { back() },
                            eyebrow = "SYSTEM",
                            trailing = {
                                SpaceHeaderChrome {
                                    SpaceChromeAction("v${BuildConfig.VERSION_NAME}")
                                }
                            },
                        )
                    }
                    onOpenChangelog?.let { open ->
                        item { UpdateChangelogRow(onClick = open) }
                    }
                    item { AppBuildsRow(onClick = onOpenBuilds) }
                    item {
                        SpaceCard(onClick = {
                            uriHandler.openUri("https://anikitty.moe/forum.html")
                        }) {
                            Text(
                                "Report a bug or suggest something",
                                color = palette.text,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                            Text(
                                "Opens the public AniFuse forum in your browser.",
                                color = palette.text.copy(alpha = 0.5f),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                    item { AiringAlertsCard() }
                    item {
                        LookSettings(
                            onExport = onExportProgress,
                            onPickImport = {
                                importPicker.launch(
                                    arrayOf("application/json", "text/plain", "application/octet-stream"),
                                )
                            },
                            importNote = importNote,
                        )
                    }
                    // Hub "Clear cache" opens this page, so the card sits with the other controls,
                    // above the About text rather than below it.
                    item { ImageCacheCard() }
                    item { SettingsBackupCard() }
                    item {
                        SpaceCard {
                            Text("About AniFuse", color = palette.text, style = KittyType.cardTitle)
                            Text(
                                "AniFuse — Discover. Stream. Enjoy.",
                                color = palette.text,
                                style = KittyType.caption,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                            Text(
                                "AniFuse is a client and player. It does not host anime video and is not " +
                                    "affiliated with MyAnimeList, AniList, any studio, or the sites its resolver fronts. " +
                                    "A stream plays only when a third-party site serves it; availability is " +
                                    "best-effort and the sites control those streams. You are responsible for " +
                                    "the laws where you are and for the terms of every site it queries. " +
                                    "Apache License 2.0.",
                                color = palette.muted,
                                style = KittyType.caption,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                "Copyright 2026 fampep. Apache License 2.0.",
                                color = palette.text.copy(alpha = 0.45f),
                                style = KittyType.caption,
                            )
                            TmdbCredit()
                        }
                    }
                }
            }
        }
        }
        }
    }
    if (showTips) {
        FirstRunTipsSheet(onDismiss = { showTips = false })
    }
}

@Composable
internal fun TmdbCredit() {
    val palette = LocalKittyPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = androidx.compose.ui.res.painterResource(site.anikitty.app.R.drawable.tmdb_logo),
                contentDescription = "The Movie Database",
                modifier = Modifier
                    .height(16.dp)
                    .width(22.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "This product uses the TMDB API but is not endorsed or certified by TMDB.",
                color = palette.muted,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            "Some logos, banners and backgrounds come from fanart.tv.",
            color = palette.muted,
            fontSize = 12.sp,
        )
    }
}

// Spec order: account first, then playback, downloads, appearance, data.
private val hubGroupOrder = listOf(
    "Account",
    "Playback",
    "Downloads",
    "Appearance",
    "Data",
    "Extensions",
    "Manga",
    "Notifications",
    "Community",
    "About",
)

/** Which TV list the settings hub rows belong to, for focus memory. */
private const val TV_SETTINGS_HUB_LIST = "settings-hub"

/** Stable row key for TV focus memory: the group plus the row title. */
private fun hubRowKey(group: String, entry: HubEntry): String = "$group/${entry.title}"

private data class HubEntry(
    val group: String,
    val icon: ImageVector,
    val title: String,
    val detail: String,
    val action: () -> Unit,
    val value: String? = null,
    val alert: Boolean = false,
    /** When set, the row shows a switch and flips in place instead of opening a page. */
    val toggle: HubToggle? = null,
    /** Renders as the storage bar row instead of a plain row. */
    val storage: Boolean = false,
    /** Other words a reader might search for; never shown. */
    val keywords: List<String> = emptyList(),
    /**
     * A setting that lives on another page. Deep rows only appear while a
     * search is running, and they say which page they open.
     */
    val deep: Boolean = false,
) {
    fun matches(needle: String): Boolean {
        if (needle.isEmpty()) return true
        return title.contains(needle, ignoreCase = true) ||
            detail.contains(needle, ignoreCase = true) ||
            group.contains(needle, ignoreCase = true) ||
            value?.contains(needle, ignoreCase = true) == true ||
            keywords.any { it.contains(needle, ignoreCase = true) }
    }
}

/** Current state and the writer for a switch row on the settings hub. */
private data class HubToggle(val checked: Boolean, val onChange: (Boolean) -> Unit)

@Composable
private fun SettingsSearchField(query: String, onQuery: (String) -> Unit) {
    // Same 40dp field as Rooms / Library search.
    LibraryFilterField(query = query, onQuery = onQuery, placeholder = "Search settings")
}

/**
 * In-app update check for the settings hub. When the release feed has a newer
 * build on this phone's channel, the top of Settings says so and shows the
 * version, the release notes and an install action. Nothing is drawn while
 * there is nothing newer, so the hub stays quiet on an up-to-date phone.
 */
@Composable
private fun SettingsUpdatePrompt(onOpenAll: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalKittyPalette.current
    val scope = rememberCoroutineScope()
    val client = remember { AppReleaseClient() }
    val store = remember { BuildChannelStore(context) }
    val installed = BuildConfig.VERSION_NAME
    val channel = installedBuildChannel(installed)
    val channelLabel = if (channel == BuildChannel.Dev) "dev" else "stable"

    var releases by remember { mutableStateOf(appReleaseListCache.retained().orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(-1) }
    var notice by remember { mutableStateOf<String?>(null) }
    var replaceUrl by remember { mutableStateOf<String?>(null) }
    var postponed by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        appReleaseListCache.load { client.load() }?.let { releases = it }
    }

    val offer = availableUpdate(installed, channel, releases)?.takeIf { it.versionName != postponed }
        ?: return

    fun install() {
        if (busy) return
        busy = true
        progress = 0
        notice = null
        replaceUrl = null
        scope.launch {
            when (val result = downloadAndInstall(context, client, offer) { progress = it }) {
                UpdateInstallResult.InstallerOpened -> Unit
                UpdateInstallResult.AlreadyInstalled -> notice = "This build is already installed."
                UpdateInstallResult.NeedsPermission ->
                    notice = "Allow AniFuse to install updates, then tap Install again."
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

    SpaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(RoundedCornerShape(KittyRadius.pill))
                    .background(KittyGreen),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "UPDATE AVAILABLE",
                style = KittyType.label,
                color = KittyMono.Ash,
                modifier = Modifier.weight(1f),
            )
            Text(
                formatReleaseDate(offer.publishedAt),
                style = KittyType.meta,
                color = KittyMono.Ash,
            )
        }
        Text(
            "${offer.versionName} is ready",
            style = KittyType.heading,
            color = KittyMono.White,
            modifier = Modifier.padding(top = 6.dp).spacePress(onOpenAll),
        )
        Text(
            listOfNotNull(
                "You have $installed",
                formatApkSize(offer.apkSizeBytes)?.let { "Size $it" },
                "$channelLabel channel",
            ).joinToString(" · "),
            style = KittyType.meta,
            color = KittyMono.Silver,
            modifier = Modifier.padding(top = 2.dp),
        )
        if (offer.notes.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .heightIn(max = 220.dp)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState()),
            ) {
                ReleaseNotes(body = offer.notes)
            }
        }
        if (busy) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(KittyRadius.pill))
                    .background(KittyMono.LineSoft),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0, 100) / 100f)
                        .height(2.dp)
                        .background(KittyGreen),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { postponed = offer.versionName },
                enabled = !busy,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(KittyRadius.pill),
                border = BorderStroke(1.dp, palette.hairline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
            ) {
                Text("Later", style = KittyType.button)
            }
            Button(
                onClick = onOpenAll,
                enabled = !busy,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(KittyRadius.pill),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                ),
            ) {
                Text(
                    when {
                        busy && progress > 0 -> "Downloading $progress%"
                        busy -> "Starting…"
                        else -> "Open"
                    },
                    style = KittyType.button,
                )
            }
        }
        notice?.let { message ->
            Text(
                message,
                color = palette.text,
                style = KittyType.caption,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (replaceUrl != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { replaceUrl?.let { openDownload(context, it) } },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(KittyRadius.pill),
                    border = BorderStroke(1.dp, palette.hairline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
                ) {
                    ButtonLeadingIcon(Icons.Outlined.FileDownload)
                    Text("Download", style = KittyType.button)
                }
                OutlinedButton(
                    onClick = { uninstallThisApp(context) },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(KittyRadius.pill),
                    border = BorderStroke(1.dp, palette.hairline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
                ) {
                    Text("Uninstall", style = KittyType.button)
                }
            }
        }
        Text(
            "All releases and release notes",
            color = palette.muted,
            style = KittyType.caption,
            modifier = Modifier
                .padding(top = 10.dp)
                .defaultMinSize(minHeight = 48.dp)
                .spacePress(onOpenAll)
                .wrapContentHeight(Alignment.CenterVertically),
        )
    }
}

@Composable
private fun SettingsHubBody(
    wide: Boolean,
    demo: Boolean,
    aniListDetail: String,
    homeShown: Int,
    sourceName: String,
    apiEndpoint: String,
    playerSummary: String = "",
    onOpen: (String) -> Unit,
    onOpenInbox: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenForum: (() -> Unit)? = null,
    onOpenBuilds: (() -> Unit)? = null,
    onOpenChangelog: (() -> Unit)? = null,
    onOpenDiagnostics: (() -> Unit)? = null,
    onOpenStats: (() -> Unit)? = null,
    onOpenSnapshots: (() -> Unit)? = null,
    /** Phone only: opens the consolidated AniFuse account page. */
    onOpenAccountPage: (() -> Unit)? = null,
    accountDetail: String = "",
    /** Phone only: the week of airing reminders. */
    onOpenReminders: (() -> Unit)? = null,
    /** Manga has its own catalogue and its own sources page. */
    onOpenManga: (() -> Unit)? = null,
    onOpenMangaSources: (() -> Unit)? = null,
    onOpenMangaLibrary: (() -> Unit)? = null,
    newsUnread: Int = 0,
    /** Opens the in-app update check and the searchable changelog. */
    onOpenUpdatesPage: () -> Unit = {},
    /** Shows the first-run tips again. */
    onOpenTips: () -> Unit = {},
) {
    val palette = LocalKittyPalette.current
    val uriHandler = LocalUriHandler.current
    var query by rememberSaveable { mutableStateOf("") }
    // Surface a crash the moment Settings opens rather than burying it.
    val crashPending = remember {
        AppLog.snapshot().any {
            it.category == LogCategory.CRASH && it.level == LogLevel.Error
        }
    }

    val context = LocalContext.current
    val playerPrefs = remember { context.getSharedPreferences("anikitty_player", 0) }
    var autoNext by remember { mutableStateOf(playerPrefs.getBoolean("auto_next", true)) }
    var autoSkip by remember { mutableStateOf(playerPrefs.getBoolean("auto_skip", false)) }
    // Same keys the Player page writes, so both screens always agree.
    val toggleAutoNext = HubToggle(autoNext) {
        autoNext = it
        playerPrefs.edit().putBoolean("auto_next", it).apply()
    }
    val toggleAutoSkip = HubToggle(autoSkip) {
        autoSkip = it
        playerPrefs.edit().putBoolean("auto_skip", it).putBoolean("auto_skip_credits", it).apply()
    }
    // Downloads hold their own prefs file (the Downloads manager writes it too).
    var wifiOnly by remember { mutableStateOf(DownloadSettings.wifiOnly(context)) }
    val toggleWifiOnly = HubToggle(wifiOnly) {
        wifiOnly = it
        DownloadSettings.setWifiOnly(context, it)
    }
    // Press / tick feedback. Read by the haptics gate, so it has to live in the
    // same prefs file the rest of the app settings use.
    var haptics by remember { mutableStateOf(playerPrefs.getBoolean("haptics", true)) }
    val toggleHaptics = HubToggle(haptics) {
        haptics = it
        playerPrefs.edit().putBoolean("haptics", it).apply()
    }
    // Walk the saved-episode folders off the main thread; the bar fills in once measured.
    var savedBytes by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) {
        savedBytes = withContext(Dispatchers.IO) { runCatchingCancellable { savedEpisodeBytes(context.applicationContext.filesDir) }.getOrNull() }
    }
    val freeBytes = remember { runCatching { context.filesDir.usableSpace }.getOrDefault(0L) }
    val baseEntries = listOf(
        HubEntry(
            group = "Playback",
            icon = Icons.Outlined.SkipNext,
            title = "Autoplay next",
            detail = "Starts the next episode after a short countdown",
            action = { toggleAutoNext.onChange(!autoNext) },
            toggle = toggleAutoNext,
        ),
        HubEntry(
            group = "Playback",
            icon = Icons.Outlined.FastForward,
            title = "Skip intro",
            detail = "Jumps past openings and credits when timestamps exist",
            action = { toggleAutoSkip.onChange(!autoSkip) },
            toggle = toggleAutoSkip,
        ),
        HubEntry(
            group = "Appearance",
            icon = FluentuiSystemIconsSettingsOutline,
            title = "Black & white",
            detail = "AniFuse theme · v${BuildConfig.VERSION_NAME}",
            action = { onOpen("app") },
            keywords = listOf("theme", "appearance", "surface", "true black", "amoled"),
        ),
        HubEntry(
            group = "Appearance",
            icon = FluentuiSystemIconsHomeOutline,
            title = "Home layout",
            detail = "$homeShown rows showing",
            action = { onOpen("home") },
            keywords = listOf("rows", "shelves", "order", "hero"),
        ),
        HubEntry(
            group = "Appearance",
            icon = Icons.Outlined.Vibration,
            title = "Haptics",
            detail = "Vibration feedback on presses and ticks",
            action = { toggleHaptics.onChange(!haptics) },
            toggle = toggleHaptics,
            keywords = listOf("vibration", "feedback"),
        ),
        HubEntry(
            group = "Playback",
            icon = FluentuiSystemIconsPlayFilled,
            title = "Player",
            detail = playerSummary.ifBlank { "Autoplay, speed, audio" },
            action = { onOpen("player") },
            keywords = listOf("video", "subtitles", "quality", "speed"),
        ),
        HubEntry(
            group = "Account",
            icon = Icons.Outlined.Sync,
            title = "Linked accounts",
            detail = aniListDetail,
            action = { onOpen("mal") },
            keywords = listOf("myanimelist", "mal", "list sync"),
        ),
        HubEntry(
            group = "Account",
            icon = FluentuiSystemIconsMoviesAndTvOutline,
            title = "Devices",
            detail = if (demo) "Not available in the demo" else "Signed-in devices · IPs · TV pairing",
            action = { onOpen("devices") },
            keywords = listOf("tv", "pair", "pairing"),
        ),
        HubEntry(
            group = "Extensions",
            icon = Icons.Outlined.Extension,
            title = "Extensions",
            detail = "Active: $sourceName",
            action = { onOpen("sources") },
            keywords = listOf("sources", "sites", "lookup order", "store"),
        ),
        HubEntry(
            group = "Extensions",
            icon = Icons.Outlined.NetworkCheck,
            title = "Optional API",
            detail = "Not used for playback · $apiEndpoint",
            action = { onOpen("anifuse") },
            keywords = listOf("hosted", "endpoint", "self-host"),
        ),
        HubEntry(
            group = "Downloads",
            icon = Icons.Outlined.Storage,
            title = "Storage used",
            detail = "Saved episodes and cached video",
            action = onOpenDownloads,
            storage = true,
        ),
        HubEntry(
            group = "Downloads",
            icon = FluentuiSystemIconsBookmarkOutline,
            title = "Saved episodes",
            detail = "Play copies stored on this phone",
            action = onOpenDownloads,
        ),
        HubEntry(
            group = "Downloads",
            icon = Icons.Outlined.Wifi,
            title = "Download over Wi-Fi only",
            detail = "Holds new downloads until the phone is on Wi-Fi",
            action = { toggleWifiOnly.onChange(!wifiOnly) },
            toggle = toggleWifiOnly,
        ),
        HubEntry(
            group = "Notifications",
            icon = FluentuiSystemIconsAlertOutline,
            title = "Notification centre",
            detail = "Airing, downloads, updates",
            action = onOpenInbox,
            keywords = listOf("inbox", "alerts", "notifications"),
        ),
        HubEntry(
            group = "Account",
            icon = FluentuiSystemIconsArrowSync,
            title = "Sync & backup",
            detail = "Cloud snapshots · restore a previous copy",
            action = { onOpenSnapshots?.invoke() },
            keywords = listOf("cloud", "snapshots", "restore"),
        ),
        HubEntry(
            group = "Account",
            icon = Icons.Outlined.Lock,
            title = "App lock",
            detail = "Fingerprint, face or screen lock",
            action = { onOpen("applock") },
            keywords = listOf("fingerprint", "face", "privacy", "pin"),
        ),
        HubEntry(
            group = "Data",
            icon = Icons.Outlined.DeleteOutline,
            title = "Clear cache",
            detail = "Artwork and thumbnails · your list stays",
            action = { onOpen("app") },
            keywords = listOf("storage", "images", "thumbnails", "space"),
        ),
        HubEntry(
            group = "Data",
            icon = Icons.Outlined.Assessment,
            title = "Data report",
            detail = "Everything stored · export / restore",
            action = { onOpen("data") },
            keywords = listOf("report", "stored", "privacy"),
        ),
        HubEntry(
            group = "Data",
            icon = Icons.Outlined.FileUpload,
            title = "Settings backup",
            detail = "Export or import your settings",
            action = { onOpen("app") },
            keywords = listOf("export", "import", "restore", "new phone", "backup", "transfer"),
        ),
        HubEntry(
            group = "Community",
            icon = Icons.Outlined.EmojiEvents,
            title = "Leaderboard",
            detail = "Weekly and all-time XP ranks",
            action = { onOpen("leaderboard") },
            keywords = listOf("rank", "xp", "level"),
        ),
        HubEntry(
            group = "Community",
            icon = Icons.Outlined.Campaign,
            title = "Team news",
            detail = "Updates and polls from the AniFuse team",
            action = { onOpen("news") },
            value = if (newsUnread > 0) "$newsUnread new" else null,
            keywords = listOf("announcements", "polls"),
        ),
        HubEntry(
            group = "Community",
            icon = FluentuiSystemIconsArrowTrending,
            title = "Watch stats",
            detail = "Hours, streak and most-watched shows",
            action = { onOpenStats?.invoke() },
            keywords = listOf("statistics", "streak", "hours"),
        ),
        HubEntry(
            group = "Community",
            icon = FluentuiSystemIconsShareOutline,
            title = "Forum & feedback",
            detail = "Report bugs, problems and ideas",
            action = {
                val open = onOpenForum
                if (open != null) {
                    open()
                } else {
                    runCatching {
                        uriHandler.openUri("https://anikitty.moe/forum.html?ref=settings")
                    }
                }
            },
            keywords = listOf("bug", "support", "help"),
        ),
        HubEntry(
            group = "About",
            icon = FluentuiSystemIconsAlertOutline,
            title = "Updates & changelog",
            detail = "New builds, coming changes and release notes",
            action = {
                val open = onOpenChangelog ?: onOpenBuilds
                if (open != null) {
                    open()
                } else {
                    runCatching { uriHandler.openUri("https://anikitty.moe/changelog.html") }
                }
            },
            keywords = listOf("update", "release notes", "version", "build"),
        ),
        HubEntry(
            group = "About",
            icon = V3Icons.Download,
            title = "Check for updates",
            detail = "Newer build, release notes and install",
            action = onOpenUpdatesPage,
            keywords = listOf("update", "install", "upgrade", "new version", "apk"),
        ),
        HubEntry(
            group = "About",
            icon = Icons.Outlined.MenuBook,
            title = "Tips",
            detail = "The dock, sources and the chat bubble",
            action = onOpenTips,
            keywords = listOf("help", "guide", "first run", "how to"),
        ),
        HubEntry(
            group = "About",
            icon = Icons.Outlined.Forum,
            title = "AniFuse Discord",
            detail = "Releases, help, and status",
            action = {
                runCatching { uriHandler.openUri(ANIFUSE_DISCORD_URL) }
            },
            keywords = listOf("chat", "discord", "community", "server", "join"),
        ),
        HubEntry(
            group = "About",
            icon = Icons.Outlined.BugReport,
            title = "Diagnostics",
            detail = if (crashPending) {
                "Last run ended unexpectedly — tap to view"
            } else {
                "Recent sources, updates and crashes"
            },
            action = {
                val open = onOpenDiagnostics
                if (open != null) open() else onOpen("data")
            },
            alert = crashPending,
            keywords = listOf("crash", "logs", "problems"),
        ),
        HubEntry(
            group = "About",
            icon = FluentuiSystemIconsSettingsOutline,
            title = "About AniFuse",
            detail = "Discover. Stream. Enjoy.",
            action = { onOpen("app") },
            keywords = listOf("version", "licence", "credits"),
        ),
    )
    val entries = buildList {
        onOpenAccountPage?.let { open ->
            add(
                HubEntry(
                    group = "Account",
                    icon = Icons.Outlined.ManageAccounts,
                    title = "AniFuse account",
                    detail = accountDetail,
                    action = open,
                ),
            )
        }
        addAll(baseEntries)
        onOpenManga?.let { open ->
            add(
                HubEntry(
                    group = "Manga",
                    icon = Icons.Outlined.MenuBook,
                    title = "Manga",
                    detail = "Read manga, manhwa and manhua",
                    action = open,
                ),
            )
        }
        onOpenMangaLibrary?.let { open ->
            add(
                HubEntry(
                    group = "Manga",
                    icon = Icons.Outlined.MenuBook,
                    title = "Manga library",
                    detail = "Series you are reading, newest first",
                    action = open,
                ),
            )
        }
        onOpenMangaSources?.let { open ->
            add(
                HubEntry(
                    group = "Manga",
                    icon = Icons.Outlined.Extension,
                    title = "Manga sources",
                    detail = "Order, toggles and adult titles for manga extensions",
                    action = open,
                ),
            )
        }
        onOpenReminders?.let { open ->
            add(
                HubEntry(
                    group = "Notifications",
                    icon = Icons.Outlined.NotificationsActive,
                    title = "Reminders",
                    detail = "This week's airing alerts",
                    action = open,
                ),
            )
        }
    }

    // Settings that only live on another page. They never clutter the hub, but
    // a search finds them and says which page opens them.
    val deepEntries = listOf(
        HubEntry(
            group = "Playback",
            icon = FluentuiSystemIconsPlayFilled,
            title = "Default audio",
            detail = "Player page · sub or dub",
            action = { onOpen("player") },
            keywords = listOf("sub", "dub", "language", "audio"),
            deep = true,
        ),
        HubEntry(
            group = "Playback",
            icon = FluentuiSystemIconsPlayFilled,
            title = "Playback speed",
            detail = "Player page · 0.75× to 2×",
            action = { onOpen("player") },
            keywords = listOf("speed", "faster", "slower"),
            deep = true,
        ),
        HubEntry(
            group = "Playback",
            icon = FluentuiSystemIconsPlayFilled,
            title = "Seek step",
            detail = "Player page · how far a double tap jumps",
            action = { onOpen("player") },
            keywords = listOf("skip", "seconds", "double tap"),
            deep = true,
        ),
        HubEntry(
            group = "Playback",
            icon = FluentuiSystemIconsPlayFilled,
            title = "Streaming quality",
            detail = "Player page · data saver, balanced, high, no limit",
            action = { onOpen("player") },
            keywords = listOf("quality", "resolution", "data saver", "bitrate"),
            deep = true,
        ),
        HubEntry(
            group = "Playback",
            icon = FluentuiSystemIconsPlayFilled,
            title = "Volume boost",
            detail = "Player page · extra gain for quiet streams",
            action = { onOpen("player") },
            keywords = listOf("volume", "loud", "gain"),
            deep = true,
        ),
        HubEntry(
            group = "Playback",
            icon = FluentuiSystemIconsPlayFilled,
            title = "Video upscaling",
            detail = "Player page · GPU pass over the picture",
            action = { onOpen("player") },
            keywords = listOf("upscale", "sharpen"),
            deep = true,
        ),
        HubEntry(
            group = "Playback",
            icon = FluentuiSystemIconsPlayFilled,
            title = "Reset player defaults",
            detail = "Player page · back to autoplay on, 1.0×, sub",
            action = { onOpen("player") },
            keywords = listOf("reset", "defaults"),
            deep = true,
        ),
        HubEntry(
            group = "Appearance",
            icon = FluentuiSystemIconsSettingsOutline,
            title = "Surface",
            detail = "App page · soft black or true black",
            action = { onOpen("app") },
            keywords = listOf("theme", "amoled", "true black", "glass"),
            deep = true,
        ),
        HubEntry(
            group = "Appearance",
            icon = FluentuiSystemIconsSettingsOutline,
            title = "Weekly goal",
            detail = "App page · minutes of watching a week",
            action = { onOpen("app") },
            keywords = listOf("goal", "minutes", "target"),
            deep = true,
        ),
        HubEntry(
            group = "Appearance",
            icon = FluentuiSystemIconsHomeOutline,
            title = "Rotate the featured hero",
            detail = "Home page · hero carousel autoplay",
            action = { onOpen("home") },
            keywords = listOf("hero", "carousel", "autoplay"),
            deep = true,
        ),
        HubEntry(
            group = "Notifications",
            icon = Icons.Outlined.NotificationsActive,
            title = "New episode alerts",
            detail = "App page · alerts at airing time",
            action = { onOpen("app") },
            keywords = listOf("airing", "episode", "alerts", "notifications"),
            deep = true,
        ),
        HubEntry(
            group = "Extensions",
            icon = Icons.Outlined.Extension,
            title = "Source order",
            detail = "Extensions page · drag to set lookup order",
            action = { onOpen("sources") },
            keywords = listOf("order", "priority", "reorder", "drag"),
            deep = true,
        ),
        HubEntry(
            group = "Data",
            icon = Icons.Outlined.FileUpload,
            title = "Export settings",
            detail = "App page · save your settings to a file",
            action = { onOpen("app") },
            keywords = listOf("export", "backup", "save", "new phone"),
            deep = true,
        ),
        HubEntry(
            group = "Data",
            icon = Icons.Outlined.FileDownload,
            title = "Import settings",
            detail = "App page · restore settings from a file",
            action = { onOpen("app") },
            keywords = listOf("import", "restore", "transfer"),
            deep = true,
        ),
        HubEntry(
            group = "Data",
            icon = Icons.Outlined.FileUpload,
            title = "Watch progress backup",
            detail = "App page · export or import watch progress",
            action = { onOpen("app") },
            keywords = listOf("progress", "history", "backup"),
            deep = true,
        ),
        HubEntry(
            group = "Data",
            icon = Icons.Outlined.DeleteOutline,
            title = "Image cache",
            detail = "App page · posters and backdrops on this phone",
            action = { onOpen("app") },
            keywords = listOf("cache", "images", "space"),
            deep = true,
        ),
    )

    val trimmed = query.trim()
    val filtered = if (trimmed.isEmpty()) {
        entries
    } else {
        (entries + deepEntries).filter { it.matches(trimmed) }
    }
    val visibleGroups = hubGroupOrder.mapNotNull { name ->
        val rows = filtered.filter { it.group == name }
        if (rows.isEmpty()) null else name to rows
    }
    // TV: a row the remote already left on restores itself, so the first
    // Appearance row only grabs focus on a first visit — or when the remembered
    // row is not on screen (a search hid it).
    val rememberedRow = TvFocusMemory.lastRow(TV_SETTINGS_HUB_LIST)
    val hubFocusRemembered = rememberedRow != null &&
        filtered.any { hubRowKey(it.group, it) == rememberedRow }

    val renderGroups: @Composable (List<Pair<String, List<HubEntry>>>) -> Unit = { groups ->
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            groups.forEach { (name, rows) ->
                SettingsGroup(title = name) {
                    rows.forEachIndexed { index, entry ->
                        if (index > 0) SettingsDivider()
                        val toggle = entry.toggle
                        // TV: remember the row the remote was on and come back to it.
                        val tvRow = rememberTvRowFocus(TV_SETTINGS_HUB_LIST, hubRowKey(name, entry))
                        if (entry.storage) {
                            SettingsStorageRow(
                                usedBytes = savedBytes,
                                freeBytes = freeBytes,
                                onClick = entry.action,
                                modifier = tvRow.modifier,
                            )
                        } else if (toggle != null) {
                            SettingsToggleRow(
                                icon = entry.icon,
                                title = entry.title,
                                checked = toggle.checked,
                                onCheckedChange = toggle.onChange,
                                detail = entry.detail,
                                modifier = tvRow.modifier,
                            )
                        } else {
                            SettingsHubRow(
                                icon = entry.icon,
                                title = entry.title,
                                detail = entry.detail,
                                // A deep row only exists to say where the setting
                                // lives, so its detail line stays visible.
                                plain = !entry.deep,
                                grabFocus = wide && name == "Appearance" && index == 0 && !hubFocusRemembered,
                                onClick = entry.action,
                                value = entry.value,
                                alert = entry.alert,
                                modifier = tvRow.modifier,
                            )
                        }
                    }
                    // Reading comfort belongs with the other appearance controls,
                    // so the text-size cap and the transparency switch live here.
                    if (name == "Appearance") {
                        SettingsDivider()
                        AccessibilitySettingsCard()
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SettingsUpdatePrompt(onOpenAll = onOpenUpdatesPage)

        SettingsSearchField(query) { query = it }

        when {
            visibleGroups.isEmpty() -> {
                Text(
                    text = "No settings match “$trimmed”.",
                    color = palette.muted,
                    style = KittyType.bodySmall,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }

            wide && visibleGroups.size > 4 -> {
                val half = (visibleGroups.size + 1) / 2
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        renderGroups(visibleGroups.take(half))
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        renderGroups(visibleGroups.drop(half))
                    }
                }
            }

            else -> renderGroups(visibleGroups)
        }
    }
}

/**
 * UI v3 grouping: a 16sp/750 section head at the 18dp gutter, then the rows as
 * their own #101010 cards, split by [SettingsDivider].
 */
@Composable
internal fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 18.dp)) {
        Text(
            title,
            style = KittyType.section,
            color = KittyMono.White,
            modifier = Modifier
                .padding(bottom = 8.dp)
                .sectionHeading(),
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = { content() },
        )
    }
}

/** The 8dp gap between the row cards of a [SettingsGroup]. */
@Composable
internal fun SettingsDivider() {
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(8.dp),
    )
}

/**
 * One UI v3 settings row: a 28dp icon tile, a 12sp/600 label, a 10.5sp Ash
 * value and a chevron, on its own 11dp-radius #101010 card with a #1F1F1F
 * edge. The row springs on press.
 */
@Composable
internal fun SettingsHubRow(
    icon: ImageVector,
    title: String,
    detail: String,
    onClick: () -> Unit,
    avatarUrl: String? = null,
    useAvatar: Boolean = false,
    plain: Boolean = false,
    grabFocus: Boolean = false,
    /** Short right-aligned value (e.g. "1080p") on plain rows. */
    value: String? = null,
    /** Plain rows hide their detail line unless it is a warning. */
    alert: Boolean = false,
    /** Applied before the row's own press handling, so TV focus memory sees it. */
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(11.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.LineSoft, shape)
            .spacePress(onClick, grabFocus)
            .semantics(mergeDescendants = true) {
                role = androidx.compose.ui.semantics.Role.Button
                if (detail.isNotBlank()) stateDescription = detail
            }
            // 10dp padding + a 28dp tile came out at ~48dp; keep the floor explicit.
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (useAvatar) {
            ProfileMark(imageUrl = avatarUrl, size = 28.dp)
        } else {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color.White.copy(alpha = 0.05f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(16.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = KittyMono.White,
                fontSize = 12.sp,
                fontWeight = FontWeight(600),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail.isNotBlank() && (!plain || alert)) {
                Text(
                    detail,
                    color = KittyMono.Ash,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (plain && value != null) {
            Text(
                value,
                color = KittyMono.Ash,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
        Icon(
            V3Icons.ChevronRight,
            contentDescription = null,
            tint = KittyMono.Ash,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun ThemeModeChip(
    label: String,
    detail: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    // Hairline card: 6dp radius, #292929 edge. The selected chip is a solid white pill fill.
    val shape = RoundedCornerShape(KittyRadius.xs)
    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(if (selected) palette.accent else KittySurfaces.card)
            .border(1.dp, if (selected) palette.accent else KittyMono.Line, shape)
            .spacePress(onClick)
            .semantics(mergeDescendants = true) {
                role = androidx.compose.ui.semantics.Role.RadioButton
                this.selected = selected
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            label,
            color = if (selected) palette.onAccent else palette.text,
            style = KittyType.bodySmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            detail,
            color = if (selected) palette.onAccent.copy(alpha = 0.78f) else palette.muted,
            style = KittyType.caption,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/**
 * 48dp stepper button for the weekly goal; announced as a button with a spoken label.
 * At the end of the range it dims, stops springing and reads as disabled.
 */
@Composable
private fun GoalStepButton(
    symbol: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(KittyRadius.xs)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .border(1.dp, KittyMono.Line, shape)
            .then(if (enabled) Modifier.spacePress(onClick) else Modifier)
            .semantics {
                contentDescription = description
                role = androidx.compose.ui.semantics.Role.Button
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            symbol,
            color = if (enabled) LocalKittyPalette.current.text else KittyMono.Ash,
            style = KittyType.heading,
            textAlign = TextAlign.Center,
        )
    }
}

internal fun sourceRowDescription(name: String, extension: Boolean, selected: Boolean): String =
    buildString {
        append(name.trim())
        append(if (extension) ", extension" else ", bundled")
        if (selected) append(", selected")
    }

/**
 * Resolver endpoint configuration: edit the base URL, test the connection,
 * and jump to the provider health board. The live URL feeds every resolve
 * request immediately — no restart needed.
 */
@Composable
private fun AnifuseApiSettingsCard(
    api: AnifuseApi,
    store: AnifuseApiStore,
    onOpenProviders: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedEndpoint by store.baseUrl.collectAsStateWithLifecycle()
    var draft by remember { mutableStateOf(savedEndpoint) }
    var note by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }

    fun test() {
        testing = true
        note = null
        scope.launch {
            note = runCatchingCancellable {
                val health: AnifuseHealth = api.health()
                if (health.ok) {
                    "Online · ${health.providers} providers · up ${uptimeShort(health.uptimeSeconds)}"
                } else {
                    "Reachable, but reports unhealthy (${health.unhealthy} providers down)"
                }
            }.getOrElse { e -> friendlyFailure(e.message) }
            testing = false
        }
    }

    Column(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SpaceCard {
            Text(
                "Base URL",
                color = KittyMono.White,
                style = KittyType.cardTitle,
            )
            Text(
                "On-device scrapers lead. This hosted API is the last-seat parachute (and powers Latest / provider health). Default is https://anikitty.moe — plain HTTP is only for local testing.",
                color = KittyMono.Silver,
                style = KittyType.caption,
                modifier = Modifier.padding(top = 4.dp),
            )
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = KittyMono.White,
                    unfocusedTextColor = KittyMono.White,
                    focusedBorderColor = KittyMono.White,
                    unfocusedBorderColor = KittyMono.Line,
                    cursorColor = KittyMono.White,
                ),
            )
            if (draft.trim().startsWith("http://", ignoreCase = true)) {
                Text(
                    "Warning: this endpoint is not encrypted. Anyone on the network can see the requests.",
                    color = KittyMono.White,
                    style = KittyType.caption,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // The one primary action on this page: a solid white pill.
                Button(
                    onClick = {
                        store.setBaseUrl(draft)
                        api.invalidate()
                        note = "Endpoint updated. Streams now resolve from ${store.baseUrl.value}."
                    },
                    enabled = draft.trim().isNotEmpty() && draft.trim() != savedEndpoint,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(KittyRadius.pill),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KittyMono.White,
                        contentColor = KittyMono.Black,
                    ),
                ) { ButtonLeadingIcon(Icons.Outlined.Check); Text("Save", style = KittyType.button) }
                if (store.isCustom) {
                    OutlinedButton(
                        onClick = {
                            store.resetBaseUrl()
                            api.invalidate()
                            draft = store.baseUrl.value
                            note = "Back to the hosted demo API."
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(KittyRadius.pill),
                        border = BorderStroke(1.dp, KittyMono.Line),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = KittyMono.Silver),
                    ) { ButtonLeadingIcon(Icons.Outlined.RestartAlt); Text("Use demo API", style = KittyType.button) }
                }
            }
        }
        SpaceCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Connection test",
                        color = KittyMono.White,
                        style = KittyType.cardTitle,
                    )
                    Text(
                        note ?: "Checks /healthz on the saved endpoint.",
                        color = if (note?.contains("Online") == true) KittyMono.White else KittyMono.Silver,
                        style = KittyType.caption,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                OutlinedButton(
                    onClick = { test() },
                    enabled = !testing,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(KittyRadius.pill),
                    border = BorderStroke(1.dp, KittyMono.Line),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = KittyMono.Silver),
                ) {
                    ButtonLeadingIcon(Icons.Outlined.NetworkCheck)
                    Text(if (testing) "Testing…" else "Test", style = KittyType.button)
                }
            }
        }
        SpaceCard(onClick = onOpenProviders) {
            Text(
                "Provider health",
                color = KittyMono.White,
                style = KittyType.cardTitle,
            )
            Text(
                "Live status, success rates, and cooldowns for every site the resolver fronts.",
                color = KittyMono.Silver,
                style = KittyType.caption,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Text(
            "AniFuse resolves streams from third-party sites and hosts nothing itself. Availability is best-effort and the sites control the streams.",
            color = KittyMono.Ash,
            style = KittyType.caption,
        )
    }
}

private fun uptimeShort(seconds: Long): String {
    val days = seconds / 86_400L
    val hours = (seconds % 86_400L) / 3_600L
    val minutes = (seconds % 3_600L) / 60L
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${minutes}m"
        else -> "${minutes}m"
    }
}

/**
 * New-episode alerts toggle. Asks for the Android 13 notification permission
 * the first time it is switched on, and re-arms or cancels the worker.
 */
@Composable
private fun AiringAlertsCard() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(AiringAlerts.isEnabled(context)) }
    var note by remember { mutableStateOf<String?>(null) }
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            AiringAlerts.setEnabled(context, true)
            enabled = true
            note = null
        } else {
            AiringAlerts.setEnabled(context, false)
            enabled = false
            note = "Notifications are blocked in Android settings, so alerts stay off."
        }
    }

    SpaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "New episode alerts",
                    color = KittyMono.White,
                    style = KittyType.cardTitle,
                )
                Text(
                    "Alerts at airing time for shows you're watching, planned from the AniList schedule. Works with the app closed; no account needed.",
                    color = KittyMono.Silver,
                    style = KittyType.caption,
                )
                if (enabled && !site.anikitty.app.data.alerts.AiringAlarms.canExact(context)) {
                    IconTextAction(
                        Icons.Outlined.Alarm,
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .spacePress {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(
                                            "android.settings.REQUEST_SCHEDULE_EXACT_ALARM",
                                            android.net.Uri.parse("package:${context.packageName}"),
                                        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            },
                        tint = KittyMono.Silver,
                    ) {
                        Text(
                            "Allow exact timing",
                            color = KittyMono.Silver,
                            style = KittyType.button,
                        )
                    }
                }
                note?.let { message ->
                    Text(
                        message,
                        color = KittyMono.Ash,
                        style = KittyType.caption,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            KittySwitch(
                checked = enabled,
                onCheckedChange = { on ->
                    if (!on) {
                        AiringAlerts.setEnabled(context, false)
                        enabled = false
                        note = null
                    } else {
                        val needsRuntimePermission = Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) != PackageManager.PERMISSION_GRANTED
                        if (needsRuntimePermission) {
                            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            AiringAlerts.setEnabled(context, true)
                            enabled = true
                            note = null
                        }
                    }
                },
            )
        }
        if (enabled) {
            ServerPushRow()
        }
    }
}

/**
 * Optional self-hosted server push. Uses a UnifiedPush distributor (the ntfy
 * app) when one is installed; the app itself never keeps a connection open.
 */
@Composable
private fun ServerPushRow() {
    val context = LocalContext.current
    val push = site.anikitty.app.data.alerts.ServerPush
    val distributors = remember { push.distributors(context) }
    val signedIn = remember {
        (context.applicationContext as? site.anikitty.app.AnikittyApp)?.accountStore?.signedIn == true
    }
    var on by remember { mutableStateOf(push.isOn(context)) }
    var label by remember { mutableStateOf(push.distributorLabel(context)) }
    // Dividers inside a card use the soft #1F1F1F edge, never the card border.
    Box(
        Modifier
            .padding(vertical = 12.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(KittyMono.LineSoft),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Server push",
                color = KittyMono.White,
                style = KittyType.cardTitle,
            )
            val detail = when {
                distributors.isEmpty() ->
                    "Optional. Install the ntfy app and set its server to ${push.NTFY_SERVER} to also get alerts pushed from our server."
                !signedIn -> "Optional. Sign in to your AniFuse account to use it."
                on -> "On via ${label ?: "UnifiedPush"}. Alarms on this phone still work without it."
                else -> "Optional. Uses your UnifiedPush app (such as ntfy); no Google services."
            }
            Text(detail, color = KittyMono.Silver, style = KittyType.caption)
        }
        if (distributors.isNotEmpty() && signedIn) {
            KittySwitch(
                checked = on,
                onCheckedChange = { want ->
                    if (want) {
                        push.enable(context) { ok ->
                            on = ok
                            label = push.distributorLabel(context)
                        }
                    } else {
                        push.disable(context)
                        on = false
                    }
                },
            )
        }
    }
}

/**
 * Player defaults, mirrored from the player's own sheets. Every value writes
 * the exact preference keys the player reads, so nothing drifts out of sync.
 */
@Composable
private fun PlayerSettingsCard() {
    val context = LocalContext.current
    val playerPrefs = remember { context.getSharedPreferences("anikitty_player", 0) }
    val watchPrefs = remember { context.getSharedPreferences("anikitty_watch", 0) }
    var autoNext by remember { mutableStateOf(playerPrefs.getBoolean("auto_next", true)) }
    var autoSkip by remember { mutableStateOf(playerPrefs.getBoolean("auto_skip", false)) }
    var speed by remember { mutableStateOf(playerPrefs.getFloat("playback_speed", 1f).coerceIn(0.25f, 3f)) }
    var boost by remember { mutableStateOf(playerPrefs.getInt("volume_boost", 0).coerceIn(0, 3)) }
    var quality by remember { mutableStateOf(playerPrefs.getInt("quality_ceiling", 0)) }
    var seekStep by remember {
        mutableStateOf(playerPrefs.getInt("seek_step_seconds", 10).coerceIn(5, 30))
    }
    var audio by remember {
        mutableStateOf(watchPrefs.getString("audio", "sub")?.takeIf { it == "dub" } ?: "sub")
    }
    var upscale by remember { mutableStateOf(playerPrefs.getBoolean(PlayerUpscale.KEY_ENABLED, false)) }

    fun persistSpeed(value: Float) {
        speed = value
        playerPrefs.edit().putFloat("playback_speed", value).apply()
    }

    Column(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            buildString {
                append(if (autoNext) "Autoplay on" else "Autoplay off")
                append(" · ")
                append(speedLabel(speed))
                append(" · ")
                append(qualityLabel(quality))
                append(" · ")
                append("${seekStep}s seek")
            },
            color = KittyMono.Ash,
            style = KittyType.meta,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        SpaceCard {
            Text(
                "Default audio",
                color = KittyMono.White,
                style = KittyType.cardTitle,
            )
            Text(
                "The Sub / Dub mode a title opens with. Multi-audio streams can still switch in the player.",
                color = KittyMono.Silver,
                style = KittyType.caption,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("sub" to "Sub", "dub" to "Dub").forEach { (value, label) ->
                    val selected = audio == value
                    PlayerOptionChip(label, selected) {
                        audio = value
                        watchPrefs.edit().putString("audio", value).apply()
                    }
                }
            }
        }
        SpaceCard {
            Text(
                "Playback speed",
                color = KittyMono.White,
                style = KittyType.cardTitle,
            )
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { value ->
                    val selected = kotlin.math.abs(speed - value) < 0.01f
                    PlayerOptionChip(speedLabel(value), selected) { persistSpeed(value) }
                }
            }
        }
        SpaceCard {
            Text(
                "Seek step",
                color = KittyMono.White,
                style = KittyType.cardTitle,
            )
            Text(
                "How far double-tap and the seek buttons jump.",
                color = KittyMono.Silver,
                style = KittyType.caption,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(5, 10, 15, 30).forEach { value ->
                    val selected = seekStep == value
                    PlayerOptionChip("${value}s", selected) {
                        seekStep = value
                        playerPrefs.edit().putInt("seek_step_seconds", value).apply()
                    }
                }
            }
        }
        SpaceCard {
            Text(
                "Video upscaling",
                color = KittyMono.White,
                style = KittyType.cardTitle,
            )
            Text(
                "Runs a GPU pass over the picture while you watch. Nothing is applied yet — the switch is here so the setting is ready when the upscaler ships.",
                color = KittyMono.Silver,
                style = KittyType.caption,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlayerOptionChip("Off", !upscale) {
                    upscale = false
                    playerPrefs.edit().putBoolean(PlayerUpscale.KEY_ENABLED, false).apply()
                }
                PlayerOptionChip("On", upscale) {
                    upscale = true
                    playerPrefs.edit().putBoolean(PlayerUpscale.KEY_ENABLED, true).apply()
                }
            }
        }
        SpaceCard {
            Text(
                "Streaming quality",
                color = KittyMono.White,
                style = KittyType.cardTitle,
            )
            Text(
                "Caps the adaptive ladder. Data saver is kind to mobile data; no limit lets the stream climb.",
                color = KittyMono.Silver,
                style = KittyType.caption,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    0 to "No limit",
                    1_200_000 to "Data saver",
                    3_000_000 to "Balanced",
                    6_000_000 to "High",
                ).forEach { (value, label) ->
                    val selected = quality == value
                    PlayerOptionChip(label, selected) {
                        quality = value
                        playerPrefs.edit().putInt("quality_ceiling", value).apply()
                    }
                }
            }
        }
        SpaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Autoplay next episode",
                        color = KittyMono.White,
                        style = KittyType.cardTitle,
                    )
                    Text(
                        "Starts the next episode after a short countdown.",
                        color = KittyMono.Silver,
                        style = KittyType.caption,
                    )
                }
                KittySwitch(
                    checked = autoNext,
                    onCheckedChange = {
                        autoNext = it
                        playerPrefs.edit().putBoolean("auto_next", it).apply()
                    },
                )
            }
        }
        SpaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Skip intro and outro",
                        color = KittyMono.White,
                        style = KittyType.cardTitle,
                    )
                    Text(
                        "Jumps past openings and credits when real timestamps exist.",
                        color = KittyMono.Silver,
                        style = KittyType.caption,
                    )
                }
                KittySwitch(
                    checked = autoSkip,
                    onCheckedChange = {
                        autoSkip = it
                        playerPrefs.edit().putBoolean("auto_skip", it).putBoolean("auto_skip_credits", it).apply()
                    },
                )
            }
        }
        SpaceCard {
            Text(
                "Volume boost · ${boostLabel(boost)}",
                color = KittyMono.White,
                style = KittyType.cardTitle,
            )
            Text(
                "Extra gain for quiet streams. Off by default.",
                color = KittyMono.Silver,
                style = KittyType.caption,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                (0..3).forEach { level ->
                    val selected = boost == level
                    PlayerOptionChip(boostLabel(level), selected) {
                        boost = level
                        playerPrefs.edit().putInt("volume_boost", level).apply()
                    }
                }
            }
        }
        SpaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Reset player defaults",
                        color = KittyMono.White,
                        style = KittyType.cardTitle,
                    )
                    Text(
                        "Autoplay on · 1.0× · no quality cap · 10 s seek · sub audio.",
                        color = KittyMono.Silver,
                        style = KittyType.caption,
                    )
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        autoNext = true
                        autoSkip = false
                        speed = 1f
                        boost = 0
                        quality = 0
                        seekStep = 10
                        audio = "sub"
                        playerPrefs.edit()
                            .putBoolean("auto_next", true)
                            .putBoolean("auto_skip", false)
                            .putFloat("playback_speed", 1f)
                            .putInt("volume_boost", 0)
                            .putInt("quality_ceiling", 0)
                            .putInt("seek_step_seconds", 10)
                            .apply()
                        watchPrefs.edit().putString("audio", "sub").apply()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(KittyRadius.pill),
                    border = BorderStroke(1.dp, KittyMono.Line),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = KittyMono.Silver),
                ) { ButtonLeadingIcon(Icons.Outlined.RestartAlt); Text("Reset", style = KittyType.button) }
            }
        }
    }
}

/**
 * Option pill for the Player page: a UI v3 chip — 11sp/600, solid white when
 * selected, otherwise a 1dp #292929 outline over a 2% white wash. 48dp tall,
 * springs on press, announced as a radio button.
 */
@Composable
private fun PlayerOptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(KittyRadius.pill)
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(if (selected) KittyMono.White else Color.White.copy(alpha = 0.02f))
            .border(1.dp, if (selected) KittyMono.White else KittyMono.Line, shape)
            .spacePress(onClick)
            .semantics {
                role = androidx.compose.ui.semantics.Role.RadioButton
                this.selected = selected
            }
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        site.anikitty.app.ui.components.AudioTrackLabel(
            label = label,
            color = if (selected) KittyMono.Black else KittyMono.White,
            style = KittyType.chip,
        )
    }
}

private fun qualityLabel(value: Int): String = when (value) {
    1_200_000 -> "Data saver"
    3_000_000 -> "Balanced"
    6_000_000 -> "High"
    else -> "No limit"
}

private fun boostLabel(level: Int): String = when (level) {
    1 -> "Low"
    2 -> "Medium"
    3 -> "High"
    else -> "Off"
}

/** Local poster/backdrop cache size and a one-tap clear. */
@OptIn(ExperimentalCoilApi::class)
@Composable
private fun ImageCacheCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    // Show what is stored before the user decides to clear it.
    LaunchedEffect(Unit) {
        val size = withContext(Dispatchers.IO) {
            runCatchingCancellable { context.imageLoader.diskCache?.size ?: 0L }.getOrNull()
        }
        if (note == null && size != null) {
            note = if (size > 0L) "${formatBytes(size)} on this phone" else "Cache is empty"
        }
    }
    SpaceCard {
        Text("Image cache", color = KittyMono.White, style = KittyType.cardTitle)
        Text(
            "Posters and backdrops stored on this phone. Clearing it frees space; images reload as you browse.",
            color = KittyMono.Silver,
            style = KittyType.caption,
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                note.orEmpty(),
                color = KittyMono.Ash,
                style = KittyType.meta,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                onClick = {
                    if (busy) return@OutlinedButton
                    busy = true
                    scope.launch {
                        // Disk I/O can throw (storage revoked, file locked); never leave the button stuck.
                        val cleared = withContext(Dispatchers.IO) {
                            runCatchingCancellable {
                                val cache = context.imageLoader.diskCache
                                val size = cache?.size ?: 0L
                                cache?.clear()
                                size
                            }
                        }
                        // Drop decoded bitmaps too, or cleared art keeps showing until the process dies.
                        context.imageLoader.memoryCache?.clear()
                        note = cleared.fold(
                            onSuccess = { if (it > 0L) "Cleared ${formatBytes(it)}" else "Cache is empty" },
                            onFailure = { "Couldn't clear the cache. Try again." },
                        )
                        busy = false
                    }
                },
                shape = RoundedCornerShape(KittyRadius.pill),
                border = BorderStroke(1.dp, KittyMono.Line),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = KittyMono.Silver),
                enabled = !busy,
            ) {
                ButtonLeadingIcon(Icons.Outlined.DeleteSweep)
                Text(if (busy) "Clearing…" else "Clear cache", style = KittyType.button)
            }
        }
    }
}

/**
 * Export and import the app's settings, so a new phone keeps the preferences as
 * well as the watch and reading progress. The file carries player defaults,
 * appearance, home layout, downloads, alerts and the reader — never a token, an
 * email or a key.
 */
@Composable
private fun SettingsBackupCard() {
    val context = LocalContext.current
    val palette = LocalKittyPalette.current
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val payload = withContext(Dispatchers.IO) {
                runCatching { exportAppSettings(context) }.getOrNull()
            }
            val written = payload != null && withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray()) }
                        ?: error("no stream")
                }.isSuccess
            }
            note = when {
                payload == null -> "Couldn't build the settings export."
                written -> "Settings exported. Import the file on the new phone."
                else -> "Couldn't write that file."
            }
            busy = false
        }
    }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader().use { reader ->
                            val out = StringBuilder()
                            val buf = CharArray(8192)
                            while (out.length <= 2_000_000) {
                                val count = reader.read(buf)
                                if (count < 0) break
                                val room = 2_000_001 - out.length
                                out.append(buf, 0, minOf(count, room))
                                if (count > room) break
                            }
                            out.toString()
                        }
                    }
                }.getOrNull()
            }
            note = withContext(Dispatchers.IO) {
                if (text == null) {
                    "Couldn't read that file."
                } else {
                    runCatching { importAppSettings(context, text) }
                        .getOrElse { "Import failed. That file isn't an AniFuse settings export." }
                }
            }
            busy = false
        }
    }

    SpaceCard {
        Text("Settings backup", color = palette.text, style = KittyType.cardTitle)
        Text(
            "Player, appearance, home layout, downloads, alerts and the reader. " +
                "Sign-in, keys and watch progress are never in this file.",
            color = palette.muted,
            style = KittyType.caption,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        Button(
            onClick = { exportPicker.launch("anifuse-settings.json") },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
            shape = RoundedCornerShape(KittyRadius.pill),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent,
            ),
        ) {
            ButtonLeadingIcon(Icons.Outlined.FileUpload)
            Text("Export settings", style = KittyType.button)
        }
        OutlinedButton(
            onClick = {
                importPicker.launch(
                    arrayOf("application/json", "text/plain", "application/octet-stream"),
                )
            },
            enabled = !busy,
            modifier = Modifier
                .padding(top = 8.dp)
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            shape = RoundedCornerShape(KittyRadius.pill),
            border = BorderStroke(1.dp, palette.hairline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
        ) {
            ButtonLeadingIcon(Icons.Outlined.FileDownload)
            Text("Import settings", style = KittyType.button)
        }
        note?.let { message ->
            Text(
                message,
                color = palette.text,
                style = KittyType.caption,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_048_576L -> "%.1f MB".format(bytes / 1_048_576.0)
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

/** AniList about fields are HTML (and often markdown) — Profile shows plain text only. */
private fun stripAniListAbout(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    val plain = android.text.Html.fromHtml(raw, android.text.Html.FROM_HTML_MODE_COMPACT)
        ?.toString()
        .orEmpty()
    return plain
        .replace('\u00a0', ' ')
        .replace(Regex("`+"), "")
        .replace(Regex("\\*{1,3}"), "")
        .replace(Regex("_{1,3}"), "")
        .replace(Regex("~{1,2}"), "")
        .lines()
        .joinToString(" ") { it.trim() }
        .replace(Regex("\\s{2,}"), " ")
        .trim()
}

/**
 * One settings row with the switch on the row itself, as in `settings.jpg`. It is
 * the same standalone UI v3 row card as [SettingsHubRow] — 11dp radius, #101010
 * fill, #1F1F1F edge, a 28dp icon tile at 5% white, a 12sp/600 label and a
 * 10.5sp Ash detail — so the hub reads as one list of cards. The whole row
 * toggles, the switch only shows the state, and the row is announced as a switch.
 */
@Composable
internal fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    detail: String? = null,
    /** Applied before the row's own press handling, so TV focus memory sees it. */
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(11.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.LineSoft, shape)
            .spacePress { onCheckedChange(!checked) }
            .semantics(mergeDescendants = true) {
                role = androidx.compose.ui.semantics.Role.Switch
                toggleableState = ToggleableState(checked)
                if (detail != null) stateDescription = detail
            }
            // 10dp padding + a 28dp tile came out at ~48dp; keep the floor explicit.
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Color.White.copy(alpha = 0.05f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(16.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = KittyMono.White,
                fontSize = 12.sp,
                fontWeight = FontWeight(600),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) {
                Text(
                    detail,
                    color = KittyMono.Ash,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // The row owns the tap; a null callback keeps the switch from announcing itself twice.
        KittySwitch(checked = checked, onCheckedChange = null)
    }
}


/**
 * The "Storage used" row from the spec: label, size, and a hairline bar of the free space it takes.
 * Same standalone UI v3 row card as [SettingsHubRow] so it sits with the rows around it.
 */
@Composable
internal fun SettingsStorageRow(
    usedBytes: Long?,
    freeBytes: Long,
    onClick: () -> Unit,
    /** Applied before the row's own press handling, so TV focus memory sees it. */
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(11.dp)
    val fraction = if (usedBytes == null || usedBytes + freeBytes <= 0L) 0f
    else (usedBytes.toFloat() / (usedBytes + freeBytes)).coerceIn(0f, 1f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.LineSoft, shape)
            .spacePress(onClick)
            .semantics(mergeDescendants = true) {
                role = androidx.compose.ui.semantics.Role.Button
                stateDescription = usedBytes?.let { "${formatBytes(it)} used" } ?: "Measuring"
            }
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color.White.copy(alpha = 0.05f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Storage, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(16.dp))
            }
            Text(
                "Storage used",
                color = KittyMono.White,
                fontSize = 12.sp,
                fontWeight = FontWeight(600),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                usedBytes?.let { formatBytes(it) } ?: "…",
                color = KittyMono.Ash,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
        // 28dp tile + 12dp gap: the bar lines up under the label, not the icon.
        Box(
            Modifier
                .padding(start = 40.dp, top = 8.dp)
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(KittyMono.Line),
        ) {
            if (fraction > 0f) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction.coerceAtLeast(0.02f))
                        .height(4.dp)
                        .background(KittyGreen),
                )
            }
        }
    }
}

/** Bytes under the episode files and episode cache folders of [root]; walks the disk, so call off the main thread. */
internal fun savedEpisodeBytes(root: java.io.File): Long =
    listOf("episode-files", "episode-cache")
        .map { java.io.File(root, it) }
        .sumOf { dir -> if (dir.exists()) dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() } else 0L }
