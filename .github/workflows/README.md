# CI on GitHub Actions

Releases now build here (`.github/workflows/release.yml`): every push to `main`
cuts a numbered dev APK, updates the rolling `dev` tag, and publishes the APK as
a GitHub release asset. The VirusTotal scan runs when `VIRUSTOTAL_API_KEY` is set.

Forgejo (`../.forgejo/workflows`) is kept for reference only; push triggers run on
GitHub.
