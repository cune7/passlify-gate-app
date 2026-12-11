package com.passlify.gate.ui.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.QrToken
import com.passlify.gate.domain.Roster
import com.passlify.gate.domain.ScanGate
import com.passlify.gate.domain.ScanOutcome
import com.passlify.gate.domain.ScanPipeline
import com.passlify.gate.domain.ScanRecorder
import com.passlify.gate.domain.TicketManifest
import com.passlify.gate.domain.Verdict
import com.passlify.gate.platform.feedback.ScanFeedback
import com.passlify.gate.scan.ScanJournal
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.scan.ScanServer
import com.passlify.gate.scan.ServerAnswer
import com.passlify.gate.scan.SyncEngine
import com.passlify.gate.scan.SyncState
import com.passlify.gate.session.Connectivity
import com.passlify.gate.session.GateSession
import com.passlify.gate.session.SessionStore
import com.passlify.gate.ui.DemoControls
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives the scanner screen.
 *
 * Everything that decides whether a person gets in — admission control, local resolution, and
 * the record-before-you-show-green ordering — lives in [ScanPipeline] in `:domain`, where it is
 * unit-tested on the JVM. This class adds the two things that need coroutines: asking the server
 * when online (**online wins**; any transport failure falls back to the manifest via
 * [ScanPipeline.decideOffline]), and presentation — feedback, the log, the overlay's lifetime.
 */
