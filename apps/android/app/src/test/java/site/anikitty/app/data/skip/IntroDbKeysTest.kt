// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.skip

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class IntroDbKeysTest {
    @Test
    fun sanitizeStripsBearerPrefix() {
        assertEquals("abc123", IntroDbKeys.sanitize("  Bearer abc123  "))
        assertEquals("abc123", IntroDbKeys.sanitize("bearer abc123"))
        assertEquals("abc123", IntroDbKeys.sanitize("abc123"))
    }

    @Test
    fun maskHidesMostOfTheKey() {
        assertEquals("", IntroDbKeys.mask(""))
        assertEquals("••••23", IntroDbKeys.mask("xy23"))
        assertEquals("••••dqeR", IntroDbKeys.mask("theintrodb:user_1:dqeR"))
    }

    @Test
    fun statusLabelMatchesPasteState() {
        assertEquals(
            "Personal key saved · syncs with your account",
            IntroDbKeys.statusLabel(hasUserKey = true),
        )
        assertEquals("Paste to contribute skips", IntroDbKeys.statusLabel(hasUserKey = false))
    }

    @Test
    fun vaultRoundTripPreservesKey() {
        val written = IntroDbKeys.withVaultIntroDbKey(null, "  Bearer secretKEY  ")
        assertEquals("secretKEY", IntroDbKeys.keyFromVaultSettings(written))
        val cleared = IntroDbKeys.withVaultIntroDbKey(written, "")
        assertEquals("", IntroDbKeys.keyFromVaultSettings(cleared))
        assertFalse(cleared.has(IntroDbKeys.VAULT_KEYS))
    }

    @Test
    fun vaultMergeKeepsSiblingSettings() {
        val prior = JSONObject().put("look", "amoled").put(
            IntroDbKeys.VAULT_KEYS,
            JSONObject().put("other", "keep"),
        )
        val next = IntroDbKeys.withVaultIntroDbKey(prior, "my-key")
        assertEquals("amoled", next.getString("look"))
        assertEquals("my-key", next.getJSONObject(IntroDbKeys.VAULT_KEYS).getString(IntroDbKeys.VAULT_INTRODB))
        assertEquals("keep", next.getJSONObject(IntroDbKeys.VAULT_KEYS).getString("other"))
    }
}
