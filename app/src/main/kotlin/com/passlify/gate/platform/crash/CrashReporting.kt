package com.passlify.gate.platform.crash

import android.content.Context
import com.passlify.gate.BuildConfig
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid

/**
 * Crash reporting (OBSERVABILITY.md §2, gate row): Sentry, **off unless a DSN was compiled in**
 * (`-PgateSentryDsn=…`) and never in a debug build. The SDK's auto-start is disabled in the manifest,
 * so with no DSN not one line of it runs.
 *
 * Reports crashes and ANRs only: no performance tracing, no sessions, no replay, no screenshots (the
 * camera preview and the roster are on screen), no view hierarchy, no breadcrumbs, no default PII;
 * every event goes through [CrashScrubber]. Uses the system trust store over HTTPS, like the rest of
 * the release build.
 */
object CrashReporting {

    fun enabled(dsn: String = BuildConfig.SENTRY_DSN, debug: Boolean = BuildConfig.DEBUG): Boolean = !debug && dsn.isNotBlank()

    fun start(context: Context) {
        if (!enabled()) return
        SentryAndroid.init(context) { options -> configure(options) }
    }

    /** The options, apart from the Android-only switches; pure for the JVM test. */
    fun configure(options: SentryOptions) {
        options.dsn = BuildConfig.SENTRY_DSN
        options.environment = BuildConfig.SENTRY_ENVIRONMENT
        options.release = "passlify-gate@${BuildConfig.VERSION_NAME}+${BuildConfig.VERSION_CODE}"
        options.isSendDefaultPii = false
        options.tracesSampleRate = null
        options.isEnableAutoSessionTracking = false
        options.maxBreadcrumbs = 0
        options.isAttachThreads = false
        options.isAttachStacktrace = true
        options.beforeSend = SentryOptions.BeforeSendCallback { event, _ -> CrashScrubber.scrubEvent(event) }
        options.beforeBreadcrumb = SentryOptions.BeforeBreadcrumbCallback { crumb, _ -> CrashScrubber.dropBreadcrumb(crumb) }
        if (options is io.sentry.android.core.SentryAndroidOptions) {
            options.isAttachScreenshot = false
            options.isAttachViewHierarchy = false
            options.isEnableActivityLifecycleBreadcrumbs = false
            options.isEnableAppLifecycleBreadcrumbs = false
            options.isEnableSystemEventBreadcrumbs = false
            options.isEnableNetworkEventBreadcrumbs = false
            options.isEnableUserInteractionBreadcrumbs = false
            options.isEnableUserInteractionTracing = false
            options.isCollectAdditionalContext = false
        }
    }
}
