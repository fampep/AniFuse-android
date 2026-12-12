// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Update
import site.anikitty.app.ui.components.ButtonLeadingIcon
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import site.anikitty.app.BuildConfig
import site.anikitty.app.data.friendlyFailure
import site.anikitty.app.data.extensions.ExtensionManifest
import site.anikitty.app.data.extensions.ExtensionStoreClient
import site.anikitty.app.data.extensions.StoreCardRole
import site.anikitty.app.data.extensions.StoreListing
import site.anikitty.app.data.extensions.ExtensionProtocol
import site.anikitty.app.data.extensions.ProviderIcons
import site.anikitty.app.data.extensions.storePlayLine
import site.anikitty.app.data.extensions.builtinStoreListings
import site.anikitty.app.data.extensions.explainInstallFailure
import site.anikitty.app.data.extensions.isCatalogSite
import site.anikitty.app.data.extensions.isRetiredExtension
import site.anikitty.app.data.extensions.storeCardRole
import site.anikitty.app.data.extensions.storeListingMatches
import site.anikitty.app.data.extensions.storeVersionDiffers
import site.anikitty.app.data.servers.HostHealthProbe
import site.anikitty.app.data.servers.PlaybackHostHealth
import site.anikitty.app.data.servers.ServerCatalog
import site.anikitty.app.data.servers.StreamServer
import site.anikitty.app.data.servers.raceDockPreferredHost
import site.anikitty.app.ui.components.AnimatedSearchIcon
import site.anikitty.app.ui.components.ExtensionIcon
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.KittySectionHeading
import site.anikitty.app.ui.theme.KittyGlassShape
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.LookState
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import site.anikitty.app.ui.theme.kittyPageBrush
import site.anikitty.app.ui.theme.prefersReducedMotion
import site.anikitty.app.ui.theme.KittyTransition
import site.anikitty.app.ui.theme.kittyTween
import site.anikitty.app.ui.tv.TvConfirmDialog
import site.anikitty.app.ui.tv.TvFocusMemory
import site.anikitty.app.ui.tv.isTelevision
import site.anikitty.app.ui.tv.rememberTvRowFocus
import site.anikitty.app.ui.tv.tvFocusRing
import site.anikitty.app.data.net.runCatchingCancellable

/** TV focus-memory id of the store list. */
private const val TV_STORE_LIST = "extension-store"

/**
 * Extension Store — black glass panels, white selection.
 * Active source lives in the header; GitHub install is a single expand panel.
 */
