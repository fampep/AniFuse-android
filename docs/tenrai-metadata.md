# Tenrai metadata (MAL) in AniFuse

Tenrai (`https://api.tenrai.org/v1`, Jikan v4 shapes, public, no key) is a **metadata-only** source that
fills gaps next to AniList. It is never a stream source and never replaces AniList. Do not use
`/anime/{id}/streaming` for playback, and never ship an `X-Server-Key` (`/anime/bulk` needs one, so it is not used).

- Client: `data/tenrai/TenraiHttp.kt`. Paced to 4 rps / 110 rpm per host, honours `Retry-After`, one retry on 5xx,
  16 MB disk cache (TTL per endpoint), stale-on-error, breaker, automatic fallback to the self-hosted Jikan mirror
  (`TENRAI_FALLBACK_BASE`). Failures end as "no data"; the UI never shows a Tenrai error.
- Merge: `data/tenrai/TenraiMerge.kt`. AniList wins; Tenrai only fills empty cover / score / genres / episodes /
  studios. Alternate titles, MAL themes, MAL score/rank and MAL relations live in their own `AnimeSummary` fields and
  never feed stream matching (`synonyms`, `searchTitles()` are untouched).
- Lists never fetch per card: `rememberTenraiCards` reads the disk cache only; `TenraiEnricher.warm` is capped
  (6 per call, 30 per hour) and only used for library rows that have no data.
