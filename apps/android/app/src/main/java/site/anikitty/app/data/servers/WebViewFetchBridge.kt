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
import java.net.URI
import kotlin.coroutines.resume

/**
 * Runs `fetch()` **inside** the site's own page context and returns the body.
 *
 * Cloudflare's Bot Management rejects plain OkHttp calls even when the phone
 * holds a valid `cf_clearance` cookie, because the TLS/JS fingerprint never
 * matches. A page-context fetch is indistinguishable from the site's own
 * requests, so an API that works in a browser works here too.
 */
fun interface WebFetchBridge {
    suspend fun fetch(url: String, method: String, body: String?): String?

    /**
     * Fetch [url] from a page loaded at [pageOrigin], with extra headers.
     * The default ignores the page and headers so callers that only need
     * [fetch] stay the same.
     */
    suspend fun fetchFrom(
        pageOrigin: String,
        url: String,
        method: String,
        body: String?,
        headers: Map<String, String> = emptyMap(),
    ): String? = fetch(url, method, body)

    object Noop : WebFetchBridge {
        override suspend fun fetch(url: String, method: String, body: String?): String? = null
    }
}

@SuppressLint("SetJavaScriptEnabled")
class WebViewFetchBridge(
    context: Context,
    private val timeoutMs: Long = 10_000L,
    private val userAgent: String =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Mobile Safari/537.36",
) : WebFetchBridge {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    override suspend fun fetch(url: String, method: String, body: String?): String? {
        val origin = runCatching {
            val u = URI(url)
            "${u.scheme}://${u.host}"
        }.getOrNull() ?: return null
        return renderOnOrigin(origin, url, method, body, emptyMap())
    }

    override suspend fun fetchFrom(
        pageOrigin: String,
        url: String,
        method: String,
        body: String?,
        headers: Map<String, String>,
    ): String? = renderOnOrigin(pageOrigin, url, method, body, headers)

    private suspend fun renderOnOrigin(
        origin: String,
        url: String,
        method: String,
        body: String?,
        headers: Map<String, String>,
    ): String? = suspendCancellableCoroutine { cont ->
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
            CookieManager.getInstance().setAcceptCookie(true)

            val payload = if (body == null) "null" else JSONArray("[$body]").optString(0).let { jsString(it) }
            val script = """
                window.__afFetch = '';
                (function(){
                  try {
                    fetch(${jsString(url)}, {
                      method: ${jsString(method.uppercase())},
                      credentials: 'include',
                      headers: ${jsHeaders(headers)}${if (body == null) "" else ","}
                      ${if (body == null) "" else "body: $payload"}
                    }).then(function(r){ return r.text(); })
                      .then(function(t){ window.__afFetch = t || ' '; })
                      .catch(function(e){ window.__afFetch = ' '; });
                  } catch (e) { window.__afFetch = ' '; }
                })();
            """.trimIndent()

            fun poll(remaining: Int) {
                if (done) return
                web.evaluateJavascript("window.__afFetch || ''") { raw ->
                    if (done) return@evaluateJavascript
                    val text = jsonString(raw).orEmpty()
                    when {
                        text.isNotBlank() -> finish(text)
                        remaining <= 0 -> finish(null)
                        else -> handler.postDelayed({ poll(remaining - 1) }, POLL_MS)
                    }
                }
            }

            web.webViewClient = object : WebViewClient() {
                override fun onPageFinished(wv: WebView?, pageUrl: String?) {
                    wv ?: return
                    wv.evaluateJavascript(script) { }
                    handler.postDelayed({ poll(POLL_ROUNDS) }, 600L)
                }
            }
            runCatching { web.loadUrl(origin) }.onFailure { finish(null) }
        }
    }

    private fun jsHeaders(extra: Map<String, String>): String {
        val all = linkedMapOf("Accept" to "application/json, text/plain, */*")
        extra.forEach { (name, value) ->
            if (name.isNotBlank() && value.isNotBlank()) all[name] = value
        }
        return all.entries.joinToString(prefix = "{", postfix = "}") { (name, value) ->
            "${jsString(name)}: ${jsString(value)}"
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
