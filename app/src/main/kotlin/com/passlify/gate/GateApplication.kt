package com.passlify.gate

import android.app.Application
import com.passlify.gate.platform.crash.CrashReporting
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class GateApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // No-op unless a release build was given a DSN (-PgateSentryDsn).
        CrashReporting.start(this)
    }
}
