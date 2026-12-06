// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.mal

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import site.anikitty.app.BuildConfig
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.local.WatchHistoryDao
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.userFailure

/** Encrypted MyAnimeList tokens, profile and the pending PKCE login. */
internal class MalAuthStore(context: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        context,
        "anikitty_mal",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun tokens(): MalTokens? {
        val access = prefs.getString("access", null) ?: return null
        val refresh = prefs.getString("refresh", null) ?: return null
        return MalTokens(access, refresh, prefs.getLong("expires_at", 0L))
    }

    fun saveTokens(t: MalTokens?) {
        prefs.edit().apply {
            if (t == null) {
                remove("access"); remove("refresh"); remove("expires_at")
            } else {
                putString("access", t.access); putString("refresh", t.refresh); putLong("expires_at", t.expiresAtMs)
            }
        }.commit()
    }

    var username: String?
        get() = prefs.getString("name", null)
        set(v) { prefs.edit().apply { if (v.isNullOrBlank()) remove("name") else putString("name", v) }.apply() }

    var picture: String?
        get() = prefs.getString("picture", null)
        set(v) { prefs.edit().apply { if (v.isNullOrBlank()) remove("picture") else putString("picture", v) }.apply() }

    fun savePending(p: MalPendingLogin) {
        prefs.edit().putString("p_state", p.state).putString("p_verifier", p.verifier).putLong("p_at", p.startedAtMs).commit()
    }

    /** The pending login, cleared on read so a callback can be used once. */
    fun takePending(): MalPendingLogin? {
        val state = prefs.getString("p_state", null)
        val verifier = prefs.getString("p_verifier", null)
        val at = prefs.getLong("p_at", 0L)
        prefs.edit().remove("p_state").remove("p_verifier").remove("p_at").commit()
        if (state.isNullOrBlank() || verifier.isNullOrBlank() || at <= 0L) return null
        return MalPendingLogin(state, verifier, at)
    }

    fun clear() {
        prefs.edit().clear().commit()
    }
}

/** What the MyAnimeList account row shows. */
internal data class MalState(
    val connected: Boolean = false,
    val name: String? = null,
    val picture: String? = null,
    val busy: Boolean = false,
    val message: String? = null,
)

/**
 * Optional MyAnimeList connection. AniList stays the main list sync; when MAL is
 * connected, progress, status, score and removals are pushed to MAL too (titles
 * without a MAL id are skipped), and "Sync from MAL" imports the MAL list into
 * the local library without lowering progress or deleting anything.
 */
internal object MalAccount {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val importLock = Mutex()
    private val _state = MutableStateFlow(MalState())
    val state: StateFlow<MalState> = _state.asStateFlow()

    private var store: MalAuthStore? = null
    private var api: MalApi? = null
    private var historyDao: WatchHistoryDao? = null
    private var aniList: AniListClient? = null

    fun clientId(): String = BuildConfig.MAL_CLIENT_ID.trim()

    /** No client id in this build: the row stays hidden. */
    fun isConfigured(): Boolean = clientId().isNotEmpty()

    fun install(context: Context, historyDao: WatchHistoryDao, aniList: AniListClient) {
        if (!isConfigured()) return
        val s = runCatching { MalAuthStore(context.applicationContext) }.getOrNull() ?: return
        store = s
        this.historyDao = historyDao
        this.aniList = aniList
        val gate = MalTokenGate(load = s::tokens, save = s::saveTokens, refresh = { r -> api!!.refresh(r) })
        api = MalApi(::clientId, gate)
        publishFromStore()
    }

    private fun publishFromStore(message: String? = _state.value.message, busy: Boolean = false) {
        val s = store
        _state.value = MalState(
            connected = s?.tokens() != null,
            name = s?.username,
            picture = s?.picture,
            busy = busy,
            message = message,
        )
    }

