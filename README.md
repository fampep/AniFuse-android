<div align="center">
  <img src="docs/brand/anifuse-a-512.png" alt="AniFuse" width="96" height="96">

  <h1>AniFuse</h1>

  <p><strong>Your AniList. On the phone. Streams from live sites.</strong><br>
  Monochrome glass chrome. Colour stays in the artwork. Progress stays with you.</p>

  <p>
    <a href="https://git.anikitty.moe/anifuse/anifuse-android/releases"><img src="https://img.shields.io/badge/stable-Forgejo_releases-f5f5f5?style=for-the-badge&labelColor=0a0a0a" alt="Stable releases on Forgejo"></a>
    <a href="https://git.anikitty.moe/anifuse/anifuse-android/releases/download/dev/AniFuse_dev.apk"><img src="https://img.shields.io/badge/dev-rolling_APK-f5f5f5?style=for-the-badge&labelColor=0a0a0a" alt="Rolling dev APK"></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/license-Apache_2.0-f5f5f5?labelColor=0a0a0a&style=for-the-badge" alt="Apache License 2.0"></a>
    <img src="https://img.shields.io/badge/Android-8%2B-f5f5f5?labelColor=0a0a0a&style=for-the-badge" alt="Android 8 or newer">
  </p>

  <p>
    <a href="https://git.anikitty.moe/anifuse/anifuse-android/releases"><img src="https://img.shields.io/badge/download-stable-f5f5f5?style=for-the-badge&labelColor=0a0a0a" alt="Download the latest stable release"></a>
    <a href="https://git.anikitty.moe/anifuse/anifuse-android/releases/download/dev/AniFuse_dev.apk"><img src="https://img.shields.io/badge/download-dev-f5f5f5?style=for-the-badge&labelColor=0a0a0a" alt="Download the rolling dev build"></a>
  </p>

  <p>
    <a href="https://ko-fi.com/E6C820K9H8"><img height="36" src="https://ko-fi.com/img/githubbutton_sm.svg" alt="Support AniFuse on Ko-fi"></a>
  </p>

  <p>
    <a href="https://t.me/Anikittymoe">Telegram</a>
    ·
    <a href="https://git.anikitty.moe/anifuse/anifuse-android/issues">Issues</a>
    ·
    <a href="CONTRIBUTING.md">Contributing</a>
  </p>
</div>

