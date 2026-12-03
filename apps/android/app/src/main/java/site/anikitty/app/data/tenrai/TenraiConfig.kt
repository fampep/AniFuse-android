package site.anikitty.app.data.tenrai

/**
 * Primary MyAnimeList metadata API: Tenrai (Jikan v4 response shapes, public,
 * no key — 4 req/s and 120 req/min per IP). Metadata only: never a stream source.
 *
 * Every Tenrai-backed surface builds its URLs from this one constant and sends
 * them through [TenraiHttp], which paces requests, honours Retry-After, caches
 * on disk and falls back to [TENRAI_FALLBACK_BASE] when Tenrai (beta) is down.
 * Never put an `X-Server-Key` in the app.
 */
internal const val TENRAI_BASE = "https://api.tenrai.org/v1"

/** Our own self-hosted Jikan v4 mirror — same shapes, used only when Tenrai fails. */
internal const val TENRAI_FALLBACK_BASE = "https://anikitty.moe/jikan/v4"
