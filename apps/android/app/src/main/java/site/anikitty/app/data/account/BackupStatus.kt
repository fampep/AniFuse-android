// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.json.JSONObject
import java.time.Instant

/** GET /v1/status/backups: nightly backups kept on the AniFuse server. */
data class BackupStatusDto(
    /** healthy, stale, failed or unknown. */
    val health: String,
    val lastBackupAt: Instant?,
    val lastBackupBytes: Long,
    val lastRunOk: Boolean?,
    val retentionDays: Int,
    val kept: Int,
    val storageLabel: String,
    val daily: List<Pair<String, Long>>,
    val diskFreePercent: Int?,
    /** Proton Drive copy: ok, failed or not_configured. */
    val offsiteState: String = "not_configured",
    val offsiteLastSync: Instant? = null,
    /** "single_latest": only the newest archive is kept off-site. */
    val offsiteRetentionPolicy: String? = null,
    val offsiteRemoteName: String? = null,
    val offsiteRemoteBytes: Long = 0L,
)

internal fun parseBackupStatus(json: JSONObject): BackupStatusDto {
    val daily = json.optJSONArray("daily")
    // Older servers sent `offsite: false`; treat anything but an object as not set up.
    val offsite = json.optJSONObject("offsite")
    val offsiteState = offsite?.optString("state")?.takeIf { it == "ok" || it == "failed" } ?: "not_configured"
    val offsiteSync = offsite?.optString("last_sync")?.takeIf { it.isNotBlank() && it != "null" }
        ?.let { runCatching { Instant.parse(it) }.getOrNull() }
    return BackupStatusDto(
        health = json.optString("health").ifBlank { "unknown" },
        lastBackupAt = json.optString("last_backup_at").takeIf { it.isNotBlank() && it != "null" }
            ?.let { runCatching { Instant.parse(it) }.getOrNull() },
        lastBackupBytes = json.optLong("last_backup_bytes", 0L),
        lastRunOk = if (json.isNull("last_run_ok") || !json.has("last_run_ok")) null else json.optBoolean("last_run_ok"),
        retentionDays = json.optInt("retention_days", 14),
        kept = json.optInt("kept", 0),
        storageLabel = json.optString("storage_label").ifBlank { "Stored on server" },
        daily = buildList {
            if (daily != null) {
                for (i in 0 until daily.length()) {
                    val d = daily.optJSONObject(i) ?: continue
                    add(d.optString("date") to d.optLong("bytes", 0L))
                }
            }
        },
        diskFreePercent = if (json.isNull("disk_free_percent") || !json.has("disk_free_percent")) {
            null
        } else {
            json.optInt("disk_free_percent")
        },
        offsiteState = offsiteState,
        offsiteLastSync = offsiteSync,
        offsiteRetentionPolicy = offsite?.optString("retention_policy")?.takeIf { it == "single_latest" },
        offsiteRemoteName = offsite?.optString("remote_name")
            ?.takeIf { it.isNotBlank() && it != "null" && !it.contains('/') }?.take(80),
        offsiteRemoteBytes = offsite?.optLong("remote_bytes", 0L)?.coerceAtLeast(0L) ?: 0L,
    )
}

/** "1.2 MB", "880 KB". */
fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> String.format(java.util.Locale.US, "%.1f GB", bytes / 1e9)
    bytes >= 1_000_000L -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1e6)
    bytes >= 1_000L -> "${bytes / 1000} KB"
    else -> "$bytes B"
}