> [!IMPORTANT]
> **Canonical source is self-hosted Forgejo — not GitHub.**
>
> **Download site:** [https://anikitty.moe](https://anikitty.moe)  
> **Source:** [https://git.anikitty.moe/anifuse/anifuse-android](https://git.anikitty.moe/anifuse/anifuse-android)
>
> Code, issues, PRs, Actions, and APK releases live on Forgejo. The marketing/download page is `anikitty.moe`. This project is hosted on our own VPS so a platform DMCA / takedown / policy swing cannot delete the source of truth. Any GitHub copy is an **archive pointer only** — do not treat it as current, and do not open PRs there.

<p align="center">
  <img src="docs/screenshots/framed/home.png" alt="AniFuse Home screen" width="200">
  &nbsp;
  <img src="docs/screenshots/framed/title.png" alt="AniFuse title page" width="200">
  &nbsp;
  <img src="docs/screenshots/framed/watch.png" alt="AniFuse watch page with the player on top" width="200">
</p>

<p align="center">
  <img src="docs/screenshots/framed/player.png" alt="AniFuse fullscreen player in landscape" width="616">
</p>

> [!WARNING]
> **Unofficial.** AniFuse is not affiliated with AniList, any studio, or any streaming site.
>
> **This project hosts no video.** A stream plays only when an extension returns a URL. The app does not control that site. The site may show ads or send you somewhere that is not safe.
>
> **You are responsible** for the laws where you are, and for the terms of every site an extension opens.
>
> **No warranty. Use at your own risk.** Install APKs only from the [releases on this Forgejo](https://git.anikitty.moe/anifuse/anifuse-android/releases). A file from anywhere else is not this project.

---

## What it is

AniFuse is a **local-first Android client** (Kotlin, Jetpack Compose, Media3).

| | |
| --- | --- |
| Package | `site.anikitty.app` |
| Deep link | `anikitty://` (kept so existing installs update in place) |
| Account | AniList on device — there is no AniFuse account |
| Streams | Live site extensions on the phone (bundled + store). Optional self-hosted resolve API on the same VPS |
| Metadata | AniList catalog + self-hosted Jikan (MyAnimeList) + AnimeThemes + ani.pm |
| Source | Self-hosted [Forgejo](https://git.anikitty.moe/anifuse/anifuse-android) (not GitHub) |

Black-and-white chrome. Anime artwork carries the colour. The floating glass dock is always one thumb away from Home, Discover, Search, Library, and Profile.

---

## Install

**Android 8 or newer.** Open a release, download the APK, allow install from this source if Android asks.

| Channel | Get it | Notes |
| --- | --- | --- |
| **Stable** | [anikitty.moe](https://anikitty.moe/builds.html) / [Forgejo releases](https://git.anikitty.moe/anifuse/anifuse-android/releases) | Everyday build. Filename is `AniFuse_<version>.apk`. |
| **Dev** | [anikitty.moe](https://anikitty.moe/builds.html) / [rolling APK](https://anikitty.moe/builds/AniFuse_dev.apk) | Auto-built on every push to `main`. Can break. |

Inside the app: **Profile → App** → Stable or Dev. A newer build on the channel you picked shows up there, and the same page reads the public forge feed so **Building now** is visible before the APK lands.

---

## Screens

Real renders of the app's own Compose screens, made in Forgejo Actions with Robolectric + Roborazzi on a phone-sized canvas (384 × 832 dp, night theme). They use the built-in demo library, so the artwork is placeholder art and every title, name and number is sample data. Extension names are neutral placeholders. How they are made: [`docs/screenshots/README.md`](docs/screenshots/README.md).

<p align="center">
  <img src="docs/screenshots/framed/library.png" alt="AniFuse Library with list tabs and saved titles" width="180">
  &nbsp;
  <img src="docs/screenshots/framed/comments.png" alt="AniFuse comments under an episode with reply threads" width="180">
  &nbsp;
  <img src="docs/screenshots/framed/rooms.png" alt="AniFuse Rooms with a live community room and title rooms" width="180">
  &nbsp;
  <img src="docs/screenshots/framed/profile.png" alt="AniFuse Profile with the account card and live pulse" width="180">
</p>

<p align="center">
  <img src="docs/screenshots/framed/settings.png" alt="AniFuse Settings hub" width="180">
  &nbsp;
  <img src="docs/screenshots/framed/extensions.png" alt="AniFuse Extensions order with one row mid-drag" width="180">
  &nbsp;
  <img src="docs/screenshots/framed/login.png" alt="AniFuse sign-in screen" width="180">
</p>

| Screen | What you get |
| --- | --- |
| **Home** | Spotlight hero, continue watching, AniList shelves, MAL seasonal + top-airing rails |
| **Discover** | Category grid, genre browser, MAL seasonal and top-upcoming rails |
| **Search** | AniList search plus voice-actor search and MAL charts shortcuts |
| **Title** | Full-bleed art, MAL episodes/arcs/facts, cast + staff, reviews, playable OP/ED themes |
| **Charts** | MAL top airing, upcoming, popular, favourites, top movies, and any season since 2013 |
| **Voice actor** | Filmography with All/Main/Supporting filter, staff credits, top-actor list |
| **Character** | MAL bio, complete animeography and every credited voice actor |
| **Player** | Media3 — Source / Quality / Audio card, failover, PiP, Cast |
| **Library** | Week goal, AniList lists, continue row |
| **Profile** | AniFuse account, GIF avatar/banner/bio editor, device list with IPs, stats, settings hub |

### App layout

The floating dock (Home, Discover, Search, Chat, Library, Profile) is the root. Everything else opens on top of it.

| Flow | Path |
| --- | --- |
| **Watch** | Home → tap a poster → Title → Watch EP → watch page (player on top, episodes and comments below) → rotate for the fullscreen player. Library is one dock tab away. |
| **Social** | Title → scroll to Comments (reply threads per episode) → Join room → Rooms (community room plus one room per title, unread counts). |
| **Customise** | Sign in → Profile tab (account, live pulse, top genres, activity) → Settings hub → Extensions (drag to set lookup order). |

---

## Features

### Browse & library

- **Home** — cinematic picks, continue watching, latest sub/dub shelves, plus MAL seasonal and top-airing rails
- **Discover** — genre, year, season, format, status, score, plus MAL seasonal and top-upcoming rails
- **Search** — AniList search, voice-actor search and MAL charts
- **Charts** — MAL top airing, upcoming, popular, favourites and top movies, plus any season back to 2013
- **Voice actors** — full filmography with an All/Main/Supporting filter, staff credits and a top-actor list
- **Characters** — MAL character pages with bio, complete animeography and every credited voice actor
- **Library** — watching / plan / completed, downloads, week goal, title filter and sort
- **Episode lists** — filler episodes are marked from a built-in catalogue (Naruto, Shippuden, Bleach), with **Hide filler** and per-episode **Mark as filler/canon** for every other show
- **Profile** — AniFuse account, in-app GIF avatar/banner/bio editor, signed-in devices (IP + sign-out), AniList link, one-tap setup presets, data report, look, player, extensions, builds

### MAL metadata

AniFuse runs its own Jikan instance (`https://anikitty.moe/jikan/v4`) so title pages are not limited to AniList's catalogue:

- **Episodes** — MAL titles, synopses, air dates and episode scores; filler/recap flags; story-arc dropdown; **Sub only / Dub only** counts from ani.pm
- **Facts** — status, episode count, score, aired dates, broadcast slot, popularity, rank, favourites, members, source, rating, studios and background
- **Cast** — Japanese voice actors on every character card; tap the CV name for the actor, or the card for the full MAL character profile
- **Staff** — key MAL credits with positions (director, script, music, character design)
- **Reviews** — MAL reviews with scores and spoiler warnings
- **Community** — MAL score histogram plus watching/completed/on-hold/dropped/planning counters
- **Extras** — promo PVs, artwork strip, external links and a "MAL users recommend" lane

### Themes

The Themes section lists every OP/ED from MAL and, when a clip exists, plays it in-app: song, artist, episode range and resolution, sourced from [AnimeThemes](https://animethemes.moe). If AnimeThemes has no clip the section falls back to the text list.

### Playback

- Sub and dub, auto next, skip intro/outro when timings exist
- Configurable seek step — double-tap and the seek buttons jump 5, 10, 15 or 30 seconds
- Next-episode pill, lock shortcut and a CC button in the theater bar
- Adaptive quality, instant source failover when a CDN dies
- Picture-in-Picture and Chromecast when a route is available
- Progress saved on the phone and synced to AniList when signed in
- New episode alerts from the AniList schedule, checked every six hours

### Look

- Black & white chrome · floating glass dock · Fluent icon set
- Artwork and stills carry colour; AMOLED look available in settings


### AniList is a link

AniList is optional and link-only. Linking brings in your lists, scores and watch
progress; the AniFuse account owns the profile (GIF avatar, banner, bio) and the
device list. Unlinking removes the AniList token from the sealed vault and stops
background sync without signing out of AniFuse. Browsing, MAL metadata and playback
work without an AniList account — linking only adds list and progress sync.

The OAuth client must register **`anikitty://anilist`** as its redirect URL (implicit
grant). Override the public client id with `anilistClientId` in `local.properties`
or `ANILIST_CLIENT_ID` in the environment when building.

### Account security

- **Devices** — every sign-in is listed with its IP, client and last-seen time. Sign one device out, or sign every other device out, from **Profile → Devices**. The account API stores session tokens hashed, so a database dump cannot be replayed.
- **Encrypted at rest** — the vault and linked tokens use AES-256-GCM with associated data bound to the owner and purpose (`vault:<user>`, `link:<user>:<provider>`). Passwords use Argon2id (96 MiB, 4 passes) and are upgraded on the next login when older settings are found.
- **On the phone** — the session lives in EncryptedSharedPreferences (Keystore-backed). Android backup is disabled so the encrypted session and watch data are never copied off-device by the OS; use **Profile → Data report** to export/import deliberately.

### Sources

Bundled live-site resolvers (Anikoto, AniGato, ani.pm / AniPm, AniNz, …) race with health-aware failover. Community extensions install from the in-app store or a manifest link and can be toggled one by one. Installed manifests and every on/off state live in the Room database, and **Settings → Data report** shows the whole configuration, copies it, and exports/imports it as one JSON file so a new phone skips setup. The app plays URLs — it does not upload episodes.

### Metadata stack

| Source | Role |
| --- | --- |
| **AniList GraphQL** | catalogue, search, lists, relations, scores, airing schedule |
| **Self-hosted Jikan** | MAL facts, episodes and arcs, characters, voice actors, staff, reviews, themes, statistics, seasons, top charts, people search |
| **ani.pm core** | per-episode Sub/Dub availability |
| **AnimeThemes** | playable OP/ED clips |
| **TMDB** | artwork, stills and cast photos |

The Jikan instance (`https://anikitty.moe/jikan/v4`) is self-hosted on the same VPS. A full MyAnimeList index runs in the background, new titles are synced daily, and current-season data refreshes on a schedule. Titles outside the index are scraped on first request, so deep cuts still open.

---

## Releases

Names follow [uBlock Origin](https://github.com/gorhill/uBlock/releases). Tag and title are the version. No `v` prefix.

| Channel | Name | Example | When |
| --- | --- | --- | --- |
| Stable | `x.y.z` | `1.2.13` | Manual: Release workflow with **stable**, or a commit message containing `[stable]` |
| Dev / alpha | `x.y.zbN` | `1.2.13b0` | Automatic on every push to `main`. Prerelease. `b` counts up from `0` |

After stable `1.2.12`, next dev builds are `1.2.13b0`, `1.2.13b1`, … Cutting stable publishes `1.2.13`, then `main` moves to `1.2.14b0`.

Older builds used `1.2.12-dev.28` and a `v` on the tag. Those still install. Each numbered release attaches `AniFuse_<version>.apk`, signed with the same key so it installs over previous builds. Version name and code live in [`VERSION`](VERSION).

Release bodies use admonitions (`WARNING` / `IMPORTANT` / `NOTE`) and the README shields above — not emoji section headers. Curated copy lives in [`docs/release-notes/`](docs/release-notes/). CI runs on **Forgejo Actions** (`.forgejo/workflows`).

The floating `dev` tag is only a moving download — not a version number.

---

## Extensions

| | |
| --- | --- |
| Author guide | [`extensions/GUIDE.md`](extensions/GUIDE.md) |
| Protocol | [`extensions/spec/PROTOCOL.md`](extensions/spec/PROTOCOL.md) |
| Store | [`fampep/anikitty-extensions`](https://github.com/fampep/anikitty-extensions) · [`store/index.json`](https://github.com/fampep/anikitty-extensions/blob/main/store/index.json) |
| Disclaimer | [`extensions/DISCLAIMER.md`](extensions/DISCLAIMER.md) |

A link in the store is not fampep running that server. Community extensions stay with their authors.

---

## Build

```bash
cd apps/android
./gradlew :app:assembleRelease
```

Release APK: `apps/android/app/build/outputs/apk/release/`.

Pull requests on Forgejo build a debug APK. Every push to `main` publishes a numbered dev APK and mirrors it to [anikitty.moe](https://anikitty.moe) (`/api/releases.json` + `/builds/`). Stable APKs still need a manual **Release** run with stable checked.

Clone:

```bash
git clone https://git.anikitty.moe/anifuse/anifuse-android.git
```

---

## Why not GitHub?

AniFuse is self-hosted on **Forgejo** so development, issues, and APK distribution are not one DMCA notice or policy change away from disappearing. Hosting the forge ourselves keeps the dedicated source under our control. GitHub may still show an old fork or mirror for discovery — it is not the live project.

---

## License

Copyright 2026 fampep · [Apache License 2.0](LICENSE)

This product uses the TMDB API but is not endorsed or certified by TMDB.

Questions and bugs → [Forgejo issues](https://git.anikitty.moe/anifuse/anifuse-android/issues). Chat → [Telegram](https://t.me/Anikittymoe). Support → [Ko-fi](https://ko-fi.com/E6C820K9H8).
