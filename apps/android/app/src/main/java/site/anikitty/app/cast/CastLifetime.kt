// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import android.content.Context
import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.data.servers.PlaybackHostHealth
import site.anikitty.app.data.servers.playableHost
import site.anikitty.app.ui.player.AbrFailoverPhase
import site.anikitty.app.ui.player.AbrNetworkClass
import site.anikitty.app.ui.player.abrNetworkCastMaxHeight

/**
 * One Chromecast session for the process. The player screen borrows it and
 * gives the listeners back. Leaving the player, or opening the next episode,
 * must not release it — that is what used to stop the TV.
 */
internal object CastLifetime {
    private val gate = Any()
    private var helper: CastSessionHelper? = null

    fun obtain(context: Context): CastSessionHelper? = synchronized(gate) {
        val existing = helper
        if (existing != null && !existing.isClosed) return existing
        val created = CastSessionHelper.create(context.applicationContext) ?: return null
        helper = created
        created
    }

    fun current(): CastSessionHelper? = synchronized(gate) {
        helper?.takeIf { !it.isClosed }
    }
}

/**
 * The foreground service stays up while the TV is playing or a load is still
 * handing the stream to the receiver. Which screen is open is not an input.
 */
internal fun castForegroundShouldRun(casting: Boolean, loadInFlight: Boolean): Boolean =
    casting || loadInFlight

/**
 * The last screen leaving after the receiver finished should stop the relay.
 * Another open screen, or a load that has not settled, keeps the session.
 */
internal fun castShouldStopWhenScreenDetaches(
    screensLeft: Int,
    episodeEnded: Boolean,
    loadInFlight: Boolean,
): Boolean = screensLeft == 0 && episodeEnded && !loadInFlight

/**
 * The screen that is leaving must not clear a listener the next screen just set.
 */
internal class CastListenerSlot<T> {
    var current: T? = null
        private set

    fun set(listener: T?) {
        current = listener
    }

    fun clear(listener: T): Boolean {
        if (current !== listener) return false
        current = null
        return true
    }
}

/** Identity of the item the receiver is already playing. */
internal data class CastItemKey(
    val anilistId: Int,
    val episode: Int,
    val url: String,
    val audio: String,
    /** Picture height ceiling in pixels. 0 = Auto (receiver ABR). */
    val height: Int = 0,
)

internal fun castAudioKey(audio: String?): String = audio?.trim()?.lowercase().orEmpty()

/** Normalize a Quality chip into the Cast item key. 0 = Auto. */
internal fun castHeightKey(height: Int?): Int = height?.takeIf { it > 0 } ?: 0

/**
 * Quality chip → height for Cast identity. Auto stays null/0 so join-live
 * can adopt a locked TV. Network caps must not enter this path.
 */
internal fun castSelectedChipHeight(
    selectedVideoId: String,
    optionHeight: Int?,
): Int? {
    if (selectedVideoId.trim().equals("auto", ignoreCase = true)) return null
    return optionHeight?.takeIf { it > 0 }
        ?: selectedVideoId.removeSuffix("p").toIntOrNull()?.takeIf { it > 0 }
}

/**
 * Remembered CDN path RTT for SoftReplace / CastRelay ceiling math.
 * Blank / unknown host → null (network-only ladder).
 */
internal fun castHostPathRttMs(url: String?): Long? {
    val host = playableHost(url.orEmpty()).takeIf { it.isNotBlank() } ?: return null
    return PlaybackHostHealth.latencyMs(host)
}

/**
 * Cast relay height for Auto / locked Quality under live network ∩ host path.
 * Auto uses the path-aware net cap; a locked chip also clamps under the same
 * ceiling so SoftReplace onto a weak mirror cannot outrun phone ABR / uplink.
 */
internal fun castEffectiveMaxHeight(
    selectedHeight: Int?,
    network: AbrNetworkClass,
    hostRttMs: Long? = null,
): Int? {
    val selected = selectedHeight?.takeIf { it > 0 }
    val net = abrNetworkCastMaxHeight(network, hostRttMs)
    return when {
        selected == null -> net
        net == null -> selected
        else -> minOf(selected, net)
    }
}

