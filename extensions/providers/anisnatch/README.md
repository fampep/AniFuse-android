# AniSnatch

Bundled resolver. AniSnatch keys episodes by MyAnimeList id, so the hint's
`mal:<id>` is used first and AniList's `idMal` is the fallback.

The public embed page is plain HTML:

`GET https://anisnatch.to/embed/server-1/mal/{malId}/{episode}/sub`

A dub request uses `dub` in that last segment. A 404 is a miss, not a block.
The page's `#player` iframe is `/video/embed-1/{token}/...` on the same site.
That page names an `as.z0r0.top` player, and that player's markup names the
`c1.z0r0.top/.../master.m3u8` master.

The phone follows those three pages with ordinary HTTP. It does not open a
WebView and it does not call the site's encrypted API. The playlist and its
segments are requested with `Referer: https://as.z0r0.top/`, which is the
header the media host asks for.

A "wait a second" gate on the player page is retried once, then reported as
unreachable so the race can move on. AniSnatch is not on the sub/dub latest
feed; this resolver only answers a specific episode.
