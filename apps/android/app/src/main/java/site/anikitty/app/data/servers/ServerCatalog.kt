// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import site.anikitty.app.data.anifuse.AnifuseApiStore
import site.anikitty.app.data.anifuse.AnifuseFeedCache
import site.anikitty.app.data.extensions.ExtensionInstaller
import site.anikitty.app.data.extensions.ExtensionManifest
import site.anikitty.app.data.extensions.ExtensionRepository
import site.anikitty.app.data.extensions.ExtensionStoreClient
import site.anikitty.app.data.extensions.applySourceOrder
import site.anikitty.app.data.extensions.HttpExtensionResolver
import site.anikitty.app.data.diagnostics.AppLog
import site.anikitty.app.data.diagnostics.LogCategory
import site.anikitty.app.data.diagnostics.ProviderStats
import site.anikitty.app.data.extensions.isRetiredExtension
import site.anikitty.app.data.skip.AniSkipClient
import site.anikitty.app.data.skip.AniSkipStamp
import site.anikitty.app.data.skip.SkipTimes
import site.anikitty.app.data.extensions.StoreIndex
import site.anikitty.app.data.extensions.StoreInstall
import site.anikitty.app.data.extensions.StoreListing
import site.anikitty.app.data.extensions.prepareStoreInstall
import site.anikitty.app.data.net.runCatchingCancellable

/**
 * Stream sources = live on-device site scrapers (Anikoto, Gotaku, …) plus
 * any community HTTP extensions the user installs, with the hosted AniFuse
 * API as a last-seat parachute so a total on-device miss still plays.
 */
