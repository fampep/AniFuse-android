# animepahe

Bundled resolver. The phone plays what animepahe.pw serves through its kwik embeds.

**Cloudflare.** The site answers a bot check, so every call runs through a cookie jar. When an answer is a challenge page (`Just a moment…`, `Attention Required`, 403 / 503), the app loads the origin in a hidden WebView, harvests `cf_clearance`, seeds the jar, and repeats the call once. The same jar keeps the kwik.cx embed warm, and kwik gets its own clearance the first time it challenges.

**Flow.** `GET /api?m=search&q=` names the show and its session; `GET /api?m=release&id=&sort=episode_asc&page=` names the episode session; `GET /play/{show}/{episode}` lists one kwik embed per fansub, picture size, and audio (`data-src`, `data-resolution`, `data-audio`). The play page also states the AniList id in a `meta` tag, and a resolve that does not match the id the app asked for is a miss — a loose title match can never play the wrong show. Sub picks `jpn`, dub picks `eng`, and the tallest listed size wins.

**kwik.** The embed ships its master inside a packed script (`eval(function(p,a,c,k,e,d){…}(…))`); it is unpacked and `const source='…'` is read from the result. A page that already states `source` is read as is.

Playback sends the kwik `Referer` and the browser `User-Agent`. The quality label comes from the play page button, because the master playlist does not state one.

The extension version of animepahe is built here. The phone still plays the stream itself.