    fun connect(context: Context) {
        val s = store ?: return
        val pending = MalPendingLogin(MalOAuthCore.newState(), MalOAuthCore.newVerifier(), System.currentTimeMillis())
        s.savePending(pending)
        val uri = Uri.parse(MalOAuthCore.authorizeUrl(clientId(), pending.verifier, pending.state))
        runCatching { CustomTabsIntent.Builder().build().launchUrl(context, uri) }.onFailure {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun matchesCallback(intent: Intent?): Boolean {
        val data = intent?.data ?: return false
        return data.scheme == "anikitty" && data.host == "myanimelist"
    }

    /** `anikitty://myanimelist?code=…&state=…` from the browser. */
    fun handleCallback(uri: Uri) {
        val s = store ?: return
        val params = uri.queryParameterNames.associateWith { uri.getQueryParameter(it).orEmpty() }
        when (val check = checkMalCallback(params, s.takePending(), System.currentTimeMillis())) {
            is MalCallback.Failed -> publishFromStore(message = check.message)
            is MalCallback.Code -> scope.launch {
                publishFromStore(message = "Connecting MyAnimeList…", busy = true)
                val result = runCatchingCancellable {
                    val tokens = api!!.exchange(check.code, check.verifier)
                        ?: error("MyAnimeList did not accept that sign-in. Tap Connect again.")
                    s.saveTokens(tokens)
                    val me = api!!.me()
                    s.username = me?.name
                    s.picture = me?.picture
                    me?.name
                }
                publishFromStore(
                    message = result.fold(
                        { name -> if (name != null) "Connected as $name" else "MyAnimeList connected" },
                        { userFailure(it, "MyAnimeList sign-in failed") },
                    ),
                )
            }
        }
    }

    fun disconnect() {
        store?.clear()
        publishFromStore(message = "MyAnimeList disconnected. Nothing was removed from either list.")
    }

    // ----- Push (fire and forget; a failed push is not queued) -----

    private fun mirror(anilistId: Int, block: suspend (MalApi, Int) -> Unit) {
        val a = api ?: return
        if (store?.tokens() == null || anilistId <= 0) return
        scope.launch {
            val malId = runCatchingCancellable { historyDao?.get(anilistId)?.malId }.getOrNull()
                ?.takeIf { it > 0 } ?: return@launch
            runCatchingCancellable { block(a, malId) }.onFailure { e ->
                if (e is MalSignedOutException) publishFromStore(message = e.message)
            }
        }
    }

    fun pushProgress(anilistId: Int, episode: Int, totalEpisodes: Int?) = mirror(anilistId) { a, malId ->
        a.updateEntry(malId, MalMapping.statusForProgress(episode, totalEpisodes), episode.coerceAtLeast(0), null)
    }

    fun pushStatus(anilistId: Int, status: String, episode: Int) = mirror(anilistId) { a, malId ->
        a.updateEntry(malId, MalMapping.toMalStatus(status), episode.takeIf { it > 0 }, null)
    }

    fun pushScore(anilistId: Int, score100: Int) = mirror(anilistId) { a, malId ->
        a.updateEntry(malId, null, null, MalMapping.toMalScore(score100))
    }

    fun pushDelete(anilistId: Int) = mirror(anilistId) { a, malId -> a.deleteEntry(malId) }

    // ----- Import -----

    /** Merges the MAL list into the library: higher progress wins, nothing is deleted. */
    fun importFromMal() {
        val a = api ?: return
        val dao = historyDao ?: return
        if (_state.value.busy) return
        scope.launch {
            importLock.withLock {
                publishFromStore(message = "Reading your MyAnimeList list…", busy = true)
                val result = runCatchingCancellable { importInto(a, dao) }
                publishFromStore(
                    message = result.fold(
                        { (updated, added) ->
                            when {
                                updated == 0 && added == 0 -> "Already up to date with MyAnimeList"
                                else -> "From MyAnimeList: $updated updated, $added added"
                            }
                        },
                        { userFailure(it, "MyAnimeList import failed") },
                    ),
                )
            }
        }
    }

    private suspend fun importInto(a: MalApi, dao: WatchHistoryDao): Pair<Int, Int> {
        val list = a.animeList()
        val local = dao.getAll()
        val byMal = local.filter { (it.malId ?: 0) > 0 }.associateBy { it.malId!! }
        val now = System.currentTimeMillis()
        val writes = ArrayList<WatchHistoryEntity>()
        val missing = ArrayList<MalListEntry>()
        for (entry in list) {
            val row = byMal[entry.malId]
            if (row == null) {
                if (MalMapping.fromMalStatus(entry.status) != null) missing += entry
                continue
            }
            val change = malImportChange(row.episodesFinished(), row.listStatus, row.listScore, entry) ?: continue
            val moved = change.episodes > row.episodesFinished()
            writes += row.copy(
                episode = if (moved) change.episodes else row.episode,
                positionMs = if (moved) 0L else row.positionMs,
                durationMs = if (moved) 0L else row.durationMs,
                listStatus = change.status,
                listScore = change.score,
                updatedAtEpochMs = now,
            )
        }
        var added = 0
        val client = aniList
        if (client != null && missing.isNotEmpty()) {
            val known = local.map { it.anilistId }.toSet()
            val media = missing.chunked(50).flatMap { chunk ->
                runCatchingCancellable { client.mediaByMalIds(chunk.map { it.malId }, slim = true) }.getOrDefault(emptyList())
            }.associateBy { it.malId }
            for (entry in missing) {
                val anime = media[entry.malId] ?: continue
                if (anime.id in known) continue
                writes += WatchHistoryEntity(
                    anilistId = anime.id,
                    title = anime.title,
                    coverImageUrl = anime.coverImageUrl,
                    episode = entry.watched.coerceAtLeast(0),
                    positionMs = 0L,
                    durationMs = 0L,
                    updatedAtEpochMs = now,
                    listStatus = MalMapping.fromMalStatus(entry.status),
                    malId = entry.malId,
                    listScore = entry.score.takeIf { it > 0 }?.let(MalMapping::fromMalScore),
                    totalEpisodes = anime.episodes,
                    format = anime.format,
                    bannerImageUrl = anime.bannerImageUrl,
                    averageScore = anime.averageScore,
                    genres = anime.genres.takeIf { it.isNotEmpty() }?.joinToString("|"),
                    studio = anime.studios.firstOrNull(),
                    durationMinutes = anime.durationMinutes,
                )
                added++
            }
        }
        if (writes.isNotEmpty()) dao.upsertAll(writes)
        return (writes.size - added) to added
    }
}
