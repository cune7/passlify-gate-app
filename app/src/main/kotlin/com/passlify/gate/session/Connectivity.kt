package com.passlify.gate.session

import kotlinx.coroutines.flow.StateFlow

/**
 * Whether the device believes it can reach the server.
 *
 * A hint, not a promise: a scan that goes online and fails still falls back to the manifest
 * (`ScanPipeline.decideOffline`). The real implementation watches `ConnectivityManager`;
 * the demo lets the operator flip it.
 */
interface Connectivity {
    val online: StateFlow<Boolean>
}
