// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app

import android.app.Application
import android.content.ComponentCallbacks2
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import kotlinx.coroutines.launch
import site.anikitty.app.cast.CastStartup
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountOfflineQueue
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.data.account.InstallIdentity
import site.anikitty.app.data.anifuse.AnifuseApi
import site.anikitty.app.data.anifuse.AnifuseApiStore
import site.anikitty.app.data.anilist.AniListAuthStore
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.anilist.AniListSync
import site.anikitty.app.data.auth.SavedPassphraseStore
import site.anikitty.app.data.auth.SessionStore
import site.anikitty.app.data.diagnostics.AppLog
import site.anikitty.app.data.diagnostics.LogCategory
import site.anikitty.app.data.local.AppDatabase
import site.anikitty.app.data.net.ConnectivityMonitor
import site.anikitty.app.data.server.DedicatedApiClient
import site.anikitty.app.data.server.ServerConfig
import site.anikitty.app.data.servers.ServerCatalog
import site.anikitty.app.data.manga.MangaCatalog
import site.anikitty.app.data.manga.MangaProgressSync
import site.anikitty.app.data.servers.SubtitleLibrary
import site.anikitty.app.data.tenrai.TenraiHttp

class AnikittyApp : Application(), ImageLoaderFactory {
    lateinit var database: AppDatabase
        private set
    lateinit var aniList: AniListClient
        private set
    lateinit var aniListAuth: AniListAuthStore
        private set
    lateinit var aniListSync: AniListSync
        private set
    lateinit var accountStore: AccountStore
        private set
    lateinit var accountApi: AccountApi
        private set
    lateinit var accountSync: AccountSync
        private set
    lateinit var streamServers: ServerCatalog
        private set
    lateinit var manga: MangaCatalog
        private set
    lateinit var anifuseStore: AnifuseApiStore
        private set
    lateinit var anifuseApi: AnifuseApi
        private set
    lateinit var serverConfig: ServerConfig
        private set
    lateinit var session: SessionStore
        private set
    lateinit var savedPassphrase: SavedPassphraseStore
        private set
    lateinit var api: DedicatedApiClient
        private set

