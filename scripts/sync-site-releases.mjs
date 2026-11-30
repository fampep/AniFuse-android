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
import { copyFile, mkdir, readdir, rename, stat, writeFile } from "node:fs/promises";
import { basename, dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { pipeline } from "node:stream/promises";
import { Readable } from "node:stream";

const SITE_ROOT = process.env.SITE_ROOT || "/var/www/anikitty.moe";
const PUBLIC_BASE = (process.env.PUBLIC_BASE || "https://anikitty.moe").replace(/\/$/, "");
const FORGEJO_API = (
  process.env.FORGEJO_API || "https://git.anikitty.moe/api/v1"
).replace(/\/$/, "");
const REPO = process.env.FORGEJO_REPO || "anifuse/anifuse-android";
const TOKEN = process.env.FORGEJO_TOKEN || "";
const LIMIT = Number(process.env.RELEASE_LIMIT || 40);
const REPO_ROOT = join(dirname(fileURLToPath(import.meta.url)), "..");
const SITE_SRC = process.env.SITE_SRC || join(REPO_ROOT, "site");

const buildsDir = join(SITE_ROOT, "builds");
const apiDir = join(SITE_ROOT, "api");

function authHeaders() {
  const headers = { Accept: "application/json", "User-Agent": "AniFuse-site-sync" };
  if (TOKEN) headers.Authorization = `Bearer ${TOKEN}`;
  return headers;
}

async function fetchJson(url) {
  const res = await fetch(url, { headers: authHeaders() });
  if (!res.ok) throw new Error(`${url} -> ${res.status}`);
  return res.json();
}

async function download(url, dest) {
  const tmp = `${dest}.partial`;
  const res = await fetch(url, { headers: authHeaders() });
  if (!res.ok) throw new Error(`download ${url} -> ${res.status}`);
  if (!res.body) throw new Error(`empty body for ${url}`);
  await pipeline(Readable.fromWeb(res.body), createWriteStream(tmp));
  await rename(tmp, dest);
}

function siteApkUrl(name) {
  return `${PUBLIC_BASE}/builds/${encodeURIComponent(name)}`;
}

async function main() {
  await mkdir(buildsDir, { recursive: true });
  await mkdir(apiDir, { recursive: true });

  const releases = await fetchJson(
    `${FORGEJO_API}/repos/${REPO}/releases?limit=${LIMIT}&draft=false`,
  );
  if (!Array.isArray(releases)) throw new Error("Forgejo releases payload is not an array");

  const mirrored = [];
  for (const rel of releases) {
    if (rel.draft) continue;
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
      const src =
        asset.browser_download_url ||
        `${FORGEJO_API.replace(/\/api\/v1$/, "")}/${REPO}/releases/download/${rel.tag_name}/${name}`;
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
        `https://git.anikitty.moe/${REPO}/releases/tag/${encodeURIComponent(rel.tag_name)}`,
      assets: nextAssets,
    });
  }

  const out = join(apiDir, "releases.json");
  await writeFile(out, `${JSON.stringify(mirrored, null, 2)}\n`, "utf8");
  process.stdout.write(`wrote ${out} (${mirrored.length} releases)\n`);

  // Publish the marketing/download homepage from repo `site/` (HTML/CSS/JS).
  // Leaves existing SITE_ROOT/assets screens + icon alone unless present in site/.
  await mirrorSitePages(SITE_SRC, SITE_ROOT);
}

async function mirrorSitePages(srcDir, destRoot) {
  let entries;
  try {
    entries = await readdir(srcDir, { withFileTypes: true });
  } catch (err) {
    process.stdout.write(`skip site pages: ${srcDir} (${err.message})\n`);
    return;
  }
  for (const entry of entries) {
    const from = join(srcDir, entry.name);
    const to = join(destRoot, entry.name);
    if (entry.isDirectory()) {
      await mkdir(to, { recursive: true });
      await mirrorSitePages(from, to);
      continue;
    }
    if (!entry.isFile()) continue;
    await copyFile(from, to);
    process.stdout.write(`site ${entry.name}\n`);
  }
  try {
    const st = await stat(join(destRoot, "index.html"));
    process.stdout.write(`mirrored site pages → ${destRoot} (index ${st.size}b)\n`);
  } catch (_) {
    process.stdout.write(`mirrored site pages → ${destRoot}\n`);
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
