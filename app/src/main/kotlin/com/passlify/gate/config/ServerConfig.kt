package com.passlify.gate.config

import android.content.Context
import com.passlify.gate.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Where the app gets its answers from. */
enum class BackendMode {
    /** `passlify-core-service`. The only mode a release build has. */
    LIVE,

    /** ⚠️ Debug only: the in-memory demo night under `demo/`, no network at all. */
    DEMO,
}

/**
 * The server URL and the backend mode.
 *
 * **Release** builds use [BuildConfig.DEFAULT_SERVER_URL] (`https://api.passlify.com`) and
 * [BackendMode.LIVE], full stop — nothing here is editable and nothing is read from storage.
 *
 * **Debug** builds expose both in the hidden Server settings (long-press the logo on the code
 * screen): the URL defaults to `http://10.0.2.2:8081` — the host machine as the emulator sees it —
 * and can be pointed at a laptop on the same Wi-Fi (`http://192.168.x.x:8081`) for a real phone.
 * Cleartext HTTP is allowed only in debug, by `src/debug/res/xml/network_security_config.xml`.
 *
 * The mode is read once per process: changing it restarts the app, because every seam in the DI
 * graph is bound to one side or the other.
 */
@Singleton
class ServerConfig @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    val editable: Boolean = BuildConfig.DEBUG

    /** Fixed for the life of the process. */
    val mode: BackendMode =
        if (!editable) BackendMode.LIVE
        else runCatching { BackendMode.valueOf(prefs.getString(KEY_MODE, null) ?: DEFAULT_DEBUG_MODE.name) }
            .getOrDefault(DEFAULT_DEBUG_MODE)

    val baseUrl: String
        get() = if (!editable) BuildConfig.DEFAULT_SERVER_URL
        else prefs.getString(KEY_URL, null)?.takeIf { it.isNotBlank() } ?: BuildConfig.DEFAULT_SERVER_URL

    val isDefaultUrl: Boolean get() = baseUrl == BuildConfig.DEFAULT_SERVER_URL

    /** Debug only. Returns false for a URL OkHttp couldn't use. */
    fun setBaseUrl(url: String): Boolean {
        if (!editable) return false
        val clean = url.trim().trimEnd('/')
        if (!VALID_URL.matches(clean)) return false
        prefs.edit().putString(KEY_URL, clean).commit()
        return true
    }

    /** Debug only. Takes effect on the next process start. */
    fun setMode(mode: BackendMode) {
        if (editable) prefs.edit().putString(KEY_MODE, mode.name).commit()
    }

    fun resetUrl() {
        if (editable) prefs.edit().remove(KEY_URL).commit()
    }

    companion object {
        private const val PREFS = "gate_server"
        private const val KEY_URL = "base_url"
        private const val KEY_MODE = "backend_mode"

        /** Debug builds open on the real backend; the demo is one toggle away. */
        private val DEFAULT_DEBUG_MODE = BackendMode.LIVE

        private val VALID_URL = Regex("""^https?://[A-Za-z0-9.\-\[\]:]+(:\d{1,5})?(/[^\s]*)?$""")
    }
}
