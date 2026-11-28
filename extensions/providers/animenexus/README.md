# Anime Nexus

On-device resolver for [anime.nexus](https://anime.nexus/).

## Flow

1. `GET /api/anime/shows?search=…&hasVideos=1` — title search.
2. `GET /api/anime/details?id={uuid}` — confirm `anilist_id`.
3. `GET /api/anime/details/episodes?id={uuid}` — pick episode number.
4. `GET /api/anime/details/episode/stream?id={episodeUuid}` — HLS master + ASS captions + thumbnails.
5. Hidden WebView loads `/watch/{episodeUuid}` and intercepts the first signed
   `video.m3u8?token=…&requestType=master&sessionId=…` request (Turnstile /
   device-signal clears on a real phone GPU).
6. [NexusSigningInterceptor] reuses the harvested token for manifest / segment
   fetches while Media3 plays.

Sub-first. Dub resolves only when `video_meta.audio_languages` lists English.

Copyright 2026 fampep. Apache License 2.0.