class ServerCatalog(
    context: Context,
    private val apiStore: AnifuseApiStore = AnifuseApiStore(context),
    database: site.anikitty.app.data.local.AppDatabase = site.anikitty.app.data.local.AppDatabase.create(context),
) {
    private val prefs = context.getSharedPreferences("anikitty_servers", Context.MODE_PRIVATE)
    private val providerHealth = AnifuseFeedCache(java.io.File(context.filesDir, "anifuse-cache"))

    init {
        val hostDir = java.io.File(context.filesDir, "playback-hosts")
        PlaybackHostHealth.attach(hostDir)
    }
    private val resolveCache = ResolveCache(context)
    private val episodeAffinity = EpisodeHostAffinity(context)
    private val liveSources = LiveSourceStore(context)
    private val episodeArtCatalog = EpisodeArtCatalog.shared(context)
    private val megaPlayCrypto = MegaPlayCrypto(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val aniSkip = AniSkipClient()
    val extensions = ExtensionRepository(
        context,
        database.extensionRecordDao(),
        database.sourceStateDao(),
        onSourceRevived = ::reviveProviderHealth,
    )
    val installer = ExtensionInstaller(extensions)
    val storeClient = ExtensionStoreClient()

    /** Shared with [AnimeNexusServer] resolve and mid-episode [NexusTokenRefresh]. */
    private val nexusHarvester = NexusWebTokenHarvester(context.applicationContext).also {
        NexusTokenRefresh.bind(it)
    }

    private val siteResolvers: List<StreamResolver> = listOf(
        // Order is the default racing order: anivault (strm.cx) answers by
        // AniList id, then the three long-standing sites, then miruro.
        AnivaultServer(cache = resolveCache),
        GotakuServer(cache = resolveCache),
        ReanimeServer(cache = resolveCache),
        AnikotoServer(cache = resolveCache, crypto = megaPlayCrypto),
        MiruroServer(
            cfClearance = AnipmWebCfBridge(context.applicationContext),
            pages = WebViewPageBridge(context.applicationContext),
        ),
        KaaServer(cache = resolveCache),
        AnimexServer(cache = resolveCache),
        XanimeServer(cache = resolveCache),
        AniPmServer(
            cache = resolveCache,
            cfClearance = AnipmWebCfBridge(context.applicationContext),
        ),
        GogoAnimeServer(cache = resolveCache),
        AnizoneServer(
            cache = resolveCache,
            pages = WebViewPageBridge(context.applicationContext),
        ),
        // ani.nz is an AniPM mirror domain, not a second site: the standalone
        // AniNzServer card is gone so the Store / Race dock show one AniPM only.
        AniwavesServer(cache = resolveCache, crypto = megaPlayCrypto),
        AnimeggServer(cache = resolveCache),
        AnisnatchServer(cache = resolveCache),
        AnigatoServer(cache = resolveCache),
        AniHostsServer(cache = resolveCache),
        OnekoServer(cache = resolveCache),
        AniRexServer(cache = resolveCache),
        AnimeHeavenServer(cache = resolveCache),
        TwoDHiveServer(cache = resolveCache),
        HinataTvServer(cache = resolveCache),
        MmaniServer(cache = resolveCache),
        AnilightServer(cache = resolveCache),
        PahenimeServer(cache = resolveCache),
        AnimetsuServer(cache = resolveCache),
        VoeServer(cache = resolveCache),
        MeguanimeServer(cache = resolveCache),
        ZanixServer(),
        AnimePaheServer(
            cache = resolveCache,
            cfClearance = AnipmWebCfBridge(context.applicationContext),
        ),
        AnvServer(cache = resolveCache),
        LunarxServer(
            cache = resolveCache,
            streams = WebViewStreamSniffer(context.applicationContext),
        ),
        UniqueStreamServer(cache = resolveCache),
        AnimeNexusServer(
            cache = resolveCache,
            tokenHarvester = nexusHarvester,
            fetchBridge = WebViewFetchBridge(
                context.applicationContext,
                timeoutMs = 3_500L,
            ),
        ),
    )
    private val bundled: List<StreamResolver> = siteResolvers

    /** Bundled site ids — live scrapers that ship with the APK. */
    val bundledSiteIds: Set<String> = bundled.map { it.server.id }.toSet()

    /** Full bundled site list (enabled or not) for Settings toggles. */
    val bundledServers: List<StreamServer> = bundled.map { it.server }

    /**
     * Nothing in the live site set is deprecated anymore.
     * Kept for store UI callers that still read the field.
     */
    val deprecatedBundledIds: Set<String> = emptySet()

    /** Optional hosted API id — kept for settings/migration only, not playback. */
    val anifuseExtensionId: String
        get() = ANIFUSE_EXTENSION_ID

    /** On-phone ids for the store UI. */
    val bundledIds: Set<String> = bundledSiteIds

    private val _resolvers = MutableStateFlow(buildResolvers(extensions.installed.value))
    val resolvers: StateFlow<List<StreamResolver>> = _resolvers.asStateFlow()

    private val _selectedId = MutableStateFlow(readSelectedId())
    val selectedId: StateFlow<String> = _selectedId.asStateFlow()

    val servers: List<StreamServer> get() = _resolvers.value.map { it.server }

    init {
        // Bundled live sites ship enabled. Installed community extensions are
        // enabled by default too; a toggle the user turned off now survives a
        // restart because the state lives in SQLite. Restored bundled ids
        // (e.g. ani.pm) must not stay disabled from an older cut.
        extensions.ensureEnabled(bundledSiteIds)
        scope.launch {
            combine(
                extensions.installed,
                extensions.disabled,
                apiStore.baseUrl,
                extensions.order,
            ) { installed, _, _, _ -> installed }.collect { installed ->
                _resolvers.value = buildResolvers(installed)
                ensureSelectionValid()
                leadWithUserOrder()
            }
        }
    }

    /**
     * Saves the user's lookup order (top is checked first). The sources page
     * calls this after every drag or move.
     */
    fun setSourceOrder(ids: List<String>) {
        extensions.setOrder(ids)
    }

    /**
     * Once the user has ordered sources, the top enabled one leads the lookup:
     * it becomes the selected provider and the rest follow in saved order.
     * Untouched installs keep the old selection rules.
     */
    private fun leadWithUserOrder() {
        if (!extensions.customOrder.value) return
        val lead = _resolvers.value
            .firstOrNull { it.server.id != ANIFUSE_EXTENSION_ID }
            ?.server?.id
            ?: return
        if (lead != _selectedId.value) select(lead)
    }

    fun select(id: String) {
        val clean = id.trim()
        if (clean.isEmpty()) return
        prefs.edit().putString(KEY_SELECTED, clean).apply()
        _selectedId.update { clean }
    }

    /**
     * AniSkip openings and endings for this MAL episode. The player lines
     * them up with the stream that is playing.
     */
    suspend fun aniSkipStamps(malId: Int, episode: Int): List<AniSkipStamp> =
        aniSkip.load(malId, episode)

    /**
     * Intro and credits published on Anikoto's own episode page.
     */
    suspend fun anikotoSkipTimes(
        anilistId: Int,
        episode: Int,
        titleHint: String?,
    ): SkipTimes {
        val anikoto = bundled.filterIsInstance<AnikotoServer>().firstOrNull()
            ?: return SkipTimes()
        return anikoto.loadSkipTimes(anilistId, episode, titleHint)
    }

    /** Latest Sub/Dub cards scraped from Anikoto's home widgets. */
    suspend fun anikotoLatestUpdates(kind: String = "all"): List<AnikotoLatestItem> {
        val anikoto = bundled.filterIsInstance<AnikotoServer>().firstOrNull()
            ?: return emptyList()
        return anikoto.latestUpdates(kind)
    }

    /**
     * Per-episode Sub/Dub map from the selected community extension, when it
     * declares `availability`. Null for on-device sources and for a failed call.
     */
    internal suspend fun extensionEpisodeAvailability(
        anilistId: Int,
        titleHint: String?,
    ): AnipmEpisodeAvailability? {
        val http = runCatching { selectedResolver() }.getOrNull() as? HttpExtensionResolver
            ?: return null
        if (!http.supportsAvailability()) return null
        return runCatching { http.availability(anilistId, titleHint) }.getOrNull()
    }

    /**
     * When the pinned extension can resolve several episodes at once, fill the
     * next episode's warm cache in the same call. Null means the caller should
     * keep the normal race. An empty list is a real miss from that extension.
     */
    suspend fun resolvePinnedBatch(
        anilistId: Int,
        episode: Int,
        audio: String,
        titleHint: String?,
    ): List<PlayableSource>? {
        val http = runCatching { selectedResolver() }.getOrNull() as? HttpExtensionResolver
            ?: return null
        if (!http.supportsBatch()) return null
        if (http.server.id != _selectedId.value) return null
        val pages = runCatching {
            http.resolveBatch(anilistId, listOf(episode, episode + 1), audio, titleHint)
        }.getOrNull() ?: return null
        val ahead = pages[episode + 1].orEmpty()
        if (ahead.isNotEmpty()) {
            PlayableWarmCache.put(anilistId, episode + 1, audio, ahead)
        }
        return pages[episode].orEmpty()
    }

    /** True Sub/Dub episode counts hosted on Anikoto for one title. */
    suspend fun anikotoAudioAvailability(
        anilistId: Int,
        titleHint: String?,
    ): AnikotoAudioAvailability? {
        val anikoto = bundled.filterIsInstance<AnikotoServer>().firstOrNull()
            ?: return null
        return anikoto.audioAvailability(anilistId, titleHint)
    }

    /**
     * Per-episode stills scraped from live sites (AniGato) and AniZip.
     * Used by the episode selector / details so thumbs are real frames,
     * not the series poster.
     */
    suspend fun episodeArt(anilistId: Int): Map<Int, SiteEpisodeArt> =
        withContext(Dispatchers.IO) { episodeArtCatalog.load(anilistId) }

    fun selectedResolver(): StreamResolver {
        val list = _resolvers.value
        return list.firstOrNull { it.server.id == _selectedId.value }
            ?: list.firstOrNull()
            ?: error("No stream extensions installed")
    }

    /**
     * Instant reopen: memory live/next lanes first, then the disk-backed copy
     * that survives process death. Empty means the caller should race CDNs.
     */
    suspend fun takeProbedLive(
        anilistId: Int,
        episode: Int,
        audio: String,
    ): List<PlayableSource> {
        val wanted = selectedResolver().server
        val wantedAudio = requestedAudioLanguage(audio)
        return takeProbedWarm(
            anilistId = anilistId,
            episode = episode,
            audio = audio,
            diskRecall = { liveSources.recall(anilistId, episode, audio) },
            onDiskMiss = { liveSources.forget(anilistId, episode, audio) },
        ).filter { source ->
            // A warm source from a previously selected site or the other audio
            // track must not override what the viewer picked.
            val name = source.serverName
            val providerOk = !name.isNullOrBlank() &&
                (name.equals(wanted.name, ignoreCase = true) ||
                    name.equals(wanted.id, ignoreCase = true))
            val audioOk = source.audioLanguage.isNullOrBlank() ||
                source.audioLanguage.equals(wantedAudio, ignoreCase = true)
            providerOk && audioOk
        }
    }

    /**
     * Probed runner-up for the playing episode — memory shadow/standby, then
     * disk. Seeds [PlayerScreen] after an OS kill so mid-play CDN death
     * still hits swapToShadow.
     */
    suspend fun takeProbedShadow(
        anilistId: Int,
        episode: Int,
        audio: String,
    ): List<PlayableSource> = site.anikitty.app.data.servers.takeProbedShadow(
        anilistId = anilistId,
        episode = episode,
        audio = audio,
        // Probe each disk lane independently — a dead shadow must not wipe standby.
        diskLanes = listOf(
            DiskLaneRecall(
                recall = {
                    liveSources.recall(
                        anilistId,
                        episode,
                        audio,
                        PlayableWarmCache.LANE_SHADOW,
                    )
                },
                onMiss = {
                    liveSources.forget(
                        anilistId,
                        episode,
                        audio,
                        PlayableWarmCache.LANE_SHADOW,
                    )
                },
            ),
            DiskLaneRecall(
                recall = {
                    liveSources.recall(
                        anilistId,
                        episode,
                        audio,
                        PlayableWarmCache.LANE_STANDBY,
                    )
                },
                onMiss = {
                    liveSources.forget(
                        anilistId,
                        episode,
                        audio,
                        PlayableWarmCache.LANE_STANDBY,
                    )
                },
            ),
        ),
    )

    /** Persist a probed shadow/standby lane across process death. */
    fun rememberLane(
        anilistId: Int,
        episode: Int,
        audio: String,
        sources: List<PlayableSource>,
        lane: String,
    ) {
        liveSources.remember(anilistId, episode, audio, sources, lane = lane)
    }

    /** AniList frontier jumped — drop every disk live/shadow recall for this title. */
    fun forgetLiveTitle(anilistId: Int) {
        liveSources.forgetTitle(anilistId)
    }

    /**
     * Resolve using the selected installed provider first, then automatically
     * try every other **enabled** provider until one returns sources.
     * A fallback plays this episode only. The provider the user picked stays selected.
     */
    suspend fun resolveWithFailover(
        anilistId: Int,
        episode: Int,
        audio: String = "sub",
        titleHint: String? = null,
        onAttempt: ((serverName: String, index: Int, total: Int) -> Unit)? = null,
        avoidHost: String? = null,
        warmLead: Boolean = false,
    ): ResolveFailoverResult {
        val list = _resolvers.value
        if (list.isEmpty()) error("No stream extensions installed")
        val preferredId = _selectedId.value
        val down = downProviderNames()
        val baseOrder = buildList {
            list.firstOrNull { it.server.id == preferredId }?.let { add(it) }
            list.filterNot { it.server.id == preferredId }.forEach { add(it) }
        }
        val sunk = sinkUnhealthy(
            ordered = baseOrder,
            down = down,
            id = { it.server.id },
            name = { it.server.name },
        )
        // Preferred stays first. Affinity for this episode rides second. Everyone
        // else is ordered by recent CDN health so the parallel window burns on
        // hosts that just played.
        val affinity = episodeAffinity.recall(anilistId, episode, audio)
        // The user's saved order is the priority order: skip the score re-sort and
        // the affinity boost, keep only "known-down sources go last" (sinkUnhealthy).
        val userOrdered = extensions.customOrder.value
        val boosted = if (userOrdered) {
            sunk
        } else {
            boostAffinityProvider(sunk, affinity?.providerId) { it.server.id }
        }
        val ordered = if (userOrdered) boosted else preferHealthyHosts(boosted) { resolver ->
            val hostScore = PlaybackHostHealth.scoreProvider(
                providerId = resolver.server.id,
                siteUrl = resolver.server.siteUrl,
            )
            val affinityHostBoost =
                if (affinity != null &&
                    resolver.server.id.equals(affinity.providerId, true) &&
                    affinity.host.isNotBlank()
                ) {
                    PlaybackHostHealth.score(affinity.host).coerceAtLeast(0)
                } else {
                    0
                }
            val affinityBoost =
                if (affinity != null && resolver.server.id.equals(affinity.providerId, true)) 250 else 0
            hostScore + affinityHostBoost + affinityBoost +
                ProviderStats.score(resolver.server.name)
        }
        val errors = java.util.Collections.synchronizedList(ArrayList<String>())
        val showLabel = titleHint?.trim()?.take(48)?.takeIf { it.isNotEmpty() }
        val preferred = ordered.first()
        val preferredCold = preferred.server.id.lowercase() in down ||
            preferred.server.name.trim().lowercase() in down
        // A selected provider is a pin, not just a suggestion: it starts first
        // and keeps a head start before anyone else joins. A provider already
        // marked down is the one exception — it still leads the order, but it
        // no longer holds the episode for a full timeout; the parallel window
        // opens around it.
        val pinnedToSelection = avoidHost.isNullOrBlank() &&
            preferredId.isNotBlank() &&
            preferred.server.id.equals(preferredId, ignoreCase = true) &&
            !preferredCold
        // Warm next-ep leads open the full pack with no head-start delay.
        val headStartMs = resolveHeadStartMs(
            anyDown = down.isNotEmpty(),
            preferredCold = preferredCold,
            warmLead = warmLead,
        )
        // The pin races the top few sources behind it instead of resolving in
        // strict order: a slow pin no longer gates the episode on its own
        // timeout. The first source with a playable stream wins and the other
        // racers are cancelled; the ordered list behind the window is still the
        // failover walk, so a full miss fails exactly as it did before.
        val raced = raceHeadStart(
            count = ordered.size,
            parallel = if (pinnedToSelection) {
                pinnedRaceParallel(ordered.size)
            } else {
                resolveParallel(ordered.size, warmLead)
            },
            headStartMs = if (pinnedToSelection) {
                pinnedRaceHeadStartMs(preferredCold = preferredCold, warmLead = warmLead)
            } else {
                headStartMs
            },
            timeoutMs = RESOLVE_TIMEOUT_MS,
        ) { index ->
            val resolver = ordered[index]
            onAttempt?.invoke(resolver.server.name, index, ordered.size)
            val startedAt = android.os.SystemClock.elapsedRealtime()
            val sources = try {
                if (coldHttpStillDown(resolver, down)) {
                    errors += "${resolver.server.name}: still down"
                    null
                } else {
                var attempt = resolver.resolve(anilistId, episode, audio, titleHint)
                // One quiet retry for transient transport misses. A real
                // "not on this site" stays a miss so the race can move on.
                if (attempt.isEmpty() && pinnedToSelection) {
                    delay(220)
                    attempt = resolver.resolve(anilistId, episode, audio, titleHint)
                }
                attempt
                }
            } catch (err: Exception) {
                if (err is CancellationException) throw err
                val retried = if (err !is IllegalStateException) {
                    runCatchingCancellable {
                        delay(220)
                        resolver.resolve(anilistId, episode, audio, titleHint)
                    }.getOrNull()
                } else {
                    null
                }
                if (!retried.isNullOrEmpty()) {
                    retried
                } else {
                    val msg = err.message?.takeIf { it.isNotBlank() } ?: err::class.java.simpleName
                    errors += "${resolver.server.name}: $msg"
                    val failedMs =
                        (android.os.SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
                    ProviderStats.attempt(resolver.server.name, win = false, ms = failedMs, error = msg)
                    // A provider saying "no episode" is normal, not a crash: keep the
                    // row short. Real transport failures keep their frames.
                    val expectedMiss = err is IllegalStateException
                    AppLog.warn(
                        LogCategory.SOURCES,
                        "${resolver.server.name} failed E$episode${showLabel?.let { " · $it" } ?: ""} " +
                            "after ${failedMs}ms: $msg",
                        if (expectedMiss) null else err,
                    )
                    rememberProviderDown(resolver, msg)
                    // A site that could not be reached proves nothing about the
                    // episode; "does not have this episode" does.
                    EpisodeSourceAvailability.note(
                        anilistId = anilistId,
                        episode = episode,
                        serverId = resolver.server.id,
                        hasEpisode = if (isHardProviderFailure(msg)) null else false,
                    )
                    null
                }
            }
            val resolveMs = (android.os.SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
            when {
                sources.isNullOrEmpty() -> {
                    if (sources != null) {
                        // Soft miss — do not pulse the provider down for one empty title.
                        errors += "${resolver.server.name}: empty sources"
                        ProviderStats.attempt(
                            resolver.server.name,
                            win = false,
                            ms = resolveMs,
                            error = "empty sources",
                        )
                        AppLog.info(
                            LogCategory.SOURCES,
                            "${resolver.server.name} returned no sources for E$episode",
                        )
                        EpisodeSourceAvailability.note(
                            anilistId = anilistId,
                            episode = episode,
                            serverId = resolver.server.id,
                            hasEpisode = false,
                        )
                    }
                    null
                }
                else -> {
                    val named = ladderFailoverOrder(
                        namedByServer(playbackAudioLanguage(sources, audio), resolver.server.name),
                    )
                    val accepted = sourcesAvoidingHost(named, avoidHost)
                    if (accepted.isEmpty()) {
                        errors += "${resolver.server.name}: same host"
                        ProviderStats.attempt(
                            resolver.server.name,
                            win = false,
                            ms = resolveMs,
                            error = "same host",
                        )
                        AppLog.info(
                            LogCategory.SOURCES,
                            "${resolver.server.name} only offered the failing host (E$episode)",
                        )
                        // It did answer with files for this episode — only the
                        // host we are avoiding was unusable.
                        EpisodeSourceAvailability.note(
                            anilistId = anilistId,
                            episode = episode,
                            serverId = resolver.server.id,
                            hasEpisode = true,
                        )
                        null
                    } else {
                        ProviderStats.attempt(resolver.server.name, win = true, ms = resolveMs)
                        AppLog.info(
                            LogCategory.SOURCES,
                            "${resolver.server.name} won E$episode" +
                                (showLabel?.let { " · $it" } ?: "") +
                                " in ${resolveMs}ms " +
                                "(${accepted.size} source${if (accepted.size == 1) "" else "s"})",
                        )
                        EpisodeSourceAvailability.note(
                            anilistId = anilistId,
                            episode = episode,
                            serverId = resolver.server.id,
                            hasEpisode = true,
                        )
                        Triple(resolver, accepted, resolveMs)
                    }
                }
            }
        }
        if (raced != null) {
            val (resolver, sources, resolveMs) = raced.second
            rememberProviderUp(resolver)
            val leadHost = playableHost(sources.firstOrNull()?.url.orEmpty())
            if (leadHost.isNotEmpty()) {
                PlaybackHostHealth.note(leadHost, ok = true, latencyMs = resolveMs)
                PlaybackHostHealth.noteProviderCdn(resolver.server.id, leadHost)
                // Prefer the lead CDN so Race dock LEAD · ms is a live HEAD sample.
                HostHealthProbe.kickRemembered(
                    preferredHost = leadHost,
                    seedHosts = affinitySeedHosts(),
                    seedProviders = affinitySeedProviders(),
                )
            }
            // Shadow / credits races pass avoidHost — never overwrite the playing live lane.
            val primaryRace = avoidHost.isNullOrBlank()
            if (primaryRace) {
                if (leadHost.isNotEmpty()) {
                    episodeAffinity.remember(
                        anilistId = anilistId,
                        episode = episode,
                        audio = audio,
                        providerId = resolver.server.id,
                        host = leadHost,
                    )
                }
                // Survive process death: next Play probes this before any race.
                PlayableWarmCache.put(
                    anilistId = anilistId,
                    episode = episode,
                    audio = audio,
                    sources = sources,
                    lane = PlayableWarmCache.LANE_LIVE,
                )
                liveSources.remember(anilistId, episode, audio, sources)
            }
            val usedFallback = resolver.server.id != preferredId
            // The pinned provider keeps its pin, so a fallback is silent from
            // the reader's side. Remember it for the title page to warn about.
            if (primaryRace && preferredId.isNotBlank()) {
                val pinnedName = list
                    .firstOrNull { it.server.id.equals(preferredId, ignoreCase = true) }
                    ?.server
                    ?.name
                if (pinnedName != null) {
                    if (usedFallback) {
                        PinnedSourceFallback.note(
                            anilistId = anilistId,
                            episode = episode,
                            pinned = pinnedName,
                            used = resolver.server.name,
                        )
                    } else {
                        PinnedSourceFallback.clear(anilistId)
                    }
                }
            }
            return ResolveFailoverResult(
                sources = sources,
                server = resolver.server,
                usedFallback = usedFallback,
                attempted = errors + "${resolver.server.name}: ok",
            )
        }
        AppLog.error(
            LogCategory.SOURCES,
            "All providers failed for AniList $anilistId E$episode ($audio)" +
                (showLabel?.let { " · $it" } ?: "") + ": " +
                errors.joinToString(" · "),
        )
        error(
            buildString {
                append("All installed providers failed")
                if (errors.isNotEmpty()) {
                    append(" — ")
                    append(errors.joinToString(" · "))
                }
            },
        )
    }

    /**
     * Which installed sources have this episode, from what the app already
     * knows: the last race's answers ([EpisodeSourceAvailability]), the ani.pm
     * core JSON's per-episode Sub/Dub rows ([AnipmAvailability]) and any
     * provider episode list sitting in [ResolveCache].
     *
     * Nothing is resolved here — a source that was never asked comes back
     * unknown rather than "no episode".
     */
    suspend fun episodeSourceAvailability(
        anilistId: Int,
        episode: Int,
    ): List<SourceEpisodeAvailability> {
        if (anilistId <= 0 || episode <= 0) return emptyList()
        val list = _resolvers.value
        if (list.isEmpty()) return emptyList()
        val anipm = runCatchingCancellable { AnipmAvailability.load(anilistId) }.getOrNull()
        return withContext(Dispatchers.IO) {
            list.map { resolver ->
                val id = resolver.server.id
                val name = resolver.server.name
                val noted = EpisodeSourceAvailability.recall(anilistId, episode, id)
                val cached = resolveCache.getShow(id, anilistId)?.let { show ->
                    resolveCache.getEpisodes(id, show.siteId)?.firstOrNull { it.number == episode }
                }
                val anipmRow = if (isAnipmAlias(id, name, resolver.server.siteUrl)) {
                    anipm?.episodes?.get(episode)
                } else {
                    null
                }
                SourceEpisodeAvailability(
                    serverId = id,
                    serverName = name,
                    hasEpisode = when {
                        noted != null -> noted
                        cached != null -> true
                        anipmRow != null -> anipmRow.sub || anipmRow.dub
                        else -> null
                    },
                    sub = cached?.hasSub ?: anipmRow?.sub ?: false,
                    dub = cached?.hasDub ?: anipmRow?.dub ?: false,
                )
            }
        }
    }

    fun uninstallExtension(id: String) {
        if (bundled.any { it.server.id == id }) return
        extensions.remove(id)
        ensureSelectionValid()
    }

    suspend fun installFromGithub(url: String): ExtensionManifest =
        installer.installFromGithub(url)

    suspend fun installStoreListing(listing: StoreListing): ExtensionManifest {
        return when (val plan = prepareStoreInstall(listing, bundledIds)) {
            is StoreInstall.OnDevice ->
                error("${listing.name} ships with AniFuse. It is already on this phone.")
            is StoreInstall.Fetch -> installer.installFromUrls(plan.urls, listing.github)
        }
    }

    suspend fun fetchStore(): StoreIndex = storeClient.fetchIndex()

    /** Newer versions of installed community extensions, id → version. */
    suspend fun extensionUpdates(): Map<String, String> = installer.availableUpdates()

    suspend fun updateExtension(id: String): ExtensionManifest = installer.update(id)

    private fun buildResolvers(installed: List<ExtensionManifest>): List<StreamResolver> {
        // Live site scrapers first — every enabled bundled source races.
        val fromSites = bundled.filter { extensions.isEnabled(it.server.id) }
        val fromExt = installed
            .filter { extensions.isEnabled(it.id) }
            .filterNot {
                it.id == ANIFUSE_EXTENSION_ID ||
                    it.id in bundledSiteIds ||
                    isAnipmAlias(it.id, it.name, it.siteUrl) ||
                    isRetiredExtension(it.id, it.name, it.siteUrl)
            }
            .map { HttpExtensionResolver(it) }
        // Hosted parallel resolve last — parachute when every on-device scraper misses.
        val local = fromSites + fromExt
        val ranked = if (extensions.customOrder.value) {
            applySourceOrder(local, extensions.order.value) { it.server.id }
        } else {
            local
        }
        return ranked + listOf(hostedAnifuseResolver())
    }

    /** Live [AnifuseApiStore.baseUrl] → /v1/resolve, rebuilt whenever the endpoint changes. */
    private fun hostedAnifuseResolver(): StreamResolver {
        val base = apiStore.baseUrl.value
        return HttpExtensionResolver(
            ExtensionManifest(
                apiVersion = ExtensionManifest.SUPPORTED_API,
                id = ANIFUSE_EXTENSION_ID,
                name = "AniFuse API",
                version = "hosted",
                description = "Hosted parallel resolve across every healthy site.",
                author = "AniFuse",
                homepage = base,
                baseUrl = base,
                resolvePath = ExtensionManifest.DEFAULT_RESOLVE_PATH,
                iconUrl = "https://www.google.com/s2/favicons?domain=anikitty.moe&sz=128",
                siteUrl = base,
            ),
        )
    }

    /**
     * ani.pm / anipm.pk ship inside the APK. A community copy with an alias id
     * must not become a second AniPm card.
     */
    private fun isAnipmAlias(id: String, name: String, siteUrl: String?): Boolean {
        val hay = "$id $name ${siteUrl.orEmpty()}".lowercase()
        return "anipm" in hay || "ani.pm" in hay || "ani.nz" in hay
    }

    private fun readSelectedId(): String {
        val defaultId = DEFAULT_SITE_ID
        val raw = prefs.getString(KEY_SELECTED, defaultId) ?: defaultId
        val migrated = when {
            raw == ANIFUSE_EXTENSION_ID -> defaultId
            raw in bundledSiteIds -> raw
            else -> FlixCrypto.migrateServerId(raw) ?: raw
        }
        if (migrated != raw) prefs.edit().putString(KEY_SELECTED, migrated).apply()
        return migrated
    }

    private fun ensureSelectionValid() {
        val list = _resolvers.value
        if (list.isEmpty()) return
        if (list.none { it.server.id == _selectedId.value }) {
            select(list.first().server.id)
        }
    }

    /** Soft-blocked provider ids/names from the last hard failures. */
    fun coldProviderKeys(): Set<String> = downProviderNames()

    /**
     * Affinity CDN hosts still warm across a binge night — seed Race-dock
     * probe waves after PlaybackHostHealth's shorter HOLD window expires.
     */
    fun affinitySeedHosts(limit: Int = 6): List<String> =
        episodeAffinity.recentHosts(limit = limit)

    /** CDN hosts that should lead [armLiveShadow] probes for this episode. */
    fun shadowAffinityHosts(
        anilistId: Int,
        episode: Int,
        audio: String,
        playingHost: String,
        bingeLimit: Int = 6,
    ): List<String> = shadowAffinityHosts(
        episodeHost = episodeAffinity.recall(anilistId, episode, audio)?.host,
        bingeHosts = episodeAffinity.recentHosts(limit = bingeLimit),
        playingHost = playingHost,
    )

    /**
     * Last-good CDN for this episode — download 403 retarget and shadow
     * inherit prefer it over a cold sibling.
     */
    fun episodeLastHost(anilistId: Int, episode: Int, audio: String): String? =
        episodeAffinity.recall(anilistId, episode, audio)?.host

    /**
     * host → providerId for affinity seeds so a successful HEAD rebinds
     * [PlaybackHostHealth.noteProviderCdn] and Race dock LEAD · ms updates.
     */
    fun affinitySeedProviders(limit: Int = 6): Map<String, String> =
        affinitySeedProviderMap(episodeAffinity.recentSeeds(limit = limit))

    /**
     * Last-good CDN for [providerId] from episode affinity — Race dock kick
     * fallback when [PlaybackHostHealth.providerCdnHost] is still cold.
     * Default [limit] matches [RACE_DOCK_AFFINITY_SEED_LIMIT] so the preferred
     * host is always present in [affinitySeedProviders] for CDN rebind.
     */
    fun affinityPreferredHost(
        providerId: String,
        limit: Int = RACE_DOCK_AFFINITY_SEED_LIMIT,
    ): String? =
        affinityPreferredHostForProvider(
            seeds = episodeAffinity.recentSeeds(limit = limit),
            providerId = providerId,
        )

    private fun downProviderNames(): Set<String> =
        providerHealth.downNames() + providerHealth.pulseDownKeys()

    /**
     * A source the user deliberately brought back (toggle on, reinstall, import)
     * must not inherit yesterday's failure marks: the pulse hold is 90s and the
     * remote down list runs 30 minutes, so a fixed extension would still lose
     * the race — or never be tried at all once the parallel window fills.
     */
    internal fun reviveProviderHealth(id: String, name: String) {
        val keys = listOf(id, name)
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
        if (keys.isEmpty()) return
        runCatching { providerHealth.clearMarks(keys) }
    }

    /**
     * A community HTTP extension that already failed, and that declared a health
     * probe, is not given another 30s resolve while that probe still says down.
     * On-device resolvers and extensions with no health endpoint are unchanged.
     */
    private suspend fun coldHttpStillDown(resolver: StreamResolver, down: Set<String>): Boolean {
        val http = resolver as? HttpExtensionResolver ?: return false
        val id = http.server.id.lowercase()
        val name = http.server.name.trim().lowercase()
        if (id !in down && name !in down) return false
        return http.probeHealth() == false
    }

    /** Soft-block providers that just hard-failed so the next race skips them first. */
    private fun rememberProviderDown(resolver: StreamResolver, message: String?) {
        if (!isHardProviderFailure(message)) return
        val keys = listOf(resolver.server.id, resolver.server.name)
        providerHealth.notePulse(keys, ok = false)
        val next = providerHealth.downNames() +
            resolver.server.id.lowercase() +
            resolver.server.name.trim().lowercase()
        providerHealth.writeDown(next)
    }

    private fun rememberProviderUp(resolver: StreamResolver) {
        providerHealth.notePulse(listOf(resolver.server.id, resolver.server.name), ok = true)
        val down = providerHealth.downNames()
        if (down.isEmpty()) return
        val cleared = down -
            resolver.server.id.lowercase() -
            resolver.server.name.trim().lowercase()
        if (cleared.size != down.size) providerHealth.writeDown(cleared)
    }

    companion object {
        /**
         * Seed / preferred / provider-map size for Race dock kicks. Preferred
         * host and seedProviders must share this limit or a successful HEAD
         * never calls [PlaybackHostHealth.noteProviderCdn].
         */
        const val RACE_DOCK_AFFINITY_SEED_LIMIT = 12

        private const val KEY_SELECTED = "selected_server_id"

        /** Default live site when nothing else is selected. */
        private const val DEFAULT_SITE_ID = "anikoto"

        /** Legacy hosted API id — migrated away from selection. */
        private const val ANIFUSE_EXTENSION_ID = "site.anikitty.anifuse"
    }
}
