package com.passlify.gate.session

import com.passlify.gate.domain.GateEvent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The one event being worked, and the gate label it's being worked at.
 *
 * Exactly one event at a time — that is the whole navigation model. Closing an event wipes
 * its local data and returns to the code screen; it does **not** sign the operator out,
 * because re-authenticating at a busy door is the worst possible moment for an OIDC redirect.
 */
@Singleton
class SessionStore @Inject constructor(
    private val wiper: LocalDataWiper,
) {
    private val _state = MutableStateFlow<GateSession>(GateSession.None)
    val state: StateFlow<GateSession> = _state.asStateFlow()

    fun open(event: GateEvent) {
        _state.value = GateSession.Open(event = event, gate = null, scanning = false)
    }

    fun setGate(gate: String?) = _state.update {
        if (it is GateSession.Open) it.copy(gate = gate?.trim()?.takeIf(String::isNotEmpty)) else it
    }

    fun startScanning() = _state.update {
        if (it is GateSession.Open) it.copy(scanning = true) else it
    }

    /**
     * Wipe and go back to the code screen.
     *
     * The wipe happens **before** the state clears, so a crash between the two leaves data
     * that the next `close` will still remove — rather than an orphaned roster with no
     * session pointing at it.
     */
    fun close() {
        wiper.wipe()
        _state.value = GateSession.None
    }
}

sealed interface GateSession {
    /** No event chosen — the code screen. */
    data object None : GateSession

    data class Open(
        val event: GateEvent,
        val gate: String?,
        val scanning: Boolean,
    ) : GateSession
}

/**
 * Removes everything about the current event from the device.
 *
 * While an event is open the device holds a full attendee roster; the privacy guarantee is
 * **lifetime, not scope** — so this is a delete on the way out, not a scheduled purge.
 * P2 backs it with a Room transaction over the manifest, roster and acknowledged queue rows.
 */
fun interface LocalDataWiper {
    fun wipe()
}
