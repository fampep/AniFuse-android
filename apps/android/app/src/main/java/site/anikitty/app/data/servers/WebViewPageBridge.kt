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
    suspend fun render(url: String): String?

    /** Tests and players without a WebView fall through to plain HTTP. */
    object Noop : WebPageBridge {
        override suspend fun render(url: String): String? = null
    }
}

@SuppressLint("SetJavaScriptEnabled")
class WebViewPageBridge(
    context: Context,
    private val userAgent: String =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Mobile Safari/537.36",
    private val timeoutMs: Long = 8_000L,
) : WebPageBridge {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    override suspend fun render(url: String): String? =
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

                var best = ""
                // Client-rendered results arrive after onPageFinished. Poll a few
                // times and keep the longest body instead of trusting one snapshot.
                fun probe(web: WebView, remaining: Int) {
                    if (done) return
                    web.evaluateJavascript(HTML_PROBE) { raw ->
                        if (done) return@evaluateJavascript
                        val html = jsonString(raw).orEmpty()
                        if (html.length > best.length) best = html
                        if (remaining <= 0 || settleSatisfied(best)) {
                            finish(best.ifBlank { null })
                        } else {
                            handler.postDelayed({ probe(web, remaining - 1) }, POLL_MS)
                        }
                    }
                }

                handler.postDelayed({ finish(best.ifBlank { null }) }, timeoutMs.coerceAtLeast(1_500L))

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
                        handler.postDelayed({ probe(wv, PROBE_ROUNDS) }, SETTLE_MS)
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

    /** Big pages have already streamed their results; stop polling early. */
    private fun settleSatisfied(html: String): Boolean = html.length > 40_000

    private companion object {
        const val SETTLE_MS = 1_000L
        const val POLL_MS = 800L
        const val PROBE_ROUNDS = 5
        const val HTML_PROBE =
            "(function(){try{return document.documentElement.outerHTML||''}catch(e){return ''}})()"
    }
}
