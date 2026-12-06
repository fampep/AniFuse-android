// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.extensions

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import site.anikitty.app.data.local.ExtensionRecordDao
import site.anikitty.app.data.local.ExtensionRecordEntity
import site.anikitty.app.data.local.SourceStateDao
import site.anikitty.app.data.local.SourceStateEntity

/**
 * Persists user-installed extension manifests (BYO stream servers) plus the
 * enabled/disabled state of every source.
 *
 * Both now live in the Room database (`extensions` + `source_state`) instead of
 * SharedPreferences, so a toggle survives a restart, the whole setup can be
 * exported and restored, and the data report can show one source of truth.
 * Disabled extensions stay installed — they just leave the failover chain
 * until re-enabled.
 */
class ExtensionRepository(
    context: Context,
    private val dao: ExtensionRecordDao,
    private val stateDao: SourceStateDao,
    /**
     * Called when a source deliberately re-enters the race — the user turned it
     * back on, re-exported the setup, or installed a newer build. Stale
     * provider-health marks must not keep it sunk after that.
     */
    private val onSourceRevived: (id: String, name: String) -> Unit = { _, _ -> },
) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _installed = MutableStateFlow(seedInstalled())
    val installed: StateFlow<List<ExtensionManifest>> = _installed.asStateFlow()

    private val _disabled = MutableStateFlow(seedDisabled())
    val disabled: StateFlow<Set<String>> = _disabled.asStateFlow()

    private val _order = MutableStateFlow(decodeSourceOrder(prefs.getString(KEY_ORDER, null)))

    /**
     * Saved lookup order of source ids, top is checked first. Only meaningful
     * while [customOrder] is true; before that the implicit order applies.
     */
    val order: StateFlow<List<String>> = _order.asStateFlow()

    private val _customOrder = MutableStateFlow(prefs.getBoolean(KEY_ORDER_CUSTOM, false))

    /** True once the user dragged a source. An untouched install keeps today's order. */
    val customOrder: StateFlow<Boolean> = _customOrder.asStateFlow()

    init {
        scope.launch {
            dao.observeAll().collect { rows ->
                _installed.value = rows.toManifests()
            }
        }
        scope.launch {
            stateDao.observeAll().collect { rows ->
                _disabled.value = rows.filterNot { it.enabled }.map { it.id }.toSet()
            }
        }
    }

    /**
     * Saves the user's lookup order. [ids] is the full list as shown, top
     * first. Ids no longer installed are dropped on the next merge.
     */
    fun setOrder(ids: List<String>) {
        val clean = ids.distinct()
        _customOrder.value = true
        _order.value = clean
        prefs.edit()
            .putString(KEY_ORDER, encodeSourceOrder(clean))
            .putBoolean(KEY_ORDER_CUSTOM, true)
            .apply()
    }

    /** Back to the implicit order (bundled sites first, then extensions by name). */
    fun resetOrder() {
        _order.value = emptyList()
        _customOrder.value = false
        prefs.edit().remove(KEY_ORDER).putBoolean(KEY_ORDER_CUSTOM, false).apply()
    }

    fun get(id: String): ExtensionManifest? = _installed.value.firstOrNull { it.id == id }

    fun isEnabled(id: String): Boolean = id !in _disabled.value

    fun setEnabled(id: String, enabled: Boolean) {
        val next = _disabled.value.toMutableSet()
        if (enabled) next.remove(id) else next.add(id)
        _disabled.value = next
        scope.launch {
            stateDao.upsert(SourceStateEntity(id = id, enabled = enabled, updatedAtMs = now()))
        }
        if (enabled) revive(id)
    }

    /** Clears every disable flag so the full failover race is live again. */
    fun enableAll() {
        if (_disabled.value.isEmpty()) return
        val revived = _installed.value.map { it.id to it.name }
        _disabled.value = emptySet()
        scope.launch { stateDao.enableAll() }
        revived.forEach { (id, name) -> notifyRevived(id, name) }
    }

    /**
     * Drop health marks for [id] so a source the user just switched back on is
     * not skipped by the race for the length of the pulse / remote-down window.
     */
    private fun revive(id: String) {
        val name = _installed.value.firstOrNull { it.id == id }?.name
        notifyRevived(id, name ?: id)
    }

    private fun notifyRevived(id: String, name: String) {
        runCatching { onSourceRevived(id, name) }
    }

    /**
     * Force-enable specific ids (bundled sites). Restored providers that were
     * left disabled from an older build come back into the race.
     */
    fun ensureEnabled(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val next = _disabled.value.toMutableSet()
        var changed = false
        for (id in ids) {
            if (next.remove(id)) {
                changed = true
                scope.launch { stateDao.clear(id) }
            }
        }
        if (changed) _disabled.value = next
    }

    fun upsert(manifest: ExtensionManifest) {
        val next = (_installed.value.filterNot { it.id == manifest.id } + manifest)
            .sortedBy { it.name.lowercase() }
        _installed.value = next
        scope.launch {
            dao.upsert(manifest.toRecord())
        }
        // Install / update is an explicit act: give the new build a clean slate.
        notifyRevived(manifest.id, manifest.name)
    }

    fun remove(id: String) {
        _installed.update { list -> list.filterNot { it.id == id } }
        _disabled.update { it - id }
        if (id in _order.value) {
            val next = _order.value - id
            _order.value = next
            prefs.edit().putString(KEY_ORDER, encodeSourceOrder(next)).apply()
        }
        scope.launch {
            dao.delete(id)
            stateDao.clear(id)
        }
    }

    /**
     * Restore a whole extension setup: install every manifest in [manifests]
     * and apply [disabledIds]. Used by the data report import.
     */
    fun restore(manifests: List<ExtensionManifest>, disabledIds: Set<String>) {
        val sorted = manifests.sortedBy { it.name.lowercase() }
        _installed.value = sorted
        _disabled.value = disabledIds
        scope.launch {
            sorted.forEach { dao.upsert(it.toRecord()) }
            stateDao.clear()
            disabledIds.forEach {
                stateDao.upsert(SourceStateEntity(id = it, enabled = false, updatedAtMs = now()))
            }
        }
        // Imported setup is a deliberate reset — every enabled row starts clean.
        sorted.filterNot { it.id in disabledIds }
            .forEach { notifyRevived(it.id, it.name) }
    }

    /** Installed extensions with their current on/off state, for the report. */
    fun snapshot(): List<ExtensionSnapshot> {
        val disabledIds = _disabled.value
        return _installed.value.map {
            ExtensionSnapshot(
                id = it.id,
                name = it.name,
                version = it.version,
                author = it.author,
                sourceGithub = it.sourceGithub,
                enabled = it.id !in disabledIds,
            )
        }
    }

    /** Raw manifest JSON for every installed extension (settings export). */
    fun exportManifests(): List<String> = _installed.value.map { ExtensionManifestParser.toJson(it) }

    private fun seedInstalled(): List<ExtensionManifest> = runCatching {
        runBlocking(Dispatchers.IO) {
            migrateLegacyPrefsLocked()
            dao.allNow().toManifests()
        }
    }.getOrDefault(emptyList())

    private fun seedDisabled(): Set<String> = runCatching {
        runBlocking(Dispatchers.IO) {
            stateDao.allNow().filterNot { it.enabled }.map { it.id }.toSet()
        }
    }.getOrDefault(emptySet())

    /**
     * One-time import of the old SharedPreferences JSON. Older builds kept the
     * installed list and the disabled id list there; after this runs the keys
     * are removed and SQLite owns both.
     */
    private suspend fun migrateLegacyPrefsLocked() {
        val raw = prefs.getString(KEY_LIST, null)
        val rawDisabled = prefs.getString(KEY_DISABLED, null)
        if (raw == null && rawDisabled == null) return
        if (raw != null) {
            runCatching {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val manifest = ExtensionManifestParser.parse(arr.getString(i))
                    dao.upsert(manifest.toRecord())
                }
            }
        }
        rawDisabled
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.forEach { id ->
                stateDao.upsert(
                    SourceStateEntity(id = id, enabled = false, updatedAtMs = now()),
                )
            }
        prefs.edit().remove(KEY_LIST).remove(KEY_DISABLED).apply()
    }

    private fun List<ExtensionRecordEntity>.toManifests(): List<ExtensionManifest> =
        mapNotNull { row ->
            runCatching { ExtensionManifestParser.parse(row.manifestJson) }.getOrNull()
        }.sortedBy { it.name.lowercase() }

    private fun ExtensionManifest.toRecord(): ExtensionRecordEntity =
        ExtensionRecordEntity(
            id = id,
            name = name,
            version = version,
            manifestJson = ExtensionManifestParser.toJson(this),
            updatedAtMs = now(),
        )

    private fun now(): Long = System.currentTimeMillis()

    private companion object {
        const val PREFS = "anikitty_extensions"
        const val KEY_LIST = "installed_json"
        const val KEY_DISABLED = "disabled_ids"
        const val KEY_ORDER = "source_order"
        const val KEY_ORDER_CUSTOM = "source_order_custom"
    }
}

/** One row of the data report's extension table. */
data class ExtensionSnapshot(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val sourceGithub: String?,
    val enabled: Boolean,
)
