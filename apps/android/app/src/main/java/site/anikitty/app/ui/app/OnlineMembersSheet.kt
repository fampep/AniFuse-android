// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType

/** Online people matching [query] (name contains, case-insensitive), A–Z. */
internal fun filterOnline(users: List<Pair<String, String>>, query: String): List<Pair<String, String>> {
    val q = query.trim()
    return users
        .distinctBy { it.first.lowercase() }
        .filter { q.isEmpty() || it.first.contains(q, ignoreCase = true) }
        .sortedBy { it.first.lowercase() }
}

/** Everyone in the live room right now, searchable; tap a name for the card. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OnlineMembersSheet(
    users: List<Pair<String, String>>,
    onPick: ((String) -> Unit)?,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val shown = remember(users, query) { filterOnline(users, query) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = KittyMono.Black, dragHandle = null) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(KittyGreen))
                Spacer(Modifier.width(8.dp))
                Text("Online now", style = KittyType.section, color = KittyMono.White, modifier = Modifier.weight(1f))
                Text("${users.distinctBy { it.first.lowercase() }.size}", style = KittyType.chip, color = KittyMono.Silver)
            }
            BasicTextField(
                value = query,
                onValueChange = { query = it.take(40) },
                singleLine = true,
                textStyle = KittyType.body.copy(color = KittyMono.White),
                cursorBrush = SolidColor(KittyMono.White),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                            .background(KittyMono.Coal)
                            .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                    ) {
                        if (query.isEmpty()) Text("Search people", style = KittyType.body, color = KittyMono.Ash)
                        inner()
                    }
                },
            )
            if (shown.isEmpty()) {
                Text("Nobody by that name is online.", style = KittyType.meta, color = KittyMono.Silver)
            }
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
                items(shown, key = { it.first.lowercase() }) { (name, avatar) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .then(if (onPick != null) Modifier.spacePress { onPick(name) } else Modifier)
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProfileMark(imageUrl = avatar.ifBlank { null }, size = 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            name,
                            style = KittyType.body,
                            color = KittyMono.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
