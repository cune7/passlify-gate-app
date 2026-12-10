package com.passlify.gate.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.passlify.gate.scan.SyncEngine
import com.passlify.gate.scan.SyncState
import com.passlify.gate.session.Authenticator
import com.passlify.gate.session.Connectivity
import com.passlify.gate.session.GateSession
import com.passlify.gate.session.Operator
import com.passlify.gate.session.SessionStore
import com.passlify.gate.ui.activity.ActivityScreen
import com.passlify.gate.ui.close.CloseEventDialog
import com.passlify.gate.ui.event.EventCodeScreen
import com.passlify.gate.ui.event.GateSetupScreen
import com.passlify.gate.ui.roster.RosterScreen
import com.passlify.gate.ui.scanner.ScannerScreen
import com.passlify.gate.ui.signin.SignInScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

/**
 * The whole navigation model: **one operator, one open event, five screens and one modal.**
 *
 * No nav graph, no back stack, no deep links. Where you are is a function of the session — not
 * signed in → sign in; no event → enter a code; event but not started → name the gate; started →
 * scan. The roster and the scan log are the two detours from the scanner; closing the event is
 * the modal. Every screen a tired operator has to navigate past at 01:00 is a cost.
 */
@Composable
fun GateApp(viewModel: GateAppViewModel = hiltViewModel()) {
    val operator by viewModel.operator.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val detour by viewModel.navigator.detour.collectAsStateWithLifecycle()
    val closing by viewModel.navigator.closing.collectAsStateWithLifecycle()
    val sync by viewModel.sync.collectAsStateWithLifecycle()
    val online by viewModel.online.collectAsStateWithLifecycle()

    if (operator == null) {
        SignInScreen()
        return
    }

    when (val current = session) {
        is GateSession.None -> {
            // A detour left set across a close would drop the next event straight into it.
            LaunchedEffect(Unit) { viewModel.navigator.detour.value = Detour.NONE }
            EventCodeScreen(operator = operator, demo = viewModel.demo)
        }

        is GateSession.Open -> when {
            !current.scanning -> GateSetupScreen(
                event = current.event,
                initialGate = current.gate,
                onStart = viewModel::startScanning,
                onClose = viewModel::closeEvent,
            )

            detour == Detour.ROSTER -> {
                BackHandler { viewModel.navigator.detour.value = Detour.NONE }
                RosterScreen(eventName = current.event.name, onBack = { viewModel.navigator.detour.value = Detour.NONE })
            }

            detour == Detour.ACTIVITY -> {
                BackHandler { viewModel.navigator.detour.value = Detour.NONE }
                ActivityScreen(gate = current.gate, onBack = { viewModel.navigator.detour.value = Detour.NONE })
            }

            else -> ScannerScreen(
                event = current.event,
                gate = current.gate,
                demo = viewModel.demo,
                onOpenRoster = { viewModel.navigator.detour.value = Detour.ROSTER },
                onOpenActivity = { viewModel.navigator.detour.value = Detour.ACTIVITY },
                onCloseEvent = { viewModel.navigator.closing.value = true },
            )
        }
    }

    if (closing && session is GateSession.Open) {
        CloseEventDialog(
            sync = sync,
            online = online,
            onSyncNow = viewModel::syncNow,
            onConfirm = viewModel::closeEvent,
            onDismiss = { viewModel.navigator.closing.value = false },
        )
    }
}

@HiltViewModel
class GateAppViewModel @Inject constructor(
    private val sessionStore: SessionStore,
    auth: Authenticator,
    private val syncEngine: SyncEngine,
    connectivity: Connectivity,
    val navigator: GateNavigator,
    val demo: DemoControls,
) : ViewModel() {

    val operator: StateFlow<Operator?> = auth.operator
    val session: StateFlow<GateSession> = sessionStore.state
    val sync: StateFlow<SyncState> = syncEngine.state
    val online: StateFlow<Boolean> = connectivity.online

    fun startScanning(gate: String?) {
        sessionStore.setGate(gate)
        sessionStore.startScanning()
    }

    fun syncNow() = syncEngine.syncNow()

    /** Wipes the event's local data and returns to the code screen. Does **not** sign out. */
    fun closeEvent() {
        navigator.reset()
        sessionStore.close()
    }
}
