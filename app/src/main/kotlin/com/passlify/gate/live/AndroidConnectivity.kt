package com.passlify.gate.live

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.passlify.gate.session.Connectivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The device's default network, as `ConnectivityManager` reports it.
 *
 * Deliberately asks for `INTERNET`, not `VALIDATED`: a venue LAN (or a laptop backend on a phone
 * hotspot) often never passes Android's captive-portal check, and treating it as offline would push
 * every scan onto the manifest for no reason. It's a hint either way — a scan that tries online and
 * fails still falls back.
 */
@Singleton
class AndroidConnectivity @Inject constructor(@ApplicationContext context: Context) : Connectivity {

    private val cm = context.getSystemService(ConnectivityManager::class.java)

    private val _online = MutableStateFlow(current())
    override val online: StateFlow<Boolean> = _online.asStateFlow()

    init {
        cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                _online.value = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }

            override fun onLost(network: Network) {
                _online.value = current()
            }

            override fun onUnavailable() {
                _online.value = false
            }
        })
    }

    private fun current(): Boolean =
        cm.activeNetwork?.let(cm::getNetworkCapabilities)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}