/**
 * SoftReplace / standby warm ceiling for a concrete mirror URL — stamped
 * Quality lock ∩ live network ∩ remembered CDN RTT for that host.
 */
internal fun castSoftReplaceMaxHeight(
    stampedHeight: Int?,
    network: AbrNetworkClass,
    mirrorUrl: String?,
): Int? = castEffectiveMaxHeight(
    selectedHeight = stampedHeight,
    network = network,
    hostRttMs = castHostPathRttMs(mirrorUrl),
)

/** Mid-cast LE must only reload when the relay ceiling key actually moves. */
internal fun castRelayCeilingChanged(previousKey: Int, nextKey: Int): Boolean =
    previousKey != nextKey

/**
 * Compare relay ceilings — higher rank is more headroom. Uncapped Auto (null / 0)
 * outranks any pixel lock so LTE→Wi‑Fi upgrades during failover hold can lift caps.
 */
internal fun castRelayCeilingRank(maxHeight: Int?): Int =
    maxHeight?.takeIf { it > 0 } ?: Int.MAX_VALUE

/**
 * While AbrFailover Cap/Soft/Climb owns the phone ladder, mirror
 * [site.anikitty.app.ui.player.abrFailoverShouldReclampCeiling]: raise the cast
 * relay ceiling on network upgrade without a mid-cast full reload.
 */
internal fun castFailoverShouldReclampCeiling(
    previousNetwork: AbrNetworkClass,
    nextNetwork: AbrNetworkClass,
    selectedHeight: Int?,
    phase: AbrFailoverPhase,
    hostRttMs: Long? = null,
): Boolean {
    if (phase == AbrFailoverPhase.Idle) return false
    if (previousNetwork == nextNetwork) return false
    val prev = castRelayCeilingRank(
        castEffectiveMaxHeight(selectedHeight, previousNetwork, hostRttMs),
    )
    val next = castRelayCeilingRank(
        castEffectiveMaxHeight(selectedHeight, nextNetwork, hostRttMs),
    )
    return next > prev
}

/**
 * Network-only ceiling moves defer a full Chromecast reload during Cap/Soft/Climb;
 * upgrades call [castFailoverShouldReclampCeiling] on the relay cache, downgrades
 * wait for Idle like the phone track selector.
 */
internal fun castMidCastDeferNetworkOnlyReload(phase: AbrFailoverPhase): Boolean =
    phase != AbrFailoverPhase.Idle

/**
 * During failover hold, a network ceiling bump without a Quality chip change should
 * republish the relay master, not tear down the TV load.
 */
internal fun castMidCastShouldReclampRelayNotReload(
    phase: AbrFailoverPhase,
    loadedRelayKey: Int,
    nextRelayKey: Int,
    nextRelayRank: Int,
    loadedRelayRank: Int,
    chipUnchanged: Boolean,
): Boolean {
    if (!chipUnchanged) return false
    if (!castMidCastDeferNetworkOnlyReload(phase)) return false
    if (!castRelayCeilingChanged(loadedRelayKey, nextRelayKey)) return false
    return nextRelayRank > loadedRelayRank
}

/** Network-class flip alone during failover hold — no full TV reload. */
internal fun castMidCastShouldDeferNetworkOnlyReload(
    phase: AbrFailoverPhase,
    loadedRelayKey: Int,
    nextRelayKey: Int,
    chipUnchanged: Boolean,
): Boolean {
    if (!chipUnchanged) return false
    if (!castMidCastDeferNetworkOnlyReload(phase)) return false
    return castRelayCeilingChanged(loadedRelayKey, nextRelayKey)
}

/**
 * After join-live Auto, mid-cast must compare chip height (0) — not the relay
 * net cap — so adoptAuto can keep a locked TV. Non-join uses the relay key so
 * Wi‑Fi→LTE Auto still reclamps.
 */
