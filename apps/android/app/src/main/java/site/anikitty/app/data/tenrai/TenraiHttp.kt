// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import site.anikitty.app.data.net.await
import site.anikitty.app.data.servers.ProviderHttp
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * The one HTTP client for Tenrai / Jikan metadata.
 *
 * - **Pacing:** at most 4 starts per second and 110 per minute per host (Tenrai
 *   allows 4 rps / 120 rpm per IP). Only real network calls count; disk cache
 *   hits are free.
 * - **Retry-After:** a 429 waits the advertised time (short waits only), pushes
 *   every later request back by the same amount, then retries.
 * - **Disk cache:** 16 MB OkHttp cache under cacheDir with TTLs rewritten per
 *   path ([tenraiTtlSeconds]) so title data lives as long as AniList's own media cache.
 * - **Fails silently:** 5xx or a dead socket retries once, then tries the
 *   self-hosted Jikan mirror, then any stale cached copy, then returns a 504
 *   response that callers already treat as "no data". A breaker skips the
 *   primary for a minute after repeated failures.
 * - Metadata only: no Nexus signing or stream interceptors, no API key.
 */
internal object TenraiHttp {
    private const val USER_AGENT = "AniFuse/1.0 (https://anikitty.moe; Android metadata client)"
    private const val CACHE_BYTES = 32L * 1024 * 1024

    internal val limiters = ConcurrentHashMap<String, TenraiRateLimiter>()
    internal val breaker = TenraiBreaker()

    @Volatile private var cacheDir: File? = null
    @Volatile private var built: OkHttpClient? = null

    /** Called once from Application.onCreate. Without it the client still works, memory-only. */
    fun init(cacheRoot: File) {
        if (cacheDir != null) return
        cacheDir = File(cacheRoot, "tenrai-http").also { it.mkdirs() }
        built = null
    }

    val client: OkHttpClient
        get() = built ?: synchronized(this) { built ?: build().also { built = it } }

    internal fun limiterFor(host: String): TenraiRateLimiter =
        limiters.getOrPut(host) { TenraiRateLimiter() }

    private fun build(): OkHttpClient {
        val builder = ProviderHttp.base.newBuilder()
            .dispatcher(Dispatcher().apply { maxRequests = 8; maxRequestsPerHost = 4 })
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
        cacheDir?.let { runCatching { builder.cache(Cache(it, CACHE_BYTES)) } }
        return builder
            .addInterceptor(TenraiHeadersInterceptor(USER_AGENT))
            .addInterceptor(TenraiRetryInterceptor(breaker = breaker, limiterFor = ::limiterFor))
            .addNetworkInterceptor(TenraiNetworkInterceptor(::limiterFor))
            .build()
    }

    /** Disk-cache-only read (stale allowed). Never opens a socket, never counts against the limiter. */
    fun peek(url: String): String? = runCatching {
        val request = Request.Builder().url(url)
            .cacheControl(CacheControl.Builder().onlyIfCached().maxStale(30, TimeUnit.DAYS).build())
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) null else response.body?.string()
        }
    }.getOrNull()

    /**
     * Cancellable GET: cancelling the coroutine cancels the OkHttp call, so a
     * stale search never keeps a thread or takes a rate-limit slot. Null on any
     * failure; [kotlinx.coroutines.CancellationException] still propagates.
     */
    suspend fun getStringAwait(url: String): String? {
        val call = client.newCall(Request.Builder().url(url).build())
        val response = try {
            call.await()
        } catch (e: IOException) {
            return null
        }
        return response.use { r ->
            if (!r.isSuccessful) {
                null
            } else {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { r.body?.string() }.getOrNull()
                }
            }
        }
    }

    /** Blocking GET for new call sites already on an IO dispatcher. Null on any failure. */
    fun getString(url: String): String? = runCatching {
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) null else response.body?.string()
        }
    }.getOrNull()
}

/** Sliding-window pacing: [perSecond] starts per 1s and [perMinute] per 60s. */
internal class TenraiRateLimiter(
    private val perSecond: Int = 4,
    private val perMinute: Int = 110,
    private val clock: () -> Long = System::currentTimeMillis,
    private val sleep: (Long) -> Unit = { Thread.sleep(it) },
) {
    private val starts = ArrayDeque<Long>()
    private var blockedUntil = 0L

    /**
     * Blocks until a request may start, then records the start. [isCancelled]
     * is checked before a slot is taken and while waiting (in short slices), so
     * a cancelled call leaves without spending the budget.
     */
    fun acquire(isCancelled: () -> Boolean = { false }) {
        while (true) {
            if (isCancelled()) throw IOException("Canceled")
            val wait = synchronized(this) {
                val now = clock()
                while (starts.isNotEmpty() && now - starts.first() >= 60_000L) starts.removeFirst()
                var w = (blockedUntil - now).coerceAtLeast(0L)
                val inSecond = starts.filter { now - it < 1_000L }
                if (inSecond.size >= perSecond) w = maxOf(w, 1_000L - (now - inSecond.first()))
                if (starts.size >= perMinute) w = maxOf(w, 60_000L - (now - starts.first()))
                if (w == 0L) starts.addLast(now)
                w
            }
            if (wait == 0L) return
            sleep(minOf(wait, CANCEL_SLICE_MS))
        }
    }

    private companion object {
        /** Longest single sleep, so cancellation is seen within this time. */
        const val CANCEL_SLICE_MS = 100L
    }

    /** Server said slow down (Retry-After): nothing starts before now + [ms]. */
    fun penalize(ms: Long) {
        synchronized(this) { blockedUntil = maxOf(blockedUntil, clock() + ms.coerceAtLeast(0L)) }
    }
}

