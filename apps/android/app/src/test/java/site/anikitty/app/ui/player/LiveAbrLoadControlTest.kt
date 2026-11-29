// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.atomic.AtomicReference

class LiveAbrLoadControlTest {
    @Test
    fun rebindSwapsLiveBufferTargetsWithoutNewPlayer() {
        val wifi = abrLoadControlMs(AbrNetworkClass.Wifi)
        val metered = abrLoadControlMs(AbrNetworkClass.Metered)
        val targets = AtomicReference(wifi)
        val control = LiveAbrLoadControl(targets)
        assertEquals(wifi.maxBufferMs, control.snapshot().maxBufferMs)
        control.rebind(metered)
        assertEquals(metered.maxBufferMs, control.snapshot().maxBufferMs)
        assertEquals(metered.minBufferMs, control.snapshot().minBufferMs)
        assertEquals(metered.bufferForPlaybackMs, control.snapshot().bufferForPlaybackMs)
    }
}
