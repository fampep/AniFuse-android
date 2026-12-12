# AniFuse extension protocol — 1.6

Manifest `apiVersion` stays **1**. Protocol 1.1 through 1.5 only add optional fields. A body with only `url` still plays. The phone speaks **1.6** and accepts every 1.x body. Unknown JSON keys are ignored.

On-device resolvers are not an HTTP protocol version. The store says "on this phone" for those. A community extension says "remote resolve". Old store rows that still say `protocol: "1.1"` are accepted; the card shows the protocol the phone speaks.

## Changelog

### 1.6

This is the change that makes a remote extension able to work like an on-device resolver.

- A resolve may return `continue` instead of `sources`. The phone performs that next request, up to 3 hops. Suggest → page → servers → embed no longer has to finish inside one 30s POST.
- `continue.url` must be on the extension's own host. A URL on any other host is ignored. The phone is not an open proxy.
- If `sources` is present, those play and `continue` is not followed.
- `sources[].qualities` is a ladder (`height`, `url`, `label`). Each rung is its own playable file, so a dead 1080 does not throw away the 720.
- The request `client.playback` says this phone plays HLS, named audio, PNG strip, and VTT/SRT/ASS. It does not play DASH. A server can omit what this phone will drop.

### 1.5

- `malId` on the resolve request when the title hint carries `mal:<id>`. Servers no longer have to parse the hint string.
- Structured errors: `{ "error", "code", "retryable" }`. `not_found` and `no_audio` are misses. `down` marks the extension down. `retry` is tried once. A 1.0 `{ "error" }` body still works; HTTP 404 is a miss.
- `POST /v1/availability` when `capabilities` contains `"availability"`. The title page uses that episode map for Sub/Dub filters and falls back to its own lookup when the call is missing.
- `POST /v1/batch` when `capabilities` contains `"batch"`. A pinned extension resolves the warmed episode and the one after it in one call. The next episode is cached.
- `sources[].audioTracks` lists named renditions (`language`, `label`). When the asked-for language is in that list and another language is too, the phone locks it the same way `namedAudio` does.
- The client object now includes `capabilities`: `availability`, `batch`, `errors`, `namedAudio`.

### 1.4

- One version. The client sends `X-AniFuse-Protocol: 1.4`. The store no longer stamps on-device sources as protocol 1.1.
- `sources[].namedAudio` is true when Sub and Dub are renditions in one master. Pair it with `audioLanguage` (`ja` or `en`). Omit it for a single untagged track.
- `expiresAtMs` and top-level `ttlMs` are honored. A URL past `expiresAtMs` is dropped. A warm cache entry dies at the soonest expiry, not only at the client's 12 minute cap.
- A server that declares `"health"` and is already marked down is probed before another full resolve. A failed probe skips the 30s timeout. A server that does not declare health is unchanged.
- Documented fields the client already accepted: `hls`, `audioLanguage`, `serverName`, `priority`.

### 1.3

- Optional `GET {baseUrl}/v1/health` readiness probe: `200 {"ok": true}`.
- Optional manifest `healthPath` (default `/v1/health`) and `capabilities` (`"health"`, `"batch"`, `"search"`).
- Optional per-source `expiresAtMs` (epoch ms) and top-level `ttlMs` so a client may cache a resolved URL only while it is still valid.
- The client sends `X-AniFuse-Protocol: 1.3` and accepts gzip for request and response bodies.

### 1.2

- Optional per-source `skip` with intro and credits ranges for that exact stream.
- Omitted or invalid ranges mean “no marker”. The app then tries AniSkip, matched to the playing duration.
- A 1.0 or 1.1 body that does not send `skip` is unchanged.

### 1.1

- Optional per-source `quality`, `audio`, and `qualityRating`.
- Omitted fields mean “unknown”. The app shows no badge for a missing field.
- Built-in resolvers (Anikoto, Gotaku, reanime, anivault) fill the same fields when the playlist or provider label actually states them. They do not invent a grade from height.

### 1.0

- Manifest, `POST /v1/resolve`, headers, subtitles, `stripBytes`.

## Roles

| Component | Responsibility |
|---|---|
| AniFuse APK | Auth VPS, AniList browse, Media3 + Chromecast playback |
| Extension HTTP service | Map AniList → playable URL(s) + request headers |
| Manifest (GitHub) | Discoverability + install metadata |

