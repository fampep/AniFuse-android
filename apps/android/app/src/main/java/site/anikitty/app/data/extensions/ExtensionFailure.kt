// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.extensions

import org.json.JSONObject
import java.io.IOException

/**
 * Protocol 1.5 error. `code` tells the race whether to retry, mark the
 * extension down, or treat the episode as missing. A 1.0 body with only
 * `error` still works: HTTP 404 is a miss, anything else is a transport miss.
 */
internal data class ExtensionFailure(
    val message: String,
    val code: String,
    val retryable: Boolean,
    val hard: Boolean,
)

internal fun extensionFailure(name: String, httpCode: Int, body: String): Exception {
    val parsed = parseExtensionFailure(name, httpCode, body)
    return if (parsed.retryable) {
        IOException(parsed.message)
    } else {
        IllegalStateException(parsed.message)
    }
}

internal fun parseExtensionFailure(name: String, httpCode: Int, body: String): ExtensionFailure {
    val json = runCatching { JSONObject(body) }.getOrNull()
    val code = json?.optString("code").orEmpty().trim().lowercase()
    val stated = json?.optString("error")?.trim()?.takeIf { it.isNotEmpty() }
    val retryable = when {
        json != null && json.has("retryable") -> json.optBoolean("retryable", false)
        code == "retry" || code == "timeout" -> true
        code == "down" || code == "blocked" || code == "not_found" || code == "no_audio" -> false
        httpCode in 500..599 -> true
        else -> false
    }
    val hard = code == "down" || code == "blocked" || code == "timeout" ||
        (code.isEmpty() && httpCode != 404 && httpCode !in 200..299 && code != "not_found")
    val message = when (code) {
        "not_found", "missing", "no_episode" -> "$name does not have this episode"
        "no_audio" -> "$name only has subbed"
        "down", "blocked" -> stated ?: "$name could not be reached"
        "retry", "timeout" -> stated ?: "$name timed out"
        else -> stated ?: if (httpCode == 404) {
            "$name does not have this episode"
        } else {
            "$name HTTP $httpCode"
        }
    }
    val soft = code == "not_found" || code == "missing" || code == "no_episode" || code == "no_audio" ||
        httpCode == 404
    return ExtensionFailure(
        message = message,
        code = code.ifEmpty { if (httpCode == 404) "not_found" else "http" },
        retryable = retryable && !soft,
        hard = hard && !soft,
    )
}
