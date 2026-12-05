# meguanime

On-device resolver compiled into the AniFuse app from this folder.

`https://meguanime.com/anime/19` is the AniList id. A full library file is `https://lib.meguanime.com/lib/{anilistId}/{sub|dub}/{episode}/index.m3u8`. A stub under 3 minutes, such as the 90-second Chainsaw Man dub, is replaced by MeguAnime's own `/api/stream` file on `cdn.meguanime.com`. MegaPlay, VidHawk, and ani.pm are never opened directly.

`quality` comes from a master playlist `RESOLUTION` when the library publishes one. `audio` is sub or dub. A missing fact stays null.

The extension version of meguanime is built here. The phone still plays the stream itself.

Copyright 2026 fampep. [Apache License 2.0](../../LICENSE).
