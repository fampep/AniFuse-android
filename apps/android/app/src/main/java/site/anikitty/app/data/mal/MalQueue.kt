// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.mal

import org.json.JSONArray
import org.json.JSONObject

/**
 * One title's not-yet-sent MyAnimeList change. Fields that are null are not
 * sent. A removal replaces every other field; a later edit cancels the removal.
 */
internal data class MalPending(
    val malId: Int,
    val anilistId: Int,
    val status: String? = null,
    val watched: Int? = null,
    val score: Int? = null,
    val delete: Boolean = false,
    val updatedAtMs: Long,
    val attempts: Int = 0,
    val nextAttemptAtMs: Long = 0L,
)

/** The change a caller wants to queue (MAL field values). */
internal data class MalEdit(
    val status: String? = null,
    val watched: Int? = null,
    val score: Int? = null,
    val delete: Boolean = false,
)

/**
 * Offline-first push queue for MyAnimeList, keyed by MAL id. Pure and
 * immutable: [MalQueueStore] persists it, [MalAccount] drains it.
 */
internal data class MalQueue(val items: Map<Int, MalPending> = emptyMap()) {
    val size: Int get() = items.size

    /** Coalesces [edit] onto any pending change for [malId]; the new change is due now. */
    fun enqueue(malId: Int, anilistId: Int, edit: MalEdit, nowMs: Long): MalQueue {
        if (malId <= 0) return this
        val prior = items[malId]
        val next = when {
            edit.delete -> MalPending(malId, anilistId, delete = true, updatedAtMs = nowMs)
            prior == null || prior.delete -> MalPending(
                malId, anilistId, edit.status, edit.watched, edit.score, delete = false, updatedAtMs = nowMs,
            )
            else -> prior.copy(
                status = edit.status ?: prior.status,
                // Progress never goes backwards inside the queue unless the edit says so explicitly.
                watched = edit.watched ?: prior.watched,
                score = edit.score ?: prior.score,
                updatedAtMs = nowMs,
                attempts = 0,
                nextAttemptAtMs = 0L,
            )
        }
        return copy(items = items + (malId to next.copy(attempts = 0, nextAttemptAtMs = 0L)))
    }

    fun due(nowMs: Long): List<MalPending> = items.values.filter { it.nextAttemptAtMs <= nowMs }.sortedBy { it.updatedAtMs }

    /** Sent: drop it unless it was edited again while the request was in flight. */
    fun sent(item: MalPending): MalQueue {
        val current = items[item.malId] ?: return this
        return if (current.updatedAtMs == item.updatedAtMs) copy(items = items - item.malId) else this
    }

    /** Failed for a reason worth retrying: back off 30 s, 1 min, 2 min … up to 1 h. */
    fun retryLater(item: MalPending, nowMs: Long): MalQueue {
        val current = items[item.malId] ?: return this
        if (current.updatedAtMs != item.updatedAtMs) return this
        val attempts = current.attempts + 1
        return copy(items = items + (item.malId to current.copy(attempts = attempts, nextAttemptAtMs = nowMs + backoffMs(attempts))))
    }

    /** Everything due now (network is back). Attempt counts are kept. */
    fun readyNow(): MalQueue = copy(items = items.mapValues { it.value.copy(nextAttemptAtMs = 0L) })

    /** MAL refused it for good (unknown title, bad value): drop it. */
    fun dropped(item: MalPending): MalQueue = sent(item)

    fun toJson(): String = JSONArray().apply {
        items.values.forEach { p ->
            put(
                JSONObject()
                    .put("mal", p.malId).put("ani", p.anilistId)
                    .put("status", p.status ?: JSONObject.NULL)
                    .put("watched", p.watched ?: JSONObject.NULL)
                    .put("score", p.score ?: JSONObject.NULL)
                    .put("delete", p.delete)
                    .put("at", p.updatedAtMs).put("tries", p.attempts).put("next", p.nextAttemptAtMs),
            )
        }
    }.toString()

    companion object {
        fun backoffMs(attempts: Int): Long = (30_000L shl (attempts - 1).coerceIn(0, 7)).coerceAtMost(3_600_000L)

        fun fromJson(raw: String?): MalQueue {
            if (raw.isNullOrBlank()) return MalQueue()
            val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return MalQueue()
            val out = LinkedHashMap<Int, MalPending>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val mal = o.optInt("mal", 0).takeIf { it > 0 } ?: continue
                fun optIntOrNull(k: String) = if (o.has(k) && !o.isNull(k)) o.optInt(k) else null
                out[mal] = MalPending(
                    malId = mal,
                    anilistId = o.optInt("ani", 0),
                    status = if (o.isNull("status")) null else o.optString("status").takeIf { it.isNotBlank() },
                    watched = optIntOrNull("watched"),
                    score = optIntOrNull("score"),
                    delete = o.optBoolean("delete", false),
                    updatedAtMs = o.optLong("at", 0L),
                    attempts = o.optInt("tries", 0),
                    nextAttemptAtMs = o.optLong("next", 0L),
                )
            }
            return MalQueue(out)
        }
    }
}

/** How one queued push ended. */
internal enum class MalPushOutcome { SENT, RETRY, DROP, SIGNED_OUT }

/** Maps an HTTP status from a list write to what the queue should do. Pure. */
internal fun malPushOutcome(httpCode: Int): MalPushOutcome = when {
    httpCode in 200..299 -> MalPushOutcome.SENT
    httpCode == 401 -> MalPushOutcome.SIGNED_OUT
    httpCode == 404 -> MalPushOutcome.DROP
    httpCode == 429 || httpCode >= 500 || httpCode == 408 -> MalPushOutcome.RETRY
    httpCode in 400..499 -> MalPushOutcome.DROP
    else -> MalPushOutcome.RETRY
}

/** The library fields "Send my library to MyAnimeList" needs. */
internal data class MalLibraryRow(
    val anilistId: Int,
    val malId: Int?,
    /** App list status (CURRENT, COMPLETED, …) or null for plain watch history. */
    val listStatus: String?,
    val episodesFinished: Int,
    val totalEpisodes: Int?,
    val score100: Int?,
)

internal data class MalLibraryPlan(val sends: List<Pair<MalLibraryRow, MalEdit>>, val skipped: Int)

/**
 * Which library rows to send to MAL. Rows with neither a list status nor any
 * finished episode are not "in the library" and are ignored; rows without a
 * MAL id are counted as skipped. Pure.
 */
internal fun malLibraryPlan(rows: List<MalLibraryRow>): MalLibraryPlan {
    val sends = ArrayList<Pair<MalLibraryRow, MalEdit>>()
    var skipped = 0
    for (row in rows) {
        val inLibrary = !row.listStatus.isNullOrBlank() || row.episodesFinished > 0
        if (!inLibrary) continue
        if ((row.malId ?: 0) <= 0) { skipped++; continue }
        val status = MalMapping.toMalStatus(row.listStatus)
            ?: MalMapping.statusForProgress(row.episodesFinished, row.totalEpisodes)
        val score = (row.score100 ?: 0).takeIf { it > 0 }?.let(MalMapping::toMalScore)
        sends += row to MalEdit(status = status, watched = row.episodesFinished.takeIf { it > 0 }, score = score)
    }
    return MalLibraryPlan(sends, skipped)
}
