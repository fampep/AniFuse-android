// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import kotlin.coroutines.resume

/**
 * Opens a watch page in a hidden WebView and returns the HLS playlist its own
 * player loads.
 *
 * Some sites hand the API a short opaque token and only their bundle turns it
 * into a CDN URL, with the key baked into the rendered page. Reversing that is
 * fragile, so this lets the page decode it and reports the `*.m3u8` it asks for.
 */
fun interface WebStreamSniffer {
    suspend fun playlist(pageUrl: String, hostHints: List<String>): String?

    object Noop : WebStreamSniffer {
        override suspend fun playlist(pageUrl: String, hostHints: List<String>): String? = null
    }
}

/**
 * Picks the playlist to play from the URLs a page fetched: a host that belongs
 * to the site's listed servers wins, otherwise the first `m3u8`.
 */
internal fun webStreamPick(urls: List<String>, hostHints: List<String>): String? {
    val playlists = urls.map { it.trim() }
        .filter { it.startsWith("http") && it.lowercase().contains("m3u8") }
    if (playlists.isEmpty()) return null
    if (hostHints.isNotEmpty()) {
        playlists.firstOrNull { url ->
            val lowered = url.lowercase()
            hostHints.any { lowered.contains(it.lowercase()) }
        }?.let { return it }
    }
    return playlists.first()
}

@SuppressLint("SetJavaScriptEnabled")
class WebViewStreamSniffer(
    context: Context,
    private val timeoutMs: Long = 14_000L,
    private val userAgent: String =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Mobile Safari/537.36",
) : WebStreamSniffer {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    override suspend fun playlist(pageUrl: String, hostHints: List<String>): String? =
        suspendCancellableCoroutine { cont ->
            main.post {
                var done = false
                var view: WebView? = null
                val handler = Handler(Looper.getMainLooper())
                var best = ""

                fun finish(url: String?) {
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
                    if (cont.isActive) cont.resume(url?.takeIf { it.startsWith("http") })
                }

                fun accept(url: String) {
                    if (done) return
                    val picked = webStreamPick(listOf(url), hostHints) ?: return
                    if (hostHints.any { picked.lowercase().contains(it.lowercase()) }) {
                        finish(picked)
                    } else if (best.isBlank()) {
                        best = picked
                    }
                }

                handler.postDelayed({ finish(best.ifBlank { null }) }, timeoutMs.coerceAtLeast(4_000L))
                handler.postDelayed({
                    val web = view ?: return@postDelayed
                    web.evaluateJavascript(PROBE) { raw ->
                        val text = raw?.trim().orEmpty()
                        if (text.isEmpty() || text == "null") return@evaluateJavascript
                        runCatching {
                            val rows = JSONArray(text)
                            val urls = ArrayList<String>(rows.length())
                            for (i in 0 until rows.length()) urls += rows.optString(i)
                            webStreamPick(urls, hostHints)?.let { finish(it) }
                        }
                    }
                }, PROBE_DELAY_MS)

                val web = WebView(app)
                view = web
                web.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    loadsImagesAutomatically = false
                    blockNetworkImage = true
                    userAgentString = userAgent
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                }
                web.webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        vw: WebView?,
                        request: WebResourceRequest?,
                    ): WebResourceResponse? {
                        accept(request?.url?.toString().orEmpty())
                        return null
                    }

                    override fun onPageFinished(vw: WebView?, url: String?) {
                        vw ?: return
                        handler.postDelayed({ finish(best.ifBlank { null }) }, PAGE_SETTLE_MS)
                    }
                }
                runCatching { web.loadUrl(pageUrl) }.onFailure { finish(null) }
            }
        }

    private companion object {
        const val PAGE_SETTLE_MS = 9_000L
        const val PROBE_DELAY_MS = 6_000L

        /** Runs inside the page: every HLS URL this document has fetched so far. */
        const val PROBE = """
            (function(){
              try {
                var out = [];
                var seen = {};
                function add(u){
                  if (!u || typeof u !== 'string') return;
                  if (u.indexOf('.m3u8') < 0 && u.indexOf('m3u8') < 0) return;
                  if (seen[u]) return;
                  seen[u] = 1;
                  out.push(u);
                }
                try {
                  var v = document.querySelector('video');
                  if (v) { add(v.currentSrc); add(v.src); }
                } catch(e){}
                try {
                  var list = performance.getEntriesByType('resource') || [];
                  for (var i = 0; i < list.length && out.length < 12; i++) add(list[i].name);
                } catch(e){}
                return JSON.stringify(out);
              } catch(e) { return '[]'; }
            })()
        """
    }
}