@Composable
fun ExtensionStoreFeed(
    catalog: ServerCatalog,
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val palette = LocalKittyPalette.current
    val scope = rememberCoroutineScope()
    val reducedStore = prefersReducedMotion()
    val selectedId by catalog.selectedId.collectAsStateWithLifecycle()
    val installedExt by catalog.extensions.installed.collectAsStateWithLifecycle()
    val resolvers by catalog.resolvers.collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)

    val television = isTelevision()
    val listState = rememberLazyListState()
    // A remote makes a mis-press easy, so removing an extension asks first on TV.
    var confirmUninstall by remember { mutableStateOf<StoreListing?>(null) }

    var query by remember { mutableStateOf("") }
    var githubUrl by remember { mutableStateOf("") }
    var listings by remember { mutableStateOf<List<StoreListing>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var busyId by remember { mutableStateOf<String?>(null) }
    var showGithub by remember { mutableStateOf(false) }
    var updates by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var storeFilter by remember { mutableStateOf("all") }

    fun refreshStore() {
        scope.launch {
            busy = true
            status = null
            runCatchingCancellable { catalog.fetchStore() }
                .onSuccess {
                    listings = it.extensions
                    updates = runCatchingCancellable { catalog.extensionUpdates() }.getOrDefault(emptyMap())
                    val from = when {
                        it.sourceUrls.any { url -> url.contains("anikitty-extensions") } ->
                            "anikitty-extensions"
                        it.sourceUrl?.contains("fampep/anikitty") == true ->
                            "main store"
                        else -> "store"
                    }
                    val updateNote = when (updates.size) {
                        0 -> ""
                        1 -> " · 1 update"
                        else -> " · ${updates.size} updates"
                    }
                    status = "${it.extensions.size} listed · $from" +
                        (it.updatedAt?.let { d -> " · $d" } ?: "") +
                        updateNote
                }
                .onFailure { status = friendlyFailure(it.message) }
            busy = false
        }
    }

    fun updateAll() {
        if (updates.isEmpty() || busy) return
        val pending = updates.keys.toList()
        scope.launch {
            busy = true
            var done = 0
            var failed = 0
            for (id in pending) {
                runCatchingCancellable { catalog.updateExtension(id) }
                    .onSuccess { manifest ->
                        updates = updates - manifest.id
                        done++
                    }
                    .onFailure { failed++ }
            }
            busy = false
            status = when {
                failed == 0 && done == 1 -> "Updated 1 extension"
                failed == 0 -> "Updated $done extensions"
                else -> "Updated $done, $failed failed"
            }
        }
    }

    LaunchedEffect(Unit) { refreshStore() }

    val activeServer = remember(selectedId, resolvers) {
        resolvers.firstOrNull { it.server.id == selectedId }?.server
            ?: resolvers.firstOrNull()?.server
    }

    val bundledIds = catalog.bundledIds
    val view = LocalView.current
    var healthTick by remember { mutableIntStateOf(0) }
    // healthTick re-reads soft-blocks so a mid-session CF/timeout flips DOWN
    // without waiting for selection churn.
    val coldKeys = remember(resolvers, selectedId, healthTick) { catalog.coldProviderKeys() }
    LaunchedEffect(Unit) {
        // Re-probe remembered + affinity CDN hosts so Race dock is hot on
        // cold open, then refresh the chip labels on a short UI cadence.
        runCatchingCancellable {
            site.anikitty.app.data.servers.HostHealthProbe.refreshRemembered(
                seedHosts = catalog.affinitySeedHosts(),
                seedProviders = catalog.affinitySeedProviders(),
            )
        }
        healthTick++
        while (true) {
            delay(2_400)
            healthTick++
            val selected = selectedId
            val selectedServer = resolvers.firstOrNull { it.server.id == selected }?.server
            val selectedLeadCold = selectedServer != null &&
                PlaybackHostHealth.providerLatencyMs(
                    selectedServer.id,
                    selectedServer.siteUrl,
                ) == null
            val dockSeedLimit = ServerCatalog.RACE_DOCK_AFFINITY_SEED_LIMIT
            val preferred = if (selectedLeadCold) {
                raceDockPreferredHost(
                    mappedCdn = PlaybackHostHealth.providerCdnHost(selectedServer.id),
                    affinityHost = catalog.affinityPreferredHost(
                        selectedServer.id,
                        limit = dockSeedLimit,
                    ),
                )
            } else {
                null
            }
            if (selectedLeadCold && preferred != null) {
                // Selected LEAD with no · ms + affinity/CDN preferred — kick
                // every UI tick until · ms lands; do not wait for ~30s wave.
                // Preferred + seedProviders share [dockSeedLimit] so HEAD rebinds.
                runCatching {
                    HostHealthProbe.kickRemembered(
                        preferredHost = preferred,
                        seedHosts = catalog.affinitySeedHosts(dockSeedLimit),
                        seedProviders = catalog.affinitySeedProviders(dockSeedLimit),
                    )
                }
            } else if (healthTick % 12 == 0) {
                // ~30s — refresh latency without hammering edges.
                runCatchingCancellable {
                    site.anikitty.app.data.servers.HostHealthProbe.refreshRemembered(
                        seedHosts = catalog.affinitySeedHosts(),
                        seedProviders = catalog.affinitySeedProviders(),
                    )
                }
            }
        }
    }
    val liveDock = remember(resolvers, bundledIds, selectedId, healthTick) {
        raceDockOrdered(
            resolvers
                .map { it.server }
                .filter { it.id in bundledIds }
                .distinctBy { it.id },
        ) { server ->
            PlaybackHostHealth.scoreProvider(server.id, server.siteUrl)
        }
    }

    // Always surface on-device resolvers even if the remote index is stale/offline.
    // First-party fampep metadata only for known bundled ids — community installs
    // keep author/github from their manifest (never mislabeled as official).
    val mergedListings = remember(listings, resolvers, installedExt, bundledIds) {
        val byId = LinkedHashMap<String, StoreListing>()
        for (listing in listings) {
            if (isRetiredExtension(listing.id, listing.name, listing.siteUrl)) continue
            byId[listing.id] = listing
        }
        val manifests = installedExt.associateBy { it.id }
        for (resolver in resolvers) {
            val server = resolver.server
            if (isRetiredExtension(server.id, server.name, server.siteUrl)) continue
            val existing = byId[server.id]
            val bundled = server.id in bundledIds
            if (existing == null) {
                byId[server.id] = server.toStoreListing(
                    bundled = bundled,
                    manifest = manifests[server.id],
                )
                continue
            }
            if (!bundled) continue
            val fallback = server.toStoreListing(bundled = true)
            // Bundled ani.pm always wins — never keep a stale settlar mirror card.
            byId[server.id] = if (server.id == "anipm") {
                fallback
            } else {
                existing.copy(
                    name = existing.name.ifBlank { fallback.name },
                    description = existing.description.ifBlank { fallback.description },
                    iconUrl = existing.iconUrl ?: fallback.iconUrl,
                    siteUrl = existing.siteUrl ?: fallback.siteUrl,
                    version = existing.version?.takeIf { it.isNotBlank() } ?: fallback.version,
                    protocol = existing.protocol?.takeIf { it.isNotBlank() } ?: fallback.protocol,
                )
            }
        }
        for (site in builtinStoreListings()) {
            if (isRetiredExtension(site.id, site.name, site.siteUrl)) continue
            if (byId[site.id] == null) byId[site.id] = site
        }
        byId.map { (id, listing) ->
            val stored = ProviderIcons.url(id) ?: return@map listing
            listing.copy(iconUrl = stored)
        }
    }

    val installedCount = remember(mergedListings, installedExt, bundledIds) {
        mergedListings.count { listing ->
            listing.id in bundledIds || installedExt.any { it.id == listing.id }
        }
    }

    val scoped = remember(mergedListings, storeFilter, installedExt, bundledIds, updates) {
        when (storeFilter) {
            "installed" -> mergedListings.filter { listing ->
                listing.id in bundledIds || installedExt.any { it.id == listing.id }
            }
            "updates" -> mergedListings.filter { updates.containsKey(it.id) }
            else -> mergedListings
        }
    }

    val filtered = remember(scoped, query, selectedId, bundledIds) {
        val q = query.trim()
        val base = if (q.isEmpty()) {
            scoped
        } else {
            scoped.filter { storeListingMatches(it, q) }
        }
        // Live site extensions are first-class again — never force-deprecate them.
        base.map { listing ->
            if (listing.id in bundledIds && listing.deprecated) {
                listing.copy(deprecated = false)
            } else if (listing.id == catalog.anifuseExtensionId) {
                listing.copy(deprecated = true)
            } else {
                listing
            }
        }.sortedWith(
            compareByDescending<StoreListing> { it.id == selectedId }
                .thenByDescending { it.id in bundledIds }
                .thenByDescending { !it.deprecated }
                .thenByDescending { it.featured }
                .thenBy { it.name.lowercase() },
        )
    }

    val rows = remember(filtered, bundledIds) {
        val onPhone = filtered.filter { it.id in bundledIds && !it.deprecated && it.playsOnDevice }
        val catalogSites = filtered.filter { isCatalogSite(it) && !it.deprecated }
        val community = filtered.filter { it.id !in bundledIds && !it.deprecated && it.playsOnDevice }
        val deprecated = filtered.filter { it.deprecated }
        buildList {
            if (onPhone.isNotEmpty()) {
                add(
                    StoreRow.Head(
                        title = "Live sites on this phone",
                        subtitle = "These resolvers race on the phone. AniList stays the catalog.",
                    ),
                )
                onPhone.forEach { add(StoreRow.Card(it)) }
            }
            if (catalogSites.isNotEmpty()) {
                add(
                    StoreRow.Head(
                        title = "Sites on the list",
                        subtitle = "Known origins. They join playback when an extension for them is installed.",
                    ),
                )
                catalogSites.forEach { add(StoreRow.Card(it)) }
            }
            if (community.isNotEmpty()) {
                add(
                    StoreRow.Head(
                        title = "Community",
                        subtitle = "Installed from GitHub. fampep does not run these.",
                    ),
                )
                community.forEach { add(StoreRow.Card(it)) }
            }
            if (deprecated.isNotEmpty()) {
                add(
                    StoreRow.Head(
                        title = "Not used for playback",
                        subtitle = "Hosted API and retired sources — kept for reference only.",
                    ),
                )
                deprecated.forEach { add(StoreRow.Card(it)) }
            }
        }
    }

    // Items the list emits before the cards: header, race dock, search field,
    // filter chips, the update row and the empty state. A card's index in
    // [rows] only becomes a list index after this offset.
    val leadingItems = 3 +
        (if (liveDock.isNotEmpty()) 1 else 0) +
        (if (updates.isNotEmpty()) 1 else 0) +
        (if (filtered.isEmpty() && !busy) 1 else 0)

    // Coming back to the store on a TV lands on the row the remote left, not the
    // top one: scroll it into view first so the card is composed and can take focus.
    LaunchedEffect(rows, television, leadingItems) {
        if (!television || !TvFocusMemory.awaiting(TV_STORE_LIST)) return@LaunchedEffect
        val remembered = TvFocusMemory.lastRow(TV_STORE_LIST) ?: return@LaunchedEffect
        val index = rows.indexOfFirst { row ->
            row is StoreRow.Card && storeRowKey(row.listing.id) == remembered
        }
        if (index >= 0) listState.scrollToItem(leadingItems + index)
    }

    LookState.ensure(context)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = 1100.dp)
            .background(kittyPageBrush(LookState.look != "amoled"))
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(bottom = 100.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SpacePageHeader(
                title = "Extensions",
                subtitle = buildString {
                    append(activeServer?.let { "Playing via ${it.name}" } ?: "Stream links only")
                    append(" · AniList stays the catalog")
                    append(" · v${BuildConfig.VERSION_NAME}")
                },
                onBack = onBack,
                eyebrow = "SOURCES",
                trailing = {
                    // SpaceHeaderChrome cluster — same floating grammar as Home / Discover / Search.
                    SpaceHeaderChrome {
                        SpaceChromeIcon(
                            onClick = { if (!busy) refreshStore() },
                            size = 40.dp,
                            selected = busy,
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Refresh store",
                                tint = if (busy) Color.Black else palette.text,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                },
            )
            if (status != null) {
                Text(
                    status!!,
                    style = KittyType.chip,
                    color = KittyMono.Silver,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(KittyRadius.pill))
                        .background(KittyMono.White.copy(alpha = 0.02f))
                        .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.pill))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }

        if (liveDock.isNotEmpty()) {
            item(key = "live-dock", contentType = "dock") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Race dock",
                        style = KittyType.section,
                        color = palette.text,
                    )
                    Text(
                        "${liveDock.size} live on this phone · tap to lead",
                        style = KittyType.meta,
                        color = KittyMono.Ash,
                        modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 4.dp),
                    ) {
                        lazyItems(liveDock, key = { it.id }) { server ->
                            val selected = server.id == selectedId
                            val cold = server.id.lowercase() in coldKeys ||
                                server.name.trim().lowercase() in coldKeys
                            val score = PlaybackHostHealth.scoreProvider(server.id, server.siteUrl)
                            val latency = PlaybackHostHealth.providerLatencyMs(server.id, server.siteUrl)
                            val pulseKind = raceDockPulseKind(
                                selected = selected,
                                cold = cold,
                                score = score,
                                latencyMs = latency,
                            )
                            val pulseMs = raceDockPulseMs(latency)
                            val reducedMotion = prefersReducedMotion()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .kittyGlassRail(
                                        shape = RoundedCornerShape(999.dp),
                                        elevation = if (selected) 8.dp else 4.dp,
                                    )
                                    .then(
                                        if (selected) {
                                            Modifier.border(0.5.dp, palette.accent, RoundedCornerShape(999.dp))
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable {
                                        catalog.select(server.id)
                                        // Prefer mapped CDN; fall back to episode affinity so a
                                        // cold CDN map still invalidates a generic probe wave.
                                        // Preferred + seedProviders share the dock seed limit.
                                        val dockSeedLimit = ServerCatalog.RACE_DOCK_AFFINITY_SEED_LIMIT
                                        HostHealthProbe.kickRemembered(
                                            preferredHost = raceDockPreferredHost(
                                                mappedCdn = PlaybackHostHealth.providerCdnHost(server.id),
                                                affinityHost = catalog.affinityPreferredHost(
                                                    server.id,
                                                    limit = dockSeedLimit,
                                                ),
                                            ),
                                            seedHosts = catalog.affinitySeedHosts(dockSeedLimit),
                                            seedProviders = catalog.affinitySeedProviders(dockSeedLimit),
                                        )
                                        KittyHaptics.perform(view, KittyHaptics.Kind.Confirm)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                V3ExtensionIcon(
                                    iconUrl = ProviderIcons.prefer(server.id, server.iconUrl),
                                    contentDescription = server.name,
                                    size = 22.dp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    server.name,
                                    style = KittyType.chip,
                                    color = palette.text,
                                )
                                if (pulseKind != "none") {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    val pulseShape = RoundedCornerShape(999.dp)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(pulseShape)
                                            .background(
                                                if (selected) site.anikitty.app.ui.theme.KittyMono.Coal else site.anikitty.app.ui.theme.KittyMono.Carbon,
                                            )
                                            .border(
                                                1.dp,
                                                Color.White.copy(
                                                    alpha = if (selected) 0.34f else 0.20f,
                                                ),
                                                pulseShape,
                                            )
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) {
                                        val pulseColor = when {
                                            selected -> Color.White
                                            pulseKind == "down" -> palette.faint
                                            else -> Color.White.copy(alpha = 0.78f)
                                        }
                                        val pulseType = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = if (selected) 9.sp else 10.sp,
                                            letterSpacing = if (selected) 0.5.sp else 0.2.sp,
                                        )
                                        if (pulseKind == "rtt" && pulseMs != null) {
                                            // Live ms only — no kind animation shell.
                                            Text(
                                                "${pulseMs}ms",
                                                color = pulseColor,
                                                style = pulseType,
                                            )
                                        } else {
                                            AnimatedContent(
                                                targetState = pulseKind,
                                                transitionSpec = {
                                                    KittyTransition.swap(reducedMotion)
                                                },
                                                label = "raceDockPulse",
                                            ) { kind ->
                                                Text(
                                                    when (kind) {
                                                        "lead" -> "LEAD"
                                                        "down" -> "DOWN"
                                                        "hot" -> "HOT"
                                                        else -> ""
                                                    },
                                                    color = pulseColor,
                                                    style = pulseType,
                                                )
                                            }
                                            // Live RTT outside AnimatedContent — never freeze ms.
                                            if (pulseKind == "lead" && pulseMs != null) {
                                                Text(
                                                    " · ${pulseMs}ms",
                                                    color = pulseColor,
                                                    style = pulseType,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            // v3 field: 13dp radius, #101010 fill, #292929 edge.
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(80) },
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusRing(KittyRadius.search),
                singleLine = true,
                textStyle = KittyType.body,
                placeholder = { Text("Search extensions by name", style = KittyType.body, color = KittyMono.Ash) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.text,
                    unfocusedTextColor = palette.text,
                    cursorColor = palette.accent,
                    focusedBorderColor = KittyMono.Line,
                    unfocusedBorderColor = KittyMono.Line,
                    focusedContainerColor = KittyMono.Coal,
                    unfocusedContainerColor = KittyMono.Coal,
                ),
                leadingIcon = {
                    AnimatedSearchIcon(
                        tint = if (query.isNotBlank()) palette.text else palette.muted,
                        active = query.isBlank(),
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = palette.muted)
                        }
                    }
                },
                shape = RoundedCornerShape(KittyRadius.search),
            )
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(
                    "all" to "All ${mergedListings.size}",
                    "installed" to "Installed $installedCount",
                    "updates" to "Updates ${updates.size}",
                ).forEach { (id, label) ->
                    SpaceChip(label, selected = storeFilter == id) {
                        storeFilter = id
                    }
                }
            }
        }

        if (updates.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "${updates.size} update${if (updates.size == 1) "" else "s"} available",
                        style = KittyType.meta,
                        color = KittyMono.Ash,
                    )
                    Button(
                        onClick = { updateAll() },
                        enabled = !busy,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(KittyRadius.button),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        ButtonLeadingIcon(Icons.Outlined.Update)
                        Text(
                            if (busy) "Updating…" else "Update all",
                            style = KittyType.button,
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty() && !busy) {
            item {
                KittyEmptyState(
                    title = if (mergedListings.isEmpty()) "Store empty or offline" else "No matches",
                    body = if (mergedListings.isEmpty()) {
                        "The store list didn't load. Refresh, or add a repository below."
                    } else {
                        "Clear search or try another keyword."
                    },
                    actionLabel = if (mergedListings.isEmpty()) "Refresh" else "Clear search",
                    onAction = if (mergedListings.isEmpty()) {
                        { refreshStore() }
                    } else {
                        { query = "" }
                    },
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }

        lazyItems(
            rows,
            key = { row ->
                when (row) {
                    is StoreRow.Head -> "head-${row.title}"
                    is StoreRow.Card -> storeRowKey(row.listing.id)
                }
            },
            contentType = { row ->
                when (row) {
                    is StoreRow.Head -> "head"
                    is StoreRow.Card -> "card"
                }
            },
        ) { row ->
            if (row is StoreRow.Head) {
                KittySectionHeading(
                    title = row.title,
                    subtitle = row.subtitle,
                    padded = false,
                )
                return@lazyItems
            }
            val listing = (row as StoreRow.Card).listing
            val isBundled = listing.id in bundledIds
            val installedManifest = installedExt.firstOrNull { it.id == listing.id }
            val installed = isBundled || installedManifest != null
            val newer = updates[listing.id]
            // Installed build next to what the store offers; they differ → update available.
            val installedVersion = installedManifest?.version?.takeIf { it.isNotBlank() }
            val availableVersion = listing.version?.takeIf { it.isNotBlank() }
            val updateAvailable = !isBundled &&
                storeVersionDiffers(installedVersion, availableVersion)
            val onDevice = resolvers.any { it.server.id == listing.id }
            val selected = selectedId == listing.id
            val cold = listing.id.lowercase() in coldKeys ||
                listing.name.trim().lowercase() in coldKeys
            val icon = ProviderIcons.prefer(
                listing.id,
                listing.iconUrl
                    ?: resolvers.firstOrNull { it.server.id == listing.id }?.server?.iconUrl,
            )
            // TV: remember the card the remote left, and bring it back on return.
            val tvRow = rememberTvRowFocus(TV_STORE_LIST, storeRowKey(listing.id))
            var cardFocused by remember { mutableStateOf(false) }

            // v3 card: 12dp on a #292929 edge. The active card keeps a white edge.
            val cardShape = RoundedCornerShape(KittyRadius.sm)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(KittyMono.Coal)
                    .border(1.dp, if (selected) KittyMono.White else KittyMono.Line, cardShape)
                    .onFocusChanged { state ->
                        cardFocused = state.hasFocus
                        if (state.hasFocus) {
                            TvFocusMemory.focused(TV_STORE_LIST, storeRowKey(listing.id))
                        }
                    }
                    .border(
                        width = if (television && cardFocused) 2.dp else 0.dp,
                        color = if (television && cardFocused) KittyMono.White else Color.Transparent,
                        shape = cardShape,
                    )
                    .padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    V3ExtensionIcon(
                        iconUrl = icon,
                        contentDescription = listing.name,
                        size = 44.dp,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                listing.name,
                                style = KittyType.button,
                                color = palette.text,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (cold && onDevice) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "COLD",
                                    style = KittyType.chip,
                                    color = KittyMono.Silver,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(KittyRadius.pill))
                                        .background(KittyMono.White.copy(alpha = 0.02f))
                                        .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.pill))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            if (selected) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "ACTIVE",
                                    style = KittyType.chip,
                                    color = palette.onAccent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(KittyRadius.pill))
                                        .background(palette.accent)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            } else if (listing.deprecated) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "DEPRECATED",
                                    style = KittyType.chip,
                                    color = KittyMono.Ash,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(KittyRadius.pill))
                                        .background(KittyMono.White.copy(alpha = 0.02f))
                                        .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.pill))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            // The installed build is not the one the store offers.
                            if (updateAvailable) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "UPDATE AVAILABLE",
                                    style = KittyType.chip,
                                    color = KittyMono.White,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(KittyRadius.pill))
                                        .background(KittyMono.White.copy(alpha = 0.02f))
                                        .border(1.dp, KittyMono.White.copy(alpha = 0.34f), RoundedCornerShape(KittyRadius.pill))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        if (listing.description.isNotBlank()) {
                            Text(
                                listing.description,
                                style = KittyType.bodySmall,
                                color = palette.muted,
                                maxLines = 2,
                            )
                        }
                        Text(
                            buildString {
                                if (listing.author.isNotBlank()) append(listing.author)
                                listing.siteUrl?.let { site ->
                                    val host = runCatching { Uri.parse(site).host }
                                        .getOrNull()
                                        ?.removePrefix("www.")
                                    if (!host.isNullOrBlank()) {
                                        if (isNotEmpty()) append(" · ")
                                        append(host)
                                    }
                                }
                                if (listing.github.isNotBlank() && !isBundled) {
                                    if (isNotEmpty()) append(" · ")
                                    append(listing.github)
                                }
                                when {
                                    isBundled -> {
                                        appendHowItPlays(onDevice = true, protocol = null)
                                        if (listing.deprecated) append(" · deprecated")
                                        appendStoreVersion(listing.version)
                                    }
                                    installed -> {
                                        if (isNotEmpty()) append(" · ")
                                        append("installed")
                                        if (installedVersion != null) append(" v$installedVersion")
                                        // What the store offers, next to what is on the device.
                                        val available = availableVersion ?: newer
                                        if (available != null) append(" · available v$available")
                                        appendHowItPlays(onDevice = false, protocol = listing.protocol)
                                    }
                                    else -> {
                                        appendStoreVersion(listing.version)
                                        appendHowItPlays(onDevice = false, protocol = listing.protocol)
                                    }
                                }
                            },
                            style = KittyType.meta,
                            color = KittyMono.Ash,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Only one white pill per card: when Update is on screen it owns the
                    // primary slot, so the role action drops to an outlined ghost.
                    val updateCta = newer != null && !isBundled
                    if (updateCta) {
                        Button(
                            onClick = {
                                scope.launch {
                                    busy = true
                                    busyId = listing.id
                                    try {
                                        status = runCatchingCancellable {
                                            val m = catalog.updateExtension(listing.id)
                                            updates = updates - m.id
                                            "Updated ${m.name} to ${m.version}"
                                        }.getOrElse { explainInstallFailure(it) }
                                    } finally {
                                        busy = false
                                        busyId = null
                                    }
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.tvFocusRing(KittyRadius.button).height(48.dp),
                            shape = RoundedCornerShape(KittyRadius.button),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            ButtonLeadingIcon(Icons.Outlined.Update)
                            Text(
                                if (busy && busyId == listing.id) "Updating…" else "Update",
                                style = KittyType.button,
                            )
                        }
                    }
                    val role = storeCardRole(
                        selected = selected,
                        deprecated = listing.deprecated,
                        onDevice = onDevice,
                        bundled = isBundled,
                        sample = listing.id == "site.anikitty.example.hello",
                        catalogSite = isCatalogSite(listing),
                    )
                    when (role) {
                        // Ghost: 1dp #292929, 12.5/650 Silver label.
                        StoreCardRole.Selected -> OutlinedButton(
                            onClick = { status = "Already using ${listing.name}" },
                            enabled = !busy,
                            modifier = Modifier
                                .then(tvRow.modifier)
                                .tvFocusRing(KittyRadius.button)
                                .height(48.dp),
                            shape = RoundedCornerShape(KittyRadius.button),
                            border = BorderStroke(1.dp, KittyMono.Line),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = KittyMono.Silver),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            ButtonLeadingIcon(Icons.Outlined.CheckCircle)
                            Text("Selected", style = KittyType.button)
                        }
                        StoreCardRole.Deprecated -> Text(
                            "Not in the playback race",
                            style = KittyType.meta,
                            color = KittyMono.Ash,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                        StoreCardRole.OpenSite -> Button(
                            onClick = {
                                val site = listing.siteUrl
                                if (site.isNullOrBlank()) {
                                    status = "${listing.name} is on the list"
                                } else {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(site)))
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier
                                .then(tvRow.modifier)
                                .tvFocusRing(KittyRadius.button)
                                .height(48.dp),
                            shape = RoundedCornerShape(KittyRadius.button),
                            border = if (updateCta) BorderStroke(1.dp, KittyMono.Line) else null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (updateCta) KittyMono.Coal else palette.accent,
                                contentColor = if (updateCta) KittyMono.Silver else palette.onAccent,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            ButtonLeadingIcon(Icons.AutoMirrored.Outlined.OpenInNew)
                            Text("Open site", style = KittyType.button)
                        }
                        else -> Button(
                            onClick = {
                                when (role) {
                                    StoreCardRole.Example -> status = "Hello is a sample listing, not a stream"
                                    StoreCardRole.Use -> {
                                        catalog.select(listing.id)
                                        status = "Selected ${listing.name}"
                                    }
                                    else -> scope.launch {
                                        busy = true
                                        busyId = listing.id
                                        try {
                                            status = runCatchingCancellable {
                                                val m = catalog.installStoreListing(listing)
                                                catalog.select(m.id)
                                                "Installed ${m.name}"
                                            }.getOrElse { explainInstallFailure(it) }
                                        } finally {
                                            busy = false
                                            busyId = null
                                        }
                                    }
                                }
                            },
                            enabled = !busy && role != StoreCardRole.Example,
                            modifier = Modifier
                                .then(tvRow.modifier)
                                .tvFocusRing(KittyRadius.button)
                                .height(48.dp),
                            shape = RoundedCornerShape(KittyRadius.button),
                            border = if (updateCta) BorderStroke(1.dp, KittyMono.Line) else null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (updateCta) KittyMono.Coal else palette.accent,
                                contentColor = if (updateCta) KittyMono.Silver else palette.onAccent,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            ButtonLeadingIcon(Icons.Outlined.AddCircleOutline)
                            Text(
                                when {
                                    busy && busyId == listing.id -> "Installing…"
                                    role == StoreCardRole.Use -> "Use"
                                    role == StoreCardRole.Example -> "Example"
                                    else -> "Install"
                                },
                                style = KittyType.button,
                            )
                        }
                    }
                    if (listing.github.contains("github.com/") &&
                        listing.github.substringAfter("github.com/").length > 1
                    ) {
                        TextButton(
                            onClick = {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(listing.github)),
                                )
                            },
                            modifier = Modifier
                                .tvFocusRing(KittyRadius.button)
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(KittyRadius.button),
                            border = BorderStroke(1.dp, KittyMono.Line),
                            colors = ButtonDefaults.textButtonColors(contentColor = KittyMono.Silver),
                        ) {
                            ButtonLeadingIcon(Icons.Outlined.Code)
                            Text("Source", style = KittyType.button)
                        }
                    }
                    if (listing.siteUrl != null) {
                        TextButton(
                            onClick = {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(listing.siteUrl)),
                                )
                            },
                            modifier = Modifier
                                .tvFocusRing(KittyRadius.button)
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(KittyRadius.button),
                            border = BorderStroke(1.dp, KittyMono.Line),
                            colors = ButtonDefaults.textButtonColors(contentColor = KittyMono.Silver),
                        ) {
                            ButtonLeadingIcon(Icons.Outlined.Language)
                            Text("Site", style = KittyType.button)
                        }
                    }
                    if (installed && !isBundled) {
                        TextButton(
                            onClick = {
                                if (television) {
                                    confirmUninstall = listing
                                } else {
                                    catalog.uninstallExtension(listing.id)
                                    status = "Removed ${listing.name}"
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier
                                .tvFocusRing(KittyRadius.button)
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(KittyRadius.button),
                            border = BorderStroke(1.dp, KittyMono.Line),
                            colors = ButtonDefaults.textButtonColors(contentColor = KittyMono.Silver),
                        ) {
                            ButtonLeadingIcon(Icons.Outlined.Delete)
                            Text("Remove", style = KittyType.button)
                        }
                    }
                }
            }
        }

        item {
            // v3 card: 12dp on a #292929 edge.
            val panelShape = RoundedCornerShape(KittyRadius.sm)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(panelShape)
                    .background(KittyMono.Coal)
                    .border(1.dp, KittyMono.Line, panelShape)
                    .tvFocusRing(KittyRadius.sm)
                    .clickable { showGithub = !showGithub }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Add from GitHub",
                            style = KittyType.button,
                            color = palette.text,
                        )
                        Text(
                            "Paste a repo with anikitty-extension.json",
                            color = KittyMono.Ash,
                            style = KittyType.meta,
                        )
                    }
                    Icon(
                        if (showGithub) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = if (showGithub) palette.text else palette.muted,
                        modifier = Modifier.size(22.dp),
                    )
                }
                AnimatedVisibility(
                    visible = showGithub,
                    enter = KittyTransition.fadeInOnly(reducedStore) +
                        expandVertically(
                            animationSpec = if (reducedStore) {
                                androidx.compose.animation.core.snap()
                            } else {
                                kittyTween(site.anikitty.app.ui.theme.KittyMotion.enter)
                            },
                        ),
                    exit = KittyTransition.fadeOutOnly(reducedStore) +
                        shrinkVertically(
                            animationSpec = if (reducedStore) {
                                androidx.compose.animation.core.snap()
                            } else {
                                kittyTween(site.anikitty.app.ui.theme.KittyMotion.exit)
                            },
                        ),
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(10.dp))
                        // v3 field: 13dp radius, #101010 fill, #292929 edge.
                        OutlinedTextField(
                            value = githubUrl,
                            onValueChange = { githubUrl = it.take(300) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusRing(KittyRadius.search),
                            singleLine = true,
                            textStyle = KittyType.body,
                            placeholder = {
                                Text("https://github.com/owner/repo", style = KittyType.body, color = KittyMono.Ash)
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = palette.text,
                                unfocusedTextColor = palette.text,
                                cursorColor = palette.accent,
                                focusedBorderColor = KittyMono.Line,
                                unfocusedBorderColor = KittyMono.Line,
                                focusedContainerColor = KittyMono.Coal,
                                unfocusedContainerColor = KittyMono.Coal,
                            ),
                            shape = RoundedCornerShape(KittyRadius.search),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                val url = githubUrl.trim()
                                if (url.length < 3) return@Button
                                scope.launch {
                                    busy = true
                                    busyId = "github"
                                    try {
                                        status = runCatchingCancellable {
                                            val m = catalog.installFromGithub(url)
                                            catalog.select(m.id)
                                            githubUrl = ""
                                            "Installed ${m.name} (${m.version})"
                                        }.getOrElse { explainInstallFailure(it) }
                                    } finally {
                                        busy = false
                                        busyId = null
                                    }
                                }
                            },
                            enabled = !busy && githubUrl.trim().length >= 3,
                            modifier = Modifier.tvFocusRing(KittyRadius.button).height(48.dp),
                            shape = RoundedCornerShape(KittyRadius.button),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                        ) {
                            ButtonLeadingIcon(Icons.Outlined.FileDownload)
                            Text(
                                if (busyId == "github") "Installing…" else "Install",
                                style = KittyType.button,
                            )
                        }
                    }
                }
            }
        }

        item {
            TextButton(
                onClick = {
                    val primary = Uri.parse(ExtensionStoreClient.SUBMIT_URL)
                    val fallback = Uri.parse(ExtensionStoreClient.SUBMIT_FALLBACK_URL)
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, primary))
                    }.onFailure {
                        context.startActivity(Intent(Intent.ACTION_VIEW, fallback))
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusRing(KittyRadius.button)
                    .defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(KittyRadius.button),
                border = BorderStroke(1.dp, KittyMono.Line),
                colors = ButtonDefaults.textButtonColors(contentColor = KittyMono.Silver),
            ) {
                ButtonLeadingIcon(Icons.AutoMirrored.Outlined.OpenInNew)
                Text(
                    "Submit an extension",
                    style = KittyType.button,
                )
            }
        }
    }
    // TV only: removing an extension takes a second, deliberate press.
    val pendingRemoval = confirmUninstall
    if (pendingRemoval != null) {
        TvConfirmDialog(
            title = "Remove ${pendingRemoval.name}?",
            body = "It leaves the playback race and the source list. " +
                "You can install it again from the store.",
            confirmLabel = "Remove",
            onConfirm = {
                confirmUninstall = null
                catalog.uninstallExtension(pendingRemoval.id)
                status = "Removed ${pendingRemoval.name}"
            },
            onDismiss = { confirmUninstall = null },
        )
    }
    }
}

