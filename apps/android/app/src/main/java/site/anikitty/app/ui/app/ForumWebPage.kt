// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import site.anikitty.app.data.diagnostics.AppLog
import site.anikitty.app.data.diagnostics.LogCategory
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.KittySpace
import org.json.JSONObject

/**
 * The public feedback board, in the app.
 *
 * The site owns the board (accounts, posts, votes), so this is the real page
 * rather than a second client that could drift. The account session is written
 * into the page's localStorage before its scripts run, so a signed-in AniFuse
 * user lands on the composer instead of a login form.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ForumWebPage(
    initialUrl: String = "https://anikitty.moe/forum.html?ref=app",
    token: String?,
    username: String?,
    avatarUrl: String?,
    onBack: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    var web by remember { mutableStateOf<WebView?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    val seed = remember(token, username, avatarUrl) {
        if (token.isNullOrBlank() || username.isNullOrBlank()) {
            ""
        } else {
            val user = JSONObject()
                .put("username", username)
                .put("avatar_url", avatarUrl.orEmpty())
                .toString()
            """
            try {
              localStorage.setItem('anifuse_account_token', ${jsString(token)});
              localStorage.setItem('anifuse_account_user', ${jsString(user)});
            } catch (e) {}
            """.trimIndent()
        }
    }

    BackHandler {
        val view = web
        if (view != null && view.canGoBack()) view.goBack() else onBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.page),
    ) {
        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
            val uriHandler = LocalUriHandler.current
            SpacePageHeader(
                title = "Forum",
                subtitle = "Bugs, problems and ideas",
                onBack = onBack,
                eyebrow = "TALK",
                trailing = {
                    SpaceHeaderChrome {
                        SpaceChromeAction(
                            label = "Browser",
                            onClick = {
                                runCatching {
                                    uriHandler.openUri("https://anikitty.moe/forum.html?ref=app")
                                }
                            },
                        )
                    }
                },
            )
        }
        if (loading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(palette.accent.copy(alpha = 0.75f)),
            )
        }
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            loadsImagesAutomatically = true
                            userAgentString =
                                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
                                    "Chrome/131.0.0.0 Mobile Safari/537.36"
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        }
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                loading = true
                                if (seed.isNotBlank()) view?.evaluateJavascript(seed, null)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                loading = false
                                // The board reads the session on boot; write it again in
                                // case a reload happened before the seed ran.
                                if (seed.isNotBlank()) view?.evaluateJavascript(seed, null)
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest,
                                error: WebResourceError,
                            ) {
                                if (request.isForMainFrame) {
                                    loading = false
                                    failed = true
                                    AppLog.warn(
                                        LogCategory.FORUM,
                                        "Board failed to load (${error.errorCode}): " +
                                            error.description?.toString().orEmpty(),
                                    )
                                }
                            }
                        }
                        loadUrl(initialUrl)
                        web = this
                    }
                },
            )
            if (failed) {
                KittyEmptyState(
                    title = "Can't reach the forum",
                    body = "Check your connection. Your post stays saved on the site.",
                    actionLabel = "Try again",
                    onAction = {
                        failed = false
                        loading = true
                        web?.reload()
                    },
                    modifier = Modifier
                        .padding(KittySpace.lg)
                        .align(androidx.compose.ui.Alignment.Center),
                )
            }
        }
    }
}

private fun jsString(value: String): String {
    val escaped = value
        .replace("\\", "\\\\")
        .replace("'", "\\'")
        .replace("\n", "\\n")
        .replace("\r", "")
        .replace("<", "\\u003c")
    return "'$escaped'"
}
