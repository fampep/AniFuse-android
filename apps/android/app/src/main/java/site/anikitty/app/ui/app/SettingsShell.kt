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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
import androidx.compose.material.icons.outlined.Home
import site.anikitty.app.ui.icons.FluentuiSystemIconsAlertOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsArrowSync
import site.anikitty.app.ui.icons.FluentuiSystemIconsArrowTrending
import site.anikitty.app.ui.icons.FluentuiSystemIconsMoviesAndTvOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsPlayFilled
import site.anikitty.app.ui.icons.FluentuiSystemIconsShareOutline
import site.anikitty.app.ui.theme.KittyGlass
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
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
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittySurfaces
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
import site.anikitty.app.ui.components.ExtensionIcon
import site.anikitty.app.ui.icons.FluentuiSystemIconsBookmarkOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsHomeOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsPersonOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsSettingsOutline
import site.anikitty.app.ui.player.speedLabel
import site.anikitty.app.ui.tv.isTelevision
import site.anikitty.app.ui.theme.KittyAccent
import site.anikitty.app.ui.theme.KittyOnAccent
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.LookState
import site.anikitty.app.data.net.runCatchingCancellable

@Composable
internal fun LookSettings(
    onExport: () -> Unit,
    onPickImport: () -> Unit,
    importNote: String?,
) {
    val context = LocalContext.current
    val palette = LocalKittyPalette.current
    Column(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Appearance", color = palette.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Text(
            "AniFuse stays black and white. Artwork is the only colour. Glass is only on the dock and cards.",
            color = palette.muted,
            fontSize = 13.sp,
        )
        Text("Surface", color = palette.muted, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "Remind me about shows I left",
                color = palette.text,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f),
            )
            KittySwitch(
                checked = LookState.abandonedReminders,
                onCheckedChange = { LookState.setAbandonedReminders(context, it) },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "Weekly goal · ${LookState.weekGoalMinutes} min",
                color = palette.text,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                "−",
                color = palette.text,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        LookState.setWeekGoal(context, LookState.weekGoalMinutes - 15)
                    }
                    .wrapContentHeight(),
            )
            Text(
                "+",
                color = palette.text,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        LookState.setWeekGoal(context, LookState.weekGoalMinutes + 15)
                    }
                    .wrapContentHeight(),
            )
        }
        Button(
            onClick = onExport,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent,
            ),
        ) {
            ButtonLeadingIcon(Icons.Outlined.FileUpload)
            Text("Export watch progress", fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
            onClick = onPickImport,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, palette.hairline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
        ) {
            ButtonLeadingIcon(Icons.Outlined.FileDownload)
            Text("Import watch progress", fontWeight = FontWeight.Bold)
        }
        Text(
            "A newer save on this phone stays. This does not change AniList.",
            color = palette.muted,
            fontSize = 12.sp,
        )
        importNote?.let { note ->
            Text(note, color = palette.text, fontSize = 13.sp)
        }
    }
}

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
        favourites = runCatching { load() }.getOrDefault(emptyList())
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
            ProfileStatCard(auth.animeCount.toString(), "Anime")
            ProfileStatCard(auth.episodesWatched.toString(), "Episodes")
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

