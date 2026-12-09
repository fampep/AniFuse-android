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
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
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
        val rejected = if (t == null) prefs.getString("refresh", null) else null
        prefs.edit().apply {
            if (t == null) {
                // MyAnimeList refused this refresh token. Remember it so the account's copy
                // of the same dead token is not adopted again.
                if (rejected != null) putString("rejected_refresh", rejected)
                remove("access"); remove("refresh"); remove("expires_at"); remove("tokens_at")
            } else {
                putString("access", t.access); putString("refresh", t.refresh); putLong("expires_at", t.expiresAtMs)
                putLong("tokens_at", System.currentTimeMillis())
                remove("rejected_refresh")
            }
        }.commit()
    }

    /** What this phone knows about the link, for the AniFuse account vault. */
    fun record(): MalLinkRecord {
        val t = tokens()
        return MalLinkRecord(
            linkedAtMs = prefs.getLong("linked_at", 0L),
            unlinkedAtMs = prefs.getLong("unlinked_at", 0L),
            tokens = t,
            tokensAtMs = if (t != null) prefs.getLong("tokens_at", 0L) else 0L,
            name = username,
            picture = picture,
        )
    }

    /** The refresh token MyAnimeList last refused on this phone, if any. */
    fun rejectedRefresh(): String? = prefs.getString("rejected_refresh", null)

    /** Writes the merged link record: tokens, profile and the link and unlink times. */
    fun apply(r: MalLinkRecord) {
        prefs.edit().apply {
            putLong("linked_at", r.linkedAtMs)
            putLong("unlinked_at", r.unlinkedAtMs)
            val t = r.tokens
            if (t != null && r.connected) {
                putString("access", t.access); putString("refresh", t.refresh); putLong("expires_at", t.expiresAtMs)
                putLong("tokens_at", r.tokensAtMs)
                remove("rejected_refresh")
                if (r.name.isNullOrBlank()) remove("name") else putString("name", r.name)
                if (r.picture.isNullOrBlank()) remove("picture") else putString("picture", r.picture)
            } else {
                remove("access"); remove("refresh"); remove("expires_at"); remove("tokens_at")
                remove("name"); remove("picture")
            }
        }.commit()
    }

    /** A connect just finished: the link is newer than every disconnect seen so far. */
    fun markLinked(nowMs: Long) {
        val at = maxOf(nowMs, prefs.getLong("unlinked_at", 0L) + 1L)
        prefs.edit().putLong("linked_at", at).commit()
    }

    /** The person disconnected: drop the sign-in and keep the times, so other phones follow. */
    fun markUnlinked(nowMs: Long) {
        val linkedAt = prefs.getLong("linked_at", 0L)
        val at = maxOf(nowMs, linkedAt + 1L, prefs.getLong("unlinked_at", 0L))
        prefs.edit().clear().commit()
        prefs.edit().putLong("linked_at", linkedAt).putLong("unlinked_at", at).commit()
    }

    /**
     * Phones that connected before the link followed the account have tokens but no
     * link time. Give them one so they join the account's record.
     */
    fun migrateLegacy(nowMs: Long) {
        if (tokens() == null || prefs.getLong("linked_at", 0L) > 0L) return
        prefs.edit().putLong("linked_at", nowMs).putLong("tokens_at", nowMs).commit()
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
 * MyAnimeList is the app's only list sync. Every progress, status, score and
 * removal change lands in Room first, then goes into a persisted queue
 * ([MalQueue]) that is sent right away and retried with backoff by
 * [MalSyncWorker] when the network comes back. The MAL list is pulled on app
 * start and on foreground (at most every 15 minutes) and merged with
 * [malMergeChange]: higher progress wins, the newer edit wins status and score,
 * and nothing is removed silently.
 */
internal object MalAccount {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val importLock = Mutex()
    private val queueLock = Mutex()
    private val drainLock = Mutex()
    private val _state = MutableStateFlow(MalState())
    val state: StateFlow<MalState> = _state.asStateFlow()
    private val _pending = MutableStateFlow(0)
    /** Changes still owed to MyAnimeList (the SYNC · N chip). */
    val pendingCount: StateFlow<Int> = _pending.asStateFlow()
    private val _overwriteAsk = MutableStateFlow<MalOverwriteAsk?>(null)
    /** Set while "Use MyAnimeList as-is" waits for the person to confirm. */
    val overwriteAsk: StateFlow<MalOverwriteAsk?> = _overwriteAsk.asStateFlow()
    private var overwriteMal: List<MalListEntry> = emptyList()
    private val _notices = MutableStateFlow(MalNotices())
    val notices: StateFlow<MalNotices> = _notices.asStateFlow()

    private var appContext: Context? = null
    private var store: MalAuthStore? = null
    private var api: MalApi? = null
    private var historyDao: WatchHistoryDao? = null
    private var aniList: AniListClient? = null
    private var queueFile: File? = null
    private var queue = MalQueue()
    @Volatile private var lastPullAtMs = 0L

    fun clientId(): String = BuildConfig.MAL_CLIENT_ID.trim()

    /** No client id in this build: MAL rows stay hidden. */
    fun isConfigured(): Boolean = clientId().isNotEmpty()

    val isConnected: Boolean get() = _state.value.connected

    /** Told when this phone connected or disconnected, so the account vault can carry it. */
    @Volatile var onLinkChanged: (() -> Unit)? = null

    /**
     * The time of the last watch-history reset. Titles pulled in from MyAnimeList get a
     * change time after it, so a rebuilt library is not mistaken for the history that
     * was just cleared.
     */
    @Volatile var historyResetFloor: () -> Long = { 0L }

    /** What this phone knows about the link, for the AniFuse account vault. */
    fun linkRecord(): MalLinkRecord = store?.record() ?: MalLinkRecord()

    /**
     * Merges the account's [remote] link record into this phone and returns the result.
     * Connecting from the account, or dropping the link after a disconnect on another
     * device, happens here. A build without a MyAnimeList key passes the record through.
     */
    fun adoptLink(remote: MalLinkRecord?): MalLinkRecord {
        val s = store ?: return remote ?: MalLinkRecord()
        val local = s.record()
        val merged = mergeMalLink(local, remote, s.rejectedRefresh())
        if (merged == local) return merged
        s.apply(merged)
        val switched = merged.connected && local.connected && merged.linkedAtMs != local.linkedAtMs
        val message = when {
            merged.connected && !local.connected -> "MyAnimeList connected from your AniFuse account"
            !merged.connected && local.connected -> "MyAnimeList was disconnected from your AniFuse account"
            switched -> "MyAnimeList switched to the one on your AniFuse account"
            else -> _state.value.message
        }
        if (merged.connected && !local.connected) lastPullAtMs = 0L
        // Unsent changes belong to the MyAnimeList account they were made for.
        if ((!merged.connected && local.connected) || switched) clearQueue()
        if (switched) lastPullAtMs = 0L
        publishFromStore(message = message)
        return merged
    }

    /** Drops every unsent change (a reset or a disconnect makes them stale). */
    fun clearQueue() {
        scope.launch { queueLock.withLock { saveQueue(MalQueue()) } }
    }

    /** Drops unsent changes made at or before [ms]; newer ones are real work. */
    fun dropQueuedUpTo(ms: Long) {
        scope.launch {
            queueLock.withLock { saveQueue(MalQueue(queue.items.filterValues { it.updatedAtMs > ms })) }
        }
    }

    /**
     * Signing out of AniFuse: forget the sign-in on this phone only. The account keeps
     * the link, so signing back in brings it back.
     */
    fun forgetOnThisDevice() {
        store?.clear()
        // Unsent changes were made for the account that just signed out.
        clearQueue()
        lastPullAtMs = 0L
        publishFromStore(message = null)
    }

    fun install(context: Context, historyDao: WatchHistoryDao, aniList: AniListClient) {
        appContext = context.applicationContext
        this.historyDao = historyDao
        this.aniList = aniList
        loadNotices(context.applicationContext)
        if (!isConfigured()) return
        val s = runCatching { MalAuthStore(context.applicationContext) }.getOrNull() ?: return
        store = s
        s.migrateLegacy(System.currentTimeMillis())
        val gate = MalTokenGate(load = s::tokens, save = s::saveTokens, refresh = { r -> api!!.refresh(r) })
        api = MalApi(::clientId, gate)
        queueFile = File(context.applicationContext.filesDir, QUEUE_FILE)
        queue = MalQueue.fromJson(runCatching { queueFile?.takeIf { it.exists() }?.readText() }.getOrNull())
        _pending.value = queue.size
        publishFromStore()
        if (queue.size > 0) scheduleDrain(0L)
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
                if (result.isSuccess) {
                    s.markLinked(System.currentTimeMillis())
                    updateNotices { it.copy(movedFromAniList = false) }
                    lastPullAtMs = 0L
                    pullNow(manual = false)
                    onLinkChanged?.invoke()
                }
            }
        }
    }

    /**
     * Disconnects MyAnimeList from the AniFuse account. This phone drops its sign-in now
     * and records the time, so every other phone drops it the next time it syncs.
     */
    fun disconnect() {
        store?.markUnlinked(System.currentTimeMillis())
        clearQueue()
        publishFromStore(message = "MyAnimeList disconnected. Your library stays as it is.")
        onLinkChanged?.invoke()
    }

    // ----- Push queue -----

    /**
     * Queues [edit] for the title. Returns true when the change is safe on this
     * device (it is in Room and, when MAL is connected, in the queue).
     * Titles without a MAL id are skipped; there is nothing to send them to.
     */
    private suspend fun enqueue(anilistId: Int, edit: MalEdit, knownMalId: Int? = null): Boolean {
        if (anilistId <= 0) return false
        if (store?.tokens() == null) return true
        val malId = knownMalId?.takeIf { it > 0 }
            ?: runCatchingCancellable { historyDao?.get(anilistId)?.malId }.getOrNull()?.takeIf { it > 0 }
            ?: return true
        queueLock.withLock { saveQueue(queue.enqueue(malId, anilistId, edit, System.currentTimeMillis())) }
        scope.launch { drain() }
        return true
    }

    /** [listStatus] is the app status after the mark, when known; it decides the MAL status. */
    suspend fun pushProgress(anilistId: Int, episode: Int, totalEpisodes: Int?, listStatus: String? = null): Boolean = enqueue(
        anilistId,
        MalEdit(
            status = MalMapping.toMalStatus(listStatus) ?: MalMapping.statusForProgress(episode, totalEpisodes),
            watched = episode.coerceAtLeast(0),
        ),
    )

    suspend fun pushStatus(anilistId: Int, status: String, episode: Int): Boolean {
        val mal = MalMapping.toMalStatus(status) ?: return false
        return enqueue(anilistId, MalEdit(status = mal, watched = episode.takeIf { it > 0 }))
    }

    suspend fun pushScore(anilistId: Int, score100: Int): Boolean =
        enqueue(anilistId, MalEdit(score = MalMapping.toMalScore(score100)))

    suspend fun pushDelete(anilistId: Int, malId: Int? = null): Boolean = enqueue(anilistId, MalEdit(delete = true), malId)

    /**
     * Mirrors one manga row to MyAnimeList. The series is looked up by title
     * once and the id remembered, so a later save is a single call. Nothing is
     * pushed unless the title matches exactly, so a series never lands on the
     * wrong entry.
     */
    suspend fun pushMangaProgress(key: String, title: String, chapter: Double): Boolean {
        val a = api ?: return false
        val ctx = appContext ?: return false
        if (!isConfigured() || store?.tokens() == null) return false
        if (key.isBlank() || title.isBlank()) return false
        val prefs = ctx.getSharedPreferences("anikitty_mal_manga", Context.MODE_PRIVATE)
        val known = prefs.getInt(key, 0)
        val malId = if (known > 0) {
            known
        } else {
            val found = runCatchingCancellable { a.findManga(title) }.getOrNull() ?: return false
            prefs.edit().putInt(key, found).apply()
            found
        }
        return runCatchingCancellable { a.updateManga(malId, "reading", chapter.toInt()) }
            .getOrDefault(false)
    }

    /** Titles that still have an unsent local change (pull must not overwrite them). */
    private fun pendingMalIds(): Set<Int> = queue.items.keys

    private fun saveQueue(next: MalQueue) {
        queue = next
        _pending.value = next.size
        val f = queueFile ?: return
        runCatching {
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(next.toJson())
            if (!tmp.renameTo(f)) { f.writeText(next.toJson()); tmp.delete() }
        }
    }

    /** Sends every due change. Safe to call often; one drain runs at a time. */
    suspend fun drain(): Int {
        val a = api ?: return 0
        if (store?.tokens() == null) return 0
        if (!drainLock.tryLock()) return 0
        var sent = 0
        try {
            val due = queueLock.withLock { queue.due(System.currentTimeMillis()) }
            for (item in due) {
                val outcome = try {
                    val ok = if (item.delete) {
                        a.deleteEntry(item.malId)
                    } else {
                        a.updateEntry(item.malId, item.status, item.watched, item.score)
                    }
                    if (ok) MalPushOutcome.SENT else MalPushOutcome.DROP
                } catch (e: MalSignedOutException) {
                    MalPushOutcome.SIGNED_OUT
                } catch (e: MalHttpException) {
                    malPushOutcome(e.code)
                } catch (e: IOException) {
                    MalPushOutcome.RETRY
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    MalPushOutcome.RETRY
                }
                queueLock.withLock {
                    when (outcome) {
                        MalPushOutcome.SENT -> { saveQueue(queue.sent(item)); sent++ }
                        MalPushOutcome.DROP -> saveQueue(queue.dropped(item))
                        MalPushOutcome.RETRY -> saveQueue(queue.retryLater(item, System.currentTimeMillis()))
                        MalPushOutcome.SIGNED_OUT -> Unit
                    }
                }
                if (outcome == MalPushOutcome.SIGNED_OUT) {
                    publishFromStore(message = "MyAnimeList signed you out. Connect again to keep syncing.")
                    break
                }
            }
        } finally {
            drainLock.unlock()
        }
        val next = queueLock.withLock { queue.items.values.minOfOrNull { it.nextAttemptAtMs } }
        if (next != null && store?.tokens() != null) {
            scheduleDrain((next - System.currentTimeMillis()).coerceAtLeast(0L))
        }
        return sent
    }

    /** The network came back: skip the backoff wait and send now. */
    fun retryNow() {
        if (store?.tokens() == null || queue.size == 0) return
        scope.launch {
            queueLock.withLock { saveQueue(queue.readyNow()) }
            drain()
        }
    }

    /** Worker entry: runs the drain on this object's scope so a replaced worker cannot cut a request. */
    suspend fun drainFromWorker(): Boolean {
        if (api == null || store?.tokens() == null) return true
        scope.async { drain() }.await()
        return true
    }

    private fun scheduleDrain(delayMs: Long) {
        val ctx = appContext ?: return
        runCatching { MalSyncWorker.schedule(ctx, delayMs) }
    }

    // ----- Pull -----

    /**
     * Pulls the MAL list when it was not pulled in the last 15 minutes. Call on
     * app start and whenever the app comes to the foreground.
     */
    fun pullIfStale() {
        if (!isConnected) return
        if (System.currentTimeMillis() - lastPullAtMs < PULL_EVERY_MS) return
        if (_notices.value.autoMode == MalSyncMode.OVERWRITE) autoOverwrite() else pullNow(manual = false)
    }

    /** The mode automatic pulls use. Merge unless the person picked MyAnimeList as-is. */
    fun setAutoMode(mode: MalSyncMode) = updateNotices { it.copy(autoMode = mode) }

    // ----- Overwrite ("Use MyAnimeList as-is") -----

    /**
     * Step 1: read MAL and work out what would change. Nothing is written; the
     * UI shows [overwriteAsk] and calls [confirmOverwrite] or [cancelOverwrite].
     */
    fun startOverwrite() {
        val a = api ?: return
        val dao = historyDao ?: return
        if (store?.tokens() == null || importLock.isLocked) return
        scope.launch {
            importLock.withLock {
                publishFromStore(message = "Reading your MyAnimeList list…", busy = true)
                val result = runCatchingCancellable {
                    val list = a.animeList()
                    val plan = malOverwritePlan(dao.getAll().map { it.toMalLocal() }, list)
                    overwriteMal = list
                    MalOverwriteAsk(
                        updated = plan.updates.size,
                        lowered = plan.lowered,
                        added = plan.missing.size,
                        localOnly = plan.localOnly.size,
                        unsent = queueLock.withLock { queue.size },
                    )
                }
                result.onSuccess { _overwriteAsk.value = it }
                publishFromStore(message = result.exceptionOrNull()?.let { userFailure(it, "MyAnimeList sync failed") })
            }
        }
    }

    fun cancelOverwrite() {
        _overwriteAsk.value = null
        overwriteMal = emptyList()
    }

    /**
     * Step 2: make the library match MAL. Unsent changes on this phone are
     * dropped (MAL is the truth now). [removeLocalOnly] also takes titles that
     * are only on the AniFuse list off the list (watch history stays).
     */
    fun confirmOverwrite(removeLocalOnly: Boolean) {
        val a = api ?: return
        val dao = historyDao ?: return
        val list = overwriteMal
        _overwriteAsk.value = null
        overwriteMal = emptyList()
        if (list.isEmpty() && !removeLocalOnly) return
        scope.launch {
            importLock.withLock {
                publishFromStore(message = "Matching MyAnimeList…", busy = true)
                val result = runCatchingCancellable {
                    queueLock.withLock { saveQueue(MalQueue()) }
                    applyOverwrite(a, dao, list, removeLocalOnly)
                }
                if (result.isSuccess) lastPullAtMs = System.currentTimeMillis()
                publishFromStore(
                    message = result.fold(
                        { r ->
                            buildString {
                                append("Library now matches MyAnimeList: ${r.updated} updated, ${r.added} added")
                                if (r.removed > 0) append(", ${r.removed} taken off your list")
                            }
                        },
                        { userFailure(it, "MyAnimeList sync failed") },
                    ),
                )
            }
        }
    }

    /** Automatic pull in overwrite mode: send local changes first, never remove anything. */
    private fun autoOverwrite() {
        val a = api ?: return
        val dao = historyDao ?: return
        if (importLock.isLocked) return
        scope.launch {
            importLock.withLock {
                val result = runCatchingCancellable {
                    drain()
                    applyOverwrite(a, dao, a.animeList(), removeLocalOnly = false)
                }
                if (result.isSuccess) lastPullAtMs = System.currentTimeMillis()
            }
        }
    }

    private data class OverwriteResult(val updated: Int, val added: Int, val removed: Int)

    private suspend fun applyOverwrite(
        a: MalApi,
        dao: WatchHistoryDao,
        list: List<MalListEntry>,
        removeLocalOnly: Boolean,
    ): OverwriteResult {
        val local = dao.getAll()
        val skip = queueLock.withLock { pendingMalIds() }
        val plan = malOverwritePlan(local.map { it.toMalLocal() }, list.filter { it.malId !in skip })
        val byId = local.associateBy { it.anilistId }
        val now = System.currentTimeMillis()
        val writes = ArrayList<WatchHistoryEntity>()
        for ((id, change) in plan.updates) {
            val row = byId[id] ?: continue
            val moved = change.episodes != row.episodesFinished()
            writes += row.copy(
                episode = if (moved) change.episodes else row.episode,
                positionMs = if (moved) 0L else row.positionMs,
                durationMs = if (moved) 0L else row.durationMs,
                listStatus = change.status,
                listScore = change.score,
                updatedAtEpochMs = now,
            )
        }
        var removed = 0
        if (removeLocalOnly) {
            for (id in plan.localOnly) {
                val row = byId[id] ?: continue
                writes += row.copy(listStatus = null, listScore = null, updatedAtEpochMs = now)
                removed++
            }
        }
        if (writes.isNotEmpty()) dao.upsertAll(writes)
        val added = addMissing(dao, local, plan.missing, now)
        return OverwriteResult(plan.updates.size, added, removed)
    }

    private fun WatchHistoryEntity.toMalLocal() =
        MalLocalRow(anilistId, malId, episodesFinished(), listStatus, listScore)

    /** Library pull-to-refresh and the "Sync now" pill. */
    fun pullNow(manual: Boolean = true) {
        val a = api ?: return
        val dao = historyDao ?: return
        if (store?.tokens() == null) return
        if (importLock.isLocked) return
        scope.launch {
            importLock.withLock {
                if (manual) publishFromStore(message = "Syncing with MyAnimeList…", busy = true)
                val result = runCatchingCancellable {
                    // Send local changes first so the pull never treats MAL as newer.
                    drain()
                    importInto(a, dao)
                }
                if (result.isSuccess) lastPullAtMs = System.currentTimeMillis()
                publishFromStore(
                    message = if (!manual && result.isSuccess) _state.value.message else result.fold(
                        { (updated, added) ->
                            when {
                                updated == 0 && added == 0 -> "Up to date with MyAnimeList"
                                else -> "From MyAnimeList: $updated updated, $added added"
                            }
                        },
                        { userFailure(it, "MyAnimeList sync failed") },
                    ),
                )
            }
        }
    }

    /** Old name kept for the account card. */
    fun importFromMal() = pullNow(manual = true)

    private suspend fun importInto(a: MalApi, dao: WatchHistoryDao): Pair<Int, Int> {
        val list = a.animeList()
        val local = dao.getAll()
        val byMal = local.filter { (it.malId ?: 0) > 0 }.associateBy { it.malId!! }
        val skip = queueLock.withLock { pendingMalIds() }
        val now = System.currentTimeMillis()
        val writes = ArrayList<WatchHistoryEntity>()
        val missing = ArrayList<MalListEntry>()
        for (entry in list) {
            if (entry.malId in skip) continue
            val row = byMal[entry.malId]
            if (row == null) {
                if (MalMapping.fromMalStatus(entry.status) != null) missing += entry
                continue
            }
            val change = malMergeChange(
                row.episodesFinished(), row.listStatus, row.listScore, row.updatedAtEpochMs, entry,
            ) ?: continue
            val moved = change.episodes > row.episodesFinished()
            writes += row.copy(
                episode = if (moved) change.episodes else row.episode,
                positionMs = if (moved) 0L else row.positionMs,
                durationMs = if (moved) 0L else row.durationMs,
                listStatus = change.status,
                listScore = change.score,
                updatedAtEpochMs = maxOf(row.updatedAtEpochMs, entry.updatedAtMs),
            )
        }
        if (writes.isNotEmpty()) dao.upsertAll(writes)
        val added = addMissing(dao, local, missing, now)
        return writes.size to added
    }

    /** Adds MAL-only titles to the library (AniList ids come from the MAL id mapping). */
    private suspend fun addMissing(
        dao: WatchHistoryDao,
        local: List<WatchHistoryEntity>,
        missing: List<MalListEntry>,
        now: Long,
    ): Int {
        val writes = ArrayList<WatchHistoryEntity>()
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
                    updatedAtEpochMs = maxOf(entry.updatedAtMs.takeIf { it > 0 } ?: now, historyResetFloor() + 1L),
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
        return added
    }

    // ----- One-time offers -----

    /**
     * After the first connect: queue every library title that has a MAL id.
     * Pulls first so MAL progress that is ahead is never overwritten.
     */
    fun sendLibrary() {
        val dao = historyDao ?: return
        if (store?.tokens() == null || importLock.isLocked) return
        scope.launch {
            publishFromStore(message = "Sending your library to MyAnimeList…", busy = true)
            val result = runCatchingCancellable {
                api?.let { a -> importLock.withLock { importInto(a, dao) } }
                val rows = dao.getAll()
                val plan = malLibraryPlan(rows.map { r ->
                    MalLibraryRow(r.anilistId, r.malId, r.listStatus, r.episodesFinished(), r.totalEpisodes, r.listScore)
                })
                val now = System.currentTimeMillis()
                queueLock.withLock {
                    var q = queue
                    plan.sends.forEach { (row, edit) -> q = q.enqueue(row.malId!!, row.anilistId, edit, now) }
                    saveQueue(q)
                }
                plan
            }
            updateNotices { it.copy(libraryOffered = true) }
            publishFromStore(
                message = result.fold(
                    { plan ->
                        buildString {
                            append("Sending ${plan.sends.size} titles to MyAnimeList")
                            if (plan.skipped > 0) append(". ${plan.skipped} skipped (no MyAnimeList id)")
                        }
                    },
                    { userFailure(it, "Could not send your library") },
                ),
            )
            scope.launch { drain() }
        }
    }

    fun dismissLibraryOffer() = updateNotices { it.copy(libraryOffered = true) }

    /** First-connect choice: make this phone match the MAL list (asks to confirm first). */
    fun replaceWithMal() {
        updateNotices { it.copy(libraryOffered = true) }
        startOverwrite()
    }

    fun dismissMovedNotice() = updateNotices { it.copy(movedFromAniList = false) }

    /** Called once by the app when it cleared an old AniList sign-in. */
    fun markMovedFromAniList() = updateNotices { it.copy(movedFromAniList = true) }

    private fun loadNotices(context: Context) {
        val p = context.getSharedPreferences(NOTICE_PREFS, Context.MODE_PRIVATE)
        _notices.value = MalNotices(
            movedFromAniList = p.getBoolean("moved_from_anilist", false),
            libraryOffered = p.getBoolean("library_offered", false),
            autoMode = MalSyncMode.parse(p.getString("auto_mode", null)),
        )
    }

    private fun updateNotices(change: (MalNotices) -> MalNotices) {
        val next = change(_notices.value)
        _notices.value = next
        appContext?.getSharedPreferences(NOTICE_PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putBoolean("moved_from_anilist", next.movedFromAniList)
            ?.putBoolean("library_offered", next.libraryOffered)
            ?.putString("auto_mode", next.autoMode.name)
            ?.apply()
    }

    private const val QUEUE_FILE = "mal_push_queue.json"
    private const val NOTICE_PREFS = "anikitty_mal_notices"
    const val PULL_EVERY_MS = 15 * 60_000L
}

/** One-time MyAnimeList notices. */
internal data class MalNotices(
    /** Had AniList linked before sync moved to MyAnimeList; not connected yet. */
    val movedFromAniList: Boolean = false,
    /** "Send my library to MyAnimeList" was used or dismissed. */
    val libraryOffered: Boolean = false,
    /** What automatic pulls do. Explicit actions pick their own mode. */
    val autoMode: MalSyncMode = MalSyncMode.MERGE,
)

/** Counts for the "Use MyAnimeList as-is" confirm dialog. */
internal data class MalOverwriteAsk(
    val updated: Int,
    val lowered: Int,
    val added: Int,
    val localOnly: Int,
    val unsent: Int,
)
