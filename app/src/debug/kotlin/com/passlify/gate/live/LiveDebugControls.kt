package com.passlify.gate.live

import android.os.Bundle
import androidx.compose.runtime.Composable
import com.passlify.gate.ui.debug.ServerSettingsDialog
import android.util.Log
import com.passlify.gate.session.AppScope
import com.passlify.gate.session.GateSession
import com.passlify.gate.session.SessionStore
import kotlinx.coroutines.launch
import com.passlify.gate.session.Connectivity
import com.passlify.gate.ui.CodePrefill
import com.passlify.gate.ui.DemoControls
import com.passlify.gate.ui.DemoScanOption
import com.passlify.gate.ui.InjectedScan
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ⚠️ **DEBUG BUILDS ONLY, live backend.** No fake tickets and no fake network — just a way to feed a
 * real QR token to the real pipeline from an emulator with no camera:
 *
 * ```
 * adb shell am start -n com.passlify.gate.debug/com.passlify.gate.MainActivity --es scan_raw '<qrToken>'
 * adb shell am start -n com.passlify.gate.debug/com.passlify.gate.MainActivity --es gate_code NE0N-… --ez submit true
 * adb shell am start -n com.passlify.gate.debug/com.passlify.gate.MainActivity --es debug_jwt '<jwt>' --es event_code <publicId>
 * ```
 *
 * `debug_jwt` is the Server settings' "Open with a JWT", for a token too long to type.
 *
 * plus a manual-entry field in the scanner's debug panel.
 */
@Singleton
class LiveDebugControls @Inject constructor(
    connectivity: Connectivity,
    private val jwtAccess: DebugJwtAccess,
    private val session: SessionStore,
    private val scope: AppScope,
) : DemoControls {
    override val enabled = true
    override val demoMode = false
    override val scanOptions = emptyList<DemoScanOption>()
    override val online: StateFlow<Boolean> = connectivity.online
    override fun setOnline(online: Boolean) = Unit
    override val panelOpen = MutableStateFlow(false)
    override val injected = MutableStateFlow<InjectedScan?>(null)
    override val prefillCode = MutableStateFlow<CodePrefill?>(null)
    override val serverSettings: @Composable (onDismiss: () -> Unit) -> Unit = { onDismiss -> ServerSettingsDialog(onDismiss = onDismiss) }
    override val demoCode: String? = null

    override fun handleLaunch(extras: Bundle?) {
        extras ?: return
        extras.getString("scan_raw")?.let { injected.value = InjectedScan(it.trim(), hold = extras.getBoolean("hold", true)) }
        extras.getString("gate_code")?.let { prefillCode.value = CodePrefill(it, submit = extras.getBoolean("submit", false)) }
        if (extras.containsKey("panel")) panelOpen.value = extras.getBoolean("panel")
        val jwt = extras.getString("debug_jwt")
        val event = extras.getString("event_code")
        if (jwt != null && event != null && session.state.value is GateSession.None) {
            scope.launch {
                jwtAccess.open(jwt, event)
                    .onSuccess(session::open)
                    .onFailure { Log.w("LiveDebugControls", "debug_jwt open failed: $it") }
            }
        }
    }
}