internal fun castMidCastIdentityHeight(
    chipHeight: Int?,
    relayHeight: Int?,
    joinLiveAdopt: Boolean,
): Int {
    val chip = castHeightKey(chipHeight)
    val relay = castHeightKey(relayHeight)
    return if (joinLiveAdopt && chip == 0) chip else relay
}

/**
 * Skip mid-cast reload when:
 * - one-shot join-live Auto adopted a locked TV (loaded > 0) — caller must
 *   clear the mid-cast latch after this returns true (keep the session
 *   join-live latch so late history resume cannot seek the live TV), or
 * - the relay key already matches what the receiver holds.
 *
 * Never treat a prior net-cap write (loaded == old relay) as a permanent
 * user lock — once the mid-cast join is consumed, only relay equality skips.
 */
internal fun castMidCastShouldSkipReload(
    joinLiveAdopt: Boolean,
    chipHeight: Int?,
    loadedHeight: Int,
    relayHeight: Int?,
): Boolean {
    val chip = castHeightKey(chipHeight)
    val loaded = castHeightKey(loadedHeight)
    val relay = castHeightKey(relayHeight)
    if (joinLiveAdopt && chip == 0 && loaded > 0) return true
    return !castRelayCeilingChanged(loaded, relay)
}

/**
 * Height match for Cast identity. Exact match always wins. [adoptAuto] lets a
 * phone that opened on Auto (height 0) join a TV already locked to 720p/1080p
 * without forcing a reload that would drop the theater ceiling.
 */
internal fun castHeightMatches(
    loadedHeight: Int,
    screenHeight: Int,
    adoptAuto: Boolean = false,
): Boolean {
    val loaded = castHeightKey(loadedHeight)
    val screen = castHeightKey(screenHeight)
    if (loaded == screen) return true
    return adoptAuto && screen == 0 && loaded > 0
}

internal fun castSameItem(
    loaded: CastItemKey?,
    screen: CastItemKey,
    adoptAutoHeight: Boolean = false,
): Boolean {
    if (loaded == null || loaded.url.isBlank() || screen.url.isBlank()) return false
    if (loaded.url != screen.url || loaded.episode != screen.episode) return false
    if (castAudioKey(loaded.audio) != castAudioKey(screen.audio)) return false
    if (!castHeightMatches(loaded.height, screen.height, adoptAuto = adoptAutoHeight)) return false
    if (loaded.anilistId > 0 && screen.anilistId > 0 && loaded.anilistId != screen.anilistId) return false
    return true
}

/** Quality chip id for a settled Cast height lock. */
internal fun castVideoIdForHeight(height: Int): String {
    val h = castHeightKey(height)
    return if (h > 0) "${h}p" else "auto"
}

/**
 * Join-live must not rewrite Auto → 720p/1080p. That locked [castMaxHeight],
 * looked like a user Quality tap, and could retrigger mid-cast load. Keep the
 * chip id; seed [renderedHeight] instead so the theater shows Auto · Xp.
 */
internal fun castAdoptQualityChipId(selectedVideoId: String): String = selectedVideoId

/** Seed Auto · Xp from the TV ceiling when phone rendered height is still 0. */
internal fun castAdoptRenderedHeight(
    selectedVideoId: String,
    liveHeight: Int,
    renderedHeight: Int,
): Int {
    if (!selectedVideoId.equals("auto", ignoreCase = true)) return renderedHeight
    val live = castHeightKey(liveHeight)
    if (live <= 0) return renderedHeight
    if (renderedHeight > 0) return renderedHeight
    return live
}

internal enum class CastJoin { Load, Adopt }

/** A screen that opens onto the item already on the TV joins it. It does not reload. */
internal fun castJoin(casting: Boolean, loadInFlight: Boolean, sameItem: Boolean): CastJoin =
    if (sameItem && (casting || loadInFlight)) CastJoin.Adopt else CastJoin.Load

