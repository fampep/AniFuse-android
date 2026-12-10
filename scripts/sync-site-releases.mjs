#!/usr/bin/env node
// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

/**
 * Mirror Forgejo releases onto anikitty.moe.
 *
 * Writes:
 *   SITE_ROOT/api/releases.json   — GitHub-shaped feed the Android app reads
 *   SITE_ROOT/builds/*.apk        — APK binaries served from the marketing domain
 *
 * Usage:
 *   node scripts/sync-site-releases.mjs
 *   SITE_ROOT=/var/www/anikitty.moe FORGEJO_API=http://127.0.0.1:3000/api/v1 \
 *     node scripts/sync-site-releases.mjs
 */

import { createWriteStream } from "node:fs";
import { chmod, mkdir, readdir, rename, unlink, writeFile } from "node:fs/promises";
import { basename, join } from "node:path";
import { pipeline } from "node:stream/promises";
import { Readable } from "node:stream";

const SITE_ROOT = process.env.SITE_ROOT || "/var/www/anikitty.moe";
const PUBLIC_BASE = (process.env.PUBLIC_BASE || "https://anikitty.moe").replace(/\/$/, "");
const FORGEJO_API = (
  process.env.FORGEJO_API || "https://api.github.com"
).replace(/\/$/, "");
const REPO = process.env.FORGEJO_REPO || "fampep/AniFuse-android";
const TOKEN = process.env.FORGEJO_TOKEN || "";
const BUILD_REPO = process.env.BUILD_REPO || "fampep/AniFuse-android";
const GH_TOKEN = process.env.GH_TOKEN || TOKEN;
const LIMIT = Number(process.env.RELEASE_LIMIT || 40);
const buildsDir = join(SITE_ROOT, "builds");
const apiDir = join(SITE_ROOT, "api");

function authHeaders() {
  const headers = { Accept: "application/json", "User-Agent": "AniFuse-site-sync" };
  if (TOKEN) headers.Authorization = `Bearer ${TOKEN}`;
  return headers;
}

async function fetchJson(url, extra = {}) {
  const res = await fetch(url, { headers: { ...authHeaders(), ...extra } });
  if (!res.ok) throw new Error(`${url} -> ${res.status}`);
  return res.json();
}

async function download(url, dest) {
  const tmp = `${dest}.partial`;
  // Release files are public. An Authorization header breaks GitHub's download redirect.
  const res = await fetch(url, { headers: { "User-Agent": "AniFuse-site-sync" } });
  if (!res.ok) throw new Error(`download ${url} -> ${res.status}`);
  if (!res.body) throw new Error(`empty body for ${url}`);
  await pipeline(Readable.fromWeb(res.body), createWriteStream(tmp));
  await rename(tmp, dest);
  await chmod(dest, 0o644);
}

function siteApkUrl(name) {
  return `${PUBLIC_BASE}/builds/${encodeURIComponent(name)}`;
}

/**
 * Latest CI run for the private source repo, so the site can show "building…"
 * or "built just now" without waiting for the release to be mirrored.
 */
async function writeBuildStatus() {
  if (!GH_TOKEN) {
    process.stdout.write("build-status: skipped (no GH_TOKEN)\n");
    return;
  }
  const out = join(apiDir, "build-status.json");
  const runs = await fetchJson(
    `${FORGEJO_API}/repos/${BUILD_REPO}/actions/runs?per_page=1`,
    {
      Authorization: `Bearer ${GH_TOKEN}`,
    },
  );
  const run = Array.isArray(runs.workflow_runs) ? runs.workflow_runs[0] : null;
  const status = run
    ? {
        status: run.status || null,
        conclusion: run.conclusion || null,
        head_sha: run.head_sha || null,
        head_branch: run.head_branch || null,
        run_number: run.run_number || null,
        event: run.event || null,
        display_title: run.display_title || run.name || null,
        created_at: run.created_at || null,
        updated_at: run.updated_at || null,
        html_url: run.html_url || null,
      }
    : { status: "unknown" };
  await writeFile(out, `${JSON.stringify(status, null, 2)}\n`, "utf8");
  await chmod(out, 0o644);
  process.stdout.write(`wrote ${out} (${status.status})\n`);
}

