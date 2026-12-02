// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.diagnostics

import android.content.Context
import android.os.Build
import site.anikitty.app.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogLevel {
    Info,
    Warn,
    Error,
}

data class LogEntry(
    val at: Long,
    val level: LogLevel,
    val category: String,
    val message: String,
    val detail: String? = null,
)

/** Categories the Diagnostics filter chips know about. */
object LogCategory {
    const val APP = "App"
    const val SOURCES = "Sources"
    const val UPDATES = "Updates"
    const val PLAYER = "Player"
    const val ACCOUNT = "Account"
    const val FORUM = "Forum"
    const val CRASH = "Crash"
}

/**
 * A small, in-memory event log for support.
 *
 * Logcat is not reachable from a sideloaded build on a phone, so provider
 * failures, update errors and crashes were invisible. This keeps the last
 * [MAX] events in process, redacts anything that looks like a credential, and
 * persists the previous crash so it can be read after a restart.
 */
object AppLog {
    const val MAX = 400
    private const val CRASH_FILE = "last-crash.txt"

    private val lock = Any()
    private val entries = ArrayDeque<LogEntry>(MAX)
    @Volatile
    private var crashHandlerInstalled = false

    fun info(category: String, message: String) = add(LogLevel.Info, category, message, null)

    fun warn(category: String, message: String, error: Throwable? = null) =
        add(LogLevel.Warn, category, message, error)

    fun error(category: String, message: String, error: Throwable? = null) =
        add(LogLevel.Error, category, message, error)

    fun snapshot(): List<LogEntry> = synchronized(lock) { entries.toList() }

    fun clear() {
        synchronized(lock) { entries.clear() }
    }

    fun toText(context: Context? = null): String = buildString {
        appendLine("AniFuse diagnostics")
        appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine(
            "Device: ${Build.MANUFACTURER} ${Build.MODEL} · Android " +
                "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
        )
        appendLine("Generated: ${stamp(System.currentTimeMillis())}")
        appendLine("Events: ${snapshot().size} (newest first)")
        appendLine()
        snapshot().asReversed().forEach { entry ->
            appendLine(
                "${stamp(entry.at)} ${entry.level.name.uppercase()} [${entry.category}] ${entry.message}",
            )
            entry.detail?.takeIf { it.isNotBlank() }?.let { detail ->
                detail.lineSequence().forEach { line -> appendLine("    $line") }
            }
        }
    }

    /** Installs a pass-through handler: logs the throwable, then lets Android crash normally. */
    fun installCrashHandler(context: Context) {
        if (crashHandlerInstalled) return
        crashHandlerInstalled = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                error(
                    LogCategory.CRASH,
                    "Uncaught ${throwable::class.java.simpleName} on ${thread.name}",
                    throwable,
                )
                File(appContext.filesDir, CRASH_FILE)
                    .writeText(toText(appContext))
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    /** Surfaces a crash from the previous process, then removes the dump. */
    fun loadPreviousCrash(context: Context) {
        val file = File(context.filesDir, CRASH_FILE)
        if (!file.exists()) return
        val text = runCatching { file.readText() }.getOrNull()
        runCatching { file.delete() }
        if (text.isNullOrBlank()) return
        add(
            LogLevel.Error,
            LogCategory.CRASH,
            "Previous run ended unexpectedly — open Diagnostics for the dump",
            null,
            detail = text.take(8_000),
        )
    }

    private fun add(
        level: LogLevel,
        category: String,
        message: String,
        throwable: Throwable?,
        detail: String? = null,
    ) {
        val entry = LogEntry(
            at = System.currentTimeMillis(),
            level = level,
            category = category,
            message = redactLogText(message),
            detail = detail?.let(::redactLogText)
                ?: throwable?.let { detailOf(it) }?.let(::redactLogText),
        )
        synchronized(lock) {
            if (entries.size >= MAX) entries.removeFirst()
            entries.addLast(entry)
        }
    }

    private fun detailOf(throwable: Throwable): String =
        throwable.stackTraceToString()
            .lineSequence()
            // First line repeats `ExceptionClass: message`, which the row already
            // shows; keep only the frames so support reads one message, not two.
            .drop(1)
            .take(7)
            .joinToString("\n")

    private fun stamp(millis: Long): String =
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(millis))
}

private val EMAIL = Regex("""[\w.+-]+@[\w-]+\.[\w.-]+""")
private val SECRET = Regex(
    """(?i)\b(token|session|authorization|bearer|password|secret|api[_-]?key)\b(\s*[=:]\s*)\S+""",
)
private val LONG_TOKEN = Regex("""[A-Za-z0-9_\-]{40,}""")

/**
 * Keeps support dumps safe to paste into the public forum: emails and anything
 * that reads like a credential are replaced, not recorded.
 */
fun redactLogText(text: String): String {
    var out = text.replace(EMAIL, "<email>")
    out = SECRET.replace(out) { match ->
        val name = match.groupValues[1]
        val separator = match.groupValues[2]
        "$name$separator<redacted>"
    }
    out = LONG_TOKEN.replace(out, "<token>")
    return out
}
