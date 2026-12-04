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
import site.anikitty.app.data.demo.DemoLibrary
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
    private val app: AnikittyApp get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        fixtures = FixtureServer()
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

    private fun show(content: @Composable () -> Unit) {
        compose.runOnUiThread {
            compose.activity.setContent { AniKittyTheme { content() } }
        }
        settle(24)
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
        store.email = "hana@example.com"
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
    private fun DemoApp(signedIn: Boolean, titleId: Int? = null) {
        val api = remember { AccountApi(fixtures.origin) }
        val sync = remember { if (signedIn) accountSync(api) else null }
        SideEffect { if (signedIn) sync?.adoptProfile(parseFixtureUser()) }
        CompositionLocalProvider(LocalDemoMode provides true) {
            LocalFirstApp(
                aniList = app.aniList,
                aniListAuth = app.aniListAuth,
                aniListSync = app.aniListSync,
                historyDao = app.database.watchHistoryDao(),
                streamServers = app.streamServers,
                anifuseApi = app.anifuseApi,
                anifuseStore = app.anifuseStore,
                accountLabel = "Demo library",
                onSignOut = {},
                demo = true,
                accountStore = if (signedIn) app.accountStore else null,
                accountApi = api,
                accountSync = sync,
                pendingTitleId = titleId,
            )
        }
    }

    private fun parseFixtureUser() = site.anikitty.app.data.account.AccountUser(
        id = 7,
        email = "hana@example.com",
        username = "hana",
        avatarUrl = FixtureServer.DEMO_COVER + "night",
        bannerUrl = FixtureServer.DEMO_BANNER + "harbor",
        bio = "Late-night watcher. Mystery, drama, anything with a good soundtrack.",
    )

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
            trending = DemoLibrary.catalog,
            seasonal = DemoLibrary.catalog.reversed(),
            popular = DemoLibrary.catalog,
            topTen = DemoLibrary.catalog,
        )
        val api = AccountApi(fixtures.origin)
        val sync = accountSync(api)
        show { AccountGateScreen(app.accountStore, api, sync, onSignedIn = {}) }
        capture("login")
        HomeShelfMemory.forgetMemory()
    }

    @Test
    fun home() {
        show { DemoApp(signedIn = false) }
        capture("home")
    }

    @Test
    fun library() {
        show { DemoApp(signedIn = false) }
        tapNav("Library")
        capture("library")
    }

    @Test
    fun title() {
        show { DemoApp(signedIn = true, titleId = DemoLibrary.harbor.id) }
        capture("title")
    }

    @Test
    fun comments() {
        signIn()
        show { DemoApp(signedIn = true, titleId = DemoLibrary.harbor.id) }
        val lists = compose.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes()
        val tallest = lists.indices.maxByOrNull { lists[it].boundsInRoot.height } ?: 0
        val page = compose.onAllNodes(hasScrollToIndexAction())[tallest]
        runCatching { page.performScrollToKey("spine-comments") }
            .recoverCatching { page.performScrollToKey("comments") }
        settle(30)
        capture("comments")
    }

    @Test
    fun watch() {
        show { DemoApp(signedIn = false, titleId = DemoLibrary.harbor.id) }
        openPlayback()
        capture("watch")
    }

    @Test
    fun player() {
        // Start playback on the portrait watch page, then turn the phone the
        // way a person does. MainActivity handles orientation itself, so this
        // is a configuration change, not a recreate (like ActivityController).
        show { DemoApp(signedIn = false, titleId = DemoLibrary.harbor.id) }
        openPlayback()
        enterFullscreen()
        rotateToLandscape()
        settle(30)
        dump("after-rotate")
        // First-run tip, then one tap on the picture to bring up the controls.
        val gotIt = hasText("Got it") and hasClickAction()
        if (compose.onAllNodes(gotIt).fetchSemanticsNodes().isNotEmpty()) {
            compose.onAllNodes(gotIt).onFirst().performClick()
            settle(10)
        }
        compose.onRoot().performTouchInput { click(center) }
        settle(3)
        dump("after-tap")
        // Short settle: the controls auto-hide after a few seconds.
        capture("player", rounds = 1)
    }

    @Test
    fun profile() {
        signIn()
        show { DemoApp(signedIn = true) }
        tapNav("Profile")
        // Account card, then the community card with top genres + activity.
        scrollPage(1)
        capture("profile")
    }

    @Test
    fun settings() {
        signIn()
        show { DemoApp(signedIn = true) }
        tapNav("Profile")
        scrollPage(6)
        capture("settings")
    }

    @Test
    fun extensions() {
        var drag: site.anikitty.app.ui.app.ExtensionDragState? = null
        show { ExtensionsPage(onDrag = { drag = it }) }
        // Lift row 2 mid-drag, like the concept: dashed slot + white outline.
        compose.runOnUiThread {
            drag?.start("two")
            drag?.dragBy(64f)
        }
        settle(10)
        capture("extensions")
    }

    @Test
    fun rooms() {
        show { RoomsPage() }
        capture("rooms")
    }

    // ---- composed pages (production rows, placeholder data) ---------------

    private data class Source(val id: String, val name: String, val art: String, val health: ExtensionHealth)

    private val sources = listOf(
        Source("one", "Source One", "harbor", ExtensionHealth.Healthy),
        Source("two", "Source Two", "night", ExtensionHealth.Healthy),
        Source("three", "Source Three", "glass", ExtensionHealth.Unreachable),
        Source("four", "Source Four", "tide", ExtensionHealth.Healthy),
        Source("five", "Source Five", "garden", ExtensionHealth.Off),
    )

    /** Mirrors SettingsShell's "sources" page: same rows, same spacing. */
    @Composable
    private fun ExtensionsPage(onDrag: (site.anikitty.app.ui.app.ExtensionDragState) -> Unit) {
        val rows = remember { mutableStateListOf(*sources.toTypedArray()) }
        val listState = rememberLazyListState()
        val drag = rememberExtensionDragState(
            listState = listState,
            onSwap = { a, b ->
                val from = rows.indexOfFirst { it.id == a }
                val to = rows.indexOfFirst { it.id == b }
                if (from >= 0 && to >= 0) rows.add(to, rows.removeAt(from))
            },
            onCommit = {},
        )
        SideEffect { onDrag(drag) }
        Box(Modifier.fillMaxSize().background(KittySurfaces.page)) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(bottom = 100.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "ext-header") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Text(
                            "Extensions",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            lineHeight = 32.sp,
                            letterSpacing = (-0.4).sp,
                            modifier = Modifier.padding(start = 2.dp, top = 8.dp),
                        )
                    }
                }
                item(key = "ext-intro") {
                    Text(
                        "Drag to set lookup order. Top is checked first.",
                        color = KittyMono.Silver,
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                }
                itemsIndexed(rows, key = { _, row -> extensionRowKey(row.id) }) { index, row ->
                    ExtensionOrderRow(
                        id = row.id,
                        name = row.name,
                        iconUrl = FixtureServer.DEMO_COVER + row.art,
                        kind = "Extension",
                        version = "1.${index + 2}.0",
                        position = index + 1,
                        count = rows.size,
                        health = row.health,
                        drag = drag,
                        dragEnabled = true,
                        onToggle = {},
                        onMoveUp = if (index > 0) ({}) else null,
                        onMoveDown = if (index < rows.lastIndex) ({}) else null,
                        onUninstall = {},
                        modifier = if (drag.draggingId == row.id) Modifier else Modifier.animateItem(),
                    )
                }
                item(key = "ext-fallback") {
                    ExtensionFallbackRow(name = "AniFuse fallback", iconUrl = null)
                }
                item(key = "ext-footer") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AddExtensionPill(onClick = {})
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExtensionTextAction("Enable all") {}
                            ExtensionTextAction("Reset order") {}
                        }
                    }
                }
            }
            Dock("profile", Modifier.align(Alignment.BottomCenter))
        }
    }

    @Composable
    private fun RoomsPage() {
        val rooms = listOf(
            RoomSummary("AniFuse Community", "kaito", "Night Market finale tonight, see you in the room", "21:42", 128, live = true, artworkUrl = FixtureServer.DEMO_BANNER + "night", unread = 3, id = "global", joined = true),
            RoomSummary("Paper Harbor", "ren", "anyone else rewatching before ep 5?", "21:10", 46, live = false, artworkUrl = FixtureServer.DEMO_COVER + "harbor", unread = 12, id = "anime-910001", joined = true),
            RoomSummary("Glass Rail", "mio", "that last shot of the tracks…", "Yesterday", 9, live = false, artworkUrl = FixtureServer.DEMO_COVER + "glass", unread = null, id = "anime-910003", joined = true),
            RoomSummary("Tide Garden", "yui", "new key visual just dropped", "Mon", 4, live = false, artworkUrl = FixtureServer.DEMO_COVER + "tide", unread = 1, id = "anime-910004", joined = true),
            RoomSummary("Night Market", "ren", "finale thread", "Sun", 31, live = false, artworkUrl = FixtureServer.DEMO_COVER + "night", unread = null, id = "anime-910002", joined = false),
        )
        Box(Modifier.fillMaxSize().background(KittySurfaces.page)) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
                RoomsDirectory(
                    rooms = rooms,
                    query = "",
                    onQuery = {},
                    tab = RoomsTab.Joined,
                    onTab = {},
                    artworkUrl = FixtureServer.DEMO_BANNER + "night",
                    signedIn = true,
                    statusLine = "Live",
                    onBack = {},
                    onOpenRoom = { _ -> },
                    onSignIn = {},
                    onRetry = null,
                    modifier = Modifier.padding(bottom = 92.dp),
                )
            }
            Dock("chat", Modifier.align(Alignment.BottomCenter))
        }
    }

    @Composable
    private fun Dock(selected: String, modifier: Modifier) {
        val tabs = remember {
            listOf(
                KittyNavTab("home", "Home", FluentuiSystemIconsHomeOutline, FluentuiSystemIconsHomeFilled),
                KittyNavTab("discover", "Discover", FluentuiSystemIconsMoviesAndTvOutline, FluentuiSystemIconsMoviesAndTvFilled),
                KittyNavTab("search", "Search", FluentuiSystemIconsSearchSparkleOutline, FluentuiSystemIconsSearchSparkleFilled),
                KittyNavTab("chat", "Chat", Icons.Outlined.ChatBubbleOutline, Icons.Filled.ChatBubble),
                KittyNavTab("library", "Library", FluentuiSystemIconsBookmarkOutline, FluentuiSystemIconsBookmarkFilled),
                KittyNavTab("profile", "Profile", FluentuiSystemIconsPersonOutline, FluentuiSystemIconsPersonFilled),
            )
        }
        KittyBottomNav(
            tabs = tabs,
            selectedId = selected,
            onSelect = {},
            modifier = modifier,
            profileTabId = "profile",
            profileImageUrl = FixtureServer.DEMO_COVER + "night",
        )
    }

    companion object {
        @JvmStatic
        @BeforeClass
        fun beforeAll() {
            FakeAndroidKeyStore.install()
            ShotNet.blockInternet()
        }
    }
}
