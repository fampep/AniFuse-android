// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.updates

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import site.anikitty.app.data.diagnostics.AppLog
import site.anikitty.app.data.diagnostics.LogCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

enum class BuildChannel {
    Stable,
    Dev,
}

data class PullRequestChange(
    val number: Int,
    val title: String,
    val url: String,
)

data class PublishedBuild(
    val versionName: String,
    val tag: String,
    val prerelease: Boolean,
    val publishedAt: String,
    val notes: String,
    val apkUrl: String,
    val pullRequests: List<PullRequestChange>,
    /** Size of the APK asset in bytes, when the feed reports one. */
    val apkSizeBytes: Long? = null,
    /** VirusTotal results permalink for this build, when the release scanned one. */
    val virustotalUrl: String? = null,
) {
    val channel: BuildChannel
        get() = if (prerelease) BuildChannel.Dev else BuildChannel.Stable
}

/** One commit in the public forge pulse. */
data class ForgeCommit(
    val short: String,
    val message: String,
    val author: String,
    val date: String,
)

/** One Actions run in the public forge pulse. */
data class ForgeRun(
    val status: String,
    val sha: String,
    val title: String,
    val started: String,
    val updated: String,
)

/** `/api/git.json` — the public commits/build feed the website also renders. */
data class ForgePulse(
    val commits: List<ForgeCommit>,
    val runs: List<ForgeRun>,
    val building: ForgeRun?,
)

class BuildChannelStore(context: Context) {
    private val prefs = context.getSharedPreferences("anikitty_builds", Context.MODE_PRIVATE)

    fun get(): BuildChannel? = when (prefs.getString(KEY, null)) {
        "dev" -> BuildChannel.Dev
        "stable" -> BuildChannel.Stable
        else -> null
    }

    fun set(channel: BuildChannel) {
        prefs.edit().putString(KEY, if (channel == BuildChannel.Dev) "dev" else "stable").apply()
    }

    /** Version name the home banner was closed for. A newer build shows again. */
    fun dismissedUpdate(): String? = prefs.getString(DISMISSED, null)?.takeIf { it.isNotBlank() }

    fun dismissUpdate(versionName: String) {
        prefs.edit().putString(DISMISSED, versionName).apply()
    }

    /** When on, a newer build on this phone's channel is downloaded and the installer opens. */
    fun autoUpdate(): Boolean = prefs.getBoolean(AUTO, false)

    fun setAutoUpdate(on: Boolean) {
        prefs.edit().putBoolean(AUTO, on).apply()
    }

    private companion object {
        const val KEY = "channel"
        const val DISMISSED = "dismissed_update"
        const val AUTO = "auto_update"
    }
}

/** Dev builds use a uBlock Origin `b` counter (`1.2.13b0`) or the older `-dev.N` form. */
fun installedBuildChannel(versionName: String): BuildChannel {
    val trimmed = versionName.trim().removePrefix("v").removePrefix("V")
    val dev = trimmed.contains("-dev.", ignoreCase = true) || DEV_BUILD_SUFFIX.containsMatchIn(trimmed)
    return if (dev) BuildChannel.Dev else BuildChannel.Stable
}

/** Saved choice, or the channel of the build already on the phone. */
fun selectedBuildChannel(stored: BuildChannel?, installedVersion: String): BuildChannel =
    stored ?: installedBuildChannel(installedVersion)

class AppReleaseClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build(),
) {
    suspend fun load(): List<PublishedBuild> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            // The feed is rewritten by every release; a query stamp stops any
            // intermediary from handing back the list it cached an hour ago.
            .url("https://anikitty.moe/api/releases.json?t=${System.currentTimeMillis()}")
            .header("User-Agent", "AniFuse")
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache")
            .header("Pragma", "no-cache")
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Releases returned ${response.code}")
            val body = response.body?.string().orEmpty()
            parseReleases(JSONArray(body))
        }
    }

    /** Live commits + build status from the same public feed the website uses. */
    suspend fun loadForgePulse(): ForgePulse = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://anikitty.moe/api/git.json?t=${System.currentTimeMillis()}")
            .header("User-Agent", "AniFuse")
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache")
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Forge feed returned ${response.code}")
            parseForgePulse(JSONObject(response.body?.string().orEmpty()))
        }
    }

    suspend fun download(url: String, dest: File, onProgress: (Int) -> Unit) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "AniFuse")
            .header("Accept", "application/vnd.android.package-archive")
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Download returned ${response.code}")
            val payload = response.body ?: error("Empty download")
            val total = payload.contentLength().coerceAtLeast(0L)
            dest.parentFile?.mkdirs()
            payload.byteStream().use { input ->
                dest.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var readTotal = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        readTotal += n
                        if (total > 0L) {
                            onProgress(((readTotal * 100L) / total).toInt().coerceIn(0, 100))
                        }
                    }
                }
            }
        }
    }
}

fun parseForgePulse(root: JSONObject): ForgePulse {
    val commits = root.optJSONArray("commits")?.let { array ->
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i)
                if (item != null) {
                    add(
                        ForgeCommit(
                            short = item.optString("short"),
                            message = item.optString("message"),
                            author = item.optString("author"),
                            date = item.optString("date"),
                        ),
                    )
                }
            }
        }
    }.orEmpty()
    val runs = root.optJSONArray("runs")?.let { array ->
        buildList {
            for (i in 0 until array.length()) {
                array.optJSONObject(i)?.let { add(parseForgeRun(it)) }
            }
        }
    }.orEmpty()
    val building = root.optJSONObject("building")?.let { item ->
        ForgeRun(
            status = item.optString("status").ifBlank { "running" },
            sha = item.optString("sha"),
            title = "",
            started = item.optString("started"),
            updated = "",
        )
    }
    return ForgePulse(commits = commits, runs = runs, building = building)
}

private fun parseForgeRun(item: JSONObject) = ForgeRun(
    status = item.optString("status"),
    sha = item.optString("sha"),
    title = item.optString("title"),
    started = item.optString("started"),
    updated = item.optString("updated"),
)

fun parseReleases(array: JSONArray): List<PublishedBuild> {
    val out = ArrayList<PublishedBuild>(array.length())
    for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        if (item.optBoolean("draft")) continue
        val assets = item.optJSONArray("assets")
        val apk = assets.apkUrl() ?: continue
        val tag = item.optString("tag_name")
        val name = item.optString("name").ifBlank { tag.removePrefix("v") }
        val notes = item.optString("body")
        out += PublishedBuild(
            versionName = name,
            tag = tag,
            prerelease = item.optBoolean("prerelease"),
            publishedAt = item.optString("published_at"),
            notes = notes,
            apkUrl = apk,
            pullRequests = parsePullRequests(notes),
            apkSizeBytes = assets.apkSize(apk),
            virustotalUrl = item.optString("virustotal_url").takeIf { it.startsWith("https://") },
        )
    }
    return out
}

fun parsePullRequests(notes: String): List<PullRequestChange> {
    if (notes.isBlank()) return emptyList()
    return notes.replace("\r\n", "\n").lineSequence().mapNotNull { raw ->
        val line = raw.trim()
        val match = PR_LINE.matchEntire(line) ?: return@mapNotNull null
        PullRequestChange(
            number = match.groupValues[3].toInt(),
            title = match.groupValues[1].trim(),
            url = match.groupValues[2],
        )
    }.toList()
}

fun devBuildsSinceStable(releases: List<PublishedBuild>): List<PublishedBuild> {
    val stableAt = releases.filter { !it.prerelease }.maxOfOrNull { it.publishedAt } ?: ""
    return releases
        .filter { it.prerelease && it.publishedAt >= stableAt }
        .sortedByDescending { it.publishedAt }
}

private data class AppVersion(val numbers: List<Int>, val dev: Int?)

