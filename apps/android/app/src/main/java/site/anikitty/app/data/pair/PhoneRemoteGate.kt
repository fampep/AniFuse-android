// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.pair

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Opens the phone remote over whatever screen is up. The player fills [local]. */
object PhoneRemoteGate {
    var open by mutableStateOf(false)
    var local by mutableStateOf<RemotePlay?>(null)
}
