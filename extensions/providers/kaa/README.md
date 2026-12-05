# kaa

On-device resolver compiled into the AniFuse app from this folder.

kaa.lt is KickAssAnime. Search is `POST /api/fsearch`. A show matches when the Japanese `title` or the English `title_en` is one of the hint names, so a romaji hint still finds an English catalog row. Episodes are `GET /api/show/{slug}/episodes?ep=&lang=` with `ja-JP` for the original audio and `en-US` for the English dub. The player is `GET /api/show/{slug}/episode/ep-{n}-{slug}`. The episode page is only used when that document has no VidStreaming url. VidStreaming's player id becomes `https://hls.krussdomi.com/manifest/{id}/master.m3u8`. Playback sends `Origin` and `Referer` of `https://krussdomi.com/`. Soft `.vtt` captions are kept when the player page lists them.

`quality` comes from the master playlist's `RESOLUTION`. `audio` is sub or dub. A missing fact stays null.

The extension version of kaa is built here. The phone still plays the stream itself.

Copyright 2026 fampep. [Apache License 2.0](../../LICENSE).
