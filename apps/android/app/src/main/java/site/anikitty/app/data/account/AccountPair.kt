// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.json.JSONObject
import java.net.URI

/**
 * TV sign-in by QR (device pairing against account.anikitty.moe).
 *
 * The TV calls `POST /v1/pair/start` and shows a QR for
 * `https://account.anikitty.moe/pair?c=ABC234` plus the code "ABC 234".
 * The phone (signed in) approves it with `POST /v1/pair/approve`.
 * The TV polls `POST /v1/pair/poll` until it gets a normal session token.
 */
const val ACCOUNT_PAIR_CODE_LENGTH = 6

/** Same alphabet as the server: no 0/O, 1/I. */
private const val PAIR_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

/**
 * The 6-character TV code from what the user typed or scanned: "abc 234",
 * "ABC-234", `https://account.anikitty.moe/pair?c=ABC234` or
 * `anikitty://tvpair?c=ABC234`. Null when it is not a valid code.
 */
fun parseAccountPairCode(raw: String?): String? {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return null
    val candidate = if (text.contains("://")) {
        val uri = runCatching { URI(text) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.lowercase()
        val okLink = (scheme == "https" && host == ACCOUNT_PAIR_HOST && uri.path == "/pair") ||
            (scheme == "anikitty" && host == "tvpair")
        if (!okLink) return null
        uri.rawQuery.orEmpty().split('&')
            .firstOrNull { it.startsWith("c=") }
            ?.substringAfter("c=")
            ?.let { java.net.URLDecoder.decode(it, Charsets.UTF_8.name()) }
            ?: return null
    } else {
        text
    }
    val code = candidate.uppercase().filter { it != ' ' && it != '-' }
    if (code.length != ACCOUNT_PAIR_CODE_LENGTH) return null
    if (code.any { it !in PAIR_ALPHABET }) return null
    return code
}

/** "ABC234" → "ABC 234", as the TV shows it. */
fun spacedAccountPairCode(code: String): String =
    if (code.length == ACCOUNT_PAIR_CODE_LENGTH) code.substring(0, 3) + " " + code.substring(3) else code

/** Filters typing in the code field: uppercase, alphabet only, max 6. */
fun accountPairCodeInput(raw: String): String =
    raw.uppercase().filter { it in PAIR_ALPHABET }.take(ACCOUNT_PAIR_CODE_LENGTH)

const val ACCOUNT_PAIR_HOST = "account.anikitty.moe"

data class PairStartDto(
    val deviceCode: String,
    val userCode: String,
    val qrUrl: String,
    val expiresInSec: Int,
    val intervalSec: Int,
)

sealed interface PairPollResult {
    data object Pending : PairPollResult
    data class SlowDown(val intervalSec: Int) : PairPollResult
    data class Approved(val token: String, val user: AccountUser) : PairPollResult
    data object Denied : PairPollResult
    data object Expired : PairPollResult
}

internal fun parsePairStart(json: JSONObject): PairStartDto = PairStartDto(
    deviceCode = json.getString("device_code"),
    userCode = json.getString("user_code"),
    qrUrl = json.getString("qr_url"),
    expiresInSec = json.optInt("expires_in", 600).coerceIn(30, 3600),
    intervalSec = json.optInt("interval", 5).coerceIn(1, 60),
)

/** [httpCode] 410 means the device code is unknown, used or expired. */
internal fun parsePairPoll(httpCode: Int, json: JSONObject): PairPollResult {
    if (httpCode == 410) return PairPollResult.Expired
    return when (json.optString("status")) {
        "pending" -> PairPollResult.Pending
        "slow_down" -> PairPollResult.SlowDown(json.optInt("interval", 5).coerceIn(1, 60))
        "denied" -> PairPollResult.Denied
        "expired" -> PairPollResult.Expired
        "approved" -> {
            val user = json.getJSONObject("user")
            PairPollResult.Approved(
                token = json.getString("token"),
                user = AccountUser(
                    id = user.getLong("id"),
                    email = user.optString("email"),
                    username = user.optString("username"),
                    avatarUrl = user.optString("avatar_url"),
                    bannerUrl = user.optString("banner_url"),
                    bio = user.optString("bio"),
                ),
            )
        }
        else -> PairPollResult.Pending
    }
}
