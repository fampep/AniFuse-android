// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsStorageTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun sumsEveryFileUnderBothEpisodeFolders() {
        val files = tmp.newFolder("episode-files")
        val cache = tmp.newFolder("episode-cache")
        File(files, "a.ts").writeBytes(ByteArray(1000))
        File(File(files, "nested").also { it.mkdirs() }, "b.ts").writeBytes(ByteArray(500))
        File(cache, "c.bin").writeBytes(ByteArray(250))
        assertEquals(1750L, savedEpisodeBytes(tmp.root))
    }

    @Test
    fun missingFoldersCountAsZero() {
        assertEquals(0L, savedEpisodeBytes(tmp.root))
    }
}
