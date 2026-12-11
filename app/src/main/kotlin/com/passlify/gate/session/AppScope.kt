package com.passlify.gate.session

import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Work that outlives any one screen: manifest refresh, background sync, the session's expiry
 * watch. Never used for a scan itself — scans are driven by the scanner's ViewModel.
 */
@Singleton
class AppScope internal constructor(context: CoroutineContext) : CoroutineScope by CoroutineScope(context) {
    @Inject constructor() : this(SupervisorJob() + Dispatchers.Main.immediate)
}
