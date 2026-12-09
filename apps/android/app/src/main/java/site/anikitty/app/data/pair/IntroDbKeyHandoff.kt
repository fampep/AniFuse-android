// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.pair

import org.json.JSONObject
import site.anikitty.app.data.skip.IntroDbKeys
import java.net.URLDecoder
import java.net.URLEncoder

/** Max length for a TheIntroDB personal key on the wire. */
const val INTRODB_KEY_MAX_LEN = 512

/**
 * Phone → TV payload for POST /introdb-key.
 * Auth is either a paired [secret] or a short-lived [code] from the TV QR.
 * The key itself is never put in a QR / deep link.
 */
data class IntroDbKeyHandoff(
    val key: String,
    val deviceName: String,
    val code: String? = null,
    val secret: String? = null,
)

data class IntroDbKeyReply(
    val ok: Boolean,
    val error: String? = null,
    val masked: String? = null,
)

/** Deep link the TV QR encodes — host/port/code only. Pure. */
fun introDbKeyUri(offer: PairOffer): String {
    val code = URLEncoder.encode(offer.code, Charsets.UTF_8.name())
    val host = URLEncoder.encode(offer.host, Charsets.UTF_8.name())
    return "anikitty://introdb?code=$code&host=$host&port=${offer.port}"
}

/** Parse `anikitty://introdb?code=&host=&port=`. Pure. */
fun parseIntroDbKeyUri(raw: String?): PairOffer? {
    val text = raw?.trim().orEmpty()
    if (!text.startsWith("anikitty://introdb")) return null
    val query = text.substringAfter('?', "")
    if (query.isEmpty() || query == text) return null
    val map = LinkedHashMap<String, String>()
    query.split('&').forEach { part ->
        val index = part.indexOf('=')
        if (index <= 0) return@forEach
        val key = URLDecoder.decode(part.substring(0, index), Charsets.UTF_8.name())
        val value = URLDecoder.decode(part.substring(index + 1), Charsets.UTF_8.name())
        map[key] = value
    }
    val code = map["code"] ?: return null
    val host = map["host"] ?: return null
    val port = map["port"]?.toIntOrNull() ?: return null
    if (!isPairCode(code) || !isPrivateLanHost(host) || port !in 1..65535) return null
    return PairOffer(code.trim().uppercase(), host, port)
}

fun introDbKeyHandoffJson(handoff: IntroDbKeyHandoff): String {
    val body = JSONObject()
        .put("key", handoff.key)
        .put("deviceName", handoff.deviceName)
    handoff.code?.takeIf { it.isNotBlank() }?.let { body.put("code", it) }
    handoff.secret?.takeIf { it.isNotBlank() }?.let { body.put("secret", it) }
    return body.toString()
}

fun parseIntroDbKeyHandoff(raw: String?): IntroDbKeyHandoff? {
    if (raw.isNullOrBlank() || raw.length > 8_000) return null
    val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return null
    val key = IntroDbKeys.sanitize(obj.optString("key"))
    if (key.isEmpty() || key.length > INTRODB_KEY_MAX_LEN) return null
    val name = obj.optString("deviceName").trim().ifBlank { "Phone" }.take(80)
    val code = obj.optString("code").trim().uppercase().takeIf { isPairCode(it) }
    val secret = obj.optString("secret").takeIf {
        it.length in 16..128 && it.all { ch -> ch.isLetterOrDigit() }
    }
    if (code == null && secret == null) return null
    return IntroDbKeyHandoff(key = key, deviceName = name, code = code, secret = secret)
}

fun introDbKeyReplyJson(reply: IntroDbKeyReply): String {
    val body = JSONObject().put("ok", reply.ok)
    reply.error?.let { body.put("error", it) }
    reply.masked?.let { body.put("masked", it) }
    return body.toString()
}

fun parseIntroDbKeyReply(raw: String?): IntroDbKeyReply? {
    if (raw.isNullOrBlank()) return null
    val obj = runCatching { JSONObject(raw.trim()) }.getOrNull() ?: return null
    if (!obj.has("ok")) return null
    return IntroDbKeyReply(
        ok = obj.optBoolean("ok", false),
        error = obj.optString("error").takeIf { it.isNotBlank() },
        masked = obj.optString("masked").takeIf { it.isNotBlank() },
    )
}