## Manifest discovery

Primary file: `anikitty-extension.json` (repo root).

Required fields: `apiVersion`, `id`, `name`, `version`, `baseUrl`, `iconUrl`.  
Optional: `description`, `author`, `homepage`, `resolvePath`, `siteUrl`, `nsfw`, `healthPath`, `capabilities`.

- `iconUrl` — HTTPS brand/favicon of the **site you scrape or front** (shown in the Extension Store).
- `siteUrl` — recommended public origin of that site.
- `healthPath` — GET path for a cheap readiness probe. Defaults to `/v1/health`.
- `capabilities` — string array of optional endpoints this server implements. Recognized values: `"health"`, `"availability"`, `"batch"`. Unknown values are ignored.

`resolvePath` defaults to `/v1/resolve`.

## Health (1.3)

`GET {baseUrl}{healthPath}` — no auth, no body.

```ts
200 { "ok": true, "latencyMs": 0, "version": "1.2.3" }
```

- `ok` is required; `latencyMs` and `version` are optional.
- Any non-2xx, or `{"ok": false}`, marks the extension down so the app can
  cheaply probe it before spending a full resolve timeout.
- Declare `"health"` in `capabilities` when you implement it.

## Continue (1.6)

When the scrape has another step and no playable URL yet:

```json
{
  "continue": {
    "url": "https://your-extension.example/v1/resolve",
    "method": "POST",
    "body": { "step": "servers", "token": "abc" }
  }
}
```

The phone sends that request with the same protocol headers. `method` may be `GET`. The host must be your `baseUrl` host. Three hops is the limit. A body that already has `sources` is played and `continue` is ignored.

## Ladder (1.6)

```json
{
  "url": "https://cdn.example/auto.m3u8",
  "qualities": [
    { "height": 1080, "url": "https://cdn.example/1080.m3u8" },
    { "height": 720, "url": "https://cdn.example/720.m3u8" }
  ]
}
```

Each rung is a separate file. The phone tries the highest first and keeps the others when that CDN refuses.

## Availability (1.5)

`POST {baseUrl}/v1/availability` when `capabilities` contains `"availability"`.

```ts
{ anilistId: number; titleHint?: string | null; malId?: number }
```

```ts
{
  episodes: Array<{ number: number; sub?: boolean; dub?: boolean }>;
  subCount?: number;
  dubCount?: number;
}
```

`is_sub` / `is_dub` as `1` or `0` are accepted. The phone uses this for the Sub/Dub filters. A failed call falls back to the phone's own lookup. Playback does not wait on it.

## Batch (1.5)

`POST {baseUrl}/v1/batch` when `capabilities` contains `"batch"`.

```ts
{ items: Array<{ anilistId: number; episode: number; audio: "sub" | "dub"; titleHint?: string | null; malId?: number }> }
```

```ts
{ results: Array<{ episode: number; sources?: Source[]; error?: string; code?: string }> }
```

At most 8 items. A pinned extension uses this to warm the next episode in the same call as the one being prepared. Other sources still race when batch is absent.

## Errors (1.5)

```json
{ "error": "Episode not found", "code": "not_found", "retryable": false }
```

| `code` | Meaning |
|---|---|
| `not_found` | This episode is not on the site. Not retried. Does not mark the extension down. |
| `no_audio` | The other language exists; this one does not. Same as a miss. |
| `down` | The extension is down. Not retried. The next race skips it until health says otherwise. |
| `retry` | Try the request once more. |

Omit `code` on a 1.0 server. HTTP 404 is `not_found`. Any other non-2xx is retried once when `retryable` is true or the status is 5xx.

## Resolve

### Request

`POST {baseUrl}{resolvePath}`  
`Content-Type: application/json`

```ts
{
  anilistId: number;   // > 0
  episode: number;     // > 0
  audio: "sub" | "dub";
  titleHint?: string | null;
  malId?: number;      // MyAnimeList id when the phone knows one
}
```

### Response

`200 application/json`

