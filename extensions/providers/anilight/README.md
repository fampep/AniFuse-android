# AniLight

On-device resolver for [anilight.live](https://anilight.live/).

## Flow

1. `GET /api/search?q=…` — title search. The row's `anilistId` picks the season.
2. `POST /api/sources/verify` with `{"token":"direct"}` — short session.
3. `GET /api/sources?slug=…&episode=…&language=sub|dub` with `x-source-session`.
4. File tokens play from the `streamProxies` host at `/e/{token}` as plain MP4.
5. Caption tokens play from `/api/proxy/captions?token=`.

A dub request never plays a sub file. Backup sources are used only when the primary list is empty.

Copyright 2026 fampep. Apache License 2.0.
