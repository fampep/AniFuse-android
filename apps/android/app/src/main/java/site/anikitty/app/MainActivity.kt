// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import site.anikitty.app.cast.CastHardwareVolume
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import site.anikitty.app.data.anilist.AniListCodeExchange
import site.anikitty.app.data.anilist.AniListOAuth
import site.anikitty.app.data.account.ACCOUNT_PAIR_HOST
import site.anikitty.app.data.account.parseAccountPairCode
import site.anikitty.app.data.pair.PairOffer
import site.anikitty.app.data.pair.parsePairUri
import site.anikitty.app.R
import site.anikitty.app.ui.tv.selectsTelevision
import site.anikitty.app.ui.app.AppRoot
import site.anikitty.app.ui.app.AppLockScreen
import site.anikitty.app.data.auth.AppLock
import site.anikitty.app.ui.player.PipAutoEnter
import site.anikitty.app.ui.theme.AniKittyTheme

/** AppCompatActivity so Chromecast MediaRouteButton / dialogs inflate correctly. */
class MainActivity : AppCompatActivity() {
    private var oauthToken by mutableStateOf<String?>(null)
    private var oauthError by mutableStateOf<String?>(null)
    private var requestDemo by mutableStateOf(false)
    private var requestBrowse by mutableStateOf(false)
    private var pendingPair by mutableStateOf<PairOffer?>(null)
    private var pendingAccountPair by mutableStateOf<String?>(null)
    private var pendingTitleId by mutableStateOf<Int?>(null)
    private var pendingEpisode by mutableStateOf<Int?>(null)
    private var appLocked by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Phone/tablet chrome is a portrait layout. The theater overrides this
        // to sensor landscape while it is active, and restores portrait on exit.
        if (!selectsTelevision(
                resources.getBoolean(R.bool.is_television),
                resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK,
            )
        ) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        requestDemo = intent?.getBooleanExtra(EXTRA_DEMO, false) == true
        requestBrowse = intent?.getBooleanExtra(EXTRA_BROWSE, false) == true
        consumePairIntent(intent)
        consumeAccountPairIntent(intent)
        consumeOAuthIntent(intent)
        consumeMalIntent(intent)
        consumeTitleIntent(intent)
        val app = application as AnikittyApp
        // Optional app lock (Settings → App lock). A fresh start always asks.
        appLocked = savedInstanceState == null && AppLock.enabled(this) ||
            savedInstanceState != null && AppLock.shouldLockOnReturn(this)
        setContent {
            AniKittyTheme {
                Box(Modifier.fillMaxSize()) {
                AppRoot(
                    session = app.session,
                    savedPassphrase = app.savedPassphrase,
                    aniList = app.aniList,
                    aniListAuth = app.aniListAuth,
                    aniListSync = app.aniListSync,
                    accountStore = app.accountStore,
                    accountApi = app.accountApi,
                    accountSync = app.accountSync,
                    historyDao = app.database.watchHistoryDao(),
                    streamServers = app.streamServers,
                    anifuseApi = app.anifuseApi,
                    anifuseStore = app.anifuseStore,
                    pendingAniListToken = oauthToken,
                    pendingAniListError = oauthError,
                    onConsumedAniListToken = {
                        oauthToken = null
                        oauthError = null
                    },
                    requestDemo = requestDemo,
                    requestBrowse = requestBrowse,
                    pendingPair = pendingPair,
                    onConsumedPair = { pendingPair = null },
                    pendingAccountPairCode = pendingAccountPair,
                    onConsumedAccountPair = { pendingAccountPair = null },
                    pendingTitleId = pendingTitleId,
                    pendingEpisode = pendingEpisode,
                    onConsumedPendingTitle = {
                        pendingTitleId = null
                        pendingEpisode = null
                    },
                )
                if (appLocked) {
                    AppLockScreen(onUnlocked = {
                        AppLock.clearLeft(this@MainActivity)
                        appLocked = false
                    })
                }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (!appLocked && AppLock.shouldLockOnReturn(this)) appLocked = true
    }

    override fun onStop() {
        super.onStop()
        // Rotation is not leaving; PiP keeps playing and locks on the way back.
        if (!isChangingConfigurations && !appLocked) AppLock.markLeft(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_DEMO, false)) requestDemo = true
        if (intent.getBooleanExtra(EXTRA_BROWSE, false)) requestBrowse = true
        consumePairIntent(intent)
        consumeAccountPairIntent(intent)
        consumeOAuthIntent(intent)
        consumeMalIntent(intent)
        consumeTitleIntent(intent)
    }

    private fun consumeMalIntent(intent: Intent?) {
        if (!site.anikitty.app.data.mal.MalAccount.matchesCallback(intent)) return
        intent?.data?.let { site.anikitty.app.data.mal.MalAccount.handleCallback(it) }
        intent?.data = null
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        PipAutoEnter.onUserLeaveHint(this)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val step = CastHardwareVolume.onStep
        val direction = when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> 1
            KeyEvent.KEYCODE_VOLUME_DOWN -> -1
            KeyEvent.KEYCODE_VOLUME_MUTE -> 0
            else -> null
        }
        if (step != null && direction != null) {
            if (direction == 0 && event.repeatCount > 0) return true
            if (step(direction)) return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun consumePairIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "anikitty" || data.host != "pair") return
        val television = selectsTelevision(
            resourceFlag = resources.getBoolean(R.bool.is_television),
            uiMode = resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK,
        )
        if (!television) {
            pendingPair = parsePairUri(data.toString())
        }
        intent.data = null
    }

