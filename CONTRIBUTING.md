# Contributing to AniFuse

AniFuse is an Android app. Pull requests land on `main` on self-hosted Forgejo: [`anifuse/anifuse-android`](http://143.246.203.212:3000/anifuse/anifuse-android). GitHub is not the live source — do not open PRs there.

## What to work on

- **App** — Kotlin, Jetpack Compose, and Media3 under `apps/android/`. Keep a change focused.
- **Extensions** — follow [`extensions/GUIDE.md`](extensions/GUIDE.md). Store listings live in [`fampep/anikitty-extensions`](https://github.com/fampep/anikitty-extensions) (`store/index.json` there); this repo keeps no listings.

The phone does not use a private AniFuse server. Sign-in is AniList on the device.

## Do not

- Put secrets, tokens, or keystores in a pull request.
- Add a new streaming site as a built-in source unless a maintainer asked for it.
- Ship an extension that steals credentials or installs malware.

## Build

```bash
cd apps/android
./gradlew :app:assembleRelease
```

## License

Copyright 2026 fampep. AniFuse is licensed under the [Apache License 2.0](LICENSE). A contribution does not move that copyright away from fampep.

Your own extension repository stays yours. See [`extensions/DISCLAIMER.md`](extensions/DISCLAIMER.md).
