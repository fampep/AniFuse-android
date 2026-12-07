# CI on GitHub Actions

## Release rule — releases are opt-in, never automatic

A normal `git push` to `main` does **not** build or bump the version. The release
pipeline only runs when you ask for it, one of two ways:

1. **Manually** — GitHub → Actions → *Release* → *Run workflow* (check *stable* to
   cut a stable `x.y.z` instead of a dev `x.y.zbN`).
2. **In a commit message** — put `[release]` in the subject, e.g.
   `Fix the player [release]`. Add `[stable]` too (`... [release][stable]`) to cut
   a stable build from that commit.

Everything else — feature commits, fixes, docs — is pushed without a build.

## What a release does

- Builds and signs the release APK.
- Scans it on VirusTotal and links the results in the release notes.
- Bumps `VERSION` and pushes a `Cut <version> [skip ci]` commit (which never loops).
- Publishes the APK to the public [`fampep/anifuse-releases`](https://github.com/fampep/anifuse-releases) repo.

Forgejo (`../.forgejo/workflows`) is kept for reference only; this repo builds on
GitHub.
