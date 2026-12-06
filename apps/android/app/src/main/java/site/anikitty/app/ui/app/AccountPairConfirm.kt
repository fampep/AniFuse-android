// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import site.anikitty.app.ui.components.ButtonLeadingIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.spacedAccountPairCode
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.data.net.runCatchingCancellable

/** Settings → Devices → Pair TV and the QR deep link both open the same confirm. */
val LocalAccountPairRequest = compositionLocalOf<(String) -> Unit> { {} }

/**
 * "Sign this TV in to your AniFuse account?" for a 6-character TV code.
 * Approve signs the TV in; Deny tells the TV to stop waiting.
 */
@Composable
internal fun AccountPairConfirm(
    code: String,
    token: String?,
    accountLabel: String,
    accountApi: AccountApi,
    onDone: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    fun decide(approve: Boolean) {
        if (busy) return
        if (token.isNullOrBlank()) {
            error = "Sign in to your AniFuse account on this phone first."
            return
        }
        busy = true
        error = null
        scope.launch {
            runCatchingCancellable { accountApi.approvePair(token, code, approve) }
                .onSuccess { name ->
                    result = if (approve) "$name is signed in as $accountLabel." else "Denied. $name stops waiting."
                }
                .onFailure { e -> error = e.message?.takeIf { it.isNotBlank() } ?: "Could not reach AniFuse" }
            busy = false
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (!busy) onDone()
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(KittyMono.Coal)
                .border(1.dp, KittyMono.Line, RoundedCornerShape(6.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(22.dp),
        ) {
            Text(
                if (result != null) "Done" else "Sign this TV in?",
                color = KittyMono.White,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                result ?: "The TV shows ${spacedAccountPairCode(code)}. Only approve a code on a TV in front of you. It signs in as $accountLabel.",
                color = KittyMono.Silver,
                fontSize = 14.sp,
            )
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = KittyMono.White, fontSize = 13.sp)
            }
            Spacer(Modifier.height(18.dp))
            if (result != null) {
                Button(
                    onClick = onDone,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = KittyMono.White, contentColor = KittyMono.Black),
                ) { ButtonLeadingIcon(Icons.Outlined.Close); Text("Close", fontWeight = FontWeight.SemiBold) }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { decide(true) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = KittyMono.White, contentColor = KittyMono.Black),
                    ) { ButtonLeadingIcon(Icons.Outlined.Check); Text(if (busy) "Approving…" else "Approve", fontWeight = FontWeight.SemiBold) }
                    OutlinedButton(
                        onClick = { decide(false) },
                        shape = RoundedCornerShape(50),
                        border = androidx.compose.foundation.BorderStroke(1.dp, KittyMono.Line),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = KittyMono.White),
                    ) { ButtonLeadingIcon(Icons.Outlined.Block); Text("Deny") }
                }
            }
        }
    }
}