/**
 * An aborted follow-up load must not wipe the settled episode still on the TV.
 * Only the ticket that actually started playback may release yield / playingItem.
 * [mediaCommitted] means CastPlayer already took the new item — previous episode
 * is gone, so keep is false.
 */
internal fun castKeepPlayingAfterDrop(
    settledTicket: Int,
    abortedTicket: Int,
    playingItem: CastItemKey?,
    mediaCommitted: Boolean = false,
): Boolean = !mediaCommitted &&
    playingItem != null &&
    settledTicket != 0 &&
    settledTicket != abortedTicket

/** Join/adopt keys off loadedItem — restore the settled episode after a keep. */
internal fun castLoadedAfterKeep(
    keep: Boolean,
    playingItem: CastItemKey?,
): CastItemKey? = if (keep) playingItem else null

/** Late keep-path publish must not overwrite a newer load's relay allowlist. */
internal fun castRelayRestoreMayPublish(
    restoreEpoch: Int,
    currentEpoch: Int,
    expectedSettled: Int,
    settledTicket: Int,
    activeLoadTicket: Int,
    hasPlayingItem: Boolean,
): Boolean = restoreEpoch == currentEpoch &&
    expectedSettled != 0 &&
    expectedSettled == settledTicket &&
    activeLoadTicket == 0 &&
    hasPlayingItem

/** Check before prepare — cancelled epochs must not mutate the live relay. */
internal fun castRelayRestoreMayPrepare(
    restoreEpoch: Int,
    currentEpoch: Int,
    expectedSettled: Int,
    settledTicket: Int,
    activeLoadTicket: Int,
    closed: Boolean,
): Boolean = !closed &&
    castRelayRestoreMayPublish(
        restoreEpoch = restoreEpoch,
        currentEpoch = currentEpoch,
        expectedSettled = expectedSettled,
        settledTicket = settledTicket,
        activeLoadTicket = activeLoadTicket,
        hasPlayingItem = true,
    )

/** prepareClaim must still match after I/O — stopCasting bumps the epoch without waiting. */
internal fun castRelayPrepareStillOwns(claim: Int, prepareEpoch: Int, closed: Boolean): Boolean =
    !closed && claim == prepareEpoch

/** Warm cache hits only when the cast load URL is unchanged. */
internal fun castWarmMatches(warmUrl: String?, nextUrl: String): Boolean {
    if (warmUrl.isNullOrBlank() || nextUrl.isBlank()) return false
    return warmUrl == nextUrl
}

/**
 * Connecting warm + mid-cast Sources/Quality switch + Race STANDBY must
 * coexist — a one-slot cache lets standby overwrite the switch master (TV
 * blackout) or the reverse (stall still cold-prepares). Cap keeps memory
 * bounded across rapid glass taps.
 */
internal const val CAST_WARM_SLOT_CAP = 3

/** MRU insert by URL — same URL replaces in place; cap drops the oldest. */
internal fun <T> castWarmSlotPut(
    slots: List<T>,
    entry: T,
    urlOf: (T) -> String,
    cap: Int = CAST_WARM_SLOT_CAP,
): List<T> {
    val url = urlOf(entry).trim()
    if (url.isEmpty()) return slots
    val without = slots.filterNot { castWarmMatches(urlOf(it), url) }
    return (listOf(entry) + without).take(cap.coerceAtLeast(1))
}

internal fun <T> castWarmSlotFind(
    slots: List<T>,
    url: String,
    urlOf: (T) -> String,
    usable: (T) -> Boolean = { true },
): T? = slots.firstOrNull { castWarmMatches(urlOf(it), url) && usable(it) }

/** Helper-side warm identity map (URL → heightKey) with the same MRU/cap rules. */
internal fun castWarmKeyPut(
    keys: Map<String, Int>,
    url: String,
    heightKey: Int,
    cap: Int = CAST_WARM_SLOT_CAP,
): Map<String, Int> {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return keys
    val without = keys.filterKeys { !castWarmMatches(it, trimmed) }
    return (linkedMapOf(trimmed to heightKey) + without)
        .entries
        .take(cap.coerceAtLeast(1))
        .associate { it.key to it.value }
}

