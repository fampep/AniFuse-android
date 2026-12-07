# uniquestream

On-device resolver for [anime.uniquestream.net](https://anime.uniquestream.net/).

## Flow

1. `GET /api/v1/search?query=<title>` — find the series by title.
2. `GET /api/v1/series/<series_id>` — read the seasons.
3. `GET /api/v1/season/<season_id>/episodes` — list episodes.
4. `GET /api/v1/episode/<content_id>/media/hls/en` — original Japanese master
   plus every dubbed `versions.hls` entry.

Playlists are plain HLS on `get4.mediacache.cc`, signed with `?sign=…&expires=…`.
Sub uses the original (`hls`); dub uses the first English `versions.hls` entry.
