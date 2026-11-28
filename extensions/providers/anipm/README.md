# ani.pm

Bundled resolver. **One** Store / Race card (`anipm`) — `ani.pm` / `ani.vg`
/ `anipm.pk` are only mirror domains on the brand Partner API, not a second
site. Public docs: https://ani.nz/developers.

The phone uses the official Partner catalogue, a soft brand native session
race, then AnimePapa Player API for Media3:

1. Resolve MAL from `mal:` on the title hint,
   `/api/partner/v1/lookup?anilist=`, or `/api/partner/v1/titles?q=`
   on brand mirrors (`ani.nz` first). Papa keeps `/api/v1/*` as catalogue
   backup when every brand edge CF-challenges OkHttp.
2. Soft brand `POST /api/session` races AnimePapa in parallel (1.2s soft
   budget; 405/501 / timeout = no demote). Brand wins cancel Papa mid-flight;
   Papa is the reliable HLS path when brand is Settlar-only.
3. Play `/playlists/{mal}_ep{n}/{sub|dub}.direct.pls?t=…` on this phone
4. [AnipmXorDataSource] honors `#EXT-X-BYTERANGE` (stream-XOR on read) and
   falls back to full PNG + IEND cut so Media3 sees clear MPEG-TS

Live origins:

**Brand** (Partner catalogue — CF clearance via hidden WebView):

- `https://ani.nz` (developers / Partner API home)
- `https://ani.pm`
- `https://ani.vg`
- `https://anipm.pk`

**Native HLS** (different product — Media3 session + PNG-XOR playlists):

- `https://animepapa.cyou` — AnimePapa Player API (also used by HinataTV)

Challenged brand hosts are demoted for 10 minutes so Play is not held by
serial Cloudflare challenge pages. The old `embed.settlar.io` session path
and the standalone `aninz` Race card are not used.

Copyright 2026 fampep. [Apache License 2.0](../LICENSE).