```ts
{
  sources: Array<{
    url: string;                          // absolute http(s) media URL
    headers?: Record<string, string>;     // request headers for Media3
    referer?: string;                     // shorthand for headers.Referer
    origin?: string;                      // shorthand for headers.Origin
    label?: string;                       // display name in the quality sheet, e.g. "1080p"
    quality?: string;                     // picture size the source stated, e.g. "1080p" or "4K"
    audio?: string;                       // audio the source stated, e.g. "AAC 2.0 · SUB"
    qualityRating?: string;               // provider grade, e.g. "HD". Not computed by the app
    skip?: {                               // intro / credits for this stream, seconds
      intro?: { start: number; end: number } | [number, number];
      outro?: { start: number; end: number } | [number, number];
      recap?: { start: number; end: number } | [number, number];
      preview?: { start: number; end: number } | [number, number];
    };
    stripBytes?: number;                  // leading bytes to strip (MegaPlay-style); 0 = none
    subtitles?: Array<{
      url: string;
      label: string;
      language?: string | null;
      mimeType?: string | null;
    }>;
    thumbnails?: string | {
      url: string;
      headers?: Record<string, string>;
    };
    expiresAtMs?: number;                  // epoch ms the URL stays valid; omit = unknown
  }>;
  ttlMs?: number;                          // suggested cache lifetime for this whole result
}
```

Constraints:

- At least one `sources[]` entry with a non-empty `url`.
- `url` must be absolute (`http://` or `https://`).
- Headers are passed through to Media3; common keys: `Referer`, `Origin`, `User-Agent`, `Cookie`.
- `referer` and `origin` are copied into those headers when the header map does not already set them.
- The client keeps the first copy of a repeated `url`, and plays the highest labeled quality first (`1080p` before `720p`).
- A dropped connection is tried once more. An HTTP error is not retried.
- Empty `sources` → client treats as failure.
- `quality`, `audio`, and `qualityRating` are optional strings. Trimmed blank values are treated as omitted.
- `skip` is optional and belongs to this source, not the whole episode. Times are seconds. Each side may be `{ "start", "end" }` or `[start, end]`. `op` / `ed` are accepted as aliases of intro and credits. A window that is inverted, shorter than 5 seconds, longer than 180 seconds, or outside the playing duration is dropped. Leave `skip` out when the site did not send times.
- `thumbnails` is an optional WebVTT URL. A string uses the source headers, so Referer and Origin still go out with the sprite sheets. An object can add its own headers. The app parses `#xywh` crops and does not require a thumbnail track.
- `namedAudio` is true only when this file lists several named audio renditions and `audioLanguage` is the one the request asked for. The player locks that language. A single untagged track must leave `namedAudio` out, or the player can go silent.
- `expiresAtMs` is the epoch ms after which this `url` must not be replayed. The client drops a source that is already past it. `ttlMs` at the top level is the suggested lifetime for the whole result and is applied when a source omits `expiresAtMs`. Omit both when links do not expire; the client falls back to its own short cache.
- `hls` is true when the URL is an HLS playlist whose path is not `.m3u8`.
- `audioLanguage` is an ISO 639-1 code (`ja`, `en`). `serverName` is the mirror name. `priority` is an integer; higher plays first.
- The client sends `Accept-Encoding: gzip` and decompresses transparently. Compress response bodies when the server can.
- There is no enum. Examples that the app will show as-is: `quality` `"480p"` `"720p"` `"1080p"` `"4K"`; `audio` `"SUB"` `"DUB"` `"AAC 2.0 · SUB"` `"AC3 5.1 · DUB"`; `qualityRating` `"SD"` `"HD"` `"FHD"` `"UHD"`.
- Do not send a grade you did not read from the stream or the site. The app will not fill one in.
- `label` is still the sheet name. It is not copied into `quality`.

### Minimal example

Request:

```json
{ "anilistId": 21, "episode": 1, "audio": "sub", "titleHint": "One Piece" }
```

Response:

```json
{
  "sources": [
    {
      "url": "https://cdn.example.com/ep1/1080/index.m3u8",
      "referer": "https://watch.example.com/",
      "label": "1080p",
      "quality": "1080p",
      "audio": "AAC 2.0 · SUB",
      "qualityRating": "FHD"
    }
  ]
}
```

A 1.0 server that returns only `url` and `label` is still valid. The phone plays it and shows no quality badge.

### Built-in and user-added

