// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.outlined.LockOpen
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import site.anikitty.app.data.auth.AppLock
import site.anikitty.app.ui.components.KittySwitch
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType

/** Shows the system unlock prompt; [onResult] gets true on success. */
internal fun showUnlockPrompt(context: Context, onResult: (Boolean) -> Unit) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
        onResult(true)
        return
    }
    val prompt = BiometricPrompt.Builder(context)
        .setTitle("Unlock AniFuse")
        .setSubtitle("Use your fingerprint, face or screen lock")
        .setAllowedAuthenticators(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL,
        )
        .build()
    prompt.authenticate(
        CancellationSignal(),
        context.mainExecutor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                onResult(true)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                onResult(false)
            }
        },
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Full-screen black cover with one white pill; asks once on its own. */
@Composable
internal fun AppLockScreen(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    fun ask() {
        val host = context.findActivity() ?: context
        showUnlockPrompt(host) { ok ->
            failed = !ok
            if (ok) {
                onUnlocked()
            }
        }
    }
    LaunchedEffect(Unit) { ask() }
    Box(
        Modifier
            .fillMaxSize()
            .background(KittyMono.Black)
            // Swallow touches so nothing underneath reacts.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text("AniFuse is locked", style = KittyType.section, color = KittyMono.White)
            Spacer(Modifier.height(4.dp))
            Text(
                if (failed) "Not unlocked. Try again." else "Unlock with your fingerprint, face or screen lock.",
                style = KittyType.meta,
                color = KittyMono.Silver,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            MonoWhitePill("Unlock", modifier = Modifier.width(200.dp), icon = Icons.Outlined.LockOpen) { ask() }
        }
    }
}

/** Settings page body: on/off and how long AniFuse may stay in the background. */
@Composable
internal fun AppLockSettings(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val supported = remember { AppLock.supported(context) }
    var on by remember { mutableStateOf(AppLock.enabled(context)) }
    var grace by remember { mutableStateOf(AppLock.graceMinutes(context)) }
    var note by remember { mutableStateOf<String?>(null) }
    val shape = RoundedCornerShape(6.dp)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(KittyMono.Coal)
                .border(1.dp, KittyMono.Line, shape),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Lock AniFuse", style = KittyType.body, color = if (supported) KittyMono.White else KittyMono.Ash)
                    Text(
                        if (supported) "Fingerprint, face or screen lock when the app opens" else
                            "Needs Android 11 or newer and a screen lock on this phone",
                        style = KittyType.meta,
                        color = KittyMono.Silver,
                    )
                }
                KittySwitch(
                    checked = on,
                    enabled = supported,
                    onCheckedChange = if (supported) {
                        { want ->
                            // Confirm with the prompt before changing, both ways.
                            showUnlockPrompt(context.findActivity() ?: context) { ok ->
                                if (ok) {
                                    AppLock.setEnabled(context, want)
                                    on = want
                                    note = null
                                } else {
                                    note = "Not changed: unlock was cancelled."
                                }
                            }
                        }
                    } else {
                        null
                    },
                )
            }
            if (on) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.Line))
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("LOCK AFTER", style = KittyType.label, color = KittyMono.Silver)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLock.GRACE_CHOICES.forEach { m ->
                            SpaceChip(if (m == 0) "Always" else "$m min", selected = grace == m) {
                                AppLock.setGraceMinutes(context, m)
                                grace = m
                            }
                        }
                    }
                }
            }
        }
        note?.let { Text(it, style = KittyType.meta, color = KittyMono.Silver) }
        Text(
            "AniFuse never sees your fingerprint or PIN; the system checks it. Downloads and playback in the background keep running.",
            style = KittyType.meta,
            color = KittyMono.Ash,
        )
    }
}
