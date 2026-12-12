// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.extensions

/**
 * One contract for every extension path.
 *
 * Manifest `apiVersion` stays 1. [CURRENT] is the document the phone speaks.
 * A 1.0 body with only `url` still plays. The store used to stamp every card
 * "protocol 1.1" even after the client moved on; that label is not a version.
 */
internal object ExtensionProtocol {
    const val API = 1
    const val CURRENT = "1.4"

    /**
     * What the store should print. Old index rows say 1.0–1.3. The phone still
     * accepts those bodies and speaks [CURRENT], so the card does not pretend
     * the app is stuck on the row's number.
     */
    fun spoken(protocol: String?): String {
        val raw = protocol?.trim()?.removePrefix("v")?.removePrefix("V").orEmpty()
        if (raw.isEmpty()) return CURRENT
        val major = raw.substringBefore('.').toIntOrNull() ?: return raw
        if (major != 1) return raw
        val minor = raw.substringAfter('.', "0").substringBefore('.').toIntOrNull() ?: 0
        return if (minor < 4) CURRENT else raw
    }
}

/** Store subtitle. On-device sources are not an HTTP protocol version. */
internal fun storePlayLine(onDevice: Boolean, protocol: String?): String =
    if (onDevice) "on this phone" else "remote resolve · protocol ${ExtensionProtocol.spoken(protocol)}"
