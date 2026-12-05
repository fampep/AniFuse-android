// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Test

class OnlineMembersTest {
    @Test
    fun filtersDedupesAndSorts() {
        val users = listOf("sora" to "", "Mika" to "a", "mika" to "b", "ren" to "")
        assertEquals(listOf("Mika", "ren", "sora"), filterOnline(users, "").map { it.first })
        assertEquals(listOf("Mika"), filterOnline(users, " MI ").map { it.first })
        assertEquals(emptyList<String>(), filterOnline(users, "zz").map { it.first })
    }
}
