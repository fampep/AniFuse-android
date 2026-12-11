# VOE

On-device resolver for [voe.sx](https://voe.sx/).

voe.sx hosts the file. It does not list shows. The episode page on anihq.cc names the voe embed.

## Flow

1. `GET https://anihq.cc/home/` — `kiraConfig.nonce.search_actions`.
2. `GET /wp-admin/admin-ajax.php?action=instant_search&query=&nonce=` — title search. The show page banner filename confirms the AniList id when the site kept it. Otherwise the page title must be the same name.
3. `GET /watch/{slug}-episode-{n}/` — sub and dub buttons. Only a `voe.sx/e/` embed is opened. mixdrop is ignored.
4. voe.sx answers with a script redirect to the current player host. That page's `application/json` blob is ROT13, symbol-swapped, shifted, reversed, and base64-decoded to the HLS master.
5. Playback uses the player host as Referer. The HLS master leads. `fallback` is every MP4 the player names (1080, 720, 480); each is kept when its first bytes answer. A duplicate download URL is dropped.

A dub request never plays a sub file.

Copyright 2026 fampep. Apache License 2.0.
