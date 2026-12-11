package com.passlify.gate.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.passlify.gate.scan.ScanJournal
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.scan.SyncEngine
import com.passlify.gate.scan.SyncState
import com.passlify.gate.session.AppScope
import com.passlify.gate.session.Connectivity
import com.passlify.gate.session.DeviceLock
import com.passlify.gate.session.GateAccess
import com.passlify.gate.session.GateSession
import com.passlify.gate.session.SessionStore
import com.passlify.gate.ui.access.AccessLostScreen
import com.passlify.gate.ui.activity.ActivityScreen
import com.passlify.gate.ui.close.CloseEventDialog
import com.passlify.gate.ui.code.GateCodeScreen
import com.passlify.gate.ui.event.GateSetupScreen
import com.passlify.gate.ui.lock.ScreenLockRequiredScreen
import com.passlify.gate.ui.roster.RosterScreen
import com.passlify.gate.ui.scanner.ScannerScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * The whole navigation model: **one device, one open event, five screens and one modal.**
 *
 * No nav graph, no back stack, no deep links. Where you are is a function of the session — no event
 * → enter a gate code; event but not started → confirm it and name the door; started → scan. The
 * roster and the scan log are the two detours from the scanner; closing the event is the modal.
 * If the organizer revokes the code (or the gate window ends), the session is **access lost** and
 * the scanner is replaced by a screen that blocks scanning but still shows what hasn't synced.
 */
@Composable
fun GateApp(viewModel: GateAppViewModel = hiltViewModel()) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val detour by viewModel.navigator.detour.collectAsStateWithLifecycle()
    val closing by viewModel.navigator.closing.collectAsStateWithLifecycle()
    val sync by viewModel.sync.collectAsStateWithLifecycle()
    val online by viewModel.online.collectAsStateWithLifecycle()
    val locked by viewModel.lockSecure.collectAsStateWithLifecycle()

    // Back from Settings (screen lock set?), or back after days away (the 7-day backstop purge).
    LifecycleResumeEffect(Unit) {
        viewModel.onForeground()
        onPauseOrDispose { }
    }

    if (screenLockRequired(secure = locked, demoMode = viewModel.demo.demoMode, session = session)) {
        ScreenLockRequiredScreen(
            onCloseEvent = if (session is GateSession.Open) ({ viewModel.navigator.closing.value = true }) else null,
            onCheckAgain = viewModel::onForeground,
        )
    } else when (val current = session) {
        is GateSession.None -> {
            // A detour left set across a close would drop the next event straight into it.
            LaunchedEffect(Unit) { viewModel.navigator.reset() }
            GateCodeScreen(demo = viewModel.demo)
        }

        is GateSession.AccessLost -> {
            val records by viewModel.records.collectAsStateWithLifecycle()
            AccessLostScreen(
                event = current.event,
                reason = current.reason,
                unsynced = records.filter { it.sync == com.passlify.gate.scan.SyncStatus.PENDING },
                onClose = viewModel::closeEvent,
            )
        }

        is GateSession.Open -> when {
            !current.scanning -> GateSetupScreen(
                session = current,
                onStart = viewModel::startScanning,
                onClose = { viewModel.navigator.closing.value = true },
            )

            detour == Detour.ROSTER -> {
                BackHandler { viewModel.navigator.detour.value = Detour.NONE }
                RosterScreen(eventName = current.event.name, onBack = { viewModel.navigator.detour.value = Detour.NONE })
            }

            detour == Detour.ACTIVITY -> {
                BackHandler { viewModel.navigator.detour.value = Detour.NONE }
                ActivityScreen(
                    eventId = current.event.id,
                    gate = current.gate,
                    onBack = { viewModel.navigator.detour.value = Detour.NONE },
                )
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

/**
 * Spec §5.4/§8: no event opens — or stays on screen — on a phone without a screen lock. Access lost is
 * exempt: it only lists unsynced scans for hand-over and can close. The debug build's in-memory demo
 * night (fake names) is exempt too.
 */
internal fun screenLockRequired(secure: Boolean, demoMode: Boolean, session: GateSession): Boolean =
    !secure && !demoMode && session !is GateSession.AccessLost

@HiltViewModel
class GateAppViewModel @Inject constructor(
    private val sessionStore: SessionStore,
    private val access: GateAccess,
    private val syncEngine: SyncEngine,
    journal: ScanJournal,
    connectivity: Connectivity,
    private val appScope: AppScope,
    val navigator: GateNavigator,
    val demo: DemoControls,
    private val deviceLock: DeviceLock,
) : ViewModel() {

    val lockSecure: StateFlow<Boolean> = deviceLock.secure

    fun onForeground() {
        deviceLock.refresh()
        sessionStore.purgeIfAbandoned()
    }

    val session: StateFlow<GateSession> = sessionStore.state
    val sync: StateFlow<SyncState> = syncEngine.state
    val online: StateFlow<Boolean> = connectivity.online
    val records: StateFlow<List<ScanRecord>> = journal.records

    fun startScanning(gate: String?) {
        sessionStore.setGate(gate)
        sessionStore.startScanning()
    }

    fun syncNow() = syncEngine.syncNow()

    /**
     * Ends the device's session server-side (`POST /gate/close` — best effort, in the background)
     * and wipes everything local **now**. The code can never be redeemed again; the next start asks
     * for a new one.
     */
    fun closeEvent() {
        val credential = sessionStore.credential.takeIf { sessionStore.state.value is GateSession.Open }
        appScope.launch { access.close(credential) }
        navigator.reset()
        sessionStore.close()
    }
}
