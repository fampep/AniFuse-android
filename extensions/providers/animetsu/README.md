# Animetsu

On-device resolver for [animetsu.site](https://animetsu.site/).

## Flow

1. `GET https://api.animetsu.site/v2/api/search?q=` — title search. The row's `anilist_id` picks the season.
2. `GET /v2/api/anime/audio/{id}/{episode}` — sub and dub availability.
3. `GET /v2/api/anime/servers/{id}/{episode}` — server order. The default server leads.
4. `GET /v2/api/anime/oppai/{id}/{episode}?server=&source_type=sub|dub` — proxy playlist, captions, and skip times.
5. A server is kept only when the proxy playlist is HLS and its first segment answers. An embed iframe is never used.

A dub request never plays a sub file.

Copyright 2026 fampep. Apache License 2.0.
