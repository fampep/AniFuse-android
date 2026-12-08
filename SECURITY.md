# Security policy

## Reporting a vulnerability

Do not open a public issue for a security problem. Send it to **security@anikitty.moe** (or a Forgejo private message to `anifuse`) with the steps to reproduce and the app build you used. Expect an answer within a week. If the report is valid, the fix lands on `main` first and the release notes say so; credit is given unless you ask otherwise.

## Scope

In scope:

- The Android app in `apps/android/` and the bundled resolvers in `extensions/providers/`.
- Handling of the MyAnimeList and AniFuse account tokens (`data/mal/`, `data/account/`).
- Anything that lets a stream URL, an extension, or a provider response execute code, read another app's data, or leave the device.
- Release supply chain: the workflows in `.forgejo/workflows/`, the signing inputs, and the APK published on the release page.

Out of scope:

- The streaming sites the resolvers talk to. Those are third parties; report problems with them to their owners.
- A site changing its markup and a resolver breaking. That is a bug, not a vulnerability — open a normal issue.
- Anything that needs a rooted device or a modified APK, unless the app itself made it possible.

## Secrets

This repository contains no credentials. The keep-out list is enforced by `.gitignore` and by review:

- `apps/android/local.properties` and `apps/android/keystore.properties` stay on the machine.
- The MyAnimeList client id, the TMDB key, the fanart.tv key, the Sentry DSN and the signing keystore are supplied by Gradle properties or the `MAL_CLIENT_ID`, `TMDB_API_KEY`, `FANART_API_KEY`, `SENTRY_DSN` and `ANIKITTY_KEYSTORE_BASE64` secrets, and never by a file in the tree.
- A pull request that adds a token, a cookie jar, or a keystore is closed, not merged.

## Supported versions

Only the newest release on the release page gets fixes. The app asks the user to update; older builds are not patched.

## What the app does with your data

Sign-in and list sync talk to MyAnimeList directly from the phone; there is no AniFuse server in between. What is stored, and how to clear it, is described in `README.md` under "Account security".
