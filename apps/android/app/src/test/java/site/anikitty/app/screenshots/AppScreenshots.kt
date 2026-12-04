// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.screenshots

import android.os.Looper
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import coil.Coil
import coil.ImageLoader
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.After
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import site.anikitty.app.AnikittyApp
import site.anikitty.app.MainActivity
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountOfflineQueue
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.ui.app.AccountGateScreen
import site.anikitty.app.ui.app.AddExtensionPill
import site.anikitty.app.ui.app.ExtensionFallbackRow
import site.anikitty.app.ui.app.ExtensionHealth
import site.anikitty.app.ui.app.ExtensionOrderRow
import site.anikitty.app.ui.app.ExtensionTextAction
import site.anikitty.app.ui.app.HomeShelfMemory
import site.anikitty.app.ui.app.LocalFirstApp
import site.anikitty.app.ui.app.RoomSummary
import site.anikitty.app.ui.app.RoomsDirectory
import site.anikitty.app.ui.app.RoomsTab
import site.anikitty.app.ui.app.extensionRowKey
import site.anikitty.app.ui.app.rememberExtensionDragState
import site.anikitty.app.ui.components.KittyBottomNav
import site.anikitty.app.ui.components.KittyNavTab
import site.anikitty.app.ui.icons.FluentuiSystemIconsBookmarkFilled
import site.anikitty.app.ui.icons.FluentuiSystemIconsBookmarkOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsHomeFilled
import site.anikitty.app.ui.icons.FluentuiSystemIconsHomeOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsMoviesAndTvFilled
import site.anikitty.app.ui.icons.FluentuiSystemIconsMoviesAndTvOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsPersonFilled
import site.anikitty.app.ui.icons.FluentuiSystemIconsPersonOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsSearchSparkleFilled
import site.anikitty.app.ui.icons.FluentuiSystemIconsSearchSparkleOutline
import site.anikitty.app.ui.theme.AniKittyTheme
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittySurfaces
import site.anikitty.app.ui.theme.LocalDemoMode
import site.anikitty.app.ui.theme.LookState
import java.io.File

/** S24-class phone in portrait: 384 x 832 dp at xxhdpi (1152 x 2496 px). */
private const val PHONE = "w384dp-h832dp-port-night-xxhdpi"
/** Same phone held sideways, for the fullscreen player. */
private const val PHONE_LAND = "w832dp-h384dp-land-night-xxhdpi"

/**
 * Real Compose renders of the app for the README and anikitty.moe.
 *
 * The app screens run the real [LocalFirstApp] in its built-in demo library
 * (sample titles and bundled art, no AniList account). Account-backed cards
 * read fixed data from a local [FixtureServer]. Two pages are composed from
 * the same production rows with neutral placeholder data: Extensions (so no
 * real source names appear) and Rooms (the backend has one global room).
 * Nothing here reaches the internet. Run with `./gradlew :app:testDebugUnitTest -Pshots`.
 */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ShotRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(sdk = [34], qualifiers = PHONE)
