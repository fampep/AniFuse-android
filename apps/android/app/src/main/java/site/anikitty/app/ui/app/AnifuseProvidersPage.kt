// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.outlined.Refresh
import site.anikitty.app.ui.components.ButtonLeadingIcon
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import site.anikitty.app.data.anifuse.AnifuseApi
import site.anikitty.app.data.anifuse.AnifuseApiStore
import site.anikitty.app.data.anifuse.AnifuseHealth
import site.anikitty.app.data.anifuse.AnifuseProvider
import site.anikitty.app.data.friendlyFailure
import site.anikitty.app.ui.components.StageProgressBar
import site.anikitty.app.ui.theme.KittyAccent
import site.anikitty.app.ui.theme.KittyFaint
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyMuted
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.LookState
import site.anikitty.app.ui.theme.ShimmerBox
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import site.anikitty.app.ui.theme.kittyPageBrush
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.ui.components.KittyErrorState

/**
 * AniFuse resolver health board.
 *
 * The hosted API asks every bundled site in parallel and remembers which ones
 * are healthy. This page surfaces that live data — status, success rate,
 * attempts, cooldown — plus the endpoint the app is talking to.
 */
@Composable
fun AnifuseProvidersPage(
    api: AnifuseApi,
    store: AnifuseApiStore,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val palette = LocalKittyPalette.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var health by remember { mutableStateOf<AnifuseHealth?>(null) }
    var providers by remember { mutableStateOf<List<AnifuseProvider>>(emptyList()) }
    var refreshedAt by remember { mutableStateOf<Long?>(null) }
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("all") }
    val endpoint by store.baseUrl.collectAsStateWithLifecycle()

    fun reload(force: Boolean = false) {
        if (force) refreshing = true else loading = true
        error = null
        scope.launch {
            runCatchingCancellable {
                val h = api.health()
                val p = api.providers(forceRefresh = force)
                health to p
            }.onSuccess { (h, p) ->
                health = h
                providers = p
                refreshedAt = System.currentTimeMillis()
            }.onFailure { e ->
                error = friendlyFailure(e.message)
            }
            loading = false
            refreshing = false
        }
    }

    LaunchedEffect(endpoint) {
        api.invalidate()
        reload()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(kittyPageBrush(LookState.look != "amoled"))
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // SpaceHeaderChrome cluster — same floating grammar as Home / Discover / Search.
                SpaceHeaderChrome {
                    SpaceChromeIcon(onClick = onBack, size = 48.dp) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = palette.text,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("AniFuse API", style = KittyType.title, color = palette.text)
                    Text(
                        endpoint,
                        style = KittyType.meta,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SpaceHeaderChrome {
                    SpaceChromeIcon(
                        onClick = { if (!refreshing) reload(force = true) },
                        size = 48.dp,
                        selected = refreshing,
                    ) {
                        if (refreshing) {
                            CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Refresh providers",
                                tint = palette.text,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
        item {
            Text(
                "The resolver API fronts every anime site in parallel and ranks the streams it finds. " +
                    "Provider health decides which sites join each race.",
                style = KittyType.body,
                color = palette.muted,
            )
        }
        when {
            loading -> {
                item { ShimmerBox(modifier = Modifier.fillMaxWidth().height(84.dp)) }
                items(4) { ShimmerBox(modifier = Modifier.fillMaxWidth().height(96.dp)) }
            }
            error != null && providers.isEmpty() -> item {
                KittyErrorState(
                    title = "Couldn't reach the API",
                    body = error ?: "Check your connection and try again.",
                    onRetry = { reload(force = true) },
                )
            }
            else -> {
                val shown = providers.filter { provider ->
                    val byStatus = when (statusFilter) {
                        "ok" -> provider.healthy
                        "degraded" -> provider.degraded
                        "down" -> provider.down
                        else -> true
                    }
                    if (!byStatus) return@filter false
                    val q = query.trim()
                    q.isEmpty() ||
                        provider.name.contains(q, ignoreCase = true) ||
                        provider.id.contains(q, ignoreCase = true)
                }
                item { HealthCard(health = health, providerCount = providers.size, demo = store.isCustom) }
                if (refreshedAt != null) {
                    item {
                        Text(
                            "Live data · refreshed ${java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(refreshedAt!!))}",
                            style = KittyType.meta,
                            color = KittyMono.Ash,
                        )
                    }
                }
                item {
                    // v3 field: 13dp radius, #101010 fill, #292929 edge.
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it.take(40) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = KittyType.body,
                        shape = RoundedCornerShape(KittyRadius.search),
                        placeholder = {
                            Text("Search providers", style = KittyType.body, color = KittyMono.Ash)
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = palette.text,
                            unfocusedTextColor = palette.text,
                            focusedBorderColor = KittyMono.Line,
                            unfocusedBorderColor = KittyMono.Line,
                            focusedContainerColor = KittyMono.Coal,
                            unfocusedContainerColor = KittyMono.Coal,
                            focusedLabelColor = palette.muted,
                            unfocusedLabelColor = palette.muted,
                        ),
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "all" to "All ${providers.size}",
                            "ok" to "OK ${providers.count { it.healthy }}",
                            "degraded" to "Degraded ${providers.count { it.degraded }}",
                            "down" to "Down ${providers.count { it.down }}",
                        ).forEach { (id, label) ->
                            SpaceChip(label, selected = statusFilter == id) {
                                statusFilter = id
                            }
                        }
                    }
                }
                item {
                    Text(
                        if (shown.size == providers.size) {
                            "Providers · ${providers.size}"
                        } else {
                            "Providers · ${shown.size} of ${providers.size}"
                        },
                        style = KittyType.section,
                        color = palette.text,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                if (shown.isEmpty()) {
                    item {
                        Text(
                            "No providers match that filter.",
                            style = KittyType.body,
                            color = palette.muted,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                }
                items(shown.distinctBy { it.id }, key = { it.id }, contentType = { "provider" }) { provider ->
                    ProviderRow(provider)
                }
            }
        }
    }
}

@Composable
private fun HealthCard(health: AnifuseHealth?, providerCount: Int, demo: Boolean) {
    val palette = LocalKittyPalette.current
    val ok = health?.ok == true
    val statusLabel = when {
        health == null -> "…"
        ok -> "Online"
        else -> "Unhealthy"
    }
    val statusColor = when {
        health == null -> palette.muted
        ok -> KittyAccent
        else -> Color(0xFF707070)
    }
    // v3 card: 12dp on a #292929 edge.
    val cardShape = RoundedCornerShape(KittyRadius.sm)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, cardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(statusColor),
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                statusLabel,
                style = KittyType.button,
                color = palette.text,
                modifier = Modifier.weight(1f),
            )
            if (health?.demo == true) {
                Text(
                    "Demo deployment",
                    style = KittyType.chip,
                    color = KittyMono.Silver,
                    modifier = Modifier
                        .clip(RoundedCornerShape(KittyRadius.pill))
                        .background(KittyMono.White.copy(alpha = 0.02f))
                        .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.pill))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Row {
            Text(
                "${providerCount} providers · up ${uptimeLabel(health?.uptimeSeconds ?: 0L)}",
                style = KittyType.meta,
                color = KittyMono.Ash,
            )
        }
        if (demo) {
            Text(
                "Custom endpoint — streams resolve from this server, not the hosted demo.",
                style = KittyType.meta,
                color = KittyMono.Ash,
            )
        }
    }
}

@Composable
private fun ProviderRow(provider: AnifuseProvider) {
    val palette = LocalKittyPalette.current
    val statusColor = when {
        provider.down -> Color(0xFF707070)
        provider.degraded -> palette.muted
        else -> KittyAccent
    }
    val statusLabel = provider.status.uppercase().ifBlank { "OK" }
    // v3 card: 12dp on a #292929 edge.
    val cardShape = RoundedCornerShape(KittyRadius.sm)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, cardShape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(statusColor),
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                provider.name.ifBlank { provider.id },
                style = KittyType.button,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                statusLabel,
                style = KittyType.label,
                color = statusColor,
            )
            if (provider.bundled) {
                Text(
                    "Bundled",
                    style = KittyType.chip,
                    color = KittyMono.Silver,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(RoundedCornerShape(KittyRadius.pill))
                        .background(KittyMono.White.copy(alpha = 0.02f))
                        .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.pill))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
        val rate = provider.ratePercent
        StageProgressBar(
            fraction = (rate / 100f).coerceIn(0f, 1f),
            modifier = Modifier.fillMaxWidth(),
            barHeight = 4.dp,
        )
        Row {
            Text(
                if (provider.attempts <= 0) {
                    "No attempts yet"
                } else {
                    "${rate}% success · ${provider.attempts} attempts"
                },
                style = KittyType.meta,
                color = KittyMono.Ash,
                modifier = Modifier.weight(1f),
            )
            if (provider.cooldownSeconds > 0) {
                Text(
                    "cooldown ${provider.cooldownSeconds}s",
                    style = KittyType.meta,
                    color = KittyMono.Ash,
                )
            }
        }
    }
}

private fun uptimeLabel(seconds: Long): String {
    val days = seconds / 86_400L
    val hours = (seconds % 86_400L) / 3_600L
    val minutes = (seconds % 3_600L) / 60L
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${minutes}m"
        else -> "${minutes}m"
    }
}
