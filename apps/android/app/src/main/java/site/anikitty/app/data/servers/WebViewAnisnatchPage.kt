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
 * Renders the AniSnatch watch page in a hidden WebView and returns the
 * `#video-player` iframe the page itself inserts.
 *
 * The server list and its opaque `/video/` token come from AniSnatch's
 * encrypted API. Rather than reverse that bundle, this lets the page call its
 * own API. For a dub request it clicks the site's Dub item and waits for the
 * iframe to change from the sub stream.
 */
@SuppressLint("SetJavaScriptEnabled")
class WebViewAnisnatchPage(
    context: Context,
    private val timeoutMs: Long = 6_000L,
    private val userAgent: String =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Mobile Safari/537.36",
) : AnisnatchPage {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    override suspend fun playerFrame(watchUrl: String, dub: Boolean): String? =
        suspendCancellableCoroutine { cont ->
            main.post {
                var done = false
                var view: WebView? = null
                val handler = Handler(Looper.getMainLooper())
                var started = false
                var initial = ""
                var polls = MAX_POLLS

                fun finish(frame: String?) {
                    if (done) return
                    done = true
                    handler.removeCallbacksAndMessages(null)
                    view?.let { web ->
                        runCatching {
                            web.stopLoading()
                            web.loadUrl("about:blank")
                            web.destroy()
                        }
                    }
                    view = null
                    if (cont.isActive) cont.resume(frame?.takeIf { it.startsWith("http") })
                }

                fun probe(web: WebView) {
                    if (done) return
                    if (polls-- <= 0) {
                        finish(null)
                        return
                    }
                    web.evaluateJavascript(FRAME_PROBE) { raw ->
                        if (done) return@evaluateJavascript
                        val frame = jsonString(raw).orEmpty()
                        if (frame.isEmpty()) {
                            handler.postDelayed({ probe(web) }, POLL_MS)
                            return@evaluateJavascript
                        }
                        if (!dub) {
                            finish(frame)
                            return@evaluateJavascript
                        }
                        if (initial.isEmpty()) {
                            initial = frame
                        }
                        if (frame != initial) {
                            finish(frame)
                            return@evaluateJavascript
                        }
                        // The player may already be on screen before the site's
                        // dropdown has bound its click handler. Retrying is safe.
                        web.evaluateJavascript(DUB_CLICK) {}
                        handler.postDelayed({ probe(web) }, POLL_MS)
                    }
                }

                handler.postDelayed({ finish(null) }, timeoutMs.coerceAtLeast(2_000L))

                val web = WebView(app)
                view = web
                web.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    loadsImagesAutomatically = false
                    blockNetworkImage = true
                    mediaPlaybackRequiresUserGesture = false
                    userAgentString = userAgent
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                }
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
                web.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(wv: WebView?, url: String?) {
                        if (started) return
                        started = true
                        handler.postDelayed({
                            if (dub) wv?.evaluateJavascript(DUB_CLICK) {}
                            handler.postDelayed({ probe(web) }, SETTLE_MS)
                        }, START_DELAY_MS)
                    }
                }
                runCatching { web.loadUrl(watchUrl) }.onFailure { finish(null) }
            }
        }

    private fun jsonString(raw: String?): String? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty() || text == "null") return null
        return runCatching { JSONArray("[$text]").optString(0) }.getOrNull()
    }

    private companion object {
        const val START_DELAY_MS = 900L
        const val SETTLE_MS = 500L
        const val POLL_MS = 350L
        const val MAX_POLLS = 14

        const val FRAME_PROBE =
            "(function(){var f=document.getElementById('video-player');" +
                "return f?String(f.src||''):''})()"

        const val DUB_CLICK =
            "(function(){" +
                "var d=document.querySelector('#serverTypeMenu [data-type=\"dub\"]');" +
                "if(d){d.click();return true}return false})()"
    }
}
