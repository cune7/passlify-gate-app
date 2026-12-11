package com.passlify.gate.ui

import androidx.annotation.StringRes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The debug build's demo hooks, behind an interface so screens never import the demo package and
 * release builds get [None] — the demo controls cannot ship.
 */
interface DemoControls {
    val enabled: Boolean

    /** One-tap scans for an emulator with no ticket to point at. */
    val scanOptions: List<DemoScanOption>

    val online: StateFlow<Boolean>
    fun setOnline(online: Boolean)

    /** Whether the scanner's demo panel is expanded. */
    val panelOpen: MutableStateFlow<Boolean>

    /** A scan requested from outside the camera (the launch hook), consumed once. */
    val injected: MutableStateFlow<InjectedScan?>

    /** Code to prefill on the code screen. */
    val prefillCode: MutableStateFlow<String?>

    val demoCode: String?

    /** Who the demo signs in as, for the sign-in screen's note. */
    val demoOperator: String?

    object None : DemoControls {
        override val enabled = false
        override val scanOptions = emptyList<DemoScanOption>()
        override val online: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setOnline(online: Boolean) = Unit
        override val panelOpen = MutableStateFlow(false)
        override val injected = MutableStateFlow<InjectedScan?>(null)
        override val prefillCode = MutableStateFlow<String?>(null)
        override val demoCode: String? = null
        override val demoOperator: String? = null
    }
}

data class DemoScanOption(
    @StringRes val label: Int,
    val tone: Tone,
    /** Produces a fresh QR string each tap — a "valid" ticket is a new person every time. */
    val produce: () -> String,
) {
    enum class Tone { ADMIT, REFUSE, PROBLEM }
}

data class InjectedScan(val raw: String, val hold: Boolean)
