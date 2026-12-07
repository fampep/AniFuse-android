#!/usr/bin/env node
// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

/**
 * Upload an APK to VirusTotal and print the results permalink.
 *
 * The permalink is `https://www.virustotal.com/gui/file/<sha256>/detection`,
 * and the SHA-256 is computed locally, so the release is never blocked waiting
 * for VirusTotal to finish analysing the file — the URL is valid as soon as the
 * file is uploaded and VT keeps filling in results behind it.
 *
 * Usage:
 *   VIRUSTOTAL_API_KEY=... node scripts/virustotal-scan.mjs <apk> [out-file]
 *
 * Prints the permalink to stdout and, when `out-file` is given, writes it there.
 * Exits 0 when VIRUSTOTAL_API_KEY is unset or the upload fails, so a VirusTotal
 * outage never blocks a release.
 */

const apk = process.argv[2];
const outFile = process.argv[3];
const key = process.env.VIRUSTOTAL_API_KEY || "";

if (!key) {
  process.stdout.write("");
  process.exit(0);
}
if (!apk) {
  console.error("usage: virustotal-scan.mjs <apk> [out-file]");
  process.exit(2);
}

const { readFile, writeFile } = await import("node:fs/promises");
const { createHash } = await import("node:crypto");

const payload = await readFile(apk);
const sha256 = createHash("sha256").update(payload).digest("hex");
const url = `https://www.virustotal.com/gui/file/${sha256}/detection`;

const boundary = "----anifusevt" + Date.now();
const head = Buffer.from(
  `--${boundary}\r\n` +
    'Content-Disposition: form-data; name="file"; filename="AniFuse.apk"\r\n' +
    "Content-Type: application/vnd.android.package-archive\r\n\r\n",
);
const tail = Buffer.from(`\r\n--${boundary}--\r\n`);
const body = Buffer.concat([head, payload, tail]);

let uploaded = false;
try {
  const upload = await fetch("https://www.virustotal.com/api/v3/files", {
    method: "POST",
    headers: {
      "x-apikey": key,
      "Content-Type": `multipart/form-data; boundary=${boundary}`,
    },
    body,
  });
  if (!upload.ok) {
    console.error(`VirusTotal upload failed: HTTP ${upload.status} — releasing without a scan link.`);
  } else {
    uploaded = true;
  }
} catch (err) {
  console.error(`VirusTotal upload failed: ${err?.message || err} — releasing without a scan link.`);
}

if (!uploaded) {
  process.stdout.write("");
  process.exit(0);
}

process.stdout.write(`${url}\n`);
if (outFile) {
  await writeFile(outFile, `${url}\n`, "utf8");
}
