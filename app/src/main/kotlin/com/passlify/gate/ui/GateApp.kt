package com.passlify.gate.ui

import kotlinx.coroutines.withContext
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
import com.passlify.gate.ui.storage.StorageUnavailableScreen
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

        // The event's data is here but can't be opened: block — no code screen over it (RV2-F01).
        // A blocking state, not a sixth screen: covered by the CR-83 exception proposed in
        // GATE_APP_SPEC §9 (owner approval pending, Q-034) — RV3-F8.
        is GateSession.StorageUnavailable -> StorageUnavailableScreen(
            state = current,
            onRetry = viewModel::retryStorage,
            onStartClean = viewModel::startClean,
        )

        is GateSession.AccessLost -> {
            val records by viewModel.records.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { viewModel.reloadQueue() }
            AccessLostScreen(
                event = current.event,
                reason = current.reason,
                unsynced = records.filter { it.sync == com.passlify.gate.scan.SyncStatus.PENDING },
                queueLoaded = sync.loaded,
                canCloseUnread = sync.canCloseUnread,
                unsyncedHint = sync.unsyncedHint,
                onReload = { viewModel.reloadQueue(byOperator = true) },
                onClose = { viewModel.closeEvent() },
                onCloseDiscard = { viewModel.closeEvent(discardConfirmed = true) },
                onCloseUnread = { viewModel.closeEvent(anyway = true) },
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
        LaunchedEffect(Unit) { viewModel.reloadQueue() }
        CloseEventDialog(
            sync = sync,
            online = online,
            onSyncNow = viewModel::syncNow,
            onReload = { viewModel.reloadQueue(byOperator = true) },
            onConfirmUnread = { viewModel.closeEvent(anyway = true) },
            onConfirm = { viewModel.closeEvent() },
            onConfirmDiscard = { viewModel.closeEvent(discardConfirmed = true) },
            onDismiss = { viewModel.navigator.closing.value = false },
        )
    }
}

/**
 * Spec §5.4/§8: no event opens — or stays on screen — on a phone without a screen lock. Access lost is
 * exempt: it only lists unsynced scans for hand-over and can close; so is storage unavailable, which shows
 * no event data at all. The debug build's in-memory demo night (fake names) is exempt too.
 */
internal fun screenLockRequired(secure: Boolean, demoMode: Boolean, session: GateSession): Boolean =
    !secure && !demoMode && session !is GateSession.AccessLost && session !is GateSession.StorageUnavailable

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

    /** Where storage is opened and the queue read — never the main thread (LAST-F21). Tests swap it. */
    @androidx.annotation.VisibleForTesting
    internal var io: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.IO

    fun onForeground() {
        deviceLock.refresh()
        // Storage that couldn't be opened may open now (VER-CR-21); an automatic retry, not the operator's,
        // and off the main thread (LAST-F21).
        if (sessionStore.state.value is GateSession.StorageUnavailable) {
            appScope.launch(io) { sessionStore.retryStorage(byOperator = false) }
        }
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

    /** The operator's "Try again": opens the database on [io], and the state says how it went (LAST-F21). */
    fun retryStorage() {
        // One retry at a time: a double tap must not count as two failed attempts (OFF-CR-22).
        if (retryJob?.isActive == true) return
        retryJob = appScope.launch(io) { sessionStore.retryStorage() }
    }

    private var retryJob: kotlinx.coroutines.Job? = null

    /** Read the stored queue now (the close dialog and access lost need a complete count), on [io]. */
    fun reloadQueue(byOperator: Boolean = false) {
        appScope.launch(io) { syncEngine.reload(byOperator) }
    }

    fun startClean() {
        navigator.reset()
        sessionStore.startClean()
    }

    /**
     * Ends the device's session server-side (`POST /gate/close` — best effort, in the background)
     * and wipes everything local **now**. The code can never be redeemed again; the next start asks
     * for a new one. [anyway]: the operator confirmed closing although the stored queue could never be
     * read — offered only after repeated failures ([SyncState.canCloseUnread]), so the phone is never
     * stuck (RVF-F30). [discardConfirmed]: the operator confirmed deleting the pending scans by count / name.
     */
    fun closeEvent(anyway: Boolean = false, discardConfirmed: Boolean = false) {
        appScope.launch {
            // The queue is read off the main thread (LAST-F21).
            val readable = withContext(io) { syncEngine.reload(byOperator = true) }
            // Until the stored queue was read, "nothing pending" may be wrong: never wipe unread scans (RV3-F5).
            if (!readable && !(anyway && syncEngine.state.value.canCloseUnread)) return@launch
            // "Close anyway" was meant for a queue that can't be read. If it just became readable, stop: the
            // dialog / access-lost screen re-render with the real count — sync first, or discard by name (LAST-F18).
            if (readable && anyway) return@launch
            // Something got queued after the dialog said "nothing pending": only a confirmed discard may
            // delete it (OFF-CR-20).
            if (readable && syncEngine.state.value.pending > 0 && !discardConfirmed) return@launch
            val credential = sessionStore.credential.takeIf { sessionStore.state.value is GateSession.Open }
            appScope.launch { access.close(credential) }
            navigator.reset()
            sessionStore.close()
        }
    }
}