| | Built-in (Anikoto, Gotaku, reanime, anivault) | User-added HTTP extension |
|---|---|---|
| Where it runs | Compiled into the APK | Your HTTPS `POST` |
| How metadata arrives | The resolver reads playlist `RESOLUTION` / `CODECS` / `CHANNELS`, or the site’s own quality label | You set `quality`, `audio`, `qualityRating` on each source |
| When a field is unknown | The field is left out | Leave the field out |
| Install | Always present | Extension Store, from `anikitty-extension.json` |

Both paths use the same source model in the app. Badges appear only for fields that are present.

### Errors

Any non-2xx. Preferred body:

```json
{ "error": "Episode not found" }
```

## Source honesty (1.3 clarification)

A resolver returns a URL the phone can actually open. Three rules follow from
that, and the built-in resolvers are expected to keep them:

- **Prove the file.** If the last hop is a CDN that can refuse a caller, fetch
  the playlist once before returning it and drop the row when it does not
  answer. A refused URL handed to the player is a black screen that retries; a
  miss in the resolver is a normal failover. Anivault is the reference: it
  probes the master with the same headers and a short timeout.
- **Never borrow audio.** A `dub` request that only has a sub track returns
  nothing, and `raw` needs a raw track. The player is allowed to fall back to
  another resolver; it is not allowed to lie about what is playing.
- **Captions must be text.** Only rows the site marks as subtitles are
  attached, and image-looking URLs are skipped, so the player never tries to
  parse a thumbnail as WebVTT.

## Timeouts (client)

Typical AniFuse client budgets:

- Connect ~8s, read ~20s, overall call ~30s per resolve.

## Versioning

- Manifest `apiVersion` stays the integer **1**. Clients reject a manifest whose `apiVersion` they do not know. Protocol 1.1, 1.2 and 1.3 do not change it, so a 1.0 client still installs a current extension.
- This document’s version is **1.4**. Additive optional response fields bump the document minor version and are listed in the changelog. A breaking request or response change bumps `apiVersion` and the document major version together.
- `version` in the manifest is the extension’s own semver, shown in the store. It is not the protocol version.

## Field reference

| Field | Type | Allowed values | Default when omitted |
|---|---|---|---|
| `anilistId` | number | integer > 0 | required |
| `episode` | number | integer > 0 | required |
| `audio` | string | `"sub"` or `"dub"` | required |
| `titleHint` | string or null | free text | omitted |
| `sources` | array | one or more objects | empty array is an error |
| `sources[].url` | string | absolute `http` or `https` | required; entry dropped if blank |
| `sources[].headers` | object of strings | any header name | none |
| `sources[].referer` | string | absolute URL | not set |
| `sources[].origin` | string | absolute URL | not set |
| `sources[].label` | string | sheet name, often `"1080p"` or `"Auto · SUB"` | `"Stream"` |
| `sources[].quality` | string | size the source stated: `"480p"`, `"720p"`, `"1080p"`, `"4K"`, or another short label | no picture badge |
| `sources[].audio` | string | what the source stated: `"SUB"`, `"DUB"`, `"AAC 2.0 · SUB"`, `"AC3 5.1 · DUB"` | no audio badge |
| `sources[].qualityRating` | string | grade the source stated: `"SD"`, `"HD"`, `"FHD"`, `"UHD"`, `"HQ"` | no grade badge |
| `sources[].skip` | object | optional `intro`, `outro`, `recap`, `preview` in seconds | no marker from this source |
| `sources[].stripBytes` | number | `0` or a positive byte count | `0` |
| `sources[].subtitles` | array | `{ url, label, language?, mimeType? }` | none |
| `sources[].thumbnails` | string or `{ url, headers? }` | absolute WebVTT URL for seek sprites | none |
| `sources[].namedAudio` | boolean | true only for a multi-audio master | false; player does not lock a language |
| `sources[].audioLanguage` | string | `ja`, `en`, or another ISO 639-1 code | playlist default |
| `sources[].hls` | boolean | true when the path is HLS but not `.m3u8` | inferred from the URL |
| `sources[].serverName` | string | mirror name | provider name |
| `sources[].expiresAtMs` | number | epoch ms the URL stays valid; past values are dropped | no expiry (client uses its own cache) |
| `ttlMs` | number | suggested cache lifetime for the whole result; applied when a source omits `expiresAtMs` | client's own short cache |

Backward compatibility: a 1.0 body with only `url` and `label` is valid. Unknown keys are ignored. Blank strings are treated as omitted. The app never copies `label` into `quality` and never invents `qualityRating` from height.
