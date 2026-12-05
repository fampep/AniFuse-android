// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.diagnostics

import android.app.Application
import android.content.Context
import io.sentry.Breadcrumb
import io.sentry.Sentry
import io.sentry.SentryEvent
import io.sentry.android.core.SentryAndroid
import org.json.JSONObject
import site.anikitty.app.BuildConfig

/**
 * Crash reporting with the Sentry SDK (GlitchTip speaks the same DSN format).
 *
 * Opt-in: nothing starts until the user turns "Send crash reports" on under
 * Settings > Security, and only when the build carries a DSN (Gradle property
 * `sentryDsn` or the SENTRY_DSN CI secret, never committed). Events carry no
 * user, account, email, request, stream URL or token; the device model is
 * removed unless "Include device model" is on.
 */
internal object CrashReporting {
    private const val PREFS = "anifuse_crash_reports"
    private const val KEY_ON = "send"
    private const val KEY_DEVICE = "device_model"
    private const val KEY_LAST = "last_report"

    @Volatile
    var enabled: Boolean = false
        private set

    @Volatile
    private var includeDevice = false

    @Volatile
    private var appContext: Context? = null

    /** A DSN is compiled into this build. */
    val configured: Boolean get() = BuildConfig.SENTRY_DSN.isNotBlank()

    /** Host that receives reports, shown in Settings so the copy stays honest. */
    val reportHost: String?
        get() = runCatching { java.net.URI(BuildConfig.SENTRY_DSN.trim()).host }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun optedIn(context: Context): Boolean = prefs(context).getBoolean(KEY_ON, false)

    fun includesDeviceModel(context: Context): Boolean = prefs(context).getBoolean(KEY_DEVICE, false)

    fun start(app: Application) {
        appContext = app.applicationContext
        includeDevice = includesDeviceModel(app)
        if (!configured || !optedIn(app)) return
        initSentry(app)
    }

    /** Turns reporting on or off now and remembers the choice. */
    fun setOptedIn(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_ON, on).apply()
        if (!configured) return
        if (on && !enabled) {
            (context.applicationContext as? Application)?.let { initSentry(it) }
        } else if (!on && enabled) {
            runCatching { Sentry.close() }
            enabled = false
        }
    }

    fun setIncludeDeviceModel(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_DEVICE, on).apply()
        includeDevice = on
    }

    /** What the last report contained (already scrubbed), or null. */
    fun lastReport(context: Context): CrashReportSummary? =
        prefs(context).getString(KEY_LAST, null)?.let { CrashReportSummary.fromJson(it) }

    private fun initSentry(app: Application) {
        val dsn = BuildConfig.SENTRY_DSN.trim()
        runCatching {
            SentryAndroid.init(app) { options ->
                options.dsn = dsn
                options.release = "anifuse@${BuildConfig.VERSION_NAME}+${BuildConfig.VERSION_CODE}"
                options.environment = if (BuildConfig.DEBUG) "debug" else "release"
                // Default PII stays off (Sentry default); the deprecated setter is not needed.
                options.isAttachScreenshot = false
                options.isAttachViewHierarchy = false
                options.maxBreadcrumbs = 60
                options.setBeforeBreadcrumb { crumb, _ -> scrub(crumb) }
                options.setBeforeSend { event, _ -> remember(scrub(event)) }
            }
            enabled = true
        }.onFailure {
            AppLog.warn(LogCategory.APP, "Crash reporting did not start: ${it::class.java.simpleName}")
        }
    }

    private fun remember(event: SentryEvent): SentryEvent {
        val ctx = appContext ?: return event
        val ex = event.exceptions?.lastOrNull()
        val summary = CrashReportSummary(
            atMillis = System.currentTimeMillis(),
            type = ex?.type ?: event.level?.name ?: "event",
            message = ex?.value ?: event.message?.formatted,
            topFrame = ex?.stacktrace?.frames?.lastOrNull()?.let { f -> listOfNotNull(f.module, f.function).joinToString(".") },
            release = "${BuildConfig.VERSION_NAME}+${BuildConfig.VERSION_CODE}",
            deviceModel = if (includeDevice) event.contexts.device?.model else null,
        )
        runCatching { prefs(ctx).edit().putString(KEY_LAST, summary.toJson()).apply() }
        return event
    }

    private fun scrub(crumb: Breadcrumb): Breadcrumb? {
        if (CrashScrub.dropsBreadcrumb(crumb.category, crumb.type)) return null
        crumb.message = CrashScrub.text(crumb.message)
        val keys = crumb.data.keys.toList()
        keys.forEach { key ->
            val value = crumb.data[key]
            if (value is String) crumb.setData(key, CrashScrub.text(value) ?: "")
        }
        return crumb
    }

    private fun scrub(event: SentryEvent): SentryEvent {
        event.user = null
        event.request = null
        event.serverName = null
        if (!includeDevice) {
            event.contexts.device?.let { d ->
                d.model = null
                d.modelId = null
                d.manufacturer = null
                d.brand = null
                d.name = null
                d.id = null
            }
        }
        event.message?.let { msg ->
            msg.message = CrashScrub.text(msg.message)
            msg.formatted = CrashScrub.text(msg.formatted)
        }
        event.exceptions?.forEach { ex -> ex.value = CrashScrub.text(ex.value) }
        event.breadcrumbs = event.breadcrumbs
            ?.filterNot { CrashScrub.dropsBreadcrumb(it.category, it.type) }
            ?.onEach { it.message = CrashScrub.text(it.message) }
        return event
    }
}

/** Scrubbed summary of the last report, shown under "View last report". */
internal data class CrashReportSummary(
    val atMillis: Long,
    val type: String,
    val message: String?,
    val topFrame: String?,
    val release: String,
    val deviceModel: String?,
) {
    fun toJson(): String = JSONObject()
        .put("at", atMillis)
        .put("type", type)
        .put("message", message ?: "")
        .put("frame", topFrame ?: "")
        .put("release", release)
        .put("device", deviceModel ?: "")
        .toString()

    companion object {
        fun fromJson(raw: String): CrashReportSummary? = runCatching {
            val o = JSONObject(raw)
            CrashReportSummary(
                atMillis = o.getLong("at"),
                type = o.optString("type"),
                message = o.optString("message").ifBlank { null },
                topFrame = o.optString("frame").ifBlank { null },
                release = o.optString("release"),
                deviceModel = o.optString("device").ifBlank { null },
            )
        }.getOrNull()
    }
}
