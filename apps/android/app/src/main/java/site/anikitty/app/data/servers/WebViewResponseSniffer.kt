// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import kotlin.coroutines.resume

/**
 * Captures the **body** of a request the site makes itself.
 *
 * Some sites sign their API calls with a token only their bundle can mint.
 * Replaying that call from OkHttp needs the exact token *and* the right
 * fingerprint. Instead this sniffer wraps `fetch` and `XMLHttpRequest` before
 * the app boots, loads the origin, and hands back the response the page got.
 */
fun interface WebResponseSniffer {
    suspend fun capture(urlMarker: String, origin: String): String?

    object Noop : WebResponseSniffer {
        override suspend fun capture(urlMarker: String, origin: String): String? = null
    }
}

@SuppressLint("SetJavaScriptEnabled")
class WebViewResponseSniffer(
    context: Context,
    private val timeoutMs: Long = 10_000L,
    private val userAgent: String =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Mobile Safari/537.36",
) : WebResponseSniffer {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    override suspend fun capture(urlMarker: String, origin: String): String? =
        suspendCancellableCoroutine { cont ->
            main.post {
                var done = false
                var view: WebView? = null
                val handler = Handler(Looper.getMainLooper())

                fun finish(text: String?) {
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
                    if (cont.isActive) cont.resume(text?.takeIf { it.isNotBlank() })
                }

                handler.postDelayed({ finish(null) }, timeoutMs.coerceAtLeast(2_000L))

                val marker = jsString(urlMarker)
                val hook = """
                    (function(){
                      if (window.__afCapHooked) return;
                      window.__afCapHooked = true;
                      window.__afCap = '';
                      var marker = $marker;
                      try {
                        var of = window.fetch;
                        window.fetch = function(){
                          var args = arguments;
                          var url = String(args[0] && args[0].url ? args[0].url : args[0]);
                          return of.apply(this, args).then(function(r){
                            try { if (url.indexOf(marker) >= 0) { r.clone().text().then(function(t){ window.__afCap = t || ' '; }); } } catch(e){}
                            return r;
                          });
                        };
                      } catch(e){}
                      try {
                        var ox = XMLHttpRequest.prototype.open;
                        XMLHttpRequest.prototype.open = function(method, url){
                          try {
                            var self = this;
                            if (String(url).indexOf(marker) >= 0) {
                              self.addEventListener('load', function(){
                                try { window.__afCap = self.responseText || ' '; } catch(e){}
                              });
                            }
                          } catch(e){}
                          return ox.apply(this, arguments);
                        };
                      } catch(e){}
                    })();
                """.trimIndent()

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
                web.webViewClient = object : WebViewClient() {
                    override fun onPageStarted(vw: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                        vw?.evaluateJavascript(hook, null)
                    }

                    override fun onPageFinished(wv: WebView?, pageUrl: String?) {
                        wv ?: return
                        wv.evaluateJavascript(hook, null)
                        handler.postDelayed({ poll(wv, POLL_ROUNDS) }, 900L)
                    }

                    fun poll(wv: WebView, remaining: Int) {
                        if (done) return
                        wv.evaluateJavascript("window.__afCap || ''") { raw ->
                            if (done) return@evaluateJavascript
                            val text = jsonString(raw).orEmpty()
                            if (text.isNotBlank()) {
                                finish(text)
                            } else if (remaining <= 0) {
                                finish(null)
                            } else {
                                handler.postDelayed({ poll(wv, remaining - 1) }, POLL_MS)
                            }
                        }
                    }
                }
                runCatching { web.loadUrl(origin) }.onFailure { finish(null) }
            }
        }

    private fun jsString(value: String): String =
        JSONArray().put(value).toString().removePrefix("[").removeSuffix("]")

    private fun jsonString(raw: String?): String? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty() || text == "null") return null
        return runCatching { JSONArray("[$text]").optString(0) }.getOrNull()
    }

    private companion object {
        const val POLL_MS = 250L
        const val POLL_ROUNDS = 32
    }
}