private fun StringBuilder.appendStoreVersion(version: String?) {
    val v = version?.takeIf { it.isNotBlank() } ?: return
    if (isNotEmpty()) append(" · ")
    append("v")
    append(v)
}

private fun StringBuilder.appendHowItPlays(onDevice: Boolean, protocol: String?) {
    if (isNotEmpty()) append(" · ")
    append(storePlayLine(onDevice, protocol))
}

private fun StreamServer.toStoreListing(
    bundled: Boolean,
    manifest: ExtensionManifest? = null,
): StoreListing {
    if (bundled) {
        return StoreListing(
            id = id,
            name = name,
            description = description,
            github = providerSource(id),
            author = "fampep",
            featured = true,
            iconUrl = iconUrl,
            siteUrl = siteUrl,
            version = bundledStoreVersion(),
            protocol = null,
        )
    }
    val author = manifest?.author?.trim()?.takeIf { it.isNotEmpty() } ?: "community"
    // Never attribute community installs to fampep — prefer manifest source, then homepage/site.
    val github = manifest?.sourceGithub?.trim()?.takeIf { it.isNotEmpty() }
        ?: manifest?.homepage?.trim()?.takeIf { it.startsWith("http") }
        ?: siteUrl?.trim()?.takeIf { it.startsWith("http") }
        ?: manifest?.siteUrl?.trim()?.takeIf { it.startsWith("http") }
        ?: "https://github.com/"
    return StoreListing(
        id = id,
        name = name,
        description = description.ifBlank { manifest?.description.orEmpty() },
        github = github,
        author = author,
        featured = false,
        iconUrl = iconUrl ?: manifest?.iconUrl,
        siteUrl = siteUrl ?: manifest?.siteUrl,
        version = manifest?.version?.takeIf { it.isNotBlank() },
        protocol = ExtensionProtocol.CURRENT,
    )
}