/** Opens after [threshold] straight failures and stays open for [openMs]. */
internal class TenraiBreaker(
    private val threshold: Int = 3,
    private val openMs: Long = 60_000L,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private var failures = 0
    private var openUntil = 0L

    @Synchronized fun isOpen(): Boolean = clock() < openUntil

    @Synchronized fun success() {
        failures = 0
        openUntil = 0L
    }

    @Synchronized fun failure() {
        failures += 1
        if (failures >= threshold) {
            openUntil = clock() + openMs
            failures = 0
        }
    }
}

internal class TenraiHeadersInterceptor(private val userAgent: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder()
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .build()
        return chain.proceed(request)
    }
}

/** Runs only when OkHttp really goes to the network: paces it and sets the cache TTL. */
internal class TenraiNetworkInterceptor(
    private val limiterFor: (String) -> TenraiRateLimiter,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val hint = original.header(TENRAI_TTL_HINT)?.toLongOrNull()?.takeIf { it > 0 }
        val request = if (original.header(TENRAI_TTL_HINT) != null) {
            original.newBuilder().removeHeader(TENRAI_TTL_HINT).build()
        } else {
            original
        }
        limiterFor(request.url.host).acquire { chain.call().isCanceled() }
        val response = chain.proceed(request)
        if (!response.isSuccessful) return response
        val path = request.url.encodedPath
        val finished = path.endsWith("/full") && path.contains("/anime/") &&
            tenraiLooksFinished(runCatching { response.peekBody(FULL_PEEK_BYTES).string() }.getOrNull())
        val ttl = hint ?: tenraiTtlSeconds(path, request.url.query, finished)
        return response.newBuilder()
            .removeHeader("Pragma")
            .removeHeader("Expires")
            .header("Cache-Control", "public, max-age=$ttl")
            .build()
    }

    private companion object {
        const val FULL_PEEK_BYTES = 512L * 1024L
    }
}

/** Retry, Retry-After, mirror fallback, stale-on-error. Everything ends in a Response, never a crash. */
internal class TenraiRetryInterceptor(
    private val breaker: TenraiBreaker,
    private val limiterFor: (String) -> TenraiRateLimiter,
    private val sleep: (Long) -> Unit = { Thread.sleep(it) },
    private val clock: () -> Long = System::currentTimeMillis,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.method != "GET" || request.cacheControl.onlyIfCached) return chain.proceed(request)
        if (breaker.isOpen()) return fallbackOrStale(chain, request)

        var retries429 = 0
        var retriesOther = 0
        while (true) {
            if (chain.call().isCanceled()) throw IOException("Canceled")
            val attempt = runCatching { chain.proceed(request) }
            val response = attempt.getOrNull()
            if (response == null) {
                if (chain.call().isCanceled()) throw IOException("Canceled")
                if (retriesOther++ < 1) {
                    pause(300) { chain.call().isCanceled() }
                    continue
                }
                break
            }
            when {
                response.code == 429 -> {
                    val wait = tenraiRetryAfterMs(response.header("Retry-After"), clock())
                    response.close()
                    limiterFor(request.url.host).penalize(wait.coerceAtMost(60_000L))
                    if (retries429++ < 2 && wait <= MAX_INLINE_WAIT_MS) {
                        pause(wait) { chain.call().isCanceled() }
                        continue
                    }
                    return fallbackOrStale(chain, request)
                }
                response.code >= 500 -> {
                    response.close()
                    if (retriesOther++ < 1) {
                        pause(400) { chain.call().isCanceled() }
                        continue
                    }
                    break
                }
                else -> {
                    breaker.success()
                    return response
                }
            }
        }
        breaker.failure()
        return fallbackOrStale(chain, request)
    }

    /** Sleeps [ms] in short slices; a cancelled call stops waiting at once. */
    private fun pause(ms: Long, isCancelled: () -> Boolean = { false }) {
        try {
            var left = ms
            while (left > 0) {
                if (isCancelled()) throw IOException("Canceled")
                val slice = minOf(left, 100L)
                sleep(slice)
                left -= slice
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IOException("Interrupted")
        }
    }

    private fun fallbackOrStale(chain: Interceptor.Chain, request: Request): Response {
        if (chain.call().isCanceled()) throw IOException("Canceled")
        tenraiFallbackUrl(request.url)?.let { mirror ->
            val response = runCatching {
                chain.proceed(request.newBuilder().url(mirror).build())
            }.getOrNull()
            if (response != null) {
                if (response.isSuccessful || response.code == 404) return response
                response.close()
            }
        }
        val stale = CacheControl.Builder().onlyIfCached().maxStale(30, TimeUnit.DAYS).build()
        return chain.proceed(request.newBuilder().cacheControl(stale).build())
    }

    private companion object {
        const val MAX_INLINE_WAIT_MS = 15_000L
    }
}