    /** TV QR (https://account.anikitty.moe/pair?c=…) or anikitty://tvpair?c=… on the phone. */
    private fun consumeAccountPairIntent(intent: Intent?) {
        val data = intent?.data ?: return
        val isLink = (data.scheme == "anikitty" && data.host == "tvpair") ||
            (data.scheme == "https" && data.host == ACCOUNT_PAIR_HOST && data.path == "/pair")
        if (!isLink) return
        val television = selectsTelevision(
            resourceFlag = resources.getBoolean(R.bool.is_television),
            uiMode = resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK,
        )
        if (!television) pendingAccountPair = parseAccountPairCode(data.toString())
        intent.data = null
    }

    private fun consumeOAuthIntent(intent: Intent?) {
        if (!AniListOAuth.matchesCallback(intent)) return
        // Only honor callbacks after Account → Link AniList (short-lived expectation + state).
        val expectedState = AniListOAuth.consumeLinkStarted(this)
        if (expectedState.isNullOrBlank()) {
            oauthToken = null
            oauthError = "Unexpected AniList callback — tap Sign in with AniList first"
            intent?.data = null
            return
        }
        runCatching {
            val code = AniListOAuth.parseRedirect(intent?.data, expectedState)
                ?: error("No authorization code in AniList redirect")
            oauthToken = null
            oauthError = null
            lifecycleScope.launch {
                runCatching { AniListCodeExchange.exchange(code) }
                    .onSuccess { token ->
                        oauthToken = token
                        oauthError = null
                    }
                    .onFailure { e ->
                        oauthToken = null
                        oauthError = e.message ?: "AniList exchange failed"
                    }
            }
        }.onFailure { e ->
            oauthToken = null
            oauthError = e.message ?: "AniList link failed"
        }
        intent?.data = null
    }

    /**
     * New-episode notification tap. The worker stores the AniList id (and the
     * episode when known); the app resolves it like a watch-history row.
     */
    private fun consumeTitleIntent(intent: Intent?) {
        val source = intent ?: return
        val data = source.data
        if (data != null && data.host.equals("anipm.pk", ignoreCase = true)) {
            val slug = data.pathSegments.lastOrNull().orEmpty()
            val id = Regex("""-(\d{2,7})-[a-z0-9]+$""", RegexOption.IGNORE_CASE)
                .find(slug)
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
            if (id != null && id > 0) {
                pendingTitleId = id
                pendingEpisode = null
                source.data = null
                return
            }
        }
        val id = source.getIntExtra(EXTRA_TITLE_ID, 0)
        if (id <= 0) return
        pendingTitleId = id
        pendingEpisode = source.getIntExtra(EXTRA_EPISODE, 0).takeIf { it > 0 }
        source.removeExtra(EXTRA_TITLE_ID)
        source.removeExtra(EXTRA_EPISODE)
    }

    companion object {
        const val EXTRA_DEMO = "demo"
        /** Public AniList catalog. Does not sign in and does not load the sample library. */
        const val EXTRA_BROWSE = "browse"
        const val EXTRA_TITLE_ID = "title_id"
        const val EXTRA_EPISODE = "episode"
    }
}
