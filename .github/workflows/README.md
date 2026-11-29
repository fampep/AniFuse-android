# CI moved to Forgejo

Workflows now live in [`.forgejo/workflows`](../../.forgejo/workflows).

GitHub Actions is not used. Do not add `.github/workflows/*.yml` — Forgejo would pick them up and ignore Authorized Integrations / runner settings meant for this host.
