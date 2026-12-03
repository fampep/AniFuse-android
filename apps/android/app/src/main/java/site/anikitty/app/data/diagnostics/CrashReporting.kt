// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.diagnostics

import android.app.Application
import io.sentry.Breadcrumb
import io.sentry.SentryEvent
import io.sentry.android.core.SentryAndroid
import site.anikitty.app.BuildConfig

/**
 * Sentry crash reporting. Off unless the build carries a DSN (Gradle
 * property `sentryDsn` or the SENTRY_DSN CI secret). No default PII, no
 * user, no request data, no stream URLs or tokens in events or breadcrumbs.
 */
internal object CrashReporting {
    @Volatile
    var enabled: Boolean = false
        private set

    fun start(app: Application) {
        val dsn = BuildConfig.SENTRY_DSN.trim()
        if (dsn.isEmpty()) return
        runCatching {
            SentryAndroid.init(app) { options ->
                options.dsn = dsn
                options.release = "anifuse@${BuildConfig.VERSION_NAME}+${BuildConfig.VERSION_CODE}"
                options.environment = if (BuildConfig.DEBUG) "debug" else "release"
                options.isSendDefaultPii = false
                options.isAttachScreenshot = false
                options.isAttachViewHierarchy = false
                options.maxBreadcrumbs = 60
                options.setBeforeBreadcrumb { crumb, _ -> scrub(crumb) }
                options.setBeforeSend { event, _ -> scrub(event) }
            }
            enabled = true
        }.onFailure {
            AppLog.warn(LogCategory.APP, "Crash reporting did not start: ${it::class.java.simpleName}")
        }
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
