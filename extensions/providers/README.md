# Providers

On-device resolvers for AniFuse. The Android app compiles this folder.
Playback stays on the phone. This repository is where the extension version of each provider is built.

| Folder | Provider |
|---|---|
| [anikoto](./anikoto) | Anikoto → MegaPlay, then kotoplay.to if Anikoto is down. Skip times used for every provider |
| [gotaku](./gotaku) | Gotaku HLS unwrap |
| [reanime](./reanime) | reanime.cz |
| [mkissa](./mkissa) | mkissa.to direct files. Tried after reanime |
| [kaa](./kaa) | kaa.lt vidstream playlist |
| [animex](./animex) | animex.one playlist |
| [xanime](./xanime) | xanime.app playlist |
| [aninz](./aninz) | ani.nz playlist |
| [gogoanime](./gogoanime) | gogoanime.by playlist |
| [anizone](./anizone) | anizone.to playlist |
| [aniwaves](./aniwaves) | aniwaves.tv playlist |
| [animegg](./animegg) | animegg.org episode file |
| [anisnatch](./anisnatch) | anisnatch.to embed page → player page → `c1.z0r0.top` HLS |
| [anigato](./anigato) | anigato.lol playlist for the AniList id |
| [oneko](./oneko) | beta.0neko.cc AniList-keyed playlist |
| [anirex](./anirex) | anirex.to AniList watch API → FlixCloud |
| [animeheaven](./animeheaven) | animeheaven.me gate.php direct mp4 |
| [2dhive](./2dhive) | 2dhive.com MAL episode page → BabaStream / Wavy / HiAnime / HAdfree (never MegaPlay) |
| [hinatatv](./hinatatv) | hinatatv.site → AnimePapa PNG HLS |
| [mmani](./mmani) | mmani.com / AniBD AniList episodes → play.anien.top HLS |
| [anilight](./anilight) | anilight.live title search → session MP4 on the named proxy |
| [pahenime](./pahenime) | pahenime.com title search → AniList confirm → fMP4 playlist |
| [animetsu](./animetsu) | animetsu.site title search → proxy playlist, first segment must answer |
| [voe](./voe) | voe.sx files from the anihq.cc episode embed. Script redirect, then the playlist and every fallback MP4 |
| [meguanime](./meguanime) | meguanime.com own library only (never MegaPlay or the other scrapers) |
| [anv](./anv) | anv.to episode file |
| [animenexus](./animenexus) | anime.nexus AniList shows → signed AV1 HLS + soft ASS |
| [zanix](./zanix) | zanix.tr R-Cloud playlist keyed by AniList id |
| [animepahe](./animepahe) | animepahe.pw play page → kwik embed, Cloudflare clearance in a cookie jar |

Each resolver sets optional `quality`, `audio`, and `qualityRating` on `PlayableSource` only from data it parsed (HLS `RESOLUTION` / `CODECS` / `CHANNELS`, or the site’s own label). A missing fact stays null.

Copyright 2026 fampep. [Apache License 2.0](../LICENSE).
