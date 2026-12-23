package com.passlify.gate.ui.scanner

import androidx.annotation.VisibleForTesting
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passlify.gate.domain.QrToken
import com.passlify.gate.domain.Roster
import com.passlify.gate.domain.ScanGate
import com.passlify.gate.domain.ScanOutcome
import com.passlify.gate.domain.ScanPipeline
import com.passlify.gate.domain.ScanRecorder
import com.passlify.gate.domain.TicketManifest
import com.passlify.gate.domain.Verdict
import com.passlify.gate.platform.feedback.ScanFeedback
import com.passlify.gate.scan.ManifestSync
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    private val manifestSync: ManifestSync,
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

    /** Where the roster counters are rebuilt. Tests swap in their scheduler. */
    @VisibleForTesting
    internal var background: CoroutineDispatcher = Dispatchers.Default

    /** The scanned string whose verdict is on screen. */
    private var onScreen: String? = null

    /** A server round-trip is in flight. One badge, one scan — nothing else starts meanwhile. */
    private var inFlight = false

    /** The roster rebuild in flight; a newer one replaces it. */
    private var recountJob: Job? = null

    init {
        // The counters follow every manifest change — a download that finishes after the scanner opened
        // (DEGRADED 0/0 otherwise), a delta, a wipe (CR-79). A StateFlow: this also counts once at start.
        viewModelScope.launch { manifestSync.state.collect { recount() } }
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

        val outcome = pipeline.submit(raw, active.event.id, active.gate, online = online)
        if (outcome !is ScanOutcome.Ignored) onScreen = raw
        when (outcome) {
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
                val answer = server.scan(token, active.event.id, active.gate)
                // Closed (or another event) while we waited: its data is wiped and nothing about this scan
                // may be written back or shown (CR-67). Access lost while we waited: a server verdict still
                // stands — online wins, the server already recorded it — but there is no offline fallback,
                // because this phone may no longer admit anyone on its own (RV3-F4, VER-CR-22).
                val now = sessionStore.state.value
                if (eventIdOf(now) != active.event.id) return@launch
                val mayDecideOffline = now is GateSession.Open
                when (answer) {
                    // A denial is a verdict, not an error — it is shown exactly like a local one.
                    is ServerAnswer.Answered -> {
                        if (answer.verdict is Verdict.Allowed) {
                            recorder.recordConfirmed(token.ticketId, active.gate, Instant.now())
                        }
                        present(answer.verdict, active.gate)
                    }
                    // Transport failure → the offline path. Never rendered as a refusal.
                    ServerAnswer.Unreachable -> if (!mayDecideOffline) Unit else when (val o = pipeline.decideOffline(token, active.event.id, active.gate)) {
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
                // Whatever is on screen now was decided seconds after the gate released this scan: the
                // badge still in frame must not be read again when the overlay clears (CR-66).
                pipeline.settled(token)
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
        // The verdict first; the counters are rebuilt off the main thread afterwards (CR-75).
        show(verdict = verdict)
        recount()
    }

    private fun cantVerify(gate: String?) {
        journal.log(ScanRecord(UUID.randomUUID().toString(), Instant.now(), gate, ScanRecord.Kind.CANT_VERIFY))
        feedback.signalProblem() // never the refusal buzz (CR-73)
        show(needsServer = true)
    }

    /** Something broke mid-scan, most importantly the durable record. Neither admit nor refusal. */
    private fun failed(gate: String?) {
        journal.log(ScanRecord(UUID.randomUUID().toString(), Instant.now(), gate, ScanRecord.Kind.FAILED))
        feedback.signalProblem() // never the refusal buzz (CR-73)
        show(failed = true)
    }

    /**
     * Rebuilds the arrived/total counters from the whole manifest — O(n log n), and a table read after
     * each download — so never on the main thread and never ahead of a verdict (CR-75).
     */
    private fun recount() {
        recountJob?.cancel()
        recountJob = viewModelScope.launch {
            val view = runCatching { withContext(background) { Roster.build(manifest.all()) } }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull() ?: return@launch
            _state.update { it.copy(admitted = view.totalAdmitted, total = view.total) }
        }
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
        // Decoding was paused for as long as the operator held the overlay — longer than the dedup
        // window. The badge may still be in frame: it must not scan again (RV2-F15).
        if (_state.value.held) onScreen?.let(pipeline::resumed)
        _state.update { it.copy(verdict = null, needsServer = false, failed = false, held = false) }
    }

    fun refresh() = recount()

    fun toggleTorch() = _state.update { it.copy(torchOn = !it.torchOn) }

    fun flipCamera() = _state.update { it.copy(useFrontCamera = !it.useFrontCamera, torchOn = false) }

    fun onTorchAvailability(available: Boolean) = _state.update { it.copy(torchAvailable = available) }

    fun onCameraAvailability(available: Boolean) = _state.update { it.copy(cameraAvailable = available) }

    /** Bind the camera again (screen resumed, or the operator tapped the no-camera hint). */
    fun retryCamera() = _state.update { it.copy(cameraAvailable = true) }

    override fun onCleared() {
        dismissJob?.cancel()
    }

    private companion object {
        const val INJECT_SETTLE_MS = 350L
    }
}

private fun eventIdOf(s: GateSession): String? = when (s) {
    is GateSession.Open -> s.event.id
    is GateSession.AccessLost -> s.event.id
    GateSession.None, is GateSession.StorageUnavailable -> null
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