/**
 * `1.2.13b4` (uBlock Origin dev/alpha), legacy `1.2.12-dev.28`, and stable `1.2.12`.
 * The floating `dev` tag is not a version. A leading `v` is ignored.
 */
private fun parseAppVersion(raw: String): AppVersion? {
    // Release "name" sometimes carries a prefix ("AniFuse 1.2.17b1"), so take
    // the first version-shaped token instead of insisting on the whole string.
    var trimmed = VERSION_IN_TEXT.find(raw)?.value?.trim() ?: return null
    trimmed = trimmed.removePrefix("v").removePrefix("V")
    if (trimmed.isEmpty() || trimmed.equals("dev", ignoreCase = true)) return null
    val dev = when {
        LEGACY_DEV.containsMatchIn(trimmed) -> {
            val match = LEGACY_DEV.find(trimmed) ?: return null
            trimmed = trimmed.removeRange(match.range)
            match.groupValues[1].toIntOrNull()
        }
        DEV_BUILD_SUFFIX.containsMatchIn(trimmed) -> {
            val match = DEV_BUILD_SUFFIX.find(trimmed) ?: return null
            trimmed = trimmed.removeRange(match.range)
            match.groupValues[1].toIntOrNull()
        }
        else -> null
    }
    if (trimmed.isEmpty() || !trimmed.all { it.isDigit() || it == '.' }) return null
    val numbers = trimmed.split('.').map { it.toIntOrNull() ?: return null }
    if (numbers.isEmpty()) return null
    return AppVersion(numbers, dev)
}

/** True when [remote] is a newer AniFuse build than [installed], including the dev counter. */
fun isNewerAppBuild(remote: String, installed: String): Boolean {
    val next = parseAppVersion(remote) ?: return false
    val current = parseAppVersion(installed) ?: return false
    val count = maxOf(next.numbers.size, current.numbers.size)
    for (index in 0 until count) {
        val diff = next.numbers.getOrElse(index) { 0 } - current.numbers.getOrElse(index) { 0 }
        if (diff != 0) return diff > 0
    }
    return when {
        next.dev == null && current.dev == null -> false
        next.dev == null -> true
        current.dev == null -> false
        else -> next.dev > current.dev
    }
}

/** Numbered releases only. The moving `dev` tag is not a build the phone can compare. */
fun numberedReleases(releases: List<PublishedBuild>): List<PublishedBuild> =
    releases.filter { parseAppVersion(it.versionName) != null }

/** Latest build on [channel], using the same split as the App builds screen. */
fun channelBuild(channel: BuildChannel, releases: List<PublishedBuild>): PublishedBuild? {
    val numbered = numberedReleases(releases)
    val pool = if (channel == BuildChannel.Dev) {
        numbered.filter { it.prerelease }
    } else {
        numbered.filter { !it.prerelease }
    }
    return pool.maxWithOrNull { left, right ->
        when {
            isNewerAppBuild(left.versionName, right.versionName) -> 1
            isNewerAppBuild(right.versionName, left.versionName) -> -1
            else -> 0
        }
    }
}

/**
 * The build to offer on the home screen. Null when this phone is already
 * on that version, the offer was dismissed, or the channel has nothing newer.
 */
fun sideloadUpdate(
    installed: String,
    channel: BuildChannel,
    releases: List<PublishedBuild>,
    dismissedVersion: String? = null,
): PublishedBuild? {
    val candidate = channelBuild(channel, releases) ?: return null
    if (!isNewerAppBuild(candidate.versionName, installed)) return null
    if (candidate.versionName == dismissedVersion) return null
    return candidate
}

private val VERSION_IN_TEXT = Regex("""\d+(?:\.\d+){0,3}(?:b\d+|-dev\.\d+)?""", RegexOption.IGNORE_CASE)
private val LEGACY_DEV = Regex("""-dev\.(\d+)$""", RegexOption.IGNORE_CASE)
private val DEV_BUILD_SUFFIX = Regex("""b(\d+)$""", RegexOption.IGNORE_CASE)

