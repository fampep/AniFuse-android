// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.mal

import java.net.URLEncoder
import java.security.SecureRandom

/**
 * Pure parts of MyAnimeList sign-in (OAuth 2 authorization code + PKCE).
 *
 * MAL only supports the `plain` challenge method, so the challenge is the
 * verifier itself. The app is a public client: there is no client secret.
 * Unit-tested; no Android types.
 */
internal object MalOAuthCore {
    const val REDIRECT = "anikitty://myanimelist"
    const val AUTHORIZE = "https://myanimelist.net/v1/oauth2/authorize"
    const val TOKEN = "https://myanimelist.net/v1/oauth2/token"
    /** A callback is honoured only this long after the person tapped Connect. */
    const val PENDING_TTL_MS = 10 * 60_000L

    private const val UNRESERVED = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"

    /** RFC 7636 verifier: [length] (43-128) unreserved characters. */
    fun newVerifier(random: SecureRandom = SecureRandom(), length: Int = 96): String {
        require(length in 43..128) { "PKCE verifier must be 43-128 characters" }
        return buildString(length) { repeat(length) { append(UNRESERVED[random.nextInt(UNRESERVED.length)]) } }
    }

    /** Opaque state; 32 unreserved characters. */
    fun newState(random: SecureRandom = SecureRandom()): String =
        buildString(32) { repeat(32) { append(UNRESERVED[random.nextInt(UNRESERVED.length)]) } }

    /** `plain` method: the challenge is the verifier. */
    fun challengeFor(verifier: String): String = verifier

    fun authorizeUrl(clientId: String, verifier: String, state: String): String {
        require(clientId.isNotBlank()) { "MyAnimeList client id not configured" }
        return AUTHORIZE + "?" + form(
            "response_type" to "code",
            "client_id" to clientId,
            "code_challenge" to challengeFor(verifier),
            "code_challenge_method" to "plain",
            "state" to state,
            "redirect_uri" to REDIRECT,
        )
    }

    fun codeExchangeBody(clientId: String, code: String, verifier: String): String = form(
        "client_id" to clientId,
        "grant_type" to "authorization_code",
        "code" to code,
        "code_verifier" to verifier,
        "redirect_uri" to REDIRECT,
    )

    fun refreshBody(clientId: String, refreshToken: String): String = form(
        "client_id" to clientId,
        "grant_type" to "refresh_token",
        "refresh_token" to refreshToken,
    )

    fun form(vararg pairs: Pair<String, String>): String =
        pairs.joinToString("&") { (k, v) -> enc(k) + "=" + enc(v) }

    private fun enc(s: String) = URLEncoder.encode(s, Charsets.UTF_8.name())
}

/** What the app remembered when the person tapped Connect. */
internal data class MalPendingLogin(val state: String, val verifier: String, val startedAtMs: Long)

/** Result of checking the `anikitty://myanimelist?...` callback. */
internal sealed class MalCallback {
    data class Code(val code: String, val verifier: String) : MalCallback()
    data class Failed(val message: String) : MalCallback()
}

/**
 * Validates the redirect query against the pending login. The state must match
 * exactly and the login must be fresh; a stray or replayed callback fails.
 */
internal fun checkMalCallback(
    params: Map<String, String>,
    pending: MalPendingLogin?,
    nowMs: Long,
): MalCallback {
    params["error"]?.let { err ->
        val why = params["error_description"]?.takeIf { it.isNotBlank() } ?: err
        return MalCallback.Failed(if (err == "access_denied") "MyAnimeList sign-in was cancelled" else why)
    }
    if (pending == null) return MalCallback.Failed("Unexpected MyAnimeList callback. Tap Connect first.")
    if (nowMs - pending.startedAtMs !in 0..MalOAuthCore.PENDING_TTL_MS) {
        return MalCallback.Failed("That sign-in took too long. Tap Connect again.")
    }
    val state = params["state"]
    if (state.isNullOrBlank() || state != pending.state) {
        return MalCallback.Failed("MyAnimeList sign-in could not be verified. Tap Connect again.")
    }
    val code = params["code"]?.takeIf { it.isNotBlank() }
        ?: return MalCallback.Failed("MyAnimeList did not return a code")
    return MalCallback.Code(code, pending.verifier)
}
