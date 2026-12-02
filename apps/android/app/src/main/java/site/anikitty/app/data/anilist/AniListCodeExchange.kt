// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anilist

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import site.anikitty.app.data.account.ACCOUNT_API_ORIGIN
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Swaps the one-time AniList authorization code for an access token through the
 * AniFuse account service. The client secret never ships in the APK.
 */
object AniListCodeExchange {
    suspend fun exchange(code: String): String = withContext(Dispatchers.IO) {
        val conn = (URL("$ACCOUNT_API_ORIGIN/v1/anilist/exchange").openConnection()
            as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val body = JSONObject().put("code", code).toString()
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
            val stream = if (conn.responseCode in 200..299) {
                conn.inputStream
            } else {
                conn.errorStream
            }
            val text = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader ->
                    reader.readText()
                }
            }.orEmpty()
            if (conn.responseCode !in 200..299) {
                val message = runCatching {
                    JSONObject(text).optString("error")
                }.getOrNull().orEmpty()
                error(message.ifBlank { "AniList exchange failed (${conn.responseCode})" })
            }
            JSONObject(text).getString("access_token")
        } finally {
            conn.disconnect()
        }
    }
}
