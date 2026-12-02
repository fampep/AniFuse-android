// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.extensions

import kotlinx.coroutines.Dispatchers
import site.anikitty.app.data.diagnostics.AppLog
import site.anikitty.app.data.diagnostics.LogCategory
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

class ExtensionInstaller(
    private val repository: ExtensionRepository,
) {
    /**
     * Paste a GitHub repo / tree / blob URL (or `owner/repo`) and install the
     * first reachable `anikitty-extension.json`.
     */
    suspend fun installFromGithub(input: String): ExtensionManifest = withContext(Dispatchers.IO) {
        val target = GitHubExtensionLocator.parse(input)
        installFromUrls(target.rawCandidates, target.githubWebUrl)
    }

    /**
     * Installed extensions whose published manifest is a newer version.
     * Keys are extension ids, values are the newer version string.
     */
    suspend fun availableUpdates(): Map<String, String> = withContext(Dispatchers.IO) {
        coroutineScope {
            repository.installed.value.map { installed ->
                async {
                    val remote = runCatching { fetchPublished(installed) }.getOrNull()
                        ?: return@async null
                    if (remote.id == installed.id && isNewerVersion(remote.version, installed.version)) {
                        installed.id to remote.version
                    } else {
                        null
                    }
                }
            }.awaitAll().filterNotNull().toMap()
        }
    }

    suspend fun update(id: String): ExtensionManifest = withContext(Dispatchers.IO) {
        val installed = repository.get(id) ?: error("Extension is not installed")
        val remote = try {
            fetchPublished(installed)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            AppLog.warn(LogCategory.SOURCES, "Extension update failed for ${installed.id}", e)
            error(explainInstallFailure(e))
        }
        require(remote.id == installed.id) { "Update published a different id" }
        repository.upsert(remote)
        remote
    }

    private fun fetchPublished(installed: ExtensionManifest): ExtensionManifest {
        val direct = installed.manifestUrl?.takeIf { it.startsWith("http") }
        if (direct != null) {
            val body = ExtensionHttp.getString(direct)
            return ExtensionManifestParser.parse(
                raw = body,
                sourceGithub = installed.sourceGithub,
                manifestUrl = direct,
            )
        }
        val github = installed.sourceGithub?.takeIf { it.isNotBlank() }
            ?: error("No manifest URL")
        val target = GitHubExtensionLocator.parse(github)
        var last: Exception? = null
        for (rawUrl in target.rawCandidates) {
            val parsed = runCatching {
                val body = ExtensionHttp.getString(rawUrl)
                ExtensionManifestParser.parse(
                    raw = body,
                    sourceGithub = target.githubWebUrl,
                    manifestUrl = rawUrl,
                )
            }
            parsed.getOrNull()?.let { return it }
            last = parsed.exceptionOrNull() as? Exception
        }
        throw last ?: IllegalStateException("Manifest not found")
    }

    suspend fun installFromManifestUrl(
        manifestUrl: String,
        github: String? = null,
    ): ExtensionManifest = installFromUrls(listOf(manifestUrl), github)

    internal suspend fun installFromUrls(
        urls: List<String>,
        github: String?,
    ): ExtensionManifest = withContext(Dispatchers.IO) {
        var last: Throwable? = null
        for (rawUrl in urls) {
            val result = runCatching {
                val body = ExtensionHttp.getString(rawUrl)
                val manifest = ExtensionManifestParser.parse(
                    raw = body,
                    sourceGithub = github,
                    manifestUrl = rawUrl,
                )
                repository.upsert(manifest)
                manifest
            }
            if (result.isSuccess) return@withContext result.getOrThrow()
            val err = result.exceptionOrNull()
            if (err is kotlinx.coroutines.CancellationException) throw err
            last = err
        }
        val failure = explainInstallFailure(
            last ?: IllegalStateException("anikitty-extension.json not found on that GitHub repo"),
        )
        val host = urls.firstOrNull()
            ?.substringAfter("://", "")
            ?.substringBefore("/")
            .orEmpty()
        AppLog.warn(
            LogCategory.SOURCES,
            "Extension install failed${if (host.isBlank()) "" else " on $host"}: $failure",
            last,
        )
        error(failure)
    }
}
