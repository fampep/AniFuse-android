// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.ui.app.backupCodesText
import site.anikitty.app.ui.app.qrModules

/**
 * Two-factor parsing against responses from anifuse-accounts d49da01 (the
 * build deployed 2026-12-04), captured from a local copy with a throwaway
 * test account.
 */
class TwoFactorParsingTest {
    private val setupJson = """{"account":"cap20587e","algorithm":"SHA1","digits":6,"issuer":"AniFuse","label":"AniFuse:cap20587e","otpauth_uri":"otpauth://totp/AniFuse:cap20587e?algorithm=SHA1\u0026digits=6\u0026issuer=AniFuse\u0026period=30\u0026secret=MDAOA3K4EMT5WAOITVF6IJ7U6DT2LSDP","period":30,"secret":"MDAOA3K4EMT5WAOITVF6IJ7U6DT2LSDP"}"""
    private val confirmJson = """{"backup_codes":["v6jtp-8e3fe","7w65k-93a97","afspr-q2p8g","3ps3p-f5erc","39f3s-wbc8u","sezrz-dd5sr","wzq7h-k2vwt","mfe59-f36xg","xdutj-bs4n9","74ttw-33kbf"],"enabled":true}"""
    private val statusJson = """{"algorithm":"SHA1","backup_codes_left":10,"digits":6,"enabled":true,"pending":false,"period":30}"""
    private val challengeJson = """{"challenge_token":"1b5f5b391f967616a80779ab01957e2890bae7e50749ba9485595661b083f00a","expires_in":300,"methods":["totp","backup_code"],"two_factor_required":true}"""

    @Test
    fun loginChallengeIsDetected() {
        assertEquals(
            "1b5f5b391f967616a80779ab01957e2890bae7e50749ba9485595661b083f00a",
            parseLoginChallenge(JSONObject(challengeJson)),
        )
        // A normal login reply (no 2FA) is not a challenge.
        assertNull(parseLoginChallenge(JSONObject().put("token", "t").put("user", JSONObject())))
    }

    @Test
    fun setupCarriesStandardOtpauthUri() {
        val s = parseTwoFactorSetup(JSONObject(setupJson))
        assertTrue(s.otpauthUri.startsWith("otpauth://totp/AniFuse:"))
        assertTrue(s.otpauthUri.contains("issuer=AniFuse"))
        assertTrue(s.otpauthUri.contains("secret=" + s.secret))
        assertEquals(6, s.digits)
        assertEquals(30, s.period)
        assertEquals("MDAO A3K4 EMT5 WAOI TVF6 IJ7U 6DT2 LSDP", groupSetupKey(s.secret))
    }

    @Test
    fun confirmReturnsTenBackupCodes() {
        val codes = parseBackupCodes(JSONObject(confirmJson))
        assertEquals(10, codes.size)
        assertTrue(codes.all { it.length == 11 && it[5] == '-' })
        val file = backupCodesText(codes, "maya")
        assertTrue(file.startsWith("AniFuse backup codes for maya"))
        assertTrue(codes.all { file.contains(it + "\n") })
    }

    @Test
    fun statusParses() {
        val s = parseTwoFactorStatus(JSONObject(statusJson))
        assertTrue(s.enabled)
        assertEquals(10, s.backupCodesLeft)
    }

    @Test
    fun pastedCodesAreCleaned() {
        assertEquals("482913", otpDigits("482 913"))
        assertEquals("482913", otpDigits("482-913"))
        assertEquals("123456", otpDigits("Your AniFuse code is 12345678"))
        assertEquals("48", otpDigits("48"))
    }

    @Test
    fun qrIsSquareWithFinderPatterns() {
        val uri = parseTwoFactorSetup(JSONObject(setupJson)).otpauthUri
        val m = qrModules(uri)
        val n = m.size
        assertTrue(n >= 21)
        assertTrue(m.all { it.size == n })
        // Finder patterns: dark corners top-left, top-right, bottom-left.
        assertTrue(m[0][0] && m[0][n - 1] && m[n - 1][0])
        assertTrue(m[0][6] && m[6][0])
        // The separator ring after the 7x7 finder is light.
        assertTrue(!m[7][7])
    }
}