/**
 * One release list for the whole process. Home throws its banner away on scroll
 * and when a title opens, and App builds asks for the same list. The fetch lives
 * in [loader], so leaving a screen does not drop a response that already finished.
 */
class AppReleaseListCache(
    private val freshForMs: Long = FRESH_FOR_MS,
    private val retryAfterFailureMs: Long = RETRY_AFTER_FAILURE_MS,
    private val clock: () -> Long = System::currentTimeMillis,
    private val loader: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val gate = Mutex()
    private val stateLock = Any()
    private var snapshot: List<PublishedBuild>? = null
    private var fetchedAtMs: Long = 0L
    private var failedAtMs: Long? = null
    private var lastError: String? = null
    private var inFlight: Deferred<List<PublishedBuild>?>? = null
    private var generation = 0
    private var publishedGeneration = 0

    /** The last successful list, while it is still fresh enough to show immediately. */
    fun peek(): List<PublishedBuild>? = synchronized(stateLock) {
        snapshot?.takeIf { clock() - fetchedAtMs < freshForMs }
    }

    /** The last successful list, including one that is past the fresh window. */
    fun retained(): List<PublishedBuild>? = synchronized(stateLock) { snapshot }

    /** Why the last fetch failed, when there is nothing newer to show. */
    fun lastFailure(): String? = synchronized(stateLock) { lastError }

    /**
     * Returns the shared list. A fresh list is reused. A recent failure is not
     * retried until [retryAfterFailureMs]. [force] is the explicit Try again path.
     * A failed refresh keeps the last list. Null means there is nothing to show.
     */
    suspend fun load(
        force: Boolean = false,
        fetch: suspend () -> List<PublishedBuild>,
    ): List<PublishedBuild>? {
        if (!force) peek()?.let { return it }
        val request = gate.withLock {
            if (!force) {
                peek()?.let { return@withLock Ready(it) }
                if (coolingDown()) return@withLock Ready(retained())
                inFlight?.takeIf { it.isActive }?.let { return@withLock Join(it) }
            }
            val ticket = ++generation
            val deferred = loader.async { fetchShared(ticket, fetch) }
            inFlight = deferred
            Join(deferred)
        }
        return when (request) {
            is Ready -> request.releases
            is Join -> request.deferred.await()
        }
    }

    private suspend fun fetchShared(
        ticket: Int,
        fetch: suspend () -> List<PublishedBuild>,
    ): List<PublishedBuild>? = try {
        val loaded = fetch()
        synchronized(stateLock) {
            if (ticket >= publishedGeneration) {
                snapshot = loaded
                fetchedAtMs = clock()
                failedAtMs = null
                lastError = null
                publishedGeneration = ticket
            }
            snapshot
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        AppLog.error(LogCategory.UPDATES, "Release feed failed: ${error.message ?: "unknown"}", error)
        synchronized(stateLock) {
            if (ticket >= publishedGeneration) {
                failedAtMs = clock()
                lastError = error.message
            }
            snapshot
        }
    }

    private fun coolingDown(): Boolean = synchronized(stateLock) {
        failedAtMs?.let { clock() - it < retryAfterFailureMs } == true
    }

    private sealed interface LoadRequest
    private class Ready(val releases: List<PublishedBuild>?) : LoadRequest
    private class Join(val deferred: Deferred<List<PublishedBuild>?>) : LoadRequest

    companion object {
        const val FRESH_FOR_MS = 60 * 1000L
        const val RETRY_AFTER_FAILURE_MS = 2 * 60 * 1000L
    }
}

val appReleaseListCache = AppReleaseListCache()

private fun JSONArray?.apkUrl(): String? {
    if (this == null) return null
    for (i in 0 until length()) {
        val asset = optJSONObject(i) ?: continue
        val name = asset.optString("name")
        val url = asset.optString("browser_download_url")
        if (name.endsWith(".apk") && url.startsWith("https://")) return url
    }
    return null
}

/** Byte size the feed lists for the asset behind [url], or null when it lists none. */
private fun JSONArray?.apkSize(url: String): Long? {
    if (this == null) return null
    for (i in 0 until length()) {
        val asset = optJSONObject(i) ?: continue
        if (asset.optString("browser_download_url") == url) {
            return asset.optLong("size", 0L).takeIf { it > 0L }
        }
    }
    return null
}

private val PR_LINE = Regex(
    """^\*\s+(.+?)\s+by\s+@\S+\s+in\s+(https://(?:github\.com|git\.anikitty\.moe)/\S+/(?:pulls?|pull)/(\d+))\s*$""",
)

sealed class InstallDecision {
    data object AlreadyInstalled : InstallDecision()
    data class Install(val apk: File) : InstallDecision()
    data class ReplaceFirst(val reason: String) : InstallDecision()
}

fun decideInstall(context: Context, apk: File, versionName: String): InstallDecision {
    if (versionName == installedVersionName()) return InstallDecision.AlreadyInstalled
    val archive = readArchive(context, apk) ?: return InstallDecision.Install(apk)
    val currentCode = installedVersionCode()
    val signaturesDiffer = archive.certs.isNotEmpty() &&
        currentCerts(context).isNotEmpty() &&
        archive.certs.none { theirs -> currentCerts(context).any { it.contentEquals(theirs) } }
    if (signaturesDiffer) {
        return InstallDecision.ReplaceFirst(
            "This build is signed with a different key than the app on this phone. Android will not update over it. Uninstall AniFuse, then install the download.",
        )
    }
    if (archive.versionCode in 1 until currentCode) {
        return InstallDecision.ReplaceFirst(
            "This build is older than the one on this phone. Android will not replace a newer build with an older one. Uninstall AniFuse, then install the download.",
        )
    }
    return InstallDecision.Install(apk)
}

fun installApk(context: Context, apk: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

fun openDownload(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

fun uninstallThisApp(context: Context) {
    val intent = Intent(Intent.ACTION_DELETE).apply {
        data = Uri.parse("package:${context.packageName}")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

fun canRequestInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

fun openInstallPermission(context: Context) {
    val intent = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
        data = Uri.parse("package:${context.packageName}")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

private data class ArchiveInfo(val versionCode: Long, val certs: List<ByteArray>)

private fun readArchive(context: Context, apk: File): ArchiveInfo? {
    val flags = signingFlags()
    val info = context.packageManager.getPackageArchiveInfo(apk.absolutePath, flags) ?: return null
    info.applicationInfo?.apply {
        sourceDir = apk.absolutePath
        publicSourceDir = apk.absolutePath
    }
    return ArchiveInfo(versionCodeOf(info), certBytes(info))
}

private fun currentCerts(context: Context): List<ByteArray> {
    val info = if (Build.VERSION.SDK_INT >= 33) {
        context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.PackageInfoFlags.of(signingFlags().toLong()),
        )
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, signingFlags())
    }
    return certBytes(info)
}

private fun installedVersionCode(): Long = site.anikitty.app.BuildConfig.VERSION_CODE.toLong()

private fun installedVersionName(): String = site.anikitty.app.BuildConfig.VERSION_NAME

private fun signingFlags(): Int =
    if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else {
        @Suppress("DEPRECATION")
        PackageManager.GET_SIGNATURES
    }

private fun versionCodeOf(info: PackageInfo): Long =
    if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else {
        @Suppress("DEPRECATION")
        info.versionCode.toLong()
    }

private fun certBytes(info: PackageInfo): List<ByteArray> {
    if (Build.VERSION.SDK_INT >= 28) {
        val signing = info.signingInfo ?: return emptyList()
        val signers = if (signing.hasMultipleSigners()) {
            signing.apkContentsSigners
        } else {
            signing.signingCertificateHistory
        }
        return signers?.map { it.toByteArray() }.orEmpty()
    }
    @Suppress("DEPRECATION")
    return info.signatures?.map { it.toByteArray() }.orEmpty()
}
