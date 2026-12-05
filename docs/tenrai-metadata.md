# Tenrai metadata (MAL) in AniFuse

Tenrai (`https://api.tenrai.org/v1`, Jikan v4 shapes, public, no key) is a **metadata-only** source that
fills gaps next to AniList. It is never a stream source and never replaces AniList. Do not use
`/anime/{id}/streaming` for playback, and never ship an `X-Server-Key` (`/anime/bulk` needs one, so it is not used).

- Client: `data/tenrai/TenraiHttp.kt`. Paced to 4 rps / 110 rpm per host, honours `Retry-After`, one retry on 5xx,
  32 MB disk cache (TTL per endpoint, ETag revalidation), stale-on-error, breaker, automatic fallback to the self-hosted Jikan mirror
  (`TENRAI_FALLBACK_BASE`). Failures end as "no data"; the UI never shows a Tenrai error.
- Merge: `data/tenrai/TenraiMerge.kt`. AniList wins; Tenrai only fills empty cover / score / genres / episodes /
  studios. Alternate titles, MAL themes, MAL score/rank and MAL relations live in their own `AnimeSummary` fields and
  never feed stream matching (`synonyms`, `searchTitles()` are untouched).
- Lists never fetch per card: `rememberTenraiCards` reads the cache only; with `warm = true` a shelf sends one
  public `/anime?ids=` batch (`TenraiBatch`, 25 ids, at most 12 batches an hour) so every card shows its MAL score.

## TTLs (`tenraiTtlSeconds`)

| Path | TTL |
|---|---|
| `/full` | 6 h airing, 7 d finished (detected from the body) |
| `/statistics` | 6 h |
| `/statistics/history` | 24 h |
| `/episodes` | 1 h airing, 30 d finished (hint header from `TenraiEpisodes.load`) |
| `/characters`, `/staff`, `/pictures`, `/external`, `/themes`, `/genres` | 7 d |
| `/recommendations` | 3 d |
| `/reviews` | 1 d |
| `/news`, `/stacks` | 12 h |
| `/schedules`, `/seasons` | 3 h |
| `/anime?ids=` | 6 h |
| search (`q=`) | 10 min |

TMDB: title art 7 d (24 h while airing), season episodes as before.

## Where the data shows (public endpoints only)

- Title top: TMDB logo, romaji / Japanese sub-line, TMDB tagline and keywords, broadcast slot in Japan time and in
  the viewer's own time (`MalBroadcast`).
- Details: 30-day trend from `/statistics/history` (`TenraiCommunityStore.trend`, loads when the tab opens), MAL
  background, every alt title, "Officially on" service **names** (never links, never a source), characters with a
  dub-language switcher, grouped key staff with the full list behind "All", TMDB networks.
- Episodes: MAL title + romaji, TMDB overview first then MAL synopsis, TMDB still first. Episode art on a streaming
  CDN is never shown (`isStreamingCdnImage`, `malHostedImage`). RECAP / FILLER from MAL, FINALE from TMDB.
- More: PVs and music videos, source material as an info card with a MAL link-out (never a watch page), stacks
  ("Appears in lists") and MAL news, both loaded when the tab opens.
- Discover: "Airing this week" in the viewer's time (`TenraiScheduleStore`, reads the JST day before, of and after),
  studio / age rating / source / dub filters on the public `/anime` search (`TenraiCatalog`, ids mapped to AniList).
  Rx is never offered. Library rows show MAL rank.

Server-key endpoints (`/bulk`, `/ids`) are not used. Anything that needs them must go through a backend proxy.

## People pages

- **Person (MAL id)**: `people/{id}/full` (7 d) parsed by `parseTenraiPerson`; native name = family + given;
  `about` is split by `parsePersonAbout` into Details facts and prose; social handles and `website_url` become
  link-outs (`personLinks`, https only, never streaming). Years, formats and studios come from AniList
  `mediaByMalIds`; staff works AniList cannot date use up to 4 public `/anime?ids=` batches (25 each), only when
  the Staff tab opens. Pictures: `people/{id}/pictures` (7 d).
- **Worked together**: one `/anime/{id}/characters` call for each of the 8 most popular main-role titles (7 d),
  only while Overview is open. The dub language tag comes from the same calls.
- **MAL <-> TMDB**: no shared id. `samePerson` merges only when the name key matches AND the birthday or the
  native name agrees; a name-only match never merges. The answer is kept 7 d (`pmatch{id}`). TMDB person is one
  call with `combined_credits,external_ids,images`, slimmed and cached on disk 7 d.
- **Character**: `characters/{id}/full` (7 d) with voice actors per language; the story text is hidden until
  opened. Library state and "Your history" read the phone's watch history only.
