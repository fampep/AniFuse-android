// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import kotlin.coroutines.resume

/**
 * Renders a URL in a hidden WebView and returns `document.documentElement.outerHTML`.
 *
 * Some sites ship no server-rendered markup at all (anizone's search page is a
 * client-rendered app). Scraping their HTML therefore finds nothing; letting the
 * page run its own JS first is the only way to see what the browser sees.
 */
fun interface WebPageBridge {
    suspend fun render(url: String, timeoutMs: Long = 8_000L): String?

    /** Tests and players without a WebView fall through to plain HTTP. */
    object Noop : WebPageBridge {
        override suspend fun render(url: String, timeoutMs: Long): String? = null
    }
}

@SuppressLint("SetJavaScriptEnabled")
class WebViewPageBridge(
    context: Context,
    private val userAgent: String =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Mobile Safari/537.36",
) : WebPageBridge {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    override suspend fun render(url: String, timeoutMs: Long): String? =
        suspendCancellableCoroutine { cont ->
            main.post {
                var done = false
                var view: WebView? = null
                val handler = Handler(Looper.getMainLooper())

                fun finish(html: String?) {
                    if (done) return
                    done = true
                    handler.removeCallbacksAndMessages(null)
                    view?.let { wv ->
                        runCatching {
                            wv.stopLoading()
                            wv.loadUrl("about:blank")
                            wv.destroy()
                        }
                    }
                    view = null
                    if (cont.isActive) cont.resume(html?.takeIf { it.length > 64 })
                }

                handler.postDelayed({ finish(null) }, timeoutMs.coerceAtLeast(1_500L))

                val web = WebView(app)
                view = web
                web.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    loadsImagesAutomatically = false
                    blockNetworkImage = true
                    userAgentString = userAgent
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                }
                CookieManager.getInstance().setAcceptCookie(true)
                web.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(wv: WebView?, pageUrl: String?) {
                        wv ?: return
                        handler.postDelayed({
                            wv.evaluateJavascript(HTML_PROBE) { raw ->
                                finish(jsonString(raw))
                            }
                        }, SETTLE_MS)
                    }
                }
                runCatching { web.loadUrl(url) }.onFailure { finish(null) }
            }
        }

    private fun jsonString(raw: String?): String? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty() || text == "null") return null
        return runCatching { JSONArray("[$text]").optString(0) }.getOrNull()
    }

    private companion object {
        const val SETTLE_MS = 1_400L
        const val HTML_PROBE =
            "(function(){try{return document.documentElement.outerHTML||''}catch(e){return ''}})()"
    }
}
