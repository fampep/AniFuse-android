// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.StandingDto
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.data.net.runCatchingCancellable

/**
 * Above a composer: why posting is paused (ban, timeout) and any new
 * warning from the moderators, with "Got it" to acknowledge. Draws nothing
 * when the account is in good standing or the server is unreachable.
 */
@Composable
internal fun StandingNotice(accountApi: AccountApi?, token: String?, modifier: Modifier = Modifier) {
    if (accountApi == null || token.isNullOrBlank()) return
    val scope = rememberCoroutineScope()
    var standing by remember(token) { mutableStateOf<StandingDto?>(null) }
    LaunchedEffect(token) {
        standing = runCatchingCancellable { accountApi.standing(token) }.getOrNull()
    }
    val s = standing ?: return
    val lines = standingLines(s)
    if (lines.isEmpty()) return
    Column(
        modifier
            .fillMaxWidth()
            .border(1.dp, KittyMono.Line, RoundedCornerShape(6.dp))
            .padding(12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        lines.forEach { (title, body) ->
            Text(title, color = KittyMono.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            if (body.isNotBlank()) Text(body, color = KittyMono.Silver, fontSize = 13.sp, lineHeight = 18.sp)
        }
        if (s.warnings.any { !it.seen }) {
            MonoOutlinePill("Got it", icon = Icons.Outlined.Check) {
                scope.launch {
                    runCatchingCancellable { accountApi.markWarningsSeen(token) }
                    standing = s.copy(warnings = s.warnings.map { it.copy(seen = true) })
                }
            }
        }
    }
}

/** (title, detail) lines for a standing; empty when nothing needs saying. */
internal fun standingLines(s: StandingDto): List<Pair<String, String>> = buildList {
    if (s.banned) {
        add("Posting is turned off for this account" to listOfNotNull(s.banReason?.let { "Reason: $it" }).joinToString())
    } else if (s.timeoutUntil != null) {
        val until = s.timeoutUntil.take(16).replace('T', ' ')
        add("Timed out until $until UTC" to listOfNotNull(s.timeoutReason?.let { "Reason: $it" }).joinToString())
    }
    s.warnings.filter { !it.seen }.take(3).forEach { w ->
        add("Warning from the moderators" to w.reason)
    }
}

/**
 * "@par" at the end of a draft → known names starting with "par"
 * (case-insensitive), excluding ones already complete and [self].
 */
internal fun mentionCandidates(draft: String, names: Collection<String>, self: String?, limit: Int = 5): List<String> {
    val last = draft.takeLastWhile { !it.isWhitespace() }
    if (!last.startsWith("@")) return emptyList()
    val prefix = last.drop(1)
    return names.asSequence()
        .filter { it.isNotBlank() && !it.equals(self, ignoreCase = true) }
        .distinctBy { it.lowercase() }
        .filter { it.startsWith(prefix, ignoreCase = true) && !it.equals(prefix, ignoreCase = true) }
        .take(limit)
        .toList()
}

/** Replace the trailing "@par" with "@name ". */
internal fun applyMention(draft: String, name: String): String {
    val last = draft.takeLastWhile { !it.isWhitespace() }
    return draft.dropLast(last.length) + "@$name "
}