async function main() {
  await mkdir(buildsDir, { recursive: true });
  await mkdir(apiDir, { recursive: true });
  // Caddy runs as its own user; keep the mirrored feed world-readable.
  await chmod(buildsDir, 0o755);
  await chmod(apiDir, 0o755);

  const releases = await fetchJson(
    `${FORGEJO_API}/repos/${REPO}/releases?per_page=${LIMIT}`,
  );
  if (!Array.isArray(releases)) throw new Error("releases payload is not an array");

  const mirrored = [];
  let newestNumberedSeen = false;
  for (const rel of releases) {
    if (rel.draft) continue;
    const isDev = rel.tag_name === "dev";
    const isNewestNumbered =
      !isDev && !newestNumberedSeen && /^\d+\.\d+\.\d+/.test(rel.tag_name || "");
    if (isNewestNumbered) newestNumberedSeen = true;
    const assets = Array.isArray(rel.assets) ? rel.assets : [];
    const nextAssets = [];
    for (const asset of assets) {
      const name = String(asset.name || "");
      if (!/\.apk$/i.test(name)) {
        nextAssets.push({
          name,
          browser_download_url: asset.browser_download_url,
          size: asset.size,
          content_type: asset.content_type,
        });
        continue;
      }
      // Store only the current build on disk. Older releases keep their
      // original download URL so the feed can still name them.
      if (!isDev && !isNewestNumbered) {
        nextAssets.push({
          name,
          browser_download_url: asset.browser_download_url,
          size: asset.size,
          content_type: asset.content_type || "application/vnd.android.package-archive",
        });
        continue;
      }
      const src =
        asset.browser_download_url ||
        `https://github.com/${REPO}/releases/download/${rel.tag_name}/${name}`;
      const dest = join(buildsDir, basename(name));
      process.stdout.write(`mirror ${name}\n`);
      await download(src, dest);
      nextAssets.push({
        name: basename(name),
        browser_download_url: siteApkUrl(basename(name)),
        size: asset.size,
        content_type: asset.content_type || "application/vnd.android.package-archive",
      });
    }
    mirrored.push({
      tag_name: rel.tag_name,
      name: rel.name || rel.tag_name,
      body: rel.body || "",
      draft: false,
      prerelease: !!rel.prerelease,
      published_at: rel.published_at || rel.created_at || "",
      html_url:
        rel.html_url ||
        `https://github.com/${REPO}/releases/tag/${encodeURIComponent(rel.tag_name)}`,
      assets: nextAssets,
    });
  }

  // Attach this run's VirusTotal results link to the newest numbered release so
  // the app's update feed can show it beside the install button. When the URL is
  // not passed explicitly, fall back to the scan link already in the release body.
  let virustotalUrl = (process.env.VIRUSTOTAL_URL || "").trim();
  if (!virustotalUrl) {
    const newest = mirrored.find((rel) => /^\d+\.\d+\.\d+/.test(rel.tag_name || ""));
    if (newest) {
      const match = (newest.body || "").match(/https:\/\/www\.virustotal\.com\/gui\/file\/[a-f0-9]+\/detection/i);
      virustotalUrl = match ? match[0] : "";
    }
  }
  if (virustotalUrl) {
    const newest = mirrored.find((rel) => /^\d+\.\d+\.\d+/.test(rel.tag_name || ""));
    if (newest) newest.virustotal_url = virustotalUrl;
  }

  const out = join(apiDir, "releases.json");
  await writeFile(out, `${JSON.stringify(mirrored, null, 2)}\n`, "utf8");
  await chmod(out, 0o644);
  process.stdout.write(`wrote ${out} (${mirrored.length} releases)\n`);

  // Only one build lives on disk: the newest numbered APK plus the rolling dev
  // aliases. Delete every older APK that a previous sync left behind.
  const keep = new Set(["AniFuse_dev.apk", "anikitty-dev.apk"]);
  for (const rel of mirrored) {
    if (/^\d+\.\d+\.\d+/.test(rel.tag_name || "")) {
      for (const asset of rel.assets || []) {
        if (/\.apk$/i.test(asset.name)) keep.add(asset.name);
      }
      break;
    }
  }
  for (const name of await readdir(buildsDir)) {
    if (/\.apk$/i.test(name) && !keep.has(name)) {
      await unlink(join(buildsDir, name));
      process.stdout.write(`pruned ${name}\n`);
    }
  }

  // CI build status for the site header (near-real-time "building / built").
  // The APKs are already mirrored by now; a status endpoint that changed or a
  // token without Actions scope must not fail the whole release.
  try {
    await writeBuildStatus();
  } catch (err) {
    console.error(`build-status: ${err.message} (mirror kept)`);
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
