# Contributing to AniFuse

AniFuse is an Android app. Pull requests land on `main` on self-hosted Forgejo: [`anifuse/anifuse-android`](https://git.anikitty.moe/anifuse/anifuse-android). GitHub is not the live source — do not open PRs there.

## Get an account

Registration is open at <https://git.anikitty.moe/user/sign_up>. There is a captcha on the form and no email confirmation.

New accounts can read everything and open issues, but **they cannot create their own repositories**. Forking is the one exception, and that is how a change gets sent:

1. Fork `anifuse/anifuse-android`.
2. Make a branch, commit, push it to your fork.
3. Open a pull request against `main` on the parent repo.

A maintainer reviews it, CI compiles and runs the unit tests, and the merge happens on Forgejo. If you would rather not fork, attach a patch to an issue.

## What to work on

- **App** — Kotlin, Jetpack Compose, and Media3 under `apps/android/`. Keep a change focused.
- **Extensions** — follow [`extensions/GUIDE.md`](extensions/GUIDE.md). Store listings live in [`fampep/anikitty-extensions`](https://github.com/fampep/anikitty-extensions) (`store/index.json` there); this repo keeps no listings.

The phone does not use a private AniFuse server. Sign-in is AniList on the device.

## Do not

- Put secrets, tokens, or keystores in a pull request.
- Add a new streaming site as a built-in source unless a maintainer asked for it.
- Ship an extension that steals credentials or installs malware.

## Build

You need JDK 17 and an Android SDK with platform 35. Point the build at the SDK once:

```bash
cd apps/android
echo "sdk.dir=/path/to/Android/sdk" > local.properties
```

Then:

```bash
./gradlew :app:assembleDebug          # an APK you can install
./gradlew :app:testDebugUnitTest      # the unit tests CI runs
```

`local.properties` is gitignored and must stay that way. Two optional keys live there rather than in the tree:

```properties
malClientId=…      # MyAnimeList sign-in; without it the account row is hidden
tmdbApiKey=…       # artwork; a public default ships in the build script
```

On CI the same values arrive as the `MAL_CLIENT_ID`, `TMDB_API_KEY`, `FANART_API_KEY` and `SENTRY_DSN` secrets.

The build is shared with the release workflow: `.forgejo/workflows/ci.yml` runs on every pull request (compile + unit tests), and `.forgejo/workflows/dev-release.yml` builds, tests and publishes on each push to `main`. If your change touches a resolver, add or adjust a unit test in `apps/android/app/src/test/` — the release job treats a red test as a red build.

## Pull requests

- One focused change per pull request, with a sentence in the description on what it fixes.
- Open it on Forgejo. CI compiles the whole app and runs the unit tests; a green run is the bar for review.
- Say what you tested. "Compiles" is not "plays the episode" — if you changed a resolver, name the title and episode you tried.

## Where things live

| Path | What it is |
| --- | --- |
| `apps/android/` | The phone app (Kotlin, Compose, Media3) |
| `extensions/providers/` | One folder per bundled resolver, compiled into the app |
| `extensions/GUIDE.md` | How a resolver is shaped and what it may return |
| `docs/` | Release notes and design notes |
| `scripts/` | Release bookkeeping (`sync-site-releases.mjs`) |

## License

Copyright 2026 fampep. AniFuse is licensed under the [Apache License 2.0](LICENSE). A contribution does not move that copyright away from fampep.

Your own extension repository stays yours. See [`extensions/DISCLAIMER.md`](extensions/DISCLAIMER.md).
