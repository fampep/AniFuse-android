# Aniyan

The Anikoto slot now resolves [aniyan.to](https://aniyan.to/home). The provider id stays `anikoto` so a saved pin still selects it.

`quality` comes from a resolution in the embed label (`1080p`, `4K`). `qualityRating` is set only when that label contains HD, FHD, UHD, SD, or HQ. `audio` is `SUB` or `DUB` from the track that was resolved.

Search is `GET /data/suggest?q=`. The show page is `GET /data/anime?slug=`. Aniyan returns that page as an object keyed `"0"`, `"1"`, …; the `"0"` row is the show and carries `ani_id`, `mal_id` and `chapters`. Servers are `GET /data/servers?chapter=`. Those links are MegaPlay embeds. Subtitles, qualities and seek sprites still come from MegaPlay. `MegaPlayCrypto.kt` reads the player key at runtime. Skip times from this provider are what the app uses for every stream.

Home cards come from `GET /data/home`. `is_sub` and `is_dub` are the hosted episode counts.

The extension version of Anikoto is built here. The phone still plays the stream itself.

Copyright 2026 fampep. [Apache License 2.0](../../LICENSE).