internal fun castWarmKeyMatches(
    keys: Map<String, Int>,
    url: String,
    maxHeight: Int?,
): Boolean {
    val height = castWarmHeightKey(maxHeight)
    val hit = keys.entries.firstOrNull { castWarmMatches(it.key, url) } ?: return false
    return hit.value == height
}

/** Drop a URL from the helper warm-key map (relay body aged out). */
internal fun castWarmKeyDrop(
    keys: Map<String, Int>,
    url: String,
): Map<String, Int> {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return keys
    return keys.filterKeys { !castWarmMatches(it, trimmed) }
}

/**
 * STANDBY / N+1 prefetch stamps [castWarmHeightKey] under the live relay
 * ceiling — same network ∩ path ladder as [castEffectiveMaxHeight], including
 * mid-hold Wi‑Fi return while Cap/Soft/Climb owns the phone track selector.
 * Pass the standby/next mirror URL so weak SoftReplace leads warm under the
 * path ceiling the TV will actually SoftReplace with.
 */
internal fun castPrefetchMaxHeight(
    selectedHeight: Int?,
    network: AbrNetworkClass,
    hostRttMs: Long? = null,
): Int? = castEffectiveMaxHeight(
    selectedHeight = selectedHeight,
    network = network,
    hostRttMs = hostRttMs,
)

/**
 * When the settled relay reclamps (LTE cap → Wi‑Fi uncapped), retag helper
 * warm keys so [castWarmKeyMatches] agrees with the lifted ceiling without
 * a cold CDN master trip. SoftReplace path-ceiling drops use
 * [castWarmKeysRetagUrl] instead (URL-scoped, tighter rank only).
 */
internal fun castWarmKeysRetag(
    keys: Map<String, Int>,
    fromHeightKey: Int,
    toHeightKey: Int,
): Map<String, Int> {
    if (fromHeightKey == toHeightKey) return keys
    return keys.mapValues { (_, key) -> if (key == fromHeightKey) toHeightKey else key }
}

/** Lookup the helper warm height key for [url], or null when absent. */
internal fun castWarmKeyHeight(
    keys: Map<String, Int>,
    url: String,
): Int? = keys.entries.firstOrNull { castWarmMatches(it.key, url) }?.value

/**
 * SoftReplace path-ceiling drop — retag one warm URL under the tighter height
 * so prepare-hit still matches. Preserves the slot URL string (MRU-touch via
 * [castWarmKeyPut]); sibling hosts keep their own path keys.
 */
internal fun castWarmKeysRetagUrl(
    keys: Map<String, Int>,
    url: String,
    toHeightKey: Int,
): Map<String, Int> {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return keys
    val hit = keys.entries.firstOrNull { castWarmMatches(it.key, trimmed) } ?: return keys
    if (hit.value == toHeightKey) return keys
    return castWarmKeyPut(keys, hit.key, toHeightKey)
}

/**
 * SoftReplace onto a weaker RTT host clamps under a tighter path ceiling.
 * Raw warm masters are uncapped ([CastRelay] presentPlaylist caps at prepare),
 * so a 1080 / Auto warm may retag down to 480 without a cold CDN reprepare.
 * Lifts stay on the existing relay-reclamp / prefetch path.
 */
internal fun castWarmKeysShouldRetagOnPathCeilingDrop(
    fromHeightKey: Int,
    toHeightKey: Int,
): Boolean {
    if (fromHeightKey == toHeightKey) return false
    val fromRank = castRelayCeilingRank(fromHeightKey.takeIf { it > 0 })
    val toRank = castRelayCeilingRank(toHeightKey.takeIf { it > 0 })
    return toRank < fromRank
}

/**
 * Exact warm-key hit, or SoftReplace path-drop retaggable (higher headroom
 * stamped key → tighter SoftReplace ceiling). Body confirmation is separate.
 */
