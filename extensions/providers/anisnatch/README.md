# AniSnatch

Bundled resolver. AniSnatch keys its catalog by MyAnimeList id, so the hint's
`mal:<id>` is used first and AniList's `idMal` is the fallback.

The watch page is a JavaScript app. A hidden WebView opens
`https://anisnatch.to/watch/{malId}?ep={episode}`; the page calls its own
encrypted API and inserts the chosen server as the `#video-player` iframe. For
a dub request the WebView clicks the site's Dub item and waits for the iframe
to change from the sub stream.

The phone then follows two public pages with plain HTTP: the iframe page names
the `as.z0r0.top` player, and that player's markup names the
`c1.z0r0.top/.../master.m3u8` master. The playlist and segments are requested
with `Referer: https://as.z0r0.top/`, which is the only header the media host
asks for.

AniSnatch is not on the sub/dub latest feed; this resolver only answers a
specific episode. If the site has no dubbed server for the episode, a dub
request falls through to the other sources.
