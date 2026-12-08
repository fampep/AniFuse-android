// Pulls this week's airing timetable from AnimeSchedule.net into api/schedule.json.
//
// The token is an application token from an AnimeSchedule account (API tab).
// It is read from ANIMESCHEDULE_TOKEN and never written to disk.
//
//   node scripts/sync-animeschedule.mjs
//
// Output shape (kept small on purpose; the app only needs these fields):
//   { updatedAt, source, count, entries: [{ id, title, english, romaji, native,
//     episode, total, date, status, airing, image }] }
import { writeFileSync, mkdirSync } from "node:fs";
import { dirname } from "node:path";

const TOKEN = (process.env.ANIMESCHEDULE_TOKEN || "").trim();
const OUT = process.env.SCHEDULE_OUT || "api/schedule.json";
const API = "https://animeschedule.net/api/v3/timetables/week";
const IMG = "https://img.animeschedule.net/production/assets/public/img/";

if (!TOKEN) {
  console.error("ANIMESCHEDULE_TOKEN is not set — refusing to pull the timetable.");
  process.exit(1);
}

const res = await fetch(API, {
  headers: {
    Authorization: `Bearer ${TOKEN}`,
    Accept: "application/json",
    "User-Agent": "AniFuse-schedule-sync (+https://anikitty.moe)",
  },
});
if (!res.ok) {
  console.error(`AnimeSchedule answered ${res.status}`);
  process.exit(1);
}
const rows = await res.json();
if (!Array.isArray(rows)) {
  console.error("AnimeSchedule did not return a timetable array");
  process.exit(1);
}

// 0001-01-01T00:00:00Z is the API's "no value".
const iso = (v) => (typeof v === "string" && !v.startsWith("0001-01-01") ? v : null);
const text = (v) => (typeof v === "string" && v.trim() ? v.trim() : null);

const entries = rows
  .map((r) => {
    const id = text(r.route) || text(r.title);
    if (!id) return null;
    return {
      id,
      title: text(r.title),
      english: text(r.english) ?? text(r.romaji),
      romaji: text(r.romaji),
      native: text(r.native),
      episode: Number.isFinite(r.episodeNumber) ? r.episodeNumber : null,
      total: Number.isFinite(r.episodes) ? r.episodes : null,
      date: iso(r.episodeDate),
      status: text(r.status),
      airing: text(r.airingStatus),
      image: text(r.imageVersionRoute) ? IMG + r.imageVersionRoute : null,
    };
  })
  .filter(Boolean)
  .sort((a, b) => String(a.date || "").localeCompare(String(b.date || "")));

const payload = {
  updatedAt: new Date().toISOString(),
  source: "https://animeschedule.net/",
  count: entries.length,
  entries,
};

mkdirSync(dirname(OUT), { recursive: true });
writeFileSync(OUT, JSON.stringify(payload) + "\n");
console.log(`wrote ${OUT}: ${entries.length} entries`);
