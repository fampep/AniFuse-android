# zanix

Bundled resolver. The phone plays what zanix.tr serves. AniList stays the catalog: both embeds are keyed by AniList id, so no title search is needed.

**Z-Cloud (tried first).** The embed is `https://zanixcloud.blog/e/ani/{anilistId}/{episode}/{sub|dub}`. It only answers when the request looks like the iframe navigation zanix.tr makes (`Sec-Fetch-Dest: iframe`, `Sec-Fetch-Mode: navigate`, `Sec-Fetch-Site: cross-site`). The page names the file it plays (`window.__ZX_FILE_ID`), the player asks `GET /nonce` for a one-shot token, and `GET /getSources?id={fileId}&s=zcdn` with `X-Requested-With: XMLHttpRequest` and `X-Playback-Nonce` answers with `result.file` (the HLS master on cdn.zanix.cyou), `result.tracks` (VTT and ASS subtitle files), and `result.intro` / `result.outro`. A stale nonce answers 403, so one fresh nonce is fetched and the call is repeated. cdn.zanix.cyou answers 403 without the `https://zanixcloud.blog/` Referer, so playback always sends it.

**R-Cloud (fallback).** The embed is `https://novuscloud.buzz/embed/hd-1/ani/{anilistId}/{episode}/{sub|dub}`. That page carries a one-shot `sourcesUrl` (`/stream/getSources?t=…`), and its JSON holds the master in `sources[0].file` — a relative `/p?t=…` path — plus the marks in `intro` and `outro`. Its variants are AES-128 with a key URI on the same host, which Media3 unwraps on its own. Its sidecar subtitle files answer 404, so the app's own subtitle library stays the caption source there.

A show or episode the player does not have answers with no file, which is a real miss. The quality label is the tallest `RESOLUTION` on the master.

The extension version of zanix is built here. The phone still plays the stream itself.