    @Volatile
    private var imageLoaderRef: ImageLoader? = null

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    // A fixed budget keeps Coil from claiming 25% of the large
                    // heap (128 MB) and leaving no room for Compose/ExoPlayer.
                    .maxSizeBytes(64 * 1024 * 1024)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(256L * 1024L * 1024L)
                    .build()
            }
            // Posters and banners are immutable per URL: serve the disk copy
            // even when the CDN says no-cache, so they still paint offline.
            .respectCacheHeaders(false)
            .allowHardware(true)
            .crossfade(120)
            .components {
                // KLIPY GIF avatars and banners animate instead of freezing on frame one.
                add(GifDecoder.Factory())
            }
            .build()
            .also { imageLoaderRef = it }

    /**
     * The player, Compose chrome and posters share one heap. When Android says
     * memory is tight, drop decoded images first — they can be re-read from the
     * disk cache instead of letting the process OOM.
     */
    @Suppress("DEPRECATION") // No replacement; still the low-memory signal.
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            imageLoaderRef?.memoryCache?.clear()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        imageLoaderRef?.memoryCache?.clear()
    }

    override fun onCreate() {
        super.onCreate()
        AppLog.installCrashHandler(this)
        AppLog.loadPreviousCrash(this)
        // No-op unless the build carries a Sentry DSN.
        site.anikitty.app.data.diagnostics.CrashReporting.start(this)
        AppLog.info(
            LogCategory.APP,
            "Started ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        )
        ConnectivityMonitor.start(this)
        TenraiHttp.init(cacheDir)
        // Anonymous install heartbeat for the public totals; never linked to an account.
        kotlin.concurrent.thread(name = "install-ping", isDaemon = true) {
            InstallIdentity.ping(this@AnikittyApp)
        }
        // Cast talks to Play services and is not needed for the first frame.
        CastStartup.start(this)
        // Disk hydrate off the first composition so Home never sync-reads JSON.
        val shelfDir = filesDir
        kotlin.concurrent.thread(name = "home-shelf-hydrate", isDaemon = true) {
            site.anikitty.app.ui.app.HomeShelfMemory.hydrate(shelfDir)
        }
        database = AppDatabase.create(this)
        aniList = AniListClient(this)
        aniListAuth = AniListAuthStore(this)
        accountStore = AccountStore(this)
        accountApi = AccountApi()
        val historyResetStore = site.anikitty.app.data.account.HistoryResetStore(this)
        historyResetStore.bootstrap(if (accountStore.signedIn) accountStore.userId else 0L)
        accountSync = AccountSync(
            accountApi,
            accountStore,
            database.watchHistoryDao(),
            aniListAuth,
            AccountOfflineQueue(this),
            historyResetStore,
            this,
        )
        site.anikitty.app.data.account.AccountLevels.install(this, accountApi, accountStore)
        anifuseStore = AnifuseApiStore(this)
        anifuseApi = AnifuseApi(anifuseStore, java.io.File(filesDir, "anifuse-cache"))
        streamServers = ServerCatalog(this, anifuseStore, database)
        val mangaSync = MangaProgressSync(this, accountApi, accountStore, database.mangaProgressDao())
        manga = MangaCatalog(this, database, mangaSync)
        aniListSync = AniListSync(
            aniList,
            aniListAuth,
            database.watchHistoryDao(),
            database.pendingAniListPushDao(),
            database.pendingAniListFavouriteDao(),
            onTitleFrontierAdvance = streamServers::forgetLiveTitle,
        )
        SubtitleLibrary.install(this)
        site.anikitty.app.data.mal.MalAccount.install(this, database.watchHistoryDao(), aniList)
        // The MyAnimeList link follows the AniFuse account: tell the account when it changes,
        // and stamp titles rebuilt from MyAnimeList after the last watch-history reset.
        site.anikitty.app.data.mal.MalAccount.onLinkChanged = { accountSync.syncMalLinkSoon() }
        site.anikitty.app.data.mal.MalAccount.historyResetFloor = {
            if (accountStore.signedIn) historyResetStore.floorMs(accountStore.userId) else 0L
        }
        retireAniListSync()
        serverConfig = ServerConfig(this)
        session = SessionStore(this)
        savedPassphrase = SavedPassphraseStore(this)
        api = DedicatedApiClient(
            baseUrlProvider = { serverConfig.baseUrl },
            tokenProvider = { session.token },
        )
        // Re-arm the six-hour new-episode check when the user has it on. The preference
        // read and WorkManager start-up are disk work, so they stay off the main thread.
        kotlin.concurrent.thread(name = "airing-alerts-arm", isDaemon = true) {
            runCatching { site.anikitty.app.data.alerts.AiringAlerts.ensureScheduled(this@AnikittyApp) }
        }
        // Optional UnifiedPush: refresh the followed list on the server.
        site.anikitty.app.data.alerts.ServerPush.syncAsync(this)
        // Home widgets read local history; refresh them once per start.
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            site.anikitty.app.ui.widget.HomeWidgets.refresh(this@AnikittyApp)
        }
    }

    /**
     * List sync moved to MyAnimeList. An old AniList sign-in is cleared once
     * (the local library stays), its unsent queue is dropped, and the person
     * gets a one-time "sync moved" notice with a Connect pill.
     */
    private fun retireAniListSync() {
        val prefs = getSharedPreferences("anikitty_mal_notices", MODE_PRIVATE)
        if (prefs.getBoolean("anilist_retired", false)) return
        val wasLinked = runCatching { aniListAuth.isLinked }.getOrDefault(false)
        runCatching { aniListAuth.clear() }
        if (wasLinked) site.anikitty.app.data.mal.MalAccount.markMovedFromAniList()
        prefs.edit().putBoolean("anilist_retired", true).apply()
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching { aniListSync.clearAniListQueues() }
        }
    }
}
