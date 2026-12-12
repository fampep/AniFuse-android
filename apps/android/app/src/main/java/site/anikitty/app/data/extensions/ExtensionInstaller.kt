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
                    val installable = extensionInstallBlock(remote, health = null, reachable = true) == null
                    if (remote.id == installed.id &&
                        installable &&
                        isNewerVersion(remote.version, installed.version)
                    ) {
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
        require(isNewerVersion(remote.version, installed.version)) {
            "Already on ${installed.version}"
        }
        acceptInstall(remote)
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
                acceptInstall(manifest)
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

    /**
     * A manifest is not an install. HTTPS (or a local lab), a live origin, and
     * a declared health probe that says ready are required before it is saved.
     */
    private fun acceptInstall(manifest: ExtensionManifest) {
        val health = if (manifest.supportsHealth()) probeReady(manifest.healthEndpoint()) else null
        val reachable = health != null || originAnswers(manifest.baseUrl)
        val block = extensionInstallBlock(manifest, health, reachable)
        if (block != null) error(block)
        repository.upsert(manifest)
    }

    private fun probeReady(url: String): Boolean = runCatching {
        val req = okhttp3.Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "AniFuse-ExtensionClient/${ExtensionProtocol.CURRENT}")
            .get()
            .build()
        ExtensionHttp.client.newCall(req).execute().use { resp ->
            if (resp.code !in 200..299) return false
            val body = resp.body?.string().orEmpty()
            runCatching { org.json.JSONObject(body).optBoolean("ok", true) }.getOrDefault(true)
        }
    }.getOrDefault(false)

    private fun originAnswers(baseUrl: String): Boolean = runCatching {
        val req = okhttp3.Request.Builder()
            .url(baseUrl)
            .header("User-Agent", "AniFuse-ExtensionClient/${ExtensionProtocol.CURRENT}")
            .get()
            .build()
        ExtensionHttp.client.newCall(req).execute().use { true }
    }.getOrDefault(false)
}
