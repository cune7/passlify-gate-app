package com.passlify.gate.ui

import androidx.lifecycle.ViewModel
import com.passlify.gate.session.GateSession
import com.passlify.gate.session.SessionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class GateAppViewModel @Inject constructor(
    private val sessionStore: SessionStore,
    private val demoTokenSource: DemoTokenSource,
) : ViewModel() {

    val session: StateFlow<GateSession> = sessionStore.state

    /** GATE-T1 only — empty in release builds. */
    val demoTokens: List<String> get() = demoTokenSource.tokens()

    fun startScanning(gate: String?) {
        sessionStore.setGate(gate)
        sessionStore.startScanning()
    }

    /** Wipes the event's local data and returns to the code screen. Does **not** sign out. */
    fun closeEvent() = sessionStore.close()
}

/** Indirection so the demo tokens don't leak into release builds or into the session model. */
fun interface DemoTokenSource {
    fun tokens(): List<String>
}
