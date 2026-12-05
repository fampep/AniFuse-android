# meguanime

On-device resolver compiled into the AniFuse app from this folder.

`https://meguanime.com/anime/19` is the AniList id. The only file used is their own library, `https://lib.meguanime.com/lib/{anilistId}/{sub|dub}/{episode}/index.m3u8`. English VTT from that same folder is kept when it is present. MegaPlay, VidHawk, ani.pm, and the other site scrapers on the page are never opened.

`quality` comes from a master playlist `RESOLUTION` when the library publishes one. `audio` is sub or dub. A missing fact stays null.

The extension version of meguanime is built here. The phone still plays the stream itself.

Copyright 2026 fampep. [Apache License 2.0](../../LICENSE).
