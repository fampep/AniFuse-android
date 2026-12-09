// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import android.content.Context
import site.anikitty.app.data.diagnostics.AppLog
import site.anikitty.app.data.diagnostics.LogCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import site.anikitty.app.data.anilist.AniListAuthStore
import site.anikitty.app.data.local.WatchHistoryDao
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.mal.MalAccount
import site.anikitty.app.data.mal.MalLinkRecord
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.skip.IntroDbKeys

/**
 * Sealed vault sync — pull-first on login, debounced push on every playhead write,
 * AniList link seal, offline comment flush. The vault also carries the
 * MyAnimeList link (so it follows the account to every device), portable API
 * keys under `settings.keys`, and the time the watch history was last reset.
 */
class AccountSync(
    private val api: AccountApi,
    private val account: AccountStore,
    private val historyDao: WatchHistoryDao,
    private val aniListAuth: AniListAuthStore,
    private val offlineQueue: AccountOfflineQueue,
    private val resetStore: HistoryResetStore,
    private val appContext: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private var debounceJob: Job? = null
    private val _profile = MutableStateFlow(account.snapshot())

    /** Latest `/v1/me` profile, including KLIPY GIF avatar/banner and bio. */
    val profile: StateFlow<AccountUser?> = _profile.asStateFlow()

    @Volatile var lastSyncLabel: String? = null
        private set
    @Volatile var lastSyncedAtMs: Long = 0L
        private set

    /**
     * The `settings` block of the sealed vault, cached so a progress push never
     * erases the setup another phone saved. Loaded once per process (or on an
     * explicit save/restore) instead of on every debounced playhead write.
     */
    private var settingsVault: JSONObject? = null
    private var settingsLoaded = false

    /** The MyAnimeList link last seen on the account, kept so a push never drops it. */
    private var remoteMal: MalLinkRecord? = null

    /** The newest history reset seen on the account, so a push never undoes it. */
    private var knownRemoteResetMs = 0L

    fun clearProfile() {
        _profile.value = null
        // Another account must not inherit this one's vault settings, link or reset.
        settingsVault = null
        settingsLoaded = false
        remoteMal = null
        knownRemoteResetMs = 0L
    }

    /** Called right after login/register so the card paints before the first sync. */
    fun adoptProfile(user: AccountUser) {
        account.saveProfile(user)
        _profile.value = user
    }

    /** Cold start / gate exit: pull remote vault before Home paints Continue. */
    suspend fun pullFirst(): String = mutex.withLock {
        val token = account.sessionToken ?: return "Sign in to sync"
        runCatchingCancellable {
            api.heartbeat(token)
            mergeRemote(token)
            flushOfflineLocked(token)
            linkAniListLocked(token)
            refreshProfileLocked(token)
            stamp("Pulled vault")
        }.getOrElse { it.message ?: "Pull failed" }
    }

    suspend fun pushAndPull(): String = mutex.withLock {
        val token = account.sessionToken ?: return "Sign in to sync"
        runCatchingCancellable {
            api.heartbeat(token)
            pushLocalLocked(token)
            mergeRemote(token)
            flushOfflineLocked(token)
            linkAniListLocked(token)
            refreshProfileLocked(token)
            stamp("Synced")
        }.getOrElse { it.message ?: "Sync failed" }
    }

    /** Pull the public profile (GIF avatar/banner/bio) into the local session. */
    suspend fun refreshProfile(): AccountUser? {
        val token = account.sessionToken ?: return null
        return mutex.withLock { refreshProfileLocked(token) }
    }

    /** Debounced push after progress / cast playhead writes (~1.2s). */
    fun schedulePush(delayMs: Long = 1_200L) {
        if (account.sessionToken.isNullOrBlank()) return
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(delayMs)
            runCatchingCancellable { pushNow() }
        }
    }


    /** Server-kept snapshots, newest first. */
    suspend fun listRevisions(): List<VaultRevisionDto> {
        val token = account.sessionToken ?: return emptyList()
        return runCatchingCancellable { api.listVaultRevisions(token) }.getOrDefault(emptyList())
    }

    /**
     * Merge one server snapshot back into local history. Newer local rows win,
     * so restoring an old snapshot can never roll playback backwards.
     */
    suspend fun restoreRevision(revisionId: Long): String = mutex.withLock {
        val token = account.sessionToken ?: return "Sign in to restore a snapshot"
        runCatchingCancellable {
            val vault = api.getVaultRevision(token, revisionId)
                ?: return "That snapshot is no longer available"
            vault.optJSONObject("settings")?.let {
                settingsVault = JSONObject(it.toString())
                settingsLoaded = true
            }
            val arr = vault.optJSONArray("watch_history") ?: JSONArray()
            val floor = effectiveFloorMs()
            var merged = 0
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue
                val entity = jsonToHistory(row) ?: continue
                if (!rowSurvivesReset(entity.updatedAtEpochMs, floor)) continue
                val existing = historyDao.get(entity.anilistId)
                if (existing == null || entity.updatedAtEpochMs >= existing.updatedAtEpochMs) {
                    historyDao.upsert(withLocalMetadata(entity, existing))
                    merged++
                }
            }
            if (merged > 0) {
                pushLocalLocked(token)
            }
            stamp("Restored $merged")
        }.onFailure {
            AppLog.warn(LogCategory.ACCOUNT, "Snapshot restore failed", it)
        }.getOrElse { it.message ?: "Restore failed" }
    }

    suspend fun pushNow(): String = mutex.withLock {
        val token = account.sessionToken ?: return "Sign in to sync"
        runCatchingCancellable {
            api.heartbeat(token)
            pushLocalLocked(token)
            flushOfflineLocked(token)
            stamp("Pushed vault")
        }.onFailure {
            AppLog.warn(LogCategory.ACCOUNT, "Vault push failed", it)
        }.getOrElse { it.message ?: "Push failed" }
    }

    suspend fun heartbeat(): String {
        val token = account.sessionToken ?: return "offline"
        return runCatchingCancellable {
            api.heartbeat(token)
            "ok"
        }.onFailure {
            AppLog.warn(LogCategory.ACCOUNT, "Heartbeat failed", it)
        }.getOrElse { it.message ?: "heartbeat failed" }
    }

    suspend fun linkAniListNow(): String {
        val token = account.sessionToken ?: return "Sign in first"
        return mutex.withLock {
            runCatchingCancellable {
                linkAniListLocked(token)
                "AniList linked to AniFuse account"
            }.onFailure {
                AppLog.warn(LogCategory.ACCOUNT, "AniList link failed", it)
            }.getOrElse { it.message ?: "Link failed" }
        }
    }

    /** Remove the AniList token from the sealed vault; the local link clears too. */
    suspend fun unlinkAniListNow(): String {
        val token = account.sessionToken ?: return "Sign in first"
        return mutex.withLock {
            runCatchingCancellable {
                api.unlinkAniList(token)
                "AniList link removed"
            }.getOrElse { it.message ?: "Unlink failed" }
        }
    }

    /**
     * Writes this phone's MyAnimeList link to the account (and takes the account's, if
     * newer): reads the vault first so an older copy never overwrites a newer one.
     */
    suspend fun syncMalLink(): String = mutex.withLock {
        val token = account.sessionToken ?: return "Sign in to AniFuse to carry MyAnimeList across devices"
        runCatchingCancellable {
            mergeRemote(token)
            pushLocalLocked(token)
            stamp("MyAnimeList link saved")
        }.onFailure {
            AppLog.warn(LogCategory.ACCOUNT, "MyAnimeList link sync failed", it)
        }.getOrElse { it.message ?: "Could not save the MyAnimeList link" }
    }

    /** Fire and forget [syncMalLink], for the connect and disconnect buttons. */
    fun syncMalLinkSoon() {
        if (account.sessionToken.isNullOrBlank()) return
        scope.launch { runCatchingCancellable { syncMalLink() } }
    }

    /**
     * Wipes the watch history: the library, progress and the stats built from it, on
     * this phone and on the account. Other phones clear theirs the next time they sync.
     * Unsent MyAnimeList changes are dropped, because they describe the old history.
     * Your MyAnimeList list itself is not touched.
     */
    suspend fun resetWatchHistory(): String = withContext(NonCancellable) {
        // Not cancellable: leaving the screen must not stop a reset halfway, with this
        // phone wiped but the account never told.
        mutex.withLock {
            val userId = account.userId
            val signedIn = account.signedIn
            val resetAt = nextResetTime(System.currentTimeMillis(), effectiveFloorMs())
            if (signedIn) resetStore.setFloorMs(userId, resetAt)
            historyDao.clear()
            historyDao.clearEvents()
            historyDao.clearDaily()
            historyDao.clearGenres()
            resetStore.clearContinueHidden()
            MalAccount.clearQueue()
            val token = account.sessionToken
            if (!signedIn || token == null) return@withLock "Watch history cleared on this phone"
            runCatchingCancellable {
                pushLocalLocked(token)
                stamp("History reset")
                "Watch history cleared on this phone and your account"
            }.getOrElse {
                AppLog.warn(LogCategory.ACCOUNT, "History reset push failed", it)
                "Cleared on this phone. Your account will follow when you are online."
            }
        }
    }

    fun enqueueComment(anilistId: Long, body: String, episode: Int?, spoiler: Boolean) {
        offlineQueue.enqueueComment(anilistId, body, episode, spoiler)
        schedulePush(400L)
    }

    fun enqueueLike(commentId: Long) {
        offlineQueue.enqueueLike(commentId)
        schedulePush(400L)
    }

    /**
     * Store a portable settings export in the sealed vault so a new phone can
     * be configured in one tap. Preserves `settings.keys` when the export
     * omitted them. Watch history keeps its own merge rules.
     */
    suspend fun saveSetup(settings: JSONObject): String = mutex.withLock {
        val token = account.sessionToken ?: return "Sign in to keep your setup"
        runCatchingCancellable {
            ensureSettingsLoaded(token)
            val priorKeys = settingsVault?.optJSONObject(IntroDbKeys.VAULT_KEYS)
            val next = JSONObject(settings.toString())
            if (!next.has(IntroDbKeys.VAULT_KEYS) && priorKeys != null) {
                next.put(IntroDbKeys.VAULT_KEYS, JSONObject(priorKeys.toString()))
            }
            settingsVault = seedLocalIntroDbKey(next)
            settingsLoaded = true
            pushLocalLocked(token)
            applyVaultKeysToDevice(settingsVault)
            stamp("Setup saved")
        }.getOrElse { it.message ?: "Couldn't save setup" }
    }

    /** Pull the saved setup from the account, or null when none was saved. */
    suspend fun loadSetup(): JSONObject? = mutex.withLock {
        val token = account.sessionToken ?: return null
        runCatchingCancellable {
            val remote = api.getVault(token)
            absorbRemote(remote)
            applyVaultKeysToDevice(settingsVault)
            settingsVault
        }.getOrNull()
    }

    /**
     * Persist a personal TheIntroDB key locally and in the sealed vault so
     * every signed-in device (including TV) picks it up on the next pull.
     */
    suspend fun saveIntroDbKey(raw: String): String = mutex.withLock {
        val clean = IntroDbKeys.sanitize(raw)
        IntroDbKeys.save(appContext, clean)
        val token = account.sessionToken
            ?: return if (clean.isEmpty()) "Key cleared on this device" else "Key saved on this device · sign in to sync"
        runCatchingCancellable {
            ensureSettingsLoaded(token)
            settingsVault = IntroDbKeys.withVaultIntroDbKey(settingsVault, clean)
            settingsLoaded = true
            pushLocalLocked(token)
            stamp(if (clean.isEmpty()) "TheIntroDB key cleared" else "TheIntroDB key synced")
        }.getOrElse { it.message ?: "Couldn't sync TheIntroDB key" }
    }

    private var introDbKeyJob: Job? = null

    /** Debounced vault write after Settings paste / Send-to-TV. */
    fun scheduleIntroDbKeySync(raw: String, debounceMs: Long = 900L) {
        if (account.sessionToken.isNullOrBlank()) return
        introDbKeyJob?.cancel()
        introDbKeyJob = scope.launch {
            delay(debounceMs)
            runCatchingCancellable { saveIntroDbKey(raw) }
                .onFailure { AppLog.warn(LogCategory.ACCOUNT, "TheIntroDB key sync failed", it) }
        }
    }

    private suspend fun pushLocalLocked(token: String) {
        ensureSettingsLoaded(token)
        settingsVault = seedLocalIntroDbKey(settingsVault ?: JSONObject())
        settingsLoaded = true
        val floor = effectiveFloorMs()
        val local = historyDao.getAll().filter { rowSurvivesReset(it.updatedAtEpochMs, floor) }
        val vault = JSONObject().put(
            "watch_history",
            JSONArray().also { arr ->
                local.forEach { e -> arr.put(historyToJson(e)) }
            },
        ).put("schema", 3)
            .put("updated_at_ms", System.currentTimeMillis())
        settingsVault?.let { vault.put("settings", JSONObject(it.toString())) }
        // The link is merged with what the account last had, so this push can neither
        // drop a link made on another phone nor undo a disconnect.
        val link = MalAccount.adoptLink(remoteMal)
        if (link.known) {
            vault.put("mal", link.toJson())
            remoteMal = link
        }
        if (floor > 0L) vault.put("history_reset_at_ms", floor)
        api.putVault(token, vault)
    }

    /** The reset time rows are measured against: this phone's, or the account's if newer. */
    private fun effectiveFloorMs(): Long = maxOf(resetStore.floorMs(account.userId), knownRemoteResetMs)

    /** Remembers the parts of the account vault that a push has to keep. */
    private fun absorbRemote(remote: JSONObject?) {
        settingsVault = remote?.optJSONObject("settings")?.let { JSONObject(it.toString()) }
        settingsLoaded = true
        applyVaultKeysToDevice(settingsVault)
        remoteMal = MalLinkRecord.fromJson(remote?.optJSONObject("mal"))
        knownRemoteResetMs = maxOf(knownRemoteResetMs, remote?.optLong("history_reset_at_ms", 0L) ?: 0L)
    }

    private fun applyVaultKeysToDevice(settings: JSONObject?) {
        val remote = IntroDbKeys.keyFromVaultSettings(settings)
        if (remote.isNotEmpty()) IntroDbKeys.save(appContext, remote)
    }

    private fun seedLocalIntroDbKey(settings: JSONObject): JSONObject {
        val local = IntroDbKeys.userKey(appContext)
        if (local.isEmpty()) return settings
        if (IntroDbKeys.keyFromVaultSettings(settings).isNotEmpty()) return settings
        return IntroDbKeys.withVaultIntroDbKey(settings, local)
    }

    /** A newer reset from another phone: clear what this phone synced before it. */
    private suspend fun wipeLocalUpTo(ms: Long) {
        historyDao.deleteUpdatedUpTo(ms)
        historyDao.deleteEventsUpTo(ms)
        historyDao.deleteDailyUpTo(ms)
        historyDao.clearGenres()
        resetStore.clearContinueHidden()
        MalAccount.dropQueuedUpTo(ms)
    }

    /**
     * A push replaces the whole vault, so the first push of a process must
     * learn the remote settings block before it writes. One GET per process.
     */
    private suspend fun ensureSettingsLoaded(token: String) {
        if (settingsLoaded) return
        val remote = runCatchingCancellable { api.getVault(token) }.getOrNull()
        absorbRemote(remote)
    }

    private suspend fun mergeRemote(token: String): Int {
        val remote = api.getVault(token) ?: return 0
        absorbRemote(remote)
        val localKey = IntroDbKeys.userKey(appContext)
        val remoteKey = IntroDbKeys.keyFromVaultSettings(settingsVault)
        if (localKey.isNotEmpty() && remoteKey.isEmpty()) {
            settingsVault = IntroDbKeys.withVaultIntroDbKey(settingsVault, localKey)
            pushLocalLocked(token)
        }
        val userId = account.userId
        val decision = decideHistoryReset(
            localFloorMs = resetStore.floorMs(userId),
            remoteResetMs = remote.optLong("history_reset_at_ms", 0L),
            syncedBefore = resetStore.hasSynced(userId),
        )
        if (decision.floorMs > resetStore.floorMs(userId)) {
            if (decision.wipeLocal) wipeLocalUpTo(decision.floorMs)
            resetStore.setFloorMs(userId, decision.floorMs)
        }
        // The account's MyAnimeList link: connect from it, or drop it after a disconnect.
        MalAccount.adoptLink(remoteMal)
        val arr = remote.optJSONArray("watch_history") ?: JSONArray()
        var merged = 0
        for (i in 0 until arr.length()) {
            val row = arr.optJSONObject(i) ?: continue
            val entity = jsonToHistory(row) ?: continue
            if (!rowSurvivesReset(entity.updatedAtEpochMs, decision.floorMs)) continue
            val existing = historyDao.get(entity.anilistId)
            if (shouldPreferRemote(existing, entity)) {
                historyDao.upsert(withLocalMetadata(entity, existing))
                merged++
            }
        }
        resetStore.markSynced(userId)
        return merged
    }

    /** Remote wins progress; local wins catalog facts it could not have. */
    private fun withLocalMetadata(
        remote: WatchHistoryEntity,
        local: WatchHistoryEntity?,
    ): WatchHistoryEntity {
        if (local == null) return remote
        return remote.copy(
            totalEpisodes = remote.totalEpisodes ?: local.totalEpisodes,
            format = remote.format ?: local.format,
            bannerImageUrl = remote.bannerImageUrl ?: local.bannerImageUrl,
            averageScore = remote.averageScore ?: local.averageScore,
            genres = remote.genres ?: local.genres,
            studio = remote.studio ?: local.studio,
            durationMinutes = remote.durationMinutes ?: local.durationMinutes,
            completedAtEpochMs = remote.completedAtEpochMs ?: local.completedAtEpochMs,
            repeatCount = remote.repeatCount ?: local.repeatCount,
            priority = remote.priority ?: local.priority,
            isPrivate = remote.isPrivate ?: local.isPrivate,
            notes = remote.notes ?: local.notes,
            hiddenFromStatusLists = remote.hiddenFromStatusLists
                ?: local.hiddenFromStatusLists,
            customLists = remote.customLists ?: local.customLists,
            advancedScores = remote.advancedScores ?: local.advancedScores,
            startedAtEpochMs = remote.startedAtEpochMs ?: local.startedAtEpochMs,
            createdAtEpochMs = remote.createdAtEpochMs ?: local.createdAtEpochMs,
        )
    }

    /**
     * Newer [updatedAtEpochMs] wins. Same timestamp: deeper episode / playhead wins
     * so cast SoftReplace and phone scrub don't clobber each other wrongly.
     */
    private fun shouldPreferRemote(local: WatchHistoryEntity?, remote: WatchHistoryEntity): Boolean {
        if (local == null) return true
        if (remote.updatedAtEpochMs > local.updatedAtEpochMs) return true
        if (remote.updatedAtEpochMs < local.updatedAtEpochMs) return false
        if (remote.episode != local.episode) return remote.episode > local.episode
        return remote.positionMs > local.positionMs
    }

    private suspend fun linkAniListLocked(token: String) {
        val aniToken = aniListAuth.accessToken ?: return
        if (aniToken.isBlank()) return
        val meta = JSONObject()
            .put("username", aniListAuth.username)
            .put("user_id", aniListAuth.userId)
            .put("avatar", aniListAuth.avatarUrl)
        api.linkAniList(token, aniToken, meta)
    }

    private suspend fun refreshProfileLocked(token: String): AccountUser? =
        runCatchingCancellable {
            api.me(token).also {
                account.saveProfile(it)
                _profile.value = it
            }
        }.getOrNull()

    private suspend fun flushOfflineLocked(token: String) {
        val pending = offlineQueue.snapshot()
        if (pending.isEmpty()) return
        val kept = mutableListOf<AccountOfflineQueue.Item>()
        for (item in pending) {
            val ok = runCatchingCancellable {
                when (item) {
                    is AccountOfflineQueue.Item.Comment -> {
                        api.postComment(
                            token = token,
                            anilistId = item.anilistId,
                            body = item.body,
                            episode = item.episode,
                            spoiler = item.spoiler,
                        )
                        true
                    }
                    is AccountOfflineQueue.Item.Like -> {
                        api.likeComment(token, item.commentId)
                        true
                    }
                    is AccountOfflineQueue.Item.Report -> {
                        api.reportComment(token, item.commentId, item.reason)
                        true
                    }
                }
            }.getOrElse { e ->
                // A refusal (ban, timeout) will not change on retry; drop it.
                e is AccountForbiddenException
            }
            if (!ok) kept += item
        }
        offlineQueue.replaceAll(kept)
    }

    private fun stamp(prefix: String): String {
        lastSyncedAtMs = System.currentTimeMillis()
        val label = "$prefix · ${java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(lastSyncedAtMs))}"
        lastSyncLabel = label
        return label
    }

    private fun historyToJson(e: WatchHistoryEntity) = JSONObject()
        .put("anilistId", e.anilistId)
        .put("title", e.title)
        .put("coverImageUrl", e.coverImageUrl)
        .put("episode", e.episode)
        .put("positionMs", e.positionMs)
        .put("durationMs", e.durationMs)
        .put("updatedAtEpochMs", e.updatedAtEpochMs)
        .put("listStatus", e.listStatus)
        .put("malId", e.malId)
        .put("listScore", e.listScore)
        .put("totalEpisodes", e.totalEpisodes)
        .put("format", e.format)
        .put("bannerImageUrl", e.bannerImageUrl)
        .put("averageScore", e.averageScore)
        .put("genres", e.genres)
        .put("studio", e.studio)
        .put("durationMinutes", e.durationMinutes)
        .put("completedAtEpochMs", e.completedAtEpochMs)
        .put("repeatCount", e.repeatCount)
        .put("priority", e.priority)
        .put("private", e.isPrivate)
        .put("notes", e.notes)
        .put("hiddenFromStatusLists", e.hiddenFromStatusLists)
        .put("customLists", e.customLists)
        .put("advancedScores", e.advancedScores)
        .put("startedAtEpochMs", e.startedAtEpochMs)
        .put("createdAtEpochMs", e.createdAtEpochMs)

    private fun jsonToHistory(o: JSONObject): WatchHistoryEntity? {
        val id = o.optInt("anilistId", 0)
        if (id <= 0) return null
        return WatchHistoryEntity(
            anilistId = id,
            title = o.optString("title").ifBlank { "Title $id" },
            coverImageUrl = o.optString("coverImageUrl").takeIf { it.isNotBlank() },
            episode = o.optInt("episode", 1).coerceAtLeast(1),
            positionMs = o.optLong("positionMs", 0L).coerceAtLeast(0L),
            durationMs = o.optLong("durationMs", 0L).coerceAtLeast(0L),
            updatedAtEpochMs = o.optLong("updatedAtEpochMs", 0L),
            listStatus = o.optString("listStatus").takeIf { it.isNotBlank() },
            malId = o.optInt("malId", 0).takeIf { it > 0 },
            listScore = o.optInt("listScore", -1).takeIf { it in 0..100 },
            totalEpisodes = o.optInt("totalEpisodes", 0).takeIf { it > 0 },
            format = o.optString("format").takeIf { it.isNotBlank() },
            bannerImageUrl = o.optString("bannerImageUrl").takeIf { it.isNotBlank() },
            averageScore = o.optInt("averageScore", 0).takeIf { it > 0 },
            genres = o.optString("genres").takeIf { it.isNotBlank() },
            studio = o.optString("studio").takeIf { it.isNotBlank() },
            durationMinutes = o.optInt("durationMinutes", 0).takeIf { it > 0 },
            completedAtEpochMs = o.optLong("completedAtEpochMs", 0L).takeIf { it > 0L },
            repeatCount = o.optInt("repeatCount", 0).takeIf { it > 0 },
            priority = o.optInt("priority", 0).takeIf { it > 0 },
            isPrivate = if (o.has("private")) o.optBoolean("private") else null,
            notes = o.optString("notes").takeIf { it.isNotBlank() },
            hiddenFromStatusLists = if (o.has("hiddenFromStatusLists")) {
                o.optBoolean("hiddenFromStatusLists")
            } else {
                null
            },
            customLists = o.optString("customLists").takeIf { it.isNotBlank() },
            advancedScores = o.optString("advancedScores").takeIf { it.isNotBlank() },
            startedAtEpochMs = o.optLong("startedAtEpochMs", 0L).takeIf { it > 0L },
            createdAtEpochMs = o.optLong("createdAtEpochMs", 0L).takeIf { it > 0L },
        )
    }
}
