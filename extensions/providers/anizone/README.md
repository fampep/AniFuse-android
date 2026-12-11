# anizone

Bundled resolver. The phone searches anizone.to and plays the episode that site embeds. AniList stays the catalog. This resolver only matches a title.

Search is `GET https://anizone.to/anime?search=`, and the same path under `index.php` when that is the page the site serves. The index/search page is an Alpine component: the anime list is embedded as `items: JSON.parse('[…]')`. Each item carries `slug`, `main_title` and `title_list` (translated names). A card matches when its main title, or another name on that same card, is the show. A movie or later season with a different title is left alone.

The site stores apostrophes as backticks (`Beyond Journey`s End`) and searches its own titles as a plain substring, so a query carrying a real apostrophe comes back empty and a card with a backtick never matches a plain AniList title. Every query is therefore asked with the site's spelling first, and apostrophes of any kind are dropped before titles are compared.

The episode page is `/anime/{id}/{number}`. The playable file is the HLS master in the `vidstackPlayer(JSON.parse('{…}'))` component (`src`), and its `subtitles` array (`file`, `language`, `format`) is kept. anizone.to serves the Japanese master with softsubs only — there is no English-dub audio file on the page, so a dub resolve returns a clear "no English dub" miss and the app falls through to a dub-capable provider. Sub resolves return the master + subtitle tracks.

Playback sends `Referer`, `Origin`, and `User-Agent` for anizone.to. The quality label is the tallest `RESOLUTION` on the master.

The extension version of anizone is built here. The phone still plays the stream itself.
