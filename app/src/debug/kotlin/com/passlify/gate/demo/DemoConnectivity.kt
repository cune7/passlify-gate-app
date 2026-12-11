package com.passlify.gate.demo

import com.passlify.gate.session.Connectivity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ⚠️ **DEMO ONLY — replaced by a `ConnectivityManager` watcher.**
 *
 * Starts **offline**: the demo night's story is that this phone's Wi-Fi dropped twelve minutes
 * ago, with seven admissions queued since. Flip it from the scanner's demo panel.
 */
@Singleton
class DemoConnectivity @Inject constructor() : Connectivity {
    private val _online = MutableStateFlow(false)
    override val online: StateFlow<Boolean> = _online.asStateFlow()

    fun set(online: Boolean) {
        _online.value = online
    }

    fun toggle() = set(!_online.value)
}