internal fun castWarmKeyMatchesAllowingPathDrop(
    keys: Map<String, Int>,
    url: String,
    maxHeight: Int?,
): Boolean {
    if (castWarmKeyMatches(keys, url, maxHeight)) return true
    val existing = castWarmKeyHeight(keys, url) ?: return false
    return castWarmKeysShouldRetagOnPathCeilingDrop(
        fromHeightKey = existing,
        toHeightKey = castWarmHeightKey(maxHeight),
    )
}

/** Mirror relay reclamp onto prefetch warm keys during AbrFailover hold. */
internal fun castWarmKeysShouldRetagOnRelayReclamp(
    loadedRelayKey: Int,
    nextRelayKey: Int,
    nextRelayRank: Int,
    loadedRelayRank: Int,
    phase: AbrFailoverPhase,
): Boolean = castMidCastShouldReclampRelayNotReload(
    phase = phase,
    loadedRelayKey = loadedRelayKey,
    nextRelayKey = nextRelayKey,
    nextRelayRank = nextRelayRank,
    loadedRelayRank = loadedRelayRank,
    chipUnchanged = true,
)

/**
 * Helper [warmKeys] alone are not enough — the relay slot body must still
 * be present. Keys-hit without body is a false warm (force CDN refetch).
 */
internal fun castWarmHitConfirmed(keysHit: Boolean, bodyPresent: Boolean): Boolean =
    keysHit && bodyPresent

/** Quality ceiling key — 0 means Auto / uncapped. */
internal fun castWarmHeightKey(maxHeight: Int?): Int =
    maxHeight?.takeIf { it > 0 } ?: 0

/**
 * Warm playlist cache identity — URL + Quality chip ceiling. A 720p warm
 * must not be reused for Auto (and the reverse).
 */
internal fun castWarmPlaylistKey(url: String, maxHeight: Int?): String {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return ""
    return "$trimmed#${castWarmHeightKey(maxHeight)}"
}

internal fun castWarmPlaylistMatches(
    cachedUrl: String?,
    cachedHeightKey: Int,
    nextUrl: String,
    nextHeight: Int?,
): Boolean {
    if (!castWarmMatches(cachedUrl, nextUrl)) return false
    return cachedHeightKey == castWarmHeightKey(nextHeight)
}

/**
 * Warm may [CastRelay.bindTransport] only when it cannot stomp a live settled
 * episode's unwrap factories. A pending switch after a failed follow-up must
 * wait for [CastSessionHelper.load] → prepare under [prepareGate].
 *
 * [settledUrl] is authoritative even when [casting] still reads false (IO thread
 * vs [settleReady] / stop teardown ordering). [casting] with a blank settled
 * URL covers the [settleReady] window that flips casting before writing settled.
 */
internal fun castWarmMayBind(
    casting: Boolean,
    settledUrl: String?,
    nextUrl: String,
    loadInFlight: Boolean,
): Boolean {
    if (nextUrl.isBlank()) return false
    if (loadInFlight) return false
    if (!settledUrl.isNullOrBlank()) {
        return castWarmMatches(settledUrl, nextUrl)
    }
    // settleReady sets casting before settledSource — refuse until settled lands.
    if (casting) return false
    return true
}

/**
 * Mid-cast Sources / Quality / Sub·Dub prefetch may download (or height-retag)
 * the next master into the warm cache on an ephemeral OkHttp stack — never
 * [CastRelay.bindTransport]. Same URL is allowed while settled so a Quality
 * ceiling change retags the warm slot without stomping live maxVideoHeight /
 * audioLanguage on the TV stream.
 */
internal fun castWarmMayPrefetch(
    settledUrl: String?,
    nextUrl: String,
    loadInFlight: Boolean,
): Boolean {
    if (nextUrl.isBlank()) return false
    if (loadInFlight) return false
    // Connecting (no settled) stays on warmForCast / bindTransport.
    if (settledUrl.isNullOrBlank()) return false
    return true
}

/**
 * Race-dock STANDBY · ms is armed for the phone — also warm the cast playlist
 * cache so a TV stall swap does not cold-prepare the standby master.
 * Same-URL standby is a no-op (LEAD already warm).
 */
