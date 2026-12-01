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
import kotlin.coroutines.resume

/**
 * Captures the headers of a request the site makes itself.
 *
 * mkissa's client-crypto bootstrap is signed with an `x-aa-boot` token that
 * only the site's obfuscated bundle can produce. Rather than reverse it, this
 * sniffer loads the origin, waits for the site to call the endpoint and hands
 * back that request's headers, which are valid for the same build id.
 */
fun interface WebRequestSniffer {
    suspend fun headersFor(urlMarker: String, origin: String): Map<String, String>?

    object Noop : WebRequestSniffer {
        override suspend fun headersFor(urlMarker: String, origin: String): Map<String, String>? = null
    }
}

@SuppressLint("SetJavaScriptEnabled")
class WebViewRequestSniffer(
    context: Context,
    private val timeoutMs: Long = 9_000L,
    private val userAgent: String =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Mobile Safari/537.36",
) : WebRequestSniffer {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    override suspend fun headersFor(urlMarker: String, origin: String): Map<String, String>? =
        suspendCancellableCoroutine { cont ->
            main.post {
                var done = false
                var view: WebView? = null
                val handler = Handler(Looper.getMainLooper())

                fun finish(headers: Map<String, String>?) {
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
                    if (cont.isActive) cont.resume(headers?.takeIf { it.isNotEmpty() })
                }

                handler.postDelayed({ finish(null) }, timeoutMs.coerceAtLeast(2_000L))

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
                    override fun shouldInterceptRequest(
                        vw: WebView?,
                        request: WebResourceRequest?,
                    ): WebResourceResponse? {
                        val url = request?.url?.toString().orEmpty()
                        if (!done && url.contains(urlMarker, ignoreCase = true)) {
                            val headers = request?.requestHeaders.orEmpty()
                                .mapKeys { it.key.lowercase() }
                            main.post { finish(headers) }
                        }
                        return null
                    }
                }
                runCatching { web.loadUrl(origin) }.onFailure { finish(null) }
            }
        }
}
