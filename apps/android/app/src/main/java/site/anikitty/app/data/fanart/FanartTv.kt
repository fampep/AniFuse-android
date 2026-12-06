// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.fanart

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import site.anikitty.app.BuildConfig
import site.anikitty.app.data.tmdb.MappedShow
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Per-title fanart.tv lookups. The project key is the only key sent (`api_key`).
 * A blank BuildConfig key skips the network. Responses are cached in memory
 * and on disk for two weeks. Nothing is prefetched in bulk.
 */
class FanartTv(context: Context) {
    private val app = context.applicationContext
    private val http = OkHttpClient.Builder().callTimeout(8, TimeUnit.SECONDS).build()
    private val memory = ConcurrentHashMap<String, FanartSet>()
    private val missing = ConcurrentHashMap<String, Long>()
    private val locks = ConcurrentHashMap<String, Any>()
    private val cacheDir = File(app.cacheDir, "fanart").also { it.mkdirs() }

    fun available(): Boolean = projectKey().isNotBlank()

    fun load(mapped: MappedShow): FanartSet? = if (mapped.movie) {
        loadMovie(mapped.tmdbId)
    } else {
        mapped.tvdbId.takeIf { it > 0 }?.let { loadTv(it) }
    }

    fun loadTv(tvdbId: Int): FanartSet? {
        if (tvdbId <= 0) return null
        return fetch("tv", tvdbId, movie = false, "https://webservice.fanart.tv/v3/tv/$tvdbId")
    }

    fun loadMovie(tmdbId: Int): FanartSet? {
        if (tmdbId <= 0) return null
        return fetch("movie", tmdbId, movie = true, "https://webservice.fanart.tv/v3/movies/$tmdbId")
    }

    /** Character art for a name, from the first few titles that have a TVDB id. */
    fun characterArt(mappedTitles: List<MappedShow>, characterName: String): String? {
        if (!available() || characterName.isBlank()) return null
        mappedTitles.distinctBy { it.tvdbId to it.tmdbId }.take(3).forEach { mapped ->
            val set = load(mapped) ?: return@forEach
            matchCharacterArt(set.characters, characterName)?.let { return it }
        }
        return null
    }

    private fun fetch(kind: String, id: Int, movie: Boolean, url: String): FanartSet? {
        val cacheKey = "$kind:$id"
        memory[cacheKey]?.let { return it }
        if (isKnownMissing(cacheKey)) return null
        // One request per title even when the page, player and rail ask at once.
        val lock = locks.computeIfAbsent(cacheKey) { Any() }
        synchronized(lock) {
            memory[cacheKey]?.let { return it }
            if (isKnownMissing(cacheKey)) return null
            val file = File(cacheDir, "${kind}_$id.json")
            val fresh = file.takeIf { it.isFile && System.currentTimeMillis() - it.lastModified() <= TTL_MS }
            if (fresh != null) {
                val parsed = runCatching { parseFanart(fresh.readText(), movie) }.getOrNull()
                if (parsed != null) {
                    memory[cacheKey] = parsed
                    return parsed
                }
            }
            val key = projectKey()
            if (key.isBlank()) return null
            val answer = get("$url?api_key=$key")
            if (answer.notFound) {
                // fanart.tv simply has no art for many titles. Remember that for a
                // while instead of asking again on every page open.
                missing[cacheKey] = System.currentTimeMillis()
                return null
            }
            val body = answer.body ?: return null
            val parsed = runCatching { parseFanart(body, movie) }.getOrNull() ?: return null
            memory[cacheKey] = parsed
            runCatching {
                val tmp = File(cacheDir, "${kind}_$id.json.tmp")
                tmp.writeText(body)
                if (!tmp.renameTo(file)) file.writeText(body)
            }
            return parsed
        }
    }

    private fun isKnownMissing(cacheKey: String): Boolean {
        val at = missing[cacheKey] ?: return false
        if (System.currentTimeMillis() - at <= MISSING_TTL_MS) return true
        missing.remove(cacheKey)
        return false
    }

    private class Answer(val body: String?, val notFound: Boolean)

    private fun get(url: String): Answer {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
            http.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> Answer(response.body?.string(), false)
                    response.code == 404 -> Answer(null, true)
                    else -> Answer(null, false)
                }
            }
        } catch (_: Exception) {
            Answer(null, false)
        }
    }

    companion object {
        @Volatile private var shared: FanartTv? = null
        private val TTL_MS = TimeUnit.DAYS.toMillis(14)
        private val MISSING_TTL_MS = TimeUnit.HOURS.toMillis(6)

        fun projectKey(): String = BuildConfig.FANART_API_KEY.trim()

        fun shared(context: Context): FanartTv {
            shared?.let { return it }
            return synchronized(this) {
                shared ?: FanartTv(context.applicationContext).also { shared = it }
            }
        }

        /** Drop any API keys a user pasted in an earlier build. */
        fun forgetSavedArtworkKeys(context: Context) {
            val prefs = context.applicationContext.getSharedPreferences("anikitty_keys", Context.MODE_PRIVATE)
            if (prefs.all.isNotEmpty()) prefs.edit().clear().apply()
        }
    }
}
