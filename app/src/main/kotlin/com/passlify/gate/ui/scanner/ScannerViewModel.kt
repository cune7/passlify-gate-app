package com.passlify.gate.ui.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.LocalDecision
import com.passlify.gate.domain.ScanGate
import com.passlify.gate.domain.LocalVerdictResolver
import com.passlify.gate.domain.ScanRecorder
import com.passlify.gate.domain.Verdict
import com.passlify.gate.platform.feedback.ScanFeedback
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives the scanner screen.
 *
 * Deliberately thin: the rules that decide whether someone gets in live in `:domain`, where
 * they are unit-tested on the JVM. What happens here is orchestration — admission control,
 * feedback, and the overlay's lifetime.
 *
 * **P0 scope.** There is no network and no real manifest yet, so a well-formed ticket that
 * isn't in the demo manifest surfaces as [ScannerUiState.needsServer] rather than being
 * guessed at. That is the honest DEGRADED behaviour and the same code path P2/P3 will use.
 */
@HiltViewModel
class ScannerViewModel @Inject constructor(
    private val resolver: LocalVerdictResolver,
    private val scanGate: ScanGate,
    private val recorder: ScanRecorder,
    private val feedback: ScanFeedback,
    private val session: ScanSession,
) : ViewModel() {

    private val _state = MutableStateFlow(ScannerUiState())
    val state: StateFlow<ScannerUiState> = _state.asStateFlow()

    private var dismissJob: Job? = null

    /**
     * Called for every frame the camera decodes a QR code — many times a second while a
     * badge sits in frame. [ScanGate] decides which of those is a scan.
     */
    fun onQrDecoded(raw: String) {
        when (scanGate.offer(raw)) {
            is ScanGate.Admission.Accepted -> try {
                handle(raw)
            } finally {
                // Always release, or the gate stays busy and the door stops.
                scanGate.release()
            }
            // Duplicate / cooling down / busy / blank are all normal. Ignore them silently —
            // beeping at a badge that simply hasn't moved would train operators to ignore beeps.
            else -> Unit
        }
    }

    private fun handle(raw: String) {
        val now = Instant.now()

        when (val decision = resolver.resolve(raw, session.eventId, now)) {
            is LocalDecision.Decided -> {
                val verdict = decision.verdict

                // Record BEFORE showing green (constitution, Principle III). In P3 this is
                // the durable queue write; if it fails, the scan must fail with it.
                if (verdict is Verdict.AllowedProvisional) {
                    verdict.ticket.ticketId?.let { recorder.recordAdmission(it, session.gate, now) }
                }

                feedback.signal(verdict)
                show(verdict, needsServer = false)
            }

            is LocalDecision.NeedsServer -> {
                // Well-formed, right event, but nothing here can confirm it. Do not invent a
                // verdict in either direction.
                feedback.signal(Verdict.Denied(DenyReason.NOT_FOUND))
                show(verdict = null, needsServer = true)
            }
        }
    }

    private fun show(verdict: Verdict?, needsServer: Boolean) {
        _state.update {
            it.copy(
                verdict = verdict,
                needsServer = needsServer,
                held = false,
                admitted = if (verdict?.isAdmitted == true) it.admitted + 1 else it.admitted,
            )
        }
        scheduleDismiss()
    }

    /**
     * The overlay clears itself so the operator never has to tap between people — but only
     * while it isn't being held open for a dispute.
     */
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
        _state.update { it.copy(verdict = null, needsServer = false, held = false) }
    }

    fun toggleTorch() = _state.update { it.copy(torchOn = !it.torchOn) }

    fun flipCamera() = _state.update { it.copy(useFrontCamera = !it.useFrontCamera, torchOn = false) }

    fun onTorchAvailability(available: Boolean) =
        _state.update { it.copy(torchAvailable = available) }

    override fun onCleared() {
        dismissJob?.cancel()
        super.onCleared()
    }
}

/** Everything the scanner screen renders. */
data class ScannerUiState(
    val verdict: Verdict? = null,
    /** Well-formed ticket we cannot confirm — no manifest, no network. */
    val needsServer: Boolean = false,
    /** True while the operator is holding the overlay open. */
    val held: Boolean = false,
    val admitted: Int = 0,
    val torchOn: Boolean = false,
    val torchAvailable: Boolean = false,
    val useFrontCamera: Boolean = false,
) {
    /** Decoding pauses while a verdict is on screen — one badge, one scan. */
    val scanningPaused: Boolean get() = verdict != null || needsServer
}

/**
 * The event and gate currently being worked.
 *
 * P0 stub: a fixed demo event. P0c replaces this with the event resolved from the code the
 * operator entered (DEP-032), and "close event" clears it.
 */
data class ScanSession(
    val eventId: String,
    val eventName: String,
    val gate: String?,
)
