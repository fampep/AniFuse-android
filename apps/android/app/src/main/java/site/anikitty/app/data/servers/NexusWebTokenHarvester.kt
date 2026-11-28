// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Harvests Anime Nexus CDN tokens by loading the watch page in a hidden
 * WebView. On a real phone the invisible Turnstile / device-signal gate
 * usually clears; the player's first signed `video.m3u8?token=…&sessionId=…`
 * request is intercepted and returned to [AnimeNexusServer].
 */
class NexusWebTokenHarvester(
    context: Context,
    /**
     * Must fit inside [RESOLVE_TIMEOUT_MS] (7.5s) after catalog/episode fetches.
     * Longer waits are cancelled by the race and never return tokens.
     */
    private val timeoutMs: Long = 4_500L,
) : NexusTokenHarvester {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    override suspend fun harvest(request: NexusHarvestRequest): NexusHarvestedTokens? =
        suspendCancellableCoroutine { cont ->
            main.post {
                var webView: WebView? = null
                var finished = false
                val timeout = Runnable {
                    if (finished) return@Runnable
                    finished = true
                    destroy(webView)
                    if (cont.isActive) cont.resume(null)
                }

                fun complete(tokens: NexusHarvestedTokens?) {
                    if (finished) return
                    finished = true
                    main.removeCallbacks(timeout)
                    destroy(webView)
                    if (cont.isActive) cont.resume(tokens)
                }

                try {
                    seedCookies(request)
                    val view = WebView(app)
                    webView = view
                    configure(view)
                    view.webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            webRequest: WebResourceRequest?,
                        ): WebResourceResponse? {
                            val url = webRequest?.url?.toString().orEmpty()
                            // Master only — a first-seen manifest/segment token must not
                            // be treated as masterToken for the HLS root playlist.
                            if (nexusIsSignedMasterUrl(url)) {
                                val parsed = nexusParseSignedQuery(url)
                                if (parsed != null && parsed.masterToken.isNotBlank()) {
                                    val headers = webRequest?.requestHeaders.orEmpty()
                                    fun header(name: String): String =
                                        headers.entries.firstOrNull { it.key.equals(name, true) }
                                            ?.value.orEmpty()
                                    val enriched = parsed.copy(
                                        fingerprint = header("X-Client-Fingerprint")
                                            .ifBlank { header("X-Fingerprint") },
                                        accessToken = header("Authorization")
                                            .removePrefix("Bearer ").trim(),
                                        challenge = header("challenge"),
                                        encryptedSecret = header("encryptedSecret"),
                                    )
                                    main.post { complete(enriched) }
                                }
                            }
                            return super.shouldInterceptRequest(view, webRequest)
                        }
                    }
                    cont.invokeOnCancellation {
                        main.post {
                            finished = true
                            main.removeCallbacks(timeout)
                            destroy(webView)
                        }
                    }
                    main.postDelayed(timeout, timeoutMs)
                    view.loadUrl(request.watchUrl)
                } catch (_: Throwable) {
                    complete(null)
                }
            }
        }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configure(view: WebView) {
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, true)
        val settings = view.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.userAgentString = AnimeNexusServer.USER_AGENT
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
    }

    private fun seedCookies(request: NexusHarvestRequest) {
        val cm = CookieManager.getInstance()
        request.cookies.forEach { (name, value) ->
            cm.setCookie(AnimeNexusServer.SITE, "$name=$value; path=/; Secure")
            cm.setCookie(AnimeNexusServer.API, "$name=$value; path=/; Secure")
        }
        // Help the watch page reuse the resolve fingerprint.
        cm.setCookie(
            AnimeNexusServer.SITE,
            "application_viewable=1; path=/; Secure",
        )
        cm.flush()
    }

    private fun destroy(view: WebView?) {
        runCatching {
            view?.stopLoading()
            view?.loadUrl("about:blank")
            view?.webViewClient = WebViewClient()
            view?.destroy()
        }
    }
}
