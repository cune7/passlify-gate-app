package com.passlify.gate.scan

/**
 * Asks the OS to run a background sync pass ([SyncEngine.syncInBackground]) as soon as the device
 * has a network — also when the app is in the background or its process was killed. The in-process
 * triggers (reconnect, every 30 s, "sync now") stay; this is the safety net for a phone that went
 * into a pocket with offline admits still queued (GATE_APP_SPEC.md §7).
 */
interface SyncScheduler {
    /** Idempotent: one pending request at a time; a second call while one waits changes nothing. */
    fun schedule()

    /** Close-event wipe: nothing left to upload, drop any pending request. */
    fun cancel()

    /** For tests and the debug demo night. */
    object None : SyncScheduler {
        override fun schedule() = Unit
        override fun cancel() = Unit
    }
}
