// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Clears Cloudflare / Turnstile gates on ani.pm brand origins by loading the
 * apex in a hidden WebView. On a real phone the challenge usually completes
 * and writes `cf_clearance` (plus `__cf_bm`) into [CookieManager]; those
 * cookies are returned to [AniPmServer] so OkHttp can reuse the session.
 *
 * Must finish inside the Race resolve budget — keep [timeoutMs] tight.
 */
class AnipmWebCfBridge(
    context: Context,
    private val timeoutMs: Long = 3_800L,
) : AnipmCfClearance {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    override suspend fun clear(origin: String): AnipmCfCookies? {
        val apex = origin.trim().trimEnd('/')
        if (apex.isBlank()) return null
        return suspendCancellableCoroutine { cont ->
            main.post {
                var webView: WebView? = null
                var finished = false
                val timeout = Runnable {
                    if (finished) return@Runnable
                    finished = true
                    val cookies = readCookies(apex)
                    destroy(webView)
                    if (cont.isActive) {
                        cont.resume(
                            if (anipmCfCookiesUsable(cookies)) {
                                AnipmCfCookies(origin = apex, cookies = cookies)
                            } else {
                                null
                            },
                        )
                    }
                }

                fun complete(cookies: Map<String, String>?) {
                    if (finished) return
                    finished = true
                    main.removeCallbacks(timeout)
                    destroy(webView)
                    if (cont.isActive) {
                        cont.resume(
                            cookies?.takeIf { anipmCfCookiesUsable(it) }?.let {
                                AnipmCfCookies(origin = apex, cookies = it)
                            },
                        )
                    }
                }

                try {
                    val view = WebView(app)
                    webView = view
                    configure(view)
                    view.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            val cookies = readCookies(apex)
                            if (anipmCfCookiesUsable(cookies)) {
                                complete(cookies)
                            }
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            // Stay inside the WebView so Turnstile can finish.
                            return false
                        }
                    }
                    cont.invokeOnCancellation {
                        main.post {
                            finished = true
                            main.removeCallbacks(timeout)
                            destroy(webView)
                        }
                    }
                    // Poll — CF often sets clearance before a clean onPageFinished.
                    val poll = object : Runnable {
                        override fun run() {
                            if (finished) return
                            val cookies = readCookies(apex)
                            if (anipmCfCookiesUsable(cookies)) {
                                complete(cookies)
                                return
                            }
                            main.postDelayed(this, 250L)
                        }
                    }
                    main.postDelayed(timeout, timeoutMs)
                    main.postDelayed(poll, 400L)
                    view.loadUrl("$apex/")
                } catch (_: Throwable) {
                    complete(null)
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configure(view: WebView) {
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cm.setAcceptThirdPartyCookies(view, true)
        val settings = view.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.userAgentString = AniPmServer.USER_AGENT
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
    }

    private fun readCookies(origin: String): Map<String, String> {
        val raw = CookieManager.getInstance().getCookie(origin).orEmpty()
        if (raw.isBlank()) return emptyMap()
        val out = linkedMapOf<String, String>()
        raw.split(';').forEach { part ->
            val trimmed = part.trim()
            val eq = trimmed.indexOf('=')
            if (eq <= 0) return@forEach
            val name = trimmed.substring(0, eq).trim()
            val value = trimmed.substring(eq + 1).trim()
            if (name.isNotBlank() && value.isNotBlank()) out[name] = value
        }
        return out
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

/** True when WebView handed us a clearance cookie OkHttp can replay. */
internal fun anipmCfCookiesUsable(cookies: Map<String, String>): Boolean {
    if (cookies.isEmpty()) return false
    return cookies.keys.any { name ->
        val n = name.lowercase()
        n == "cf_clearance" || n == "cf_clearance2" || n.startsWith("cf_clearance")
    }
}