@HiltViewModel
class ScannerViewModel @Inject constructor(
    private val pipeline: ScanPipeline,
    private val server: ScanServer,
    private val recorder: ScanRecorder,
    private val manifest: TicketManifest,
    private val journal: ScanJournal,
    private val sync: SyncEngine,
    private val connectivity: Connectivity,
    private val feedback: ScanFeedback,
    private val sessionStore: SessionStore,
    demo: DemoControls,
) : ViewModel() {

    /** Read per scan: the gate label can change without the screen being recreated. */
    private val session: GateSession.Open?
        get() = sessionStore.state.value as? GateSession.Open

    private val _state = MutableStateFlow(ScannerUiState())
    val state: StateFlow<ScannerUiState> = _state.asStateFlow()

    val online: StateFlow<Boolean> = connectivity.online
    val syncState: StateFlow<SyncState> = sync.state
    val records: StateFlow<List<ScanRecord>> = journal.records

    private var dismissJob: Job? = null

    /** A server round-trip is in flight. One badge, one scan — nothing else starts meanwhile. */
    private var inFlight = false

    init {
        recount()
        viewModelScope.launch {
            demo.injected.filterNotNull().collect { scan ->
                demo.injected.value = null
                delay(INJECT_SETTLE_MS)
                onQrDecoded(scan.raw)
                if (scan.hold) {
                    // Wait out the server round-trip, then pin the verdict open.
                    while (inFlight) delay(20)
                    holdVerdict()
                }
            }
        }
    }

    /**
     * Called for every frame the camera decodes a QR code — many times a second while a badge
     * sits in frame. The pipeline decides which of those is a scan.
     */
    fun onQrDecoded(raw: String) {
        val active = session ?: return
        if (inFlight) return
        val online = connectivity.online.value

        when (val outcome = pipeline.submit(raw, active.event.id, active.gate, online = online)) {
            is ScanOutcome.Decided -> present(outcome.verdict, active.gate, outcome.scanId)
            is ScanOutcome.NeedsServer ->
                if (online) askServer(outcome.token, active) else cantVerify(active.gate)
            // A badge still in frame, a scan during the cooldown, or empty input. Show nothing and
            // make no sound — beeping at a badge that hasn't moved trains operators to ignore beeps.
            is ScanOutcome.Ignored -> Unit
            is ScanOutcome.Failed -> failed(active.gate)
        }
    }

    private fun askServer(token: QrToken, active: GateSession.Open) {
        inFlight = true
        _state.update { it.copy(checking = true) }
        viewModelScope.launch {
            try {
                when (val answer = server.scan(token, active.event.id, active.gate)) {
                    // A denial is a verdict, not an error — it is shown exactly like a local one.
                    is ServerAnswer.Answered -> {
                        if (answer.verdict is Verdict.Allowed) {
                            recorder.recordConfirmed(token.ticketId, active.gate, Instant.now())
                        }
                        present(answer.verdict, active.gate)
                    }
                    // Transport failure → the offline path. Never rendered as a refusal.
                    ServerAnswer.Unreachable -> when (val o = pipeline.decideOffline(token, active.event.id, active.gate)) {
                        is ScanOutcome.Decided -> present(o.verdict, active.gate, o.scanId)
                        is ScanOutcome.NeedsServer -> cantVerify(active.gate)
                        is ScanOutcome.Failed -> failed(active.gate)
                        is ScanOutcome.Ignored -> Unit
                    }
                    // This device was refused (code revoked, gate closed). Not a verdict about the
                    // ticket and not an offline fallback either — the session now blocks scanning.
                    ServerAnswer.AccessLost -> Unit
                }
            } finally {
                inFlight = false
                _state.update { it.copy(checking = false) }
            }
        }
    }

    private fun present(verdict: Verdict, gate: String?, scanId: String? = null) {
        // An offline admit was durably queued by the pipeline before we got here, under [scanId];
        // logging with the same id fills in that queue row's display fields rather than adding one.
        journal.log(ScanRecord.of(scanId ?: UUID.randomUUID().toString(), verdict, Instant.now(), gate))
        feedback.signal(verdict)
        recount()
        show(verdict = verdict)
    }

    private fun cantVerify(gate: String?) {
        journal.log(ScanRecord(UUID.randomUUID().toString(), Instant.now(), gate, ScanRecord.Kind.CANT_VERIFY))
        feedback.signal(Verdict.Denied(DenyReason.NOT_FOUND))
        show(needsServer = true)
    }

    /** Something broke mid-scan, most importantly the durable record. Neither admit nor refusal. */
    private fun failed(gate: String?) {
        journal.log(ScanRecord(UUID.randomUUID().toString(), Instant.now(), gate, ScanRecord.Kind.FAILED))
        feedback.signal(Verdict.Denied(DenyReason.NOT_FOUND))
        show(failed = true)
    }

    private fun recount() {
        val view = Roster.build(manifest.all())
        _state.update { it.copy(admitted = view.totalAdmitted, total = view.total) }
    }

    private fun show(verdict: Verdict? = null, needsServer: Boolean = false, failed: Boolean = false) {
        _state.update { it.copy(verdict = verdict, needsServer = needsServer, failed = failed, held = false) }
        scheduleDismiss()
    }

    /** The overlay clears itself so the operator never taps between people — unless held. */
    private fun scheduleDismiss() {
        dismissJob?.cancel()
        dismissJob = viewModelScope.launch {
            delay(ScanGate.COOLDOWN_MS)
            if (!_state.value.held) dismissVerdict()
        }
    }

    /** Tapping the overlay pins it open — someone is arguing and the detail is needed. */
    fun holdVerdict() {
        dismissJob?.cancel()
        _state.update { it.copy(held = true) }
    }

    fun dismissVerdict() {
        dismissJob?.cancel()
        _state.update { it.copy(verdict = null, needsServer = false, failed = false, held = false) }
    }

    fun refresh() = recount()

    fun toggleTorch() = _state.update { it.copy(torchOn = !it.torchOn) }

    fun flipCamera() = _state.update { it.copy(useFrontCamera = !it.useFrontCamera, torchOn = false) }

    fun onTorchAvailability(available: Boolean) = _state.update { it.copy(torchAvailable = available) }

    fun onCameraAvailability(available: Boolean) = _state.update { it.copy(cameraAvailable = available) }

    override fun onCleared() {
        dismissJob?.cancel()
    }

    private companion object {
        const val INJECT_SETTLE_MS = 350L
    }
}

/** Everything the scanner screen renders. */
data class ScannerUiState(
    val verdict: Verdict? = null,
    /** Well-formed ticket nothing can confirm — not in the manifest, no connection. */
    val needsServer: Boolean = false,
    /** The scan broke before it could be recorded. Not a refusal — "try again". */
    val failed: Boolean = false,
    /** True while the operator is holding the overlay open. */
    val held: Boolean = false,
    /** Waiting on the server. */
    val checking: Boolean = false,
    val admitted: Int = 0,
    val total: Int = 0,
    val torchOn: Boolean = false,
    val torchAvailable: Boolean = false,
    val useFrontCamera: Boolean = false,
    val cameraAvailable: Boolean = true,
) {
    /** Decoding pauses while anything is on screen — one badge, one scan. */
    val scanningPaused: Boolean get() = verdict != null || needsServer || failed || checking
}
