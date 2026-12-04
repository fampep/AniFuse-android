// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.updates

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import site.anikitty.app.data.diagnostics.AppLog
import site.anikitty.app.data.diagnostics.LogCategory
import java.io.File

/** How a download-and-install attempt ended. */
sealed interface UpdateInstallResult {
    /** The system installer is open on the downloaded APK. */
    data object InstallerOpened : UpdateInstallResult

    data object AlreadyInstalled : UpdateInstallResult

    /** Android needs "install unknown apps" switched on first; its settings page was opened. */
    data object NeedsPermission : UpdateInstallResult

    /** Android would refuse to update over this phone's build. Uninstall first. */
    data class ReplaceFirst(val reason: String, val downloadUrl: String) : UpdateInstallResult

    data class Failed(val message: String) : UpdateInstallResult
}

/**
 * Downloads [build] and hands it to the system installer. Uses the same client,
 * install checks and FileProvider path as the App builds screen.
 */
suspend fun downloadAndInstall(
    context: Context,
    client: AppReleaseClient,
    build: PublishedBuild,
    onProgress: (Int) -> Unit,
): UpdateInstallResult {
    if (!canRequestInstall(context)) {
        AppLog.warn(LogCategory.UPDATES, "Install permission missing for ${build.versionName}")
        openInstallPermission(context)
        return UpdateInstallResult.NeedsPermission
    }
    AppLog.info(LogCategory.UPDATES, "Downloading ${build.versionName}")
    return try {
        val dest = File(context.cacheDir, "updates/${build.versionName}.apk")
        client.download(build.apkUrl, dest, onProgress)
        when (val decision = withContext(Dispatchers.IO) { decideInstall(context, dest, build.versionName) }) {
            InstallDecision.AlreadyInstalled -> UpdateInstallResult.AlreadyInstalled
            is InstallDecision.Install -> {
                AppLog.info(LogCategory.UPDATES, "Opening installer for ${build.versionName}")
                installApk(context, decision.apk)
                UpdateInstallResult.InstallerOpened
            }
            is InstallDecision.ReplaceFirst -> {
                AppLog.warn(LogCategory.UPDATES, "Android refused ${build.versionName}: ${decision.reason}")
                UpdateInstallResult.ReplaceFirst(decision.reason, build.apkUrl)
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        AppLog.error(LogCategory.UPDATES, "Download failed for ${build.versionName}", error)
        UpdateInstallResult.Failed(error.message ?: "Couldn't download that build")
    }
}
