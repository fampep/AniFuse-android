# mkissa

On-device resolver compiled into the AniFuse app from this folder.

mkissa.to is a catalog. Search is a public GraphQL `shows` query on `api.mkissa.net`, matched by AniList id and, when a row carries none, by the show name. Episode sources are behind the site's aa-crypto lane, and everything here is plain HTTP: one bootstrap per session, one sealed episode query, one clock fetch per row.

## The lane

Read out of the site's own bundle and checked against the live endpoint:

- The site's build id is published at `/_app/version.json` (`{"version":"194"}`) and is used for the mask, the `x-build-id` header and the boot message.
- The boot epoch is a ten-year bucket: `floor(now / 315360000000)`. It is not a week.
- The mask is `frag ^ buildIdByte ^ ((i*178+186)&255) ^ ((piece*102+slot*196)&255)` over four base64 fragments.
- The boot token is `HMAC(HMAC(mask, "5QBMvTG:" + buildId), "lane/group/epoch/buildId/host")`, hex.
- The session key is `partB` from the bootstrap reply XOR the same mask; that key seals the episode query and opens the reply.

A token built this way is accepted by `client-crypto/v1/bootstrap` (verified live: HTTP 200 with `partB`, `epoch: 5`, `switchAt`). The fragments ship in the APK, so a mask rotation still needs a release; the build id and the epoch do not.

The sealed episode query is accepted too (the server resolves the persisted hash and does not reject the seal), but the site then gates `episode` behind a Turnstile check and a five-second throttle. Both arrive as GraphQL errors, so they map to soft provider messages instead of a hard block.

## Sources

Each `sourceUrl` is hex-obfuscated or already a URL. A `/apivtwo/…clock` path resolves over `/clock.json`, which answers with a `links` list of direct HLS/MP4 files and their subtitles. A row that already states a direct file is kept as it is, and iframe hosts are skipped. The file host requires a Referer of `https://mkissa.to/`.

`quality` comes from the clock link's stated resolution, else the episode's video height. `audio` is sub, dub, or raw. A missing fact stays null.

The extension version of mkissa is built here. The phone still plays the stream itself. In the app it is tried after reanime.

Copyright 2026 fampep. [Apache License 2.0](../../LICENSE).
