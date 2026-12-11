package com.passlify.gate.ui

import android.os.Bundle
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The debug build's hooks, behind an interface so screens never import `demo/` or `live/` debug
 * code and release builds get [None]. The implementations live in `src/debug` and are not compiled
 * into a release APK (SEC-G-04).
 *
 * Two debug flavours: the in-memory **demo** night ([demoMode] — one-tap fake tickets, a fake
 * network toggle), and **live** debug against a real backend (manual token entry, launch hooks).
 */
interface DemoControls {
    /** Any debug tooling at all. False in release. */
    val enabled: Boolean

    /** The in-memory demo backend is active (no network). */
    val demoMode: Boolean

    /** One-tap scans for an emulator with no ticket to point at. Demo mode only. */
    val scanOptions: List<DemoScanOption>

    val online: StateFlow<Boolean>
    fun setOnline(online: Boolean)

    /** Whether the scanner's debug panel is expanded. */
    val panelOpen: MutableStateFlow<Boolean>

    /** A scan requested from outside the camera (the launch hook, manual entry), consumed once. */
    val injected: MutableStateFlow<InjectedScan?>

    /** A code to put in the code field, optionally submitting it (launch hook, for screenshots). */
    val prefillCode: MutableStateFlow<CodePrefill?>

    /** The demo night's working gate code. */
    val demoCode: String?

    /** `adb shell am start … --es …` extras. Debug builds only. */
    fun handleLaunch(extras: Bundle?) = Unit

    /**
     * The hidden Server settings dialog (long-press the logo on the code screen). Debug builds only —
     * the dialog itself lives in `src/debug`; `null` here means the entry point does not exist.
     */
    val serverSettings: (@Composable (onDismiss: () -> Unit) -> Unit)? get() = null

    object None : DemoControls {
        override val enabled = false
        override val demoMode = false
        override val scanOptions = emptyList<DemoScanOption>()
        override val online: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setOnline(online: Boolean) = Unit
        override val panelOpen = MutableStateFlow(false)
        override val injected = MutableStateFlow<InjectedScan?>(null)
        override val prefillCode = MutableStateFlow<CodePrefill?>(null)
        override val demoCode: String? = null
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

data class CodePrefill(val code: String, val submit: Boolean = false)
