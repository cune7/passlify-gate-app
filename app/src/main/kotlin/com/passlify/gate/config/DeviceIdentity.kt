package com.passlify.gate.config

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.passlify.gate.BuildConfig
import com.passlify.gate.api.HeaderValues
import com.passlify.gate.domain.DeviceName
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
class DeviceIdentity @Inject constructor(@ApplicationContext private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    val deviceId: String = prefs.getString(KEY_ID, null) ?: UUID.randomUUID().toString().also {
        prefs.edit().putString(KEY_ID, it).commit()
    }

    /**
     * The operator's own name for this phone if they set one on the code screen, else the phone's
     * user-visible name (`Settings.Global.DEVICE_NAME`, API 25+, no permission), else a tidied
     * manufacturer + model — see [DeviceName]. Read at redeem time, so an edit applies to the next code.
     */
    val deviceName: String
        get() = DeviceName.resolve(prefs.getString(KEY_NAME, null), systemName(), Build.MANUFACTURER, Build.MODEL)

    /** What [deviceName] would be without the operator's override — the field's placeholder. */
    val automaticName: String
        get() = DeviceName.resolve(null, systemName(), Build.MANUFACTURER, Build.MODEL)

    /** Blank clears the override (back to [automaticName]). */
    fun setDeviceName(name: String) {
        val v = name.trim().take(DeviceName.MAX_LENGTH)
        prefs.edit().apply { if (v.isEmpty()) remove(KEY_NAME) else putString(KEY_NAME, v) }.apply()
    }

    /** The override as typed, or empty. */
    val customName: String get() = prefs.getString(KEY_NAME, null).orEmpty()

    val appVersion: String = BuildConfig.VERSION_NAME

    /** ASCII only (SEC-G-02) — the real name, diacritics and all, goes in the redeem body. */
    val userAgent: String get() = HeaderValues.userAgent(appVersion, Build.VERSION.RELEASE.orEmpty(), deviceName)

    private fun systemName(): String? =
        runCatching { Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME) }.getOrNull()

    private companion object {
        const val PREFS = "gate_device"
        const val KEY_ID = "device_id"
        const val KEY_NAME = "device_name"
    }
}
