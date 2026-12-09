// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.diagnostics.AppLog
import site.anikitty.app.data.diagnostics.LogCategory
import site.anikitty.app.data.local.MangaProgressDao
import site.anikitty.app.data.local.MangaProgressEntity
import site.anikitty.app.data.mal.MalAccount
import site.anikitty.app.data.net.runCatchingCancellable

/**
 * Mirrors reading progress to the account backend.
 *
 * The local database stays the source of truth: a sync that fails, or a server
 * that has never heard of manga, must never cost the reader their place. Every
 * failure is swallowed and logged once, never surfaced in the reader.
 */
class MangaProgressSync(
    context: Context,
    private val api: AccountApi,
    private val account: AccountStore,
    private val dao: MangaProgressDao,
) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pushJob: Job? = null

    /** The reader saved a page. Coalesce: a binge pushes once, not per page. */
    fun onProgressSaved() {
        if (pushJob?.isActive == true) return
        pushJob = scope.launch {
            delay(PUSH_DEBOUNCE_MS)
            push()
        }
    }

    /** Start of the app, or after signing in. */
    fun syncNow() {
        scope.launch {
            pull()
            push()
        }
    }

    private suspend fun push() {
        val since = prefs.getLong(KEY_LAST_PUSH, 0L)
        val rows = dao.getAll().filter { it.updatedAtEpochMs > since }
        if (rows.isEmpty()) return
        // MyAnimeList gets the same rows. A failure there never blocks the
        // account push, and the reader never sees it.
        runCatchingCancellable {
            rows.forEach { row -> MalAccount.pushMangaProgress(row.key, row.title, row.chapterNumber) }
        }
        val token = account.sessionToken ?: return
        val payload = JSONArray()
        rows.forEach { payload.put(it.toJson()) }
        runCatchingCancellable { api.pushMangaProgress(token, payload) }
            .onSuccess { prefs.edit().putLong(KEY_LAST_PUSH, System.currentTimeMillis()).apply() }
            .onFailure { noteFailure("push", it) }
    }

    private suspend fun pull() {
        val token = account.sessionToken ?: return
        val since = prefs.getLong(KEY_LAST_PULL, 0L)
        runCatchingCancellable { api.pullMangaProgress(token, since) }
            .onSuccess { remote ->
                var newest = since
                for (i in 0 until remote.length()) {
                    val row = remote.optJSONObject(i)?.toEntity() ?: continue
                    newest = maxOf(newest, row.updatedAtEpochMs)
                    val local = dao.get(row.key)
                    // Newer wins, exactly like the server's upsert.
                    if (local == null || local.updatedAtEpochMs < row.updatedAtEpochMs) {
                        dao.upsert(row)
                    }
                }
                prefs.edit().putLong(KEY_LAST_PULL, newest).apply()
            }
            .onFailure { noteFailure("pull", it) }
    }

    private fun noteFailure(kind: String, error: Throwable) {
        val key = if (kind == "push") KEY_PUSH_WARNED else KEY_PULL_WARNED
        if (prefs.getBoolean(key, false)) return
        prefs.edit().putBoolean(key, true).apply()
        AppLog.warn(
            LogCategory.ACCOUNT,
            "Manga progress $kind failed; reading stays local",
            error,
        )
    }

    private fun MangaProgressEntity.toJson(): JSONObject = JSONObject()
        .put("sourceId", sourceId)
        .put("mangaId", mangaId)
        .put("chapterId", chapterId)
        .put("readerSource", readerSource)
        .put("chapterNumber", chapterNumber)
        .put("page", page)
        .put("pageCount", pageCount)
        .put("title", title)
        .put("coverUrl", coverUrl ?: "")
        .put("isAdult", isAdult)
        .put("updatedAtMs", updatedAtEpochMs)

    private fun JSONObject.toEntity(): MangaProgressEntity? {
        val sourceId = optString("sourceId")
        val mangaId = optString("mangaId")
        val chapterId = optString("chapterId")
        if (sourceId.isBlank() || mangaId.isBlank() || chapterId.isBlank()) return null
        return MangaProgressEntity(
            key = "$sourceId:$mangaId",
            sourceId = sourceId,
            mangaId = mangaId,
            chapterId = chapterId,
            readerSource = optString("readerSource"),
            chapterNumber = optDouble("chapterNumber", 0.0),
            page = optInt("page", 0),
            pageCount = optInt("pageCount", 0),
            title = optString("title"),
            coverUrl = optString("coverUrl").takeIf { it.isNotBlank() },
            isAdult = optBoolean("isAdult", false),
            updatedAtEpochMs = optLong("updatedAtMs", 0L),
        )
    }

    private companion object {
        const val PREFS = "anikitty_manga_sync"
        const val KEY_LAST_PUSH = "last_push_ms"
        const val KEY_LAST_PULL = "last_pull_ms"
        const val KEY_PUSH_WARNED = "push_warned"
        const val KEY_PULL_WARNED = "pull_warned"
        const val PUSH_DEBOUNCE_MS = 20_000L
    }
}