/** Bundled resolvers ship inside the app, so their build is the app build. */
private fun bundledStoreVersion(): String = BuildConfig.VERSION_NAME

private sealed interface StoreRow {
    data class Head(val title: String, val subtitle: String) : StoreRow
    data class Card(val listing: StoreListing) : StoreRow
}

/** Lazy item key of one store card, and its TV focus-memory key. */
private fun storeRowKey(id: String): String = "store-$id"

private fun providerSource(id: String): String = when (id) {
    "anikoto" -> "https://github.com/fampep/anikitty-extensions/tree/main/providers/anikoto"
    "gotaku" -> "https://github.com/fampep/anikitty-extensions/tree/main/providers/gotaku"
    "reanime" -> "https://github.com/fampep/anikitty-extensions/tree/main/providers/reanime"
    "mkissa" -> "https://github.com/fampep/anikitty-extensions/tree/main/providers/mkissa"
    "kaa" -> "https://github.com/fampep/anikitty-extensions/tree/main/providers/kaa"
    "animex" -> "https://github.com/fampep/anikitty-extensions/tree/main/providers/animex"
    "xanime" -> "https://github.com/fampep/anikitty-extensions/tree/main/providers/xanime"
    "aninz" -> "https://github.com/fampep/anikitty-extensions/tree/main/providers/aninz"
    "anipm" -> "https://github.com/fampep/anikitty-extensions/tree/main/providers/anipm"
    "gogoanime" -> "https://github.com/fampep/anikitty-extensions/tree/main/providers/gogoanime"
    "aniwaves" -> "https://github.com/fampep/anikitty-extensions/tree/main/providers/aniwaves"
    "animegg" -> "https://github.com/fampep/anikitty-extensions/tree/main/providers/animegg"
    "anigato" -> "https://github.com/fampep/anikitty-extensions/tree/main/providers/anigato"
    "oneko" -> "https://github.com/fampep/AniFuse-android/tree/main/extensions/providers/oneko"
    "anirex" -> "https://github.com/fampep/AniFuse-android/tree/main/extensions/providers/anirex"
    "animeheaven" -> "https://github.com/fampep/AniFuse-android/tree/main/extensions/providers/animeheaven"
    "twodhive" -> "https://github.com/fampep/AniFuse-android/tree/main/extensions/providers/2dhive"
    "hinatatv" -> "https://github.com/fampep/AniFuse-android/tree/main/extensions/providers/hinatatv"
    "mmani" -> "https://github.com/fampep/AniFuse-android/tree/main/extensions/providers/mmani"
    "anilight" -> "https://github.com/fampep/AniFuse-android/tree/main/extensions/providers/anilight"
    "pahenime" -> "https://github.com/fampep/AniFuse-android/tree/main/extensions/providers/pahenime"
    "animetsu" -> "https://github.com/fampep/AniFuse-android/tree/main/extensions/providers/animetsu"
    "voe" -> "https://github.com/fampep/AniFuse-android/tree/main/extensions/providers/voe"
    "meguanime" -> "https://github.com/fampep/AniFuse-android/tree/main/extensions/providers/meguanime"
    "anv" -> "https://github.com/fampep/AniFuse-android/tree/main/extensions/providers/anv"
    "miruro" -> "https://github.com/fampep/AniFuse-android/tree/main/extensions/providers/miruro"
    else -> "https://github.com/fampep/anikitty-extensions"
}
