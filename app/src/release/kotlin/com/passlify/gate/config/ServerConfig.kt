package com.passlify.gate.config

import com.passlify.gate.BuildConfig
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The server — **release build** version. Fixed to [BuildConfig.DEFAULT_SERVER_URL] and
 * [BackendMode.LIVE]; nothing is editable and nothing is read from storage. The debug build's
 * editable version (Server settings, demo backend) lives in `src/debug` and is not compiled into a
 * release APK at all (SEC-G-04).
 */
@Singleton
class ServerConfig @Inject constructor() {
    val editable: Boolean = false
    val mode: BackendMode = BackendMode.LIVE
    val baseUrl: String = BuildConfig.DEFAULT_SERVER_URL
    val isDefaultUrl: Boolean = true
}
