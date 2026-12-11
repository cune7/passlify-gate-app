package com.passlify.gate.config

import android.content.Context
import android.os.Build
import com.passlify.gate.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * How this phone describes itself to the backend on redeem and batch sync — what the organizer
 * sees in admin next to each code ("Pixel 8 · android · 0.2.0").
 *
 * [deviceId] is a UUID minted **once per install** and kept across "close event" (it is not
 * event data). It is not secret and identifies nothing outside Passlify.
 */
@Singleton
class DeviceIdentity @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    val deviceId: String = prefs.getString(KEY_ID, null) ?: UUID.randomUUID().toString().also {
        prefs.edit().putString(KEY_ID, it).commit()
    }

    val deviceName: String = listOf(Build.MANUFACTURER, Build.MODEL)
        .map { it.orEmpty().trim() }.filter { it.isNotEmpty() }.distinct()
        .let { parts ->
            // "Google Pixel 8", not "Google Google Pixel 8".
            if (parts.size == 2 && parts[1].startsWith(parts[0], ignoreCase = true)) parts[1] else parts.joinToString(" ")
        }
        .ifEmpty { "Android" }
        .take(MAX_NAME)

    val appVersion: String = BuildConfig.VERSION_NAME

    val userAgent: String = "PasslifyGate/$appVersion (Android ${Build.VERSION.RELEASE}; $deviceName)"

    private companion object {
        const val PREFS = "gate_device"
        const val KEY_ID = "device_id"
        const val MAX_NAME = 120
    }
}