internal fun castStandbyPrefetchAllowed(
    casting: Boolean,
    settledUrl: String?,
    standbyUrl: String?,
    loadInFlight: Boolean,
): Boolean {
    if (!casting) return false
    val next = standbyUrl.orEmpty()
    if (next.isBlank()) return false
    // Standby must be a different host — same URL is not a failover warm.
    if (castWarmMatches(settledUrl, next)) return false
    return castWarmMayPrefetch(
        settledUrl = settledUrl,
        nextUrl = next,
        loadInFlight = loadInFlight,
    )
}

/**
 * Free MRU slots left under [CAST_WARM_SLOT_CAP] for sibling Sources warms.
 * [reserved] holds a seat for Race STANDBY that has not [rememberWarm]'d yet
 * so sibling fill cannot age the standby master out of the 3-slot MRU.
 */
internal fun castSiblingWarmSlotsFree(
    warmKeyCount: Int,
    reserved: Int = 0,
    cap: Int = CAST_WARM_SLOT_CAP,
): Int = (
    cap.coerceAtLeast(0) -
        warmKeyCount.coerceAtLeast(0) -
        reserved.coerceAtLeast(0)
    ).coerceAtLeast(0)

/**
 * Reserve one warm slot when Race STANDBY is armed but not yet in the helper
 * keys — LEAD + STANDBY must coexist; siblings only take leftovers.
 */
internal fun castSiblingWarmStandbyReserve(
    standbyUrl: String?,
    settledUrl: String?,
    standbyAlreadyWarm: Boolean,
): Int {
    if (standbyUrl.isNullOrBlank()) return 0
    if (castWarmMatches(settledUrl, standbyUrl)) return 0
    if (standbyAlreadyWarm) return 0
    return 1
}

/**
 * Mid-cast sibling warm may fill free slots when a settled episode is on the
 * TV and no load is in flight. Connecting / in-flight leave slots alone.
 */
internal fun castSiblingWarmAllowed(
    casting: Boolean,
    settledUrl: String?,
    loadInFlight: Boolean,
    freeSlots: Int,
): Boolean {
    if (!casting) return false
    if (loadInFlight) return false
    if (settledUrl.isNullOrBlank()) return false
    return freeSlots > 0
}

/**
 * After the 350ms yield, poll while a mid-cast Quality/Sources load owns
 * prepareGate. Aborting on the first in-flight sample left leftover slots
 * empty forever (sibling keys omit selectedVideoId / source.url).
 */
internal const val CAST_SIBLING_WARM_LOAD_POLL_MS = 250L
internal const val CAST_SIBLING_WARM_LOAD_MAX_POLLS = 40

internal fun castSiblingWarmLoadPollBudget(
    maxPolls: Int = CAST_SIBLING_WARM_LOAD_MAX_POLLS,
): Int = maxPolls.coerceAtLeast(0)

/**
 * Race-ordered playlist indices to ephemeral-warm into free cast slots.
 * Playing index and [settledUrl] are skipped; [alreadyWarm] URLs are skipped.
 * Higher [scoreOf] rises first so Sources LEAD mirrors land before cold ones.
 */
internal fun castSiblingWarmIndices(
    count: Int,
    playingIndex: Int,
    settledUrl: String?,
    urlOf: (Int) -> String,
    alreadyWarm: (String) -> Boolean,
    scoreOf: (Int) -> Int,
    limit: Int,
): List<Int> {
    if (limit <= 0 || count <= 0) return emptyList()
    val candidates = (0 until count)
        .filter { it != playingIndex }
        .sortedByDescending(scoreOf)
    val out = ArrayList<Int>(limit.coerceAtMost(count))
    for (index in candidates) {
        if (out.size >= limit) break
        val url = urlOf(index).trim()
        if (url.isEmpty()) continue
        if (castWarmMatches(settledUrl, url)) continue
        if (alreadyWarm(url)) continue
        out += index
    }
    return out
}

