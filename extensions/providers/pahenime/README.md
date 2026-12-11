# Pahenime

On-device resolver for [pahenime.com](https://pahenime.com/).

## Flow

1. `POST /api/catalog/find` with `{"q","page"}` — title search. The request must look like a same-origin fetch.
2. `GET /api/anime/{uuid}` — the AniList id confirms the season. Episode rows carry the player id.
3. `GET /stream/metadata/{id}` — picture sizes and audio tracks (`jpn` / `eng`).
4. `POST /stream/start/{id}` with `quality`, `audioIndex`, and an empty `serverUrl`.
5. The returned file is fMP4 HLS. Playlists wear an 8-byte PNG header and segments wear a JPEG header; the player drops that header before decode.

A dub request never plays a sub file.

Copyright 2026 fampep. Apache License 2.0.