/** Retry-After as seconds or an HTTP date; defaults to 2s when absent or unreadable. */
internal fun tenraiRetryAfterMs(header: String?, nowMs: Long): Long {
    val raw = header?.trim().orEmpty()
    raw.toLongOrNull()?.let { return (it * 1_000L).coerceIn(0L, 10 * 60_000L) }
    val date = runCatching {
        java.time.ZonedDateTime.parse(raw, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME)
            .toInstant().toEpochMilli()
    }.getOrNull()
    return if (date != null) (date - nowMs).coerceIn(0L, 10 * 60_000L) else 2_000L
}

/** Request header a caller may set to pick the cache lifetime (seconds). Stripped before the network. */
internal const val TENRAI_TTL_HINT = "X-AniFuse-Ttl"
internal const val TENRAI_TTL_HOUR = 60 * 60L
internal const val TENRAI_TTL_DAY = 24 * TENRAI_TTL_HOUR
internal const val TENRAI_TTL_WEEK = 7 * TENRAI_TTL_DAY
internal const val TENRAI_TTL_MONTH = 30 * TENRAI_TTL_DAY

/**
 * Cache lifetime by endpoint: lists move faster than a title's own facts.
 * [finished] (a finished show's `/full`) keeps title facts a week.
 */
internal fun tenraiTtlSeconds(path: String, query: String?, finished: Boolean = false): Long {
    val q = query.orEmpty()
    return when {
        q.startsWith("q=") || q.contains("&q=") -> 10 * 60L
        q.startsWith("ids=") || q.contains("&ids=") -> 6 * TENRAI_TTL_HOUR
        path.contains("/top/") -> 30 * 60L
        path.contains("/schedules") -> 3 * TENRAI_TTL_HOUR
        path.contains("/seasons") -> 3 * TENRAI_TTL_HOUR
        path.contains("/statistics/history") -> TENRAI_TTL_DAY
        path.contains("/statistics") -> 6 * TENRAI_TTL_HOUR
        path.contains("/episodes") -> TENRAI_TTL_HOUR
        path.endsWith("/characters") || path.endsWith("/staff") || path.endsWith("/pictures") ||
            path.endsWith("/external") || path.endsWith("/themes") || path.contains("/genres/") -> TENRAI_TTL_WEEK
        path.endsWith("/recommendations") -> 3 * TENRAI_TTL_DAY
        path.endsWith("/reviews") -> TENRAI_TTL_DAY
        path.endsWith("/news") || path.endsWith("/stacks") -> 12 * TENRAI_TTL_HOUR
        (path.contains("/people/") || path.contains("/characters/")) && path.endsWith("/full") -> TENRAI_TTL_WEEK
        finished && path.endsWith("/full") -> TENRAI_TTL_WEEK
        else -> 6 * TENRAI_TTL_HOUR
    }
}

/** A `/anime/{id}/full` body for a title that has finished airing (or a movie that is out). */
internal fun tenraiLooksFinished(body: String?): Boolean {
    if (body.isNullOrEmpty()) return false
    if (Regex("\"airing\"\\s*:\\s*true").containsMatchIn(body)) return false
    return Regex("\"status\"\\s*:\\s*\"Finished Airing\"").containsMatchIn(body)
}

/** `api.tenrai.org/v1/x` -> `anikitty.moe/jikan/v4/x`; null when [url] is not a primary URL. */
internal fun tenraiFallbackUrl(url: HttpUrl): HttpUrl? {
    val primary = TENRAI_BASE.toHttpUrlOrNull() ?: return null
    if (url.host != primary.host || !url.encodedPath.startsWith(primary.encodedPath)) return null
    val rest = url.encodedPath.removePrefix(primary.encodedPath.trimEnd('/'))
    val mirror = TENRAI_FALLBACK_BASE.toHttpUrlOrNull() ?: return null
    return url.newBuilder()
        .scheme(mirror.scheme)
        .host(mirror.host)
        .port(mirror.port)
        .encodedPath(mirror.encodedPath.trimEnd('/') + rest)
        .build()
}