/** profile.jpg section heading: 17sp SemiBold with a 20dp chevron when it opens. */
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
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 17.sp,
            modifier = Modifier.weight(1f).sectionHeading(),
        )
        if (onMore != null) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Open $title",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Profile stat card: #101010 with a hairline, value over a muted label. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.ProfileStatCard(value: String, label: String) {
    // profile.jpg stat card: 42dp, 6dp radius, #292929 hairline, 18sp
    // SemiBold value over a 13sp #A1A1A1 label.
    val shape = RoundedCornerShape(6.dp)
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(shape)
            .background(KittySurfaces.card)
            .border(1.dp, KittyMono.Line, shape)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            value,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            lineHeight = 22.sp,
            maxLines = 1,
        )
        Text(
            label,
            color = KittyMono.Silver,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            maxLines = 1,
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
) {
    val palette = LocalKittyPalette.current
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

    fun syncAniList() {
        scope.launch {
            onSyncLabel(cloudSyncPhaseLabel(AniListSyncPhase.Pushing))
            withContext(NonCancellable) {
                runCatchingCancellable {
                    val result = aniListSync.pull(
                        forceRefresh = true,
                        onPhase = { onSyncLabel(cloudSyncPhaseLabel(it)) },
                    )
                    if (result.frontierWarms.isNotEmpty()) {
                        val audio = context.getSharedPreferences(
                            "anikitty_watch",
                            android.content.Context.MODE_PRIVATE,
                        ).getString("audio", "sub")?.takeIf { it == "dub" } ?: "sub"
                        site.anikitty.app.data.servers.launchWarmFrontierContinues(
                            catalog = catalog,
                            targets = result.frontierWarms,
                            audio = audio,
                            appContext = context.applicationContext,
                        )
                    }
                    onSyncLabel(aniListSyncResultLabel(result))
                }.onFailure { e ->
                    if (anilistShouldStampSyncFailure(e)) {
                        onSyncLabel(friendlyFailure(e.message))
                    }
                }
            }
        }
    }

    fun unlinkAniList() {
        aniListAuth.clear()
        aniList.invalidateCache()
        onSyncLabel(null)
        onLinkStatus("AniList unlinked — your AniFuse profile and devices stay signed in.")
        onLinkTick()
        scope.launch { accountSync?.unlinkAniListNow() }
    }

    fun linkAniListToken(raw: String) {
        val value = raw.trim()
        if (value.isEmpty()) return
        scope.launch {
            onLinkStatus("Linking AniList…")
            onLinkStatus(
                runCatchingCancellable {
                    // The field accepts either a real access token (JWT) or the
                    // short authorization code / pasted anikitty:// redirect.
                    val looksLikeToken = value.startsWith("eyJ") ||
                        (value.length > 120 && value.count { it == '.' } >= 2)
                    val token = if (looksLikeToken) {
                        value
                    } else {
                        val code = if (value.startsWith("anikitty://", ignoreCase = true)) {
                            val uri = android.net.Uri.parse(value)
                            uri.getQueryParameter("code")
                                ?: uri.fragment
                                    ?.split('&')
                                    ?.firstOrNull { it.startsWith("code=") }
                                    ?.substringAfter("code=")
                                ?: value
                        } else {
                            value
                        }
                        onLinkStatus("Exchanging AniList code…")
                        AniListCodeExchange.exchange(code)
                    }
                    val viewer = aniList.viewer(token)
                        ?: error("AniList did not accept that token")
                    aniListAuth.saveViewer(token, viewer)
                    accountSync?.linkAniListNow()
                    onLinkTick()
                    "AniList linked as @${viewer.name}"
                }.getOrElse { friendlyFailure(it.message) },
            )
        }
    }

    // linkTick bumps after save/clear so Compose re-reads prefs-backed isLinked.
    val isLinked = linkTick.let { aniListAuth.isLinked }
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
                val dir = if (backward) -1 else 1
                (slideInHorizontally(tween(280)) { it / 5 * dir } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(tween(200)) { -it / 6 * dir } + fadeOut(tween(150)))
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
                            subtitle = "Connect your MAL account to keep its list in step with AniFuse.",
                            onBack = { back() },
                            eyebrow = "PROFILE",
                        )
                    }
                    item(key = "mal-card") { MalAccountCard() }
                }
                "community" -> {
                    item(key = "community-header") {
                        SpacePageHeader(
                            title = "Community",
                            subtitle = "The live room, people you follow and what's happening on AniFuse.",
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
                        item(key = "community-chat") {
                            LiveChatEntry(
                                accountStore = accountStore,
                                accountApi = accountApi,
                                onOpen = onOpenChat,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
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
                    if (signedIn) {
                        item(key = "anifuse-account-security") {
                            SettingsGroup(title = "Security") {
                                SettingsHubRow(
                                    icon = Icons.Outlined.Security,
                                    title = "Password & two-factor",
                                    detail = "Password, authenticator and backup codes",
                                    onClick = { go("security") },
                                )
                            }
                        }
                    }
                    item(key = "anifuse-account-devices") {
                        SettingsGroup(title = "Devices") {
                            SettingsHubRow(
                                icon = Icons.Outlined.Devices,
                                title = "Devices",
                                detail = if (demo) "Not available in the demo" else "This phone, other devices and TV pairing",
                                onClick = { go("devices") },
                            )
                        }
                    }
                    item(key = "anifuse-account-connections") {
                        SettingsGroup(title = "Connections") {
                            SettingsHubRow(
                                icon = Icons.Outlined.Sync,
                                title = "AniList",
                                detail = when {
                                    demo -> "Demo library"
                                    isLinked -> aniListAuth.username?.takeIf { it.isNotBlank() }
                                        ?.let { "Linked as @$it" } ?: "Linked"
                                    else -> "Not linked"
                                },
                                onClick = { go("account") },
                            )
                        }
                    }
                    item(key = "anifuse-account-data") {
                        SettingsGroup(title = "Privacy & data") {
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
                                    SpaceChip("AniList", selected = false, icon = Icons.Outlined.Sync) { go("account") }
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
                            item {
                                LiveChatEntry(
                                    accountStore = accountStore,
                                    accountApi = accountApi,
                                    onOpen = onOpenChat,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            }
                        }
                    }
                    item {
                        SettingsHubBody(
                            wide = television,
                            demo = demo,
                            aniListDetail = when {
                                demo -> "Demo library"
                                isLinked -> aniListAuth.username?.takeIf { it.isNotBlank() }
                                    ?.let { "Linked as @$it" } ?: "Linked"
                                else -> "Not linked"
                            },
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
                            newsUnread = newsUnread,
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
                                        isLinked -> SpaceChromeAction("Linked")
                                        else -> SpaceChromeAction(
                                            "Link",
                                            onClick = { AniListOAuth.openAuthorize(context) },
                                        )
                                    }
                                }
                            },
                        )
                    }
                    item {
                        DevicePairingPage(
                            demo = demo,
                            linked = isLinked,
                            accountLabel = when {
                                demo -> "Demo library"
                                isLinked -> aniListAuth.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
                                    ?: accountLabel.ifBlank { "Signed in" }
                                else -> "Not signed in"
                            },
                            onSignIn = { AniListOAuth.openAuthorize(context) },
                            onSignOut = { unlinkAniList() },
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
                "account" -> {
                    item {
                        SpacePageHeader(
                            title = "AniList link",
                            subtitle = if (demo) {
                                "Sample library. Nothing is linked."
                            } else {
                                "Lists and progress only — your AniFuse profile stays separate."
                            },
                            onBack = { back() },
                            eyebrow = "LINK",
                            trailing = {
                                SpaceHeaderChrome {
                                    when {
                                        demo -> SpaceChromeAction(
                                            "Leave demo",
                                            onClick = onSignOut,
                                        )
                                        isLinked -> SpaceChromeAction(
                                            "Sync",
                                            onClick = { syncAniList() },
                                        )
                                        else -> SpaceChromeAction(
                                            "Link",
                                            onClick = { AniListOAuth.openAuthorize(context) },
                                        )
                                    }
                                }
                            },
                        )
                    }
                    if (demo) {
                        item {
                            SpaceCard(onClick = onSignOut) {
                                Text(
                                    "Leave demo",
                                    color = palette.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                )
                                Text(
                                    "Returns to sign-in. Nothing on your AniFuse account changes.",
                                    color = palette.text.copy(alpha = 0.5f),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    } else {
                        item {
                            AniListLinkCard(
                                linked = isLinked,
                                username = aniListAuth.username,
                                syncLabel = syncLabel,
                                pendingPushCount = pendingPushCount,
                                lastSyncAtMs = aniListSync.lastSyncedAtMs,
                                autoSync = aniListAutoSync,
                                onAutoSync = onAniListAutoSync,
                                onLink = { AniListOAuth.openAuthorize(context) },
                                onUnlink = { unlinkAniList() },
                                onSync = { syncAniList() },
                                onTokenLink = { linkAniListToken(it) },
                            )
                        }
                        if (!linkStatus.isNullOrBlank()) {
                            item {
                                SpaceStatusChip(linkStatus.orEmpty())
                            }
                        }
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
                            Text(
                                "Extensions",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                                lineHeight = 32.sp,
                                letterSpacing = (-0.4).sp,
                                modifier = Modifier.padding(start = 2.dp, top = 8.dp),
                            )
                        }
                    }
                    item(key = "ext-intro") {
                        Text(
                            "Drag to set lookup order. Top is checked first.",
                            color = KittyMono.Silver,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            modifier = Modifier.padding(horizontal = 18.dp),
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
                    itemsIndexed(shownIds, key = { _, id -> extensionRowKey(id) }) { index, id ->
                        val server = rowById[id] ?: return@itemsIndexed
                        val manifest = installedExt.firstOrNull { it.id == id }
                        val isBundled = id in catalog.bundledSiteIds
                        val isEnabled = catalog.extensions.isEnabled(id)
                        val cold = id.lowercase() in coldKeys || server.name.trim().lowercase() in coldKeys
                        fun moveTo(target: Int) {
                            catalog.setSourceOrder(
                                site.anikitty.app.data.extensions.moveSource(shownIds, index, target),
                            )
                            extensionStatus = "${server.name} moved to position ${target + 1}"
                        }
                        ExtensionOrderRow(
                            id = id,
                            name = server.name,
                            iconUrl = server.iconUrl,
                            kind = when {
                                isBundled -> "Live site"
                                manifest != null -> "Extension"
                                else -> "Source"
                            },
                            version = manifest?.version,
                            position = index + 1,
                            count = shownIds.size,
                            health = when {
                                !isEnabled -> ExtensionHealth.Off
                                cold -> ExtensionHealth.Unreachable
                                else -> ExtensionHealth.Healthy
                            },
                            drag = extDrag,
                            dragEnabled = shownIds.size > 1,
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
                            ExtensionFallbackRow(name = fallbackRow.name, iconUrl = fallbackRow.iconUrl)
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
                            subtitle = "Defaults the video player uses. Changes apply the next time you play.",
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
                    item {
                        SpaceCard {
                            Text(
                                "About AniFuse",
                                color = palette.text,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                "AniFuse — Discover. Stream. Enjoy.",
                                color = palette.text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                            Text(
                                "AniFuse is a client and player. It does not host anime video and is not " +
                                    "affiliated with AniList, any studio, or the sites its resolver fronts. " +
                                    "A stream plays only when a third-party site serves it; availability is " +
                                    "best-effort and the sites control those streams. You are responsible for " +
                                    "the laws where you are and for the terms of every site it queries. " +
                                    "Apache License 2.0.",
                                color = palette.muted,
                                style = MaterialTheme.typography.bodySmall,
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                    item { ImageCacheCard() }
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                "Copyright 2026 fampep. Apache License 2.0.",
                                color = palette.text.copy(alpha = 0.45f),
                                fontSize = 13.sp,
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
    "Notifications",
    "Community",
    "About",
)

private data class HubEntry(
    val group: String,
    val icon: ImageVector,
    val title: String,
    val detail: String,
    val action: () -> Unit,
    val value: String? = null,
    val alert: Boolean = false,
)

@Composable
private fun SettingsSearchField(query: String, onQuery: (String) -> Unit) {
    // Same 40dp field as Rooms / Library search.
    LibraryFilterField(query = query, onQuery = onQuery, placeholder = "Search settings")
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
    newsUnread: Int = 0,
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

    val baseEntries = listOf(
        HubEntry(
            group = "Appearance",
            icon = FluentuiSystemIconsSettingsOutline,
            title = "Black & white",
            detail = "AniFuse theme · v${BuildConfig.VERSION_NAME}",
            action = { onOpen("app") },
        ),
        HubEntry(
            group = "Appearance",
            icon = FluentuiSystemIconsHomeOutline,
            title = "Home layout",
            detail = "$homeShown rows showing",
            action = { onOpen("home") },
        ),
        HubEntry(
            group = "Playback",
            icon = FluentuiSystemIconsPlayFilled,
            title = "Player",
            detail = playerSummary.ifBlank { "Autoplay, speed, audio" },
            action = { onOpen("player") },
        ),
        HubEntry(
            group = "Account",
            icon = FluentuiSystemIconsArrowSync,
            title = "Linked accounts",
            detail = aniListDetail,
            action = { onOpen("account") },
        ),
        HubEntry(
            group = "Account",
            icon = FluentuiSystemIconsMoviesAndTvOutline,
            title = "Devices",
            detail = if (demo) "Not available in the demo" else "Signed-in devices · IPs · TV pairing",
            action = { onOpen("devices") },
        ),
        HubEntry(
            group = "Extensions",
            icon = Icons.Outlined.Extension,
            title = "Extensions",
            detail = "Active: $sourceName",
            action = { onOpen("sources") },
        ),
        HubEntry(
            group = "Extensions",
            icon = FluentuiSystemIconsArrowSync,
            title = "Optional API",
            detail = "Not used for playback · $apiEndpoint",
            action = { onOpen("anifuse") },
        ),
        HubEntry(
            group = "Downloads",
            icon = FluentuiSystemIconsBookmarkOutline,
            title = "Saved episodes",
            detail = "Play copies stored on this phone",
            action = onOpenDownloads,
        ),
        HubEntry(
            group = "Notifications",
            icon = FluentuiSystemIconsAlertOutline,
            title = "Notification centre",
            detail = "Airing, downloads, updates",
            action = onOpenInbox,
        ),
        HubEntry(
            group = "Account",
            icon = FluentuiSystemIconsArrowSync,
            title = "Sync & backup",
            detail = "Cloud snapshots · restore a previous copy",
            action = { onOpenSnapshots?.invoke() },
        ),
        HubEntry(
            group = "Account",
            icon = Icons.Outlined.Lock,
            title = "App lock",
            detail = "Fingerprint, face or screen lock",
            action = { onOpen("applock") },
        ),
        HubEntry(
            group = "Data",
            icon = Icons.Outlined.DeleteOutline,
            title = "Clear cache",
            detail = "Artwork and thumbnails · your list stays",
            action = { onOpen("data") },
        ),
        HubEntry(
            group = "Data",
            icon = FluentuiSystemIconsArrowSync,
            title = "Data report",
            detail = "Everything stored · export / restore",
            action = { onOpen("data") },
        ),
        HubEntry(
            group = "Community",
            icon = Icons.Outlined.EmojiEvents,
            title = "Leaderboard",
            detail = "Weekly and all-time XP ranks",
            action = { onOpen("leaderboard") },
        ),
        HubEntry(
            group = "Community",
            icon = Icons.Outlined.Campaign,
            title = "Team news",
            detail = "Updates and polls from the AniFuse team",
            action = { onOpen("news") },
            value = if (newsUnread > 0) "$newsUnread new" else null,
        ),
        HubEntry(
            group = "Community",
            icon = FluentuiSystemIconsArrowTrending,
            title = "Watch stats",
            detail = "Hours, streak and most-watched shows",
            action = { onOpenStats?.invoke() },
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
        ),
        HubEntry(
            group = "About",
            icon = Icons.Outlined.Forum,
            title = "Community chat",
            detail = "Join the AniFuse Fluxer",
            action = {
                runCatching { uriHandler.openUri(ANIFUSE_FLUXER_URL) }
            },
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
        ),
        HubEntry(
            group = "About",
            icon = FluentuiSystemIconsSettingsOutline,
            title = "About AniFuse",
            detail = "Discover. Stream. Enjoy.",
            action = { onOpen("app") },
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

    val trimmed = query.trim()
    val filtered = if (trimmed.isEmpty()) {
        entries
    } else {
        entries.filter { entry ->
            entry.title.contains(trimmed, ignoreCase = true) ||
                entry.detail.contains(trimmed, ignoreCase = true) ||
                entry.group.contains(trimmed, ignoreCase = true)
        }
    }
    val visibleGroups = hubGroupOrder.mapNotNull { name ->
        val rows = filtered.filter { it.group == name }
        if (rows.isEmpty()) null else name to rows
    }

    val renderGroups: @Composable (List<Pair<String, List<HubEntry>>>) -> Unit = { groups ->
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            groups.forEach { (name, rows) ->
                SettingsGroup(title = name) {
                    rows.forEachIndexed { index, entry ->
                        if (index > 0) SettingsDivider()
                        SettingsHubRow(
                            icon = entry.icon,
                            title = entry.title,
                            detail = entry.detail,
                            plain = true,
                            grabFocus = wide && name == "Appearance" && index == 0,
                            onClick = entry.action,
                            value = entry.value,
                            alert = entry.alert,
                        )
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SettingsSearchField(query) { query = it }

        when {
            visibleGroups.isEmpty() -> {
                Text(
                    text = "No settings match “$trimmed”.",
                    color = palette.muted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 20.dp),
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
 * Spec grouping: an uppercase #707070 label, then one #101010 card with a
 * #292929 hairline. Rows inside are split by [SettingsDivider].
 */
@Composable
internal fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit,
) {
    // settings.jpg: 13sp #A1A1A1 caps label 3dp in, 6dp above a #101010 card
    // with a 6dp radius and #292929 edge, 14dp page gutter.
    Column(modifier = Modifier.padding(horizontal = 14.dp)) {
        Text(
            title.uppercase(),
            color = site.anikitty.app.ui.theme.KittyMono.Silver,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(start = 3.dp, bottom = 6.dp),
        )
        val shape = RoundedCornerShape(6.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(site.anikitty.app.ui.theme.KittySurfaces.card)
                .border(1.dp, site.anikitty.app.ui.theme.KittyMono.Line, shape),
            content = { content() },
        )
    }
}

/** Hairline between rows of a [SettingsGroup], inset past the icon column. */
@Composable
internal fun SettingsDivider() {
    // Spec rows are split edge to edge.
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(site.anikitty.app.ui.theme.KittyMono.Graphite),
    )
}

/**
 * One settings row: bare 22dp outline icon, title, a muted detail line, and a
 * chevron. The row springs on press and fills #1C1C1C while held.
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
) {
    val palette = LocalKittyPalette.current
    val row: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (useAvatar) {
                ProfileMark(imageUrl = avatarUrl, size = 40.dp)
                Spacer(modifier = Modifier.width(12.dp))
            } else {
                Box(modifier = Modifier.width(31.dp), contentAlignment = Alignment.CenterStart) {
                    Icon(icon, contentDescription = null, tint = palette.text, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    color = palette.text,
                    fontWeight = FontWeight.Normal,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    letterSpacing = (-0.1).sp,
                )
                if (detail.isNotBlank() && (!plain || alert)) {
                    Text(
                        detail,
                        color = palette.faint,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (plain && value != null) {
                Text(
                    value,
                    color = site.anikitty.app.ui.theme.KittyMono.Silver,
                    fontSize = 15.sp,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 8.dp, end = 4.dp),
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = site.anikitty.app.ui.theme.KittyMono.Silver,
                modifier = Modifier.size(18.dp),
            )
        }
    }
    if (plain) {
        // settings.jpg row: 12dp inset, 20dp icon, 16sp title at 43dp, value
        // and chevron on the right. Detail text is kept for screen readers.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .spacePress(onClick, grabFocus)
                .semantics(mergeDescendants = true) {
                    if (detail.isNotBlank()) stateDescription = detail
                }
                .padding(horizontal = 12.dp, vertical = 11.dp),
        ) {
            row()
        }
    } else {
        SpaceCard(onClick = onClick) { row() }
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
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .then(
                if (selected) {
                    Modifier
                        .clip(shape)
                        .background(palette.accent)
                        .border(0.6.dp, palette.accent.copy(alpha = 0.60f), shape)
                } else {
                    Modifier.kittyGlassRail(shape = shape, elevation = 6.dp)
                },
            )
            .clickable(onClick = onClick)
            .padding(15.dp),
    ) {
        Text(
            label,
            color = if (selected) palette.onAccent else palette.text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        )
        Text(
            detail,
            color = if (selected) palette.onAccent.copy(alpha = 0.78f) else palette.muted,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 3.dp),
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
    val palette = LocalKittyPalette.current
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
                color = palette.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                "On-device scrapers lead. This hosted API is the last-seat parachute (and powers Latest / provider health). Default is https://anikitty.moe — plain HTTP is only for local testing.",
                color = palette.muted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.text,
                    unfocusedTextColor = palette.text,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.hairline,
                    cursorColor = palette.accent,
                ),
            )
            if (draft.trim().startsWith("http://", ignoreCase = true)) {
                Text(
                    "Warning: this endpoint is not encrypted. Anyone on the network can see the requests.",
                    color = palette.accent,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        store.setBaseUrl(draft)
                        api.invalidate()
                        note = "Endpoint updated. Streams now resolve from ${store.baseUrl.value}."
                    },
                    enabled = draft.trim().isNotEmpty() && draft.trim() != savedEndpoint,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) { ButtonLeadingIcon(Icons.Outlined.Check); Text("Save", fontWeight = FontWeight.Bold) }
                if (store.isCustom) {
                    OutlinedButton(
                        onClick = {
                            store.resetBaseUrl()
                            api.invalidate()
                            draft = store.baseUrl.value
                            note = "Back to the hosted demo API."
                        },
                        shape = RoundedCornerShape(12.dp),
                    ) { ButtonLeadingIcon(Icons.Outlined.RestartAlt); Text("Use demo API") }
                }
            }
        }
        SpaceCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Connection test",
                        color = palette.text,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        note ?: "Checks /healthz on the saved endpoint.",
                        color = if (note?.contains("Online") == true) palette.accent else palette.muted,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Button(
                    onClick = { test() },
                    enabled = !testing,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.surface.copy(),
                        contentColor = palette.text,
                    ),
                ) { ButtonLeadingIcon(Icons.Outlined.NetworkCheck); Text(if (testing) "Testing…" else "Test") }
            }
        }
        SpaceCard(onClick = onOpenProviders) {
            Text(
                "Provider health",
                color = palette.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                "Live status, success rates, and cooldowns for every site the resolver fronts.",
                color = palette.muted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Text(
            "AniFuse resolves streams from third-party sites and hosts nothing itself. Availability is best-effort and the sites control the streams.",
            color = palette.faint,
            fontSize = 12.sp,
            lineHeight = 17.sp,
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
    val palette = LocalKittyPalette.current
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
                    color = palette.text,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    "Alerts at airing time for shows you're watching, planned from the AniList schedule. Works with the app closed; no account needed.",
                    color = palette.muted,
                    style = MaterialTheme.typography.bodySmall,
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
                        tint = palette.text,
                    ) {
                        Text(
                            "Allow exact timing",
                            color = palette.text,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
                note?.let { message ->
                    Text(
                        message,
                        color = palette.muted,
                        style = MaterialTheme.typography.bodySmall,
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
    val palette = LocalKittyPalette.current
    val push = site.anikitty.app.data.alerts.ServerPush
    val distributors = remember { push.distributors(context) }
    val signedIn = remember {
        (context.applicationContext as? site.anikitty.app.AnikittyApp)?.accountStore?.signedIn == true
    }
    var on by remember { mutableStateOf(push.isOn(context)) }
    var label by remember { mutableStateOf(push.distributorLabel(context)) }
    MonoHairline(modifier = Modifier.padding(vertical = 12.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Server push",
                color = palette.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            val detail = when {
                distributors.isEmpty() ->
                    "Optional. Install the ntfy app and set its server to ${push.NTFY_SERVER} to also get alerts pushed from our server."
                !signedIn -> "Optional. Sign in to your AniFuse account to use it."
                on -> "On via ${label ?: "UnifiedPush"}. Alarms on this phone still work without it."
                else -> "Optional. Uses your UnifiedPush app (such as ntfy); no Google services."
            }
            Text(detail, color = palette.muted, style = MaterialTheme.typography.bodySmall)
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
    val palette = LocalKittyPalette.current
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
            color = palette.muted,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        SpaceCard {
            Text(
                "Default audio",
                color = palette.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                "The Sub / Dub mode a title opens with. Multi-audio streams can still switch in the player.",
                color = palette.muted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("sub" to "Sub", "dub" to "Dub").forEach { (value, label) ->
                    val selected = audio == value
                    Text(
                        label,
                        color = if (selected) palette.page else palette.text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) palette.text else Color.Transparent)
                            .border(
                                1.dp,
                                if (selected) palette.text else palette.hairline,
                                RoundedCornerShape(999.dp),
                            )
                            .clickable {
                                audio = value
                                watchPrefs.edit().putString("audio", value).apply()
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
        SpaceCard {
            Text(
                "Playback speed",
                color = palette.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { value ->
                    val selected = kotlin.math.abs(speed - value) < 0.01f
                    Text(
                        speedLabel(value),
                        color = if (selected) palette.page else palette.text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) palette.text else Color.Transparent)
                            .border(
                                1.dp,
                                if (selected) palette.text else palette.hairline,
                                RoundedCornerShape(999.dp),
                            )
                            .clickable { persistSpeed(value) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }
        SpaceCard {
            Text(
                "Seek step",
                color = palette.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                "How far double-tap and the seek buttons jump.",
                color = palette.muted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(5, 10, 15, 30).forEach { value ->
                    val selected = seekStep == value
                    Text(
                        "${value}s",
                        color = if (selected) palette.page else palette.text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) palette.text else Color.Transparent)
                            .border(
                                1.dp,
                                if (selected) palette.text else palette.hairline,
                                RoundedCornerShape(999.dp),
                            )
                            .clickable {
                                seekStep = value
                                playerPrefs.edit().putInt("seek_step_seconds", value).apply()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }
        SpaceCard {
            Text(
                "Streaming quality",
                color = palette.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                "Caps the adaptive ladder. Data saver is kind to mobile data; no limit lets the stream climb.",
                color = palette.muted,
                style = MaterialTheme.typography.bodySmall,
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
                    Text(
                        label,
                        color = if (selected) palette.page else palette.text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) palette.text else Color.Transparent)
                            .border(
                                1.dp,
                                if (selected) palette.text else palette.hairline,
                                RoundedCornerShape(999.dp),
                            )
                            .clickable {
                                quality = value
                                playerPrefs.edit().putInt("quality_ceiling", value).apply()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    )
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
                        color = palette.text,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        "Starts the next episode after a short countdown.",
                        color = palette.muted,
                        style = MaterialTheme.typography.bodySmall,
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
                        color = palette.text,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        "Jumps past openings and credits when real timestamps exist.",
                        color = palette.muted,
                        style = MaterialTheme.typography.bodySmall,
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
                color = palette.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                "Extra gain for quiet streams. Off by default.",
                color = palette.muted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                (0..3).forEach { level ->
                    val selected = boost == level
                    Text(
                        boostLabel(level),
                        color = if (selected) palette.page else palette.text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) palette.text else Color.Transparent)
                            .border(
                                1.dp,
                                if (selected) palette.text else palette.hairline,
                                RoundedCornerShape(999.dp),
                            )
                            .clickable {
                                boost = level
                                playerPrefs.edit().putInt("volume_boost", level).apply()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    )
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
                        color = palette.text,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        "Autoplay on · 1.0× · no quality cap · 10 s seek · sub audio.",
                        color = palette.muted,
                        style = MaterialTheme.typography.bodySmall,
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
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
                ) { ButtonLeadingIcon(Icons.Outlined.RestartAlt); Text("Reset") }
            }
        }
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
    val palette = LocalKittyPalette.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    SpaceCard {
        Text(
            "Image cache",
            color = palette.text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        )
        Text(
            "Posters and backdrops stored on this phone. Clearing it frees space; images reload as you browse.",
            color = palette.muted,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!note.isNullOrBlank()) {
                Text(
                    note.orEmpty(),
                    color = palette.muted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedButton(
                onClick = {
                    if (busy) return@OutlinedButton
                    busy = true
                    scope.launch {
                        val cleared = withContext(Dispatchers.IO) {
                            val cache = context.imageLoader.diskCache ?: return@withContext 0L
                            val size = cache.size
                            cache.clear()
                            size
                        }
                        note = if (cleared > 0L) "Cleared ${formatBytes(cleared)}" else "Cache is empty"
                        busy = false
                    }
                },
                shape = RoundedCornerShape(12.dp),
                enabled = !busy,
            ) { ButtonLeadingIcon(Icons.Outlined.DeleteSweep); Text(if (busy) "Clearing…" else "Clear cache") }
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