class AppScreenshots {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private lateinit var fixtures: FixtureServer
    private lateinit var data: ShotData
    private val app: AnikittyApp get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        ShotNet.blockInternet()
        data = loadData()
        fixtures = FixtureServer(data)
        (app.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager)
            .setStreamVolume(android.media.AudioManager.STREAM_MUSIC, 9, 0)
        neutralizeSources()
        LookState.ensure(app)
        LookState.setWelcomed(app)
        Coil.setImageLoader(
            ImageLoader.Builder(app)
                .allowHardware(false)
                .crossfade(false)
                // KittyImage asks for hardware bitmaps per request; Robolectric
                // can't draw those, so every request is forced to software.
                .components {
                    add(
                        object : coil.intercept.Interceptor {
                            override suspend fun intercept(chain: coil.intercept.Interceptor.Chain): coil.request.ImageResult =
                                chain.proceed(
                                    chain.request.newBuilder()
                                        .allowHardware(false)
                                        .transitionFactory(coil.transition.Transition.Factory.NONE)
                                        .build(),
                                )
                        },
                    )
                }
                .build(),
        )
        compose.mainClock.autoAdvance = false
    }

    @After
    fun tearDown() {
        fixtures.stop()
    }

    // ---- helpers ---------------------------------------------------------

    private fun show(waitSeconds: Int = 14, content: @Composable () -> Unit) {
        compose.runOnUiThread {
            compose.activity.setContent { AniKittyTheme { content() } }
        }
        settleFor(waitSeconds)
    }

    /** Real network: give AniList and the image CDN wall-clock time to answer. */
    private fun settleFor(seconds: Int) {
        val end = System.currentTimeMillis() + seconds * 1000L
        while (System.currentTimeMillis() < end) settle(1)
    }

    /** Lets frames, springs, Coil decodes and the fixture server finish. */
    private fun settle(rounds: Int = 12) {
        repeat(rounds) {
            forceOnline()
            compose.mainClock.advanceTimeBy(120)
            Thread.sleep(60)
            shadowOf(Looper.getMainLooper()).idle()
            compose.waitForIdle()
        }
    }

    /**
     * Robolectric's network shadow reports no INTERNET capability, which would
     * put the offline pill on every screen. The renders show the app online.
     */
    private fun forceOnline() {
        runCatching {
            val field = site.anikitty.app.data.net.ConnectivityMonitor::class.java.getDeclaredField("_online")
            field.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            (field.get(site.anikitty.app.data.net.ConnectivityMonitor) as kotlinx.coroutines.flow.MutableStateFlow<Boolean>).value = true
        }
    }

    /** Robolectric can't draw a TextureView; the video surface stays black. */
    private fun hideTextures(view: android.view.View) {
        if (view is android.view.TextureView) view.visibility = android.view.View.INVISIBLE
        if (view is android.view.ViewGroup) for (i in 0 until view.childCount) hideTextures(view.getChildAt(i))
    }

    private fun capture(name: String, rounds: Int = 8) {
        settle(rounds)
        compose.runOnUiThread { hideTextures(compose.activity.window.decorView) }
        settle(2)
        val dir = File(System.getProperty("anifuse.shots.dir") ?: "build/outputs/roborazzi")
        dir.mkdirs()
        captureScreenRoboImage(File(dir, "$name.png").absolutePath)
    }

    private fun signIn() {
        val store = app.accountStore
        store.sessionToken = "screenshot-session"
        store.userId = 7
        store.username = "hana"
        store.email = ""
    }

    private fun accountSync(api: AccountApi): AccountSync = AccountSync(
        api,
        app.accountStore,
        app.database.watchHistoryDao(),
        app.aniListAuth,
        AccountOfflineQueue(app),
    )

    private fun tapNav(label: String) {
        compose.onAllNodes(
            hasContentDescription(label) and
                SemanticsMatcher.keyIsDefined(SemanticsProperties.Role) and
                hasClickAction(),
        ).onFirst().performClick()
        settle(20)
    }

    /** Scrolls the tallest lazy list (the page itself, not a shelf). */
    private fun scrollPage(index: Int) {
        val lists = compose.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes()
        val tallest = lists.indices.maxByOrNull { lists[it].boundsInRoot.height } ?: return
        compose.onAllNodes(hasScrollToIndexAction())[tallest].performScrollToIndex(index)
        settle(16)
    }

    @Composable
    private fun RealApp(signedIn: Boolean, titleId: Int? = null) {
        val api = remember { AccountApi(fixtures.origin) }
        val sync = remember { if (signedIn) accountSync(api) else null }
        SideEffect { if (signedIn) sync?.adoptProfile(fixtureUser()) }
        LocalFirstApp(
            aniList = app.aniList,
            aniListAuth = app.aniListAuth,
            aniListSync = app.aniListSync,
            historyDao = app.database.watchHistoryDao(),
            streamServers = app.streamServers,
            anifuseApi = app.anifuseApi,
            anifuseStore = app.anifuseStore,
            accountLabel = "",
            onSignOut = {},
            accountStore = if (signedIn) app.accountStore else null,
            accountApi = api,
            accountSync = sync,
            pendingTitleId = titleId,
        )
    }

    private fun fixtureUser() = site.anikitty.app.data.account.AccountUser(
        id = 7,
        email = "",
        username = "hana",
        avatarUrl = data.avatar,
        bannerUrl = data.banner,
        bio = "Late-night watcher. Mystery, drama, anything with a good soundtrack.",
    )

    /** Library rows come from the on-device watch history, using real AniList titles. */
    private fun seedHistory() {
        val dao = app.database.watchHistoryDao()
        val now = System.currentTimeMillis()
        val rows = listOf(data.hero to 4) + data.others.take(3).mapIndexed { i, t -> t to (i + 2) }
        kotlinx.coroutines.runBlocking {
            rows.forEachIndexed { i, (t, ep) ->
                val summary = catalog.firstOrNull { it.id == t.id }
                dao.upsert(
                    WatchHistoryEntity(
                        anilistId = t.id,
                        title = t.title,
                        coverImageUrl = t.cover,
                        episode = ep,
                        positionMs = if (i < 2) 600_000L + i * 300_000L else 0L,
                        durationMs = 1_440_000L,
                        updatedAtEpochMs = now - i * 3_600_000L,
                        listStatus = "CURRENT",
                        malId = summary?.malId,
                        totalEpisodes = summary?.episodes,
                        format = summary?.format,
                    ),
                )
            }
        }
    }

    private fun neutralizeSources() {
        val words = listOf(
            "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten",
            "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen",
            "Eighteen", "Nineteen", "Twenty", "Twenty-one", "Twenty-two", "Twenty-three", "Twenty-four",
        )
        val order = LinkedHashMap<String, Int>()
        fun rename(server: site.anikitty.app.data.servers.StreamServer) {
            val n = order.getOrPut(server.id) { order.size }
            fun set(field: String, value: Any?) {
                val f = server.javaClass.getDeclaredField(field)
                f.isAccessible = true
                f.set(server, value)
            }
            set("name", "Source ${words.getOrElse(n) { (n + 1).toString() }}")
            set("description", "Extension")
            set("iconUrl", null)
            set("siteUrl", null)
        }
        val cat = app.streamServers
        cat.bundledServers.forEach(::rename)
        cat.resolvers.value.forEach { rename(it.server) }
    }

    private val catalog: List<AnimeSummary> get() = trendingCache

    private fun dump(tag: String) {
        val nodes = compose.onAllNodes(hasClickAction(), useUnmergedTree = false).fetchSemanticsNodes().map {
            (it.config.getOrNull(SemanticsProperties.Text)?.joinToString() ?: "") + "|" +
                (it.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() ?: "")
        }
        println("shots[$tag] clickables=$nodes")
    }

    private fun openPlayback() {
        dump("before-play")
        val candidates = listOf(
            hasText("Continue EP", substring = true),
            hasText("Watch EP", substring = true),
            hasText("Watch Now", substring = true),
            hasText("Resume Watching", substring = true),
        )
        val match = candidates.firstOrNull { compose.onAllNodes(it).fetchSemanticsNodes().isNotEmpty() }
            ?: error("openPlayback: no play button")
        compose.onAllNodes(match).onFirst().performClick()
        settle(30)
        dump("after-play")
    }

    private fun rotateToLandscape() {
        val res = app.resources
        RuntimeEnvironment.setQualifiers(PHONE_LAND)
        runCatching {
            org.robolectric.shadows.ShadowDisplayManager.changeDisplay(android.view.Display.DEFAULT_DISPLAY, PHONE_LAND)
        }.onFailure { println("shots: changeDisplay failed: $it") }
        val config = android.content.res.Configuration(res.configuration)
        compose.runOnUiThread {
            val activity = compose.activity
            activity.resources.updateConfiguration(config, res.displayMetrics)
            activity.onConfigurationChanged(config)
            val root = activity.window.decorView.parent
            if (root != null) {
                runCatching {
                    root.javaClass.getMethod("updateConfiguration", Int::class.javaPrimitiveType)
                        .invoke(root, android.view.Display.INVALID_DISPLAY)
                }.onFailure { println("shots: updateConfiguration failed: $it") }
                runCatching {
                    org.robolectric.shadow.api.Shadow.extract<org.robolectric.shadows.ShadowViewRootImpl>(root).callDispatchResized()
                }.onFailure { println("shots: callDispatchResized failed: $it") }
            } else {
                println("shots: no view root")
            }
            activity.window.decorView.requestLayout()
        }
        settle(6)
        val decor = compose.activity.window.decorView
        println("shots: decor ${decor.width}x${decor.height} orientation=${compose.activity.resources.configuration.orientation}")
    }

    /** Taps the player's own Fullscreen control, if the chrome shows one. */
    private fun enterFullscreen() {
        val full = hasContentDescription("Fullscreen") and hasClickAction()
        if (compose.onAllNodes(full).fetchSemanticsNodes().isNotEmpty()) {
            compose.onAllNodes(full).onFirst().performClick()
            settle(30)
        }
        dump("after-fullscreen")
    }

    // ---- screens ---------------------------------------------------------

    @Test
    fun login() {
        HomeShelfMemory.bind(app.filesDir)
        HomeShelfMemory.save(
            trending = trendingCache,
            seasonal = trendingCache.reversed(),
            popular = trendingCache,
            topTen = trendingCache,
        )
        val api = AccountApi(fixtures.origin)
        val sync = accountSync(api)
        show(8) { AccountGateScreen(app.accountStore, api, sync, onSignedIn = {}) }
        capture("login")
        HomeShelfMemory.forgetMemory()
    }

    @Test
    fun home() {
        signIn()
        seedHistory()
        show(18) { RealApp(signedIn = true) }
        capture("home")
    }

    @Test
    fun library() {
        signIn()
        seedHistory()
        show(10) { RealApp(signedIn = true) }
        tapNav("Library")
        settleFor(8)
        capture("library")
    }

    @Test
    fun title() {
        signIn()
        seedHistory()
        show(18) { RealApp(signedIn = true, titleId = data.hero.id) }
        capture("title")
    }

    @Test
    fun comments() {
        signIn()
        seedHistory()
        show(18) { RealApp(signedIn = true, titleId = data.hero.id) }
        val lists = compose.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes()
        val tallest = lists.indices.maxByOrNull { lists[it].boundsInRoot.height } ?: 0
        val page = compose.onAllNodes(hasScrollToIndexAction())[tallest]
        runCatching { page.performScrollToKey("spine-comments") }
            .recoverCatching { page.performScrollToKey("comments") }
        settleFor(6)
        capture("comments")
    }

    @Composable
    private fun PlayerPage() {
        val detail = heroDetail
        val api = remember { AccountApi(fixtures.origin) }
        val clip = remember {
            val file = File(app.cacheDir, "shots-clip.mp4")
            if (!file.exists() || file.length() == 0L) {
                app.resources.openRawResource(site.anikitty.app.R.raw.demo_clip).use { i ->
                    file.outputStream().use { i.copyTo(it) }
                }
            }
            PlayableSource(
                url = file.toURI().toString(),
                label = "1080p",
                quality = "1080p",
                audio = "AAC 2.0 · SUB",
                qualityRating = "FHD",
                serverName = "Source One",
            )
        }
        val slides = remember {
            detail.streamingEpisodes.mapIndexed { i, ep ->
                site.anikitty.app.ui.components.EpisodeSlide(number = i + 1, title = ep.title ?: "Episode ${i + 1}", imageUrl = ep.thumbnailUrl)
            }
        }
        site.anikitty.app.ui.player.screen.PlayerScreen(
            title = detail.title,
            episode = 4,
            sources = listOf(clip),
            anilistId = detail.id,
            totalEpisodes = detail.episodes ?: 28,
            watchedThrough = 3,
            episodeSlides = slides,
            fallbackArt = detail.coverImageUrl,
            accountStore = app.accountStore,
            accountApi = api,
            onClose = {},
            onNextEpisode = {},
            onPickEpisode = {},
            onToggleWatched = {},
        )
    }

    private fun findTexture(view: android.view.View): android.view.TextureView? {
        if (view is android.view.TextureView) return view
        if (view is android.view.ViewGroup) for (i in 0 until view.childCount) findTexture(view.getChildAt(i))?.let { return it }
        return null
    }

    /**
     * Robolectric has no video decoder, so the picture area would stay black.
     * The harness paints the title's real banner into the video surface as
     * the still frame. Only the render harness does this, never the app.
     */
    private fun paintStill() {
        val url = heroDetail.bannerImageUrl ?: heroDetail.coverImageUrl ?: return
        val result = kotlinx.coroutines.runBlocking {
            Coil.imageLoader(app).execute(
                coil.request.ImageRequest.Builder(app).data(url).allowHardware(false).build(),
            )
        }
        val drawable = (result as? coil.request.SuccessResult)?.drawable ?: return
        compose.runOnUiThread {
            val tv = findTexture(compose.activity.window.decorView) ?: return@runOnUiThread
            val parent = tv.parent as? android.view.ViewGroup ?: return@runOnUiThread
            val iv = android.widget.ImageView(compose.activity).apply {
                setImageDrawable(drawable)
                scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            }
            parent.addView(
                iv,
                android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            parent.requestLayout()
        }
        settle(3)
    }

    @Test
    fun watch() {
        signIn()
        show(14) { PlayerPage() }
        paintStill()
        capture("watch")
    }

    @Test
    fun player() {
        // Start on the portrait watch page, then turn the phone the way a
        // person does. MainActivity handles orientation itself, so this is a
        // configuration change, not a recreate.
        signIn()
        show(10) { PlayerPage() }
        rotateToLandscape()
        settle(20)
        val gotIt = hasText("Got it") and hasClickAction()
        if (compose.onAllNodes(gotIt).fetchSemanticsNodes().isNotEmpty()) {
            compose.onAllNodes(gotIt).onFirst().performClick()
            settle(10)
        }
        paintStill()
        compose.onRoot().performTouchInput { click(center) }
        settle(3)
        dump("after-tap")
        // Short settle: the controls auto-hide after a few seconds.
        capture("player", rounds = 1)
    }

    @Test
    fun rooms() {
        signIn()
        seedHistory()
        show(10) { RealApp(signedIn = true) }
        tapNav("Chat")
        settleFor(8)
        capture("rooms")
    }

    @Test
    fun profile() {
        signIn()
        seedHistory()
        show(10) { RealApp(signedIn = true) }
        tapNav("Profile")
        settleFor(8)
        // Account card, then the community card with top genres + activity.
        scrollPage(1)
        settleFor(4)
        capture("profile")
    }

    private fun openSettingsList() {
        signIn()
        show(10) { RealApp(signedIn = true) }
        tapNav("Profile")
        settleFor(4)
        val lists = compose.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes()
        val tallest = lists.indices.maxByOrNull { lists[it].boundsInRoot.height } ?: 0
        compose.onAllNodes(hasScrollToIndexAction())[tallest]
            .performScrollToNode(hasText("Search settings"))
        settle(16)
    }

    @Test
    fun settings() {
        openSettingsList()
        capture("settings")
    }

    @Test
    fun extensions() {
        openSettingsList()
        val lists = compose.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes()
        val tallest = lists.indices.maxByOrNull { lists[it].boundsInRoot.height } ?: 0
        compose.onAllNodes(hasScrollToIndexAction())[tallest]
            .performScrollToNode(hasText("Extensions") and hasClickAction())
        settle(8)
        compose.onAllNodes(hasText("Extensions") and hasClickAction()).onFirst().performClick()
        settleFor(3)
        // Lift row 2 mid-drag like a finger would: press, hold, move, no release.
        runCatching {
            compose.onNode(hasText("Source Two")).performTouchInput {
                down(center)
                advanceEventTime(700)
                moveBy(androidx.compose.ui.geometry.Offset(0f, 60f))
                advanceEventTime(100)
                moveBy(androidx.compose.ui.geometry.Offset(0f, 50f))
            }
        }.onFailure { println("shots: drag failed: $it") }
        settle(6)
        capture("extensions")
    }

    companion object {
        @Volatile private var trendingCache: List<AnimeSummary> = emptyList()
        @Volatile private lateinit var heroDetail: AnimeSummary
        @Volatile private var shotData: ShotData? = null

        /** Fetches real titles and art from AniList's public GraphQL once per run. */
        private fun loadData(): ShotData {
            shotData?.let { return it }
            val app = ApplicationProvider.getApplicationContext<AnikittyApp>()
            var trending: List<AnimeSummary> = emptyList()
            var attempt = 0
            while (trending.size < 8 && attempt < 5) {
                if (attempt > 0) Thread.sleep(4000)
                trending = kotlinx.coroutines.runBlocking {
                    runCatching { app.aniList.trending(1, 24) }.getOrDefault(emptyList())
                }
                attempt++
            }
            check(trending.size >= 8) { "AniList trending came back empty" }
            var hero: AnimeSummary? = null
            attempt = 0
            while (hero == null && attempt < 5) {
                if (attempt > 0) Thread.sleep(4000)
                hero = kotlinx.coroutines.runBlocking { runCatching { app.aniList.media(HERO_ID) }.getOrNull() }
                attempt++
            }
            checkNotNull(hero) { "AniList detail for $HERO_ID came back empty" }
            trendingCache = trending
            heroDetail = hero
            fun title(a: AnimeSummary) = ShotTitle(a.id, a.title, a.coverImageUrl.orEmpty(), a.bannerImageUrl)
            val others = trending.filter { it.id != HERO_ID && !it.coverImageUrl.isNullOrBlank() }.take(6).map(::title)
            return ShotData(title(hero), others).also { shotData = it }
        }

        private const val HERO_ID = 154587

        @JvmStatic
        @BeforeClass
        fun beforeAll() {
            FakeAndroidKeyStore.install()
            ShotNet.blockInternet()
        }
    }
}
