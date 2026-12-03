package site.anikitty.app.data.tenrai

/**
 * Base URL for the MyAnimeList metadata API used across the app.
 *
 * This is our own self-hosted Jikan instance (same v4 response shapes as the
 * public Jikan API). Swap this single constant to move every Tenrai-backed
 * surface — title facts, episodes, arcs, characters, voice actors, reviews and
 * seasonal rails — to another mirror.
 */
internal const val TENRAI_BASE = "https://anikitty.moe/jikan/v4"
