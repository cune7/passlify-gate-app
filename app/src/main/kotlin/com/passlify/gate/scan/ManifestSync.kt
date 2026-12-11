package com.passlify.gate.scan

import java.time.Instant
import kotlinx.coroutines.flow.StateFlow

/**
 * Keeps the local manifest current: a full download when an event opens, then deltas
 * (`?since=version`) while online, and a full re-download when the server answers 409.
 *
 * Runs on its own and **never blocks a scan** — a scan simply uses whatever manifest is there.
 */
interface ManifestSync {
    val state: StateFlow<ManifestState>
    fun refresh()
}

sealed interface ManifestState {
    data object Idle : ManifestState
    data object Downloading : ManifestState
    data class Ready(val version: Long?, val entries: Int, val at: Instant) : ManifestState

    /** [entries] > 0 means an older manifest is still in use. */
    data class Failed(val entries: Int, val offline: Boolean) : ManifestState
}
