package com.passlify.gate.session

import android.app.KeyguardManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether this phone has a screen lock (PIN, pattern, password, biometric). The spec pairs SQLCipher
 * with a **required** screen lock (`GATE_APP_SPEC.md` §5.4, §8): the event database holds the whole
 * guest list, and an unlocked phone left on a table would hand it to anyone. Re-checked whenever the
 * app returns to the foreground ([refresh]) — the operator goes to Settings and comes back.
 */
@Singleton
class DeviceLock @Inject constructor(@ApplicationContext private val context: Context) {

    private val _secure = MutableStateFlow(check())
    val secure: StateFlow<Boolean> = _secure.asStateFlow()

    fun refresh() {
        _secure.value = check()
    }

    private fun check(): Boolean =
        runCatching { context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure }.getOrNull() ?: false
}
