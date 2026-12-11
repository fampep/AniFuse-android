// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import site.anikitty.app.cast.CastStartup
import site.anikitty.app.ui.theme.KittySans
import site.anikitty.app.ui.theme.KittyTransition
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.prefersReducedMotion

/** Player preference: friendly name of the receiver this phone last cast to. */
internal const val CAST_LAST_DEVICE_NAME_KEY = "cast_last_device_name"

/** Player preference: route id of that receiver, so a rename still reconnects. */
internal const val CAST_LAST_DEVICE_ID_KEY = "cast_last_device_id"

/** How long the offer waits for the receiver to show up on the network. */
private const val CAST_RECONNECT_POLL_MS = 150L
private const val CAST_RECONNECT_POLLS = 20

/** Long enough to read, short enough that it never sits over the picture. */
private const val CAST_RECONNECT_OFFER_MS = 15_000L

/** Store the receiver a session just connected to. Blank fields are left alone. */
internal fun rememberCastDevice(
    prefs: SharedPreferences,
    deviceId: String?,
    deviceName: String?,
) {
    val id = deviceId?.trim()?.takeIf { it.isNotEmpty() }
    val name = deviceName?.trim()?.takeIf { it.isNotEmpty() }
    if (id == null && name == null) return
    val edit = prefs.edit()
    if (id != null) edit.putString(CAST_LAST_DEVICE_ID_KEY, id)
    if (name != null) edit.putString(CAST_LAST_DEVICE_NAME_KEY, name)
    edit.apply()
}

/** Friendly name of the remembered receiver, or null when there is none. */
internal fun lastCastDeviceName(prefs: SharedPreferences): String? =
    prefs.getString(CAST_LAST_DEVICE_NAME_KEY, null)?.trim()?.takeIf { it.isNotEmpty() }

/** Route id of the remembered receiver, or null when it was never stored. */
internal fun lastCastDeviceId(prefs: SharedPreferences): String? =
    prefs.getString(CAST_LAST_DEVICE_ID_KEY, null)?.trim()?.takeIf { it.isNotEmpty() }

/**
 * True when [route] is the remembered receiver: the id wins, the friendly name
 * is the fallback for a route that was re-created under a new id. The route
 * must still be a Cast route, or a Bluetooth speaker of the same name matches.
 */
internal fun castRouteMatchesDevice(
    route: MediaRouter.RouteInfo,
    selector: MediaRouteSelector,
    deviceId: String?,
    deviceName: String?,
): Boolean {
    if (runCatching { route.isDefault }.getOrDefault(true)) return false
    if (!runCatching { route.matchesSelector(selector) }.getOrDefault(false)) return false
    val id = deviceId?.trim()?.takeIf { it.isNotEmpty() }
    if (id != null && runCatching { route.id }.getOrNull() == id) return true
    val name = deviceName?.trim()?.takeIf { it.isNotEmpty() } ?: return false
    val routeName = runCatching { route.name?.toString() }.getOrNull()?.trim() ?: return false
    return routeName.equals(name, ignoreCase = true)
}

/**
 * Start a Cast session on the remembered receiver through the Cast SDK's own
 * MediaRouter route, which is the same route the system Cast button selects.
 *
 * Routes are only discovered while a callback asks for it, so this holds one
 * open, polls until the receiver appears, selects it and always removes the
 * callback again. Returns false when Cast never started or the receiver is
 * not on the network — the caller then falls back to the Cast button.
 */
internal suspend fun reconnectToCastDevice(
    context: Context,
    deviceId: String?,
    deviceName: String?,
): Boolean {
    if (deviceId.isNullOrBlank() && deviceName.isNullOrBlank()) return false
    val castContext = CastStartup.context ?: return false
    val router = runCatching { MediaRouter.getInstance(context) }.getOrNull() ?: return false
    val selector = runCatching { castContext.mergedSelector }.getOrNull() ?: return false
    val callback = object : MediaRouter.Callback() {}
    // addCallback answers with Unit; only a throw means discovery never started.
    val added = runCatching {
        router.addCallback(selector, callback, MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY)
        true
    }.getOrDefault(false)
    if (!added) return false
    try {
        repeat(CAST_RECONNECT_POLLS) {
            val routes = runCatching { router.routes }.getOrDefault(emptyList())
            val route = routes.firstOrNull { candidate ->
                castRouteMatchesDevice(candidate, selector, deviceId, deviceName)
            }
            if (route != null) {
                runCatching { router.selectRoute(route) }
                return true
            }
            delay(CAST_RECONNECT_POLL_MS)
        }
        return false
    } finally {
        runCatching { router.removeCallback(callback) }
    }
}

