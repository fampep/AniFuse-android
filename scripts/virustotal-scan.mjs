#!/usr/bin/env node
// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

/**
 * Upload an APK to VirusTotal, wait for the analysis to finish, and print the
 * results permalink. Used by the release workflow so every published build
 * carries a link to its own VirusTotal scan.
 *
 * Usage:
 *   VIRUSTOTAL_API_KEY=... node scripts/virustotal-scan.mjs <apk> [out-file]
 *
 * Prints the permalink to stdout and, when `out-file` is given, writes it there.
 * Exits 0 (and prints nothing) when VIRUSTOTAL_API_KEY is unset, so the step is
 * a no-op until the secret is added.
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

const payload = await readFile(apk);
const boundary = "----anifusevt" + Date.now();
const head = Buffer.from(
  `--${boundary}\r\n` +
    'Content-Disposition: form-data; name="file"; filename="AniFuse.apk"\r\n' +
    "Content-Type: application/vnd.android.package-archive\r\n\r\n",
);
const tail = Buffer.from(`\r\n--${boundary}--\r\n`);
const body = Buffer.concat([head, payload, tail]);

const upload = await fetch("https://www.virustotal.com/api/v3/files", {
  method: "POST",
  headers: {
    "x-apikey": key,
    "Content-Type": `multipart/form-data; boundary=${boundary}`,
  },
  body,
});
if (!upload.ok) {
  console.error(`VirusTotal upload failed: HTTP ${upload.status}`);
  process.exit(1);
}
const up = await upload.json();
const id = up?.data?.id;
if (!id) {
  console.error("VirusTotal upload returned no analysis id");
  process.exit(1);
}

// The public API queues the file; poll until the analysis completes.
let sha = "";
for (let i = 0; i < 48 && !sha; i++) {
  await new Promise((resolve) => setTimeout(resolve, 5000));
  const res = await fetch(`https://www.virustotal.com/api/v3/analyses/${id}`, {
    headers: { "x-apikey": key },
  });
  if (!res.ok) {
    console.error(`VirusTotal poll failed: HTTP ${res.status}`);
    process.exit(1);
  }
  const analysis = await res.json();
  if (analysis?.data?.attributes?.status === "completed") {
    sha = analysis?.data?.meta?.file_info?.sha256 || "";
  }
}
if (!sha) {
  console.error("VirusTotal analysis did not complete in time");
  process.exit(1);
}

const url = `https://www.virustotal.com/gui/file/${sha}/detection`;
process.stdout.write(`${url}\n`);
if (outFile) {
  await writeFile(outFile, `${url}\n`, "utf8");
}