/**
 * Phone already raced episode N+1 into [PlayableWarmCache] at ~42% — also warm
 * that master into the cast playlist cache so credits autoplay does not
 * cold-prepare on the TV critical path.
 */
internal fun castNextEpisodePrefetchAllowed(
    casting: Boolean,
    settledUrl: String?,
    nextUrl: String?,
    loadInFlight: Boolean,
): Boolean {
    if (!casting) return false
    val next = nextUrl.orEmpty()
    if (next.isBlank()) return false
    // Next-ep warm must be a different master — same URL is already settled.
    // (castWarmMayPrefetch allows same-URL for Quality retag; credits must not.)
    if (castWarmMatches(settledUrl, next)) return false
    return castWarmMayPrefetch(
        settledUrl = settledUrl,
        nextUrl = next,
        loadInFlight = loadInFlight,
    )
}

/**
 * Lead URL from a next-episode warm peek that is safe to prefetch under the
 * settled cast item. Same URL as settled is Connecting/load territory.
 */
internal fun castNextEpisodeWarmLead(
    peeked: List<PlayableSource>?,
    settledUrl: String?,
): PlayableSource? {
    val lead = peeked?.firstOrNull() ?: return null
    if (lead.url.isBlank()) return null
    if (!settledUrl.isNullOrBlank() && castWarmMatches(settledUrl, lead.url)) return null
    return lead
}

/**
 * Theater status while Cast is connecting — surface warm work so the gap
 * before the TV starts is not a frozen "Connecting…" spinner.
 */
internal fun castTheaterWarmHint(
    pending: Boolean,
    connecting: Boolean,
    warmReady: Boolean,
): String? = when {
    !pending -> null
    warmReady -> "Starting on your TV…"
    connecting -> "Warming stream…"
    else -> "Connecting to your TV"
}

/** Mid-cast Sources / Quality reload — same copy, different gate. */
internal fun castTheaterSwitchHint(warming: Boolean, ready: Boolean): String? = when {
    ready -> "Starting on your TV…"
    warming -> "Warming stream…"
    else -> null
}

/**
 * Ready-session first attach skips the Connecting warm LE ([castPending]
 * clears before load). Warm the Quality-capped master before prepare unless
 * join-live adopted the TV item or Connecting already confirmed a warm hit.
 */
internal fun castFirstAttachShouldWarm(
    joinLiveAdopt: Boolean,
    warmConfirmed: Boolean,
): Boolean {
    if (joinLiveAdopt) return false
    return !warmConfirmed
}

/**
 * Drop a stale warm-then-load after a newer [loadOntoCast] captured a fresher
 * playhead (history resume) while CDN I/O was still in flight.
 */
internal fun castAttachLoadStillCurrent(ticket: Int, current: Int): Boolean =
    ticket == current

/**
 * A discarded prepare may have reopened the socket after [CastRelay.stop].
 * Tear down only when closed, or when our claim is stale and no newer load
 * owns the relay. A follow-up [CastSessionHelper.load] bumps prepareEpoch and
 * sets activeLoadTicket — stopping then kills its live server (publish does
 * not restart it).
 */
internal fun castRelayDiscardShouldStop(
    claim: Int,
    prepareEpoch: Int,
    closed: Boolean,
    activeLoadTicket: Int,
): Boolean {
    if (closed) return true
    if (claim == prepareEpoch) return false
    return activeLoadTicket == 0
}

/** The playback service, not the player, hears session end and item end. */
internal interface CastServiceWatch {
    fun onSessionEnded()
    fun onItemFinished()
    /** Settled item died mid-stream — browse-away SoftReplace may catch this. */
    fun onItemFailed(message: String) {}
}

/** Screen callbacks for one load. Clearing the token drops them after the screen is gone. */
internal class CastLoadHooks(
    private val onReady: () -> Unit,
    private val onError: (String) -> Unit,
) {
    fun ready() = onReady()
    fun failed(message: String) = onError(message)
}
