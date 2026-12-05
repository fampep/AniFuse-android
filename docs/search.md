# Search

One page for anime, characters, people (voice actors and staff) and studios.
Discover shares the same filter sheet (`CatalogFilterSheet`) and engine.

## Speed

- **Local first.** `LocalSearchIndex` (history, list, titles seen this session,
  home shelves) answers on the first keystroke, offline too.
- **Query cache.** `SearchQueryCache`: 64 queries, fresh for 10 min, usable stale
  for 24 h. A longer query is narrowed from the longest cached complete prefix,
  so results show before the network answers.
- **Debounce.** 0 ms on a cache hit, 180 ms for titles, 450 ms for characters,
  people and studios (3+ letters on All).
- **Real cancellation.** A newer keystroke cancels the coroutine, which cancels
  the OkHttp call (`Call.await()`), the Tenrai rate-limiter wait (100 ms slices)
  and retry back-off.
- **Parallel sources, merged once.** AniList and public Tenrai title search run in
  parallel on page 1. Tenrai-only hits are resolved in one batched
  `mediaByMalIds` call and deduped by AniList id and MAL id (`mergeSearchHits`).
- **Budget.** Search uses at most 30 of Tenrai's 110 calls a minute (`SearchBudget`);
  the shared limiter still enforces 4 rps / 110 rpm and Retry-After.
- **Live count.** The filter sheet asks for a total only (`pageInfo.total`,
  perPage 1, or Tenrai pagination) 400 ms after the last change.

## Filters

AniList answers format, status, season and years, genres, tags, country,
episodes, duration, score and sort. Studio, age rating, source and dub run on MAL
data (Tenrai `/anime`); while one is on, tags, country, episodes and duration
are paused.
