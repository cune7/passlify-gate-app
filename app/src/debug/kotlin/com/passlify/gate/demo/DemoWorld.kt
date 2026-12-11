package com.passlify.gate.demo

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * ⚠️ **DEMO ONLY.** The one in-memory night at the door that every demo seam reads from, so the
 * manifest, the scan log, the "server" and the sync queue all agree with each other.
 *
 * [reset] is what "close event" wipes to; the next open gets a fresh night.
 */
@Singleton
class DemoWorld @Inject constructor() {
    @Volatile
    var data: DemoDataset = DemoDataset()
        private set

    /** Demo-only async work (the fake server's latency, the fake sync). */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val listeners = mutableListOf<() -> Unit>()

    fun onReset(listener: () -> Unit) {
        listeners += listener
    }

    fun reset() {
        data = DemoDataset()
        listeners.forEach { it() }
    }
}
