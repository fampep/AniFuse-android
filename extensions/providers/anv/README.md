# anv

On-device resolver compiled into the AniFuse app from this folder.

`https://anv.to/anime/fool-night-faef2-episode-1` is their slug plus the episode number. Search is `POST /api/catalog` `SearchAnime`. The episode file is `POST /api/episode`, then their own `/stream/.../index.m3u8`. Playback sends the watch cookie from `anv.to`. A source whose media playlist does not open is skipped.

`quality` comes from the master playlist `RESOLUTION`. `audio` is sub or dub. A missing fact stays null.

The extension version of anv is built here. The phone still plays the stream itself.

Copyright 2026 fampep. [Apache License 2.0](../../LICENSE).
