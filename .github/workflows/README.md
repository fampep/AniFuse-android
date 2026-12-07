# CI on GitHub Actions

Every push to `main` builds and releases a new numbered dev APK automatically.
The version-bump commit carries `[skip ci]` so the pipeline never loops on itself.

- **Dev build:** any push to `main`.
- **Stable build:** manually via *Actions → Release → Run workflow* (check
  *stable*), or a commit message containing `[stable]`.

The release builds/signs the APK and publishes it to the public
[`fampep/anifuse-releases`](https://github.com/fampep/anifuse-releases) repo.
VirusTotal scanning is manual — the maintainer scans before releasing if desired.

Forgejo (`../.forgejo/workflows`) is kept for reference only; this repo builds on
GitHub.