/**
 * Offer to pick the cast session back up on the receiver this phone used last.
 *
 * The offer only appears when the player opened with no session at all: a TV
 * that is already playing, connecting or loading is never asked again. It
 * waits a moment so it cannot flash over the opening frame, and it leaves on
 * its own if nobody answers.
 */
@Composable
internal fun BoxScope.CastReconnectOffer(ctx: PlayerScreenContext) {
    val context = ctx.context
    val prefs = ctx.playerPrefs
    val helper = ctx.castHelper
    val castRouteReason = ctx.castRouteReason
    val television = ctx.television
    var isCasting by ctx.isCastingState
    var panel by ctx.panelState
    var inPip by ctx.inPipState
    var castHint by ctx.castHintState
    val scope = rememberCoroutineScope()

    // A session that is up is the only moment a device can be remembered.
    val liveId = helper?.receiverDeviceId()
    val liveName = helper?.receiverName()
    val sessionUp = isCasting ||
        helper?.casting == true ||
        helper?.isLoadInFlight() == true ||
        helper?.isSessionAvailable() == true ||
        helper?.isSessionConnecting() == true
    LaunchedEffect(helper, sessionUp, liveId, liveName) {
        if (helper == null || !sessionUp) return@LaunchedEffect
        rememberCastDevice(prefs, liveId, liveName)
    }

    // Re-read after a session goes down so a device remembered during this
    // open is the one that is offered next.
    val rememberedName = remember(prefs, sessionUp) { lastCastDeviceName(prefs) }
    val rememberedId = remember(prefs, sessionUp) { lastCastDeviceId(prefs) }
    var dismissed by remember(prefs, rememberedName) { mutableStateOf(false) }
    var connecting by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }

    val eligible = helper != null &&
        castRouteReason == null &&
        rememberedName != null &&
        !sessionUp &&
        !dismissed &&
        !inPip &&
        panel == PlayerMenuPage.None

    LaunchedEffect(eligible) {
        shown = false
        if (!eligible) return@LaunchedEffect
        // The opening frame is busy enough; do not race it with an offer.
        delay(1_200)
        shown = true
        delay(CAST_RECONNECT_OFFER_MS)
        // A connect that is still running keeps the pill up.
        if (connecting) return@LaunchedEffect
        shown = false
        dismissed = true
    }

    val reduced = prefersReducedMotion()
    AnimatedVisibility(
        visible = shown && eligible,
        enter = KittyTransition.chromeIn(reduced) { -it / 4 },
        exit = KittyTransition.chromeOut(reduced) { -it / 4 },
        modifier = Modifier
            .align(Alignment.TopCenter)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = if (television) 24.dp else 64.dp, start = 20.dp, end = 20.dp),
    ) {
        val name = rememberedName.orEmpty()
        val shape = RoundedCornerShape(16.dp)
        Column(
            modifier = Modifier
                .kittyFloatingChrome(shape = shape, elevation = 18.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.Cast,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Play on $name?",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = KittySans,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .playerFocusCue(RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White)
                        .clickable(enabled = !connecting, role = Role.Button) {
                            connecting = true
                            scope.launch {
                                val started = reconnectToCastDevice(context, rememberedId, name)
                                connecting = false
                                dismissed = true
                                if (!started) {
                                    castHint = "Couldn't reach $name. Open Cast and pick it."
                                }
                            }
                        }
                        .clearAndSetSemantics { contentDescription = "Play on $name" }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (connecting) "Connecting…" else "Connect",
                        color = Color.Black,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight(650),
                        fontFamily = KittySans,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .playerFocusCue(RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
                        .clickable(enabled = !connecting, role = Role.Button) { dismissed = true }
                        .clearAndSetSemantics { contentDescription = "Not now" }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Not now",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight(650),
                        fontFamily = KittySans,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
