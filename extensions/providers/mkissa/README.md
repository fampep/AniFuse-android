# mkissa

On-device resolver compiled into the AniFuse app from this folder.

mkissa.to is a catalog. Search is a public GraphQL `shows` query on `api.mkissa.net`, matched by AniList id and, when a row carries none, by the show name. Episode sources are behind the site's aa-crypto lane. The phone seals that query and opens the reply.

Each `sourceUrl` is hex-obfuscated or already a URL. A `/apivtwo/…clock` path is resolved over `/clock.json`, which answers with a `links` list of direct HLS/MP4 files and their subtitles. A row that already states a direct file (`type: player` with a named file, or a URL naming one) is kept as it is, and iframe hosts are skipped. The file host requires a Referer of `https://mkissa.to/`.

`quality` comes from the clock link's stated resolution, else the episode's video height. `audio` is sub, dub, or raw. A missing fact stays null. Subtitles come from the clock link when the host lists them. Intro and credits markers are read from the episode or link payload when the site sends them.

The crypto constants track the current site build (`194`). They are the fast path. When the site moves to a new build the bootstrap answers `invalid_boot_token`, and the resolver then reads the live build id and boot token off the site's own bootstrap call (a WebView request sniffer) and falls back to the reply the page itself received. That carries the provider through a build bump without an APK, at the cost of one page load. If the site moves its persisted episode-query hash, the resolver retries with the literal query text before giving up, and it re-keys the lane once when a session rotates mid-resolve.

The extension version of mkissa is built here. The phone still plays the stream itself. In the app it is tried after reanime.

Copyright 2026 fampep. [Apache License 2.0](../../LICENSE).
