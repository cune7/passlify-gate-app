package com.passlify.gate.ui.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.ScanGate
import com.passlify.gate.domain.ScanOutcome
import com.passlify.gate.domain.ScanPipeline
import com.passlify.gate.domain.Verdict
import com.passlify.gate.platform.feedback.ScanFeedback
import com.passlify.gate.session.GateSession
import com.passlify.gate.session.SessionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives the scanner screen, and nothing more.
 *
 * Everything that decides whether a person gets in — admission control, local resolution,
 * and the record-before-you-show-green ordering — lives in [ScanPipeline] in `:domain`,
 * where it is unit-tested on the JVM. What's left here is presentation: feedback, the
 * overlay's lifetime, and the camera controls.
 *
 * **P0 scope.** No network yet, so a well-formed ticket the demo manifest doesn't know
 * surfaces as [ScannerUiState.needsServer] rather than being guessed at.
 */
@HiltViewModel
class ScannerViewModel @Inject constructor(
    private val pipeline: ScanPipeline,
    private val feedback: ScanFeedback,
    private val sessionStore: SessionStore,
) : ViewModel() {

    /**
     * Read per scan rather than captured once: the gate label can change without the screen
     * being recreated, and a scan recorded against a stale door is a scan nobody can trace.
     */
    private val session: GateSession.Open?
        get() = sessionStore.state.value as? GateSession.Open

    private val _state = MutableStateFlow(ScannerUiState())
    val state: StateFlow<ScannerUiState> = _state.asStateFlow()

    private var dismissJob: Job? = null

    /**
     * Called for every frame the camera decodes a QR code — many times a second while a
     * badge sits in frame. The pipeline decides which of those is a scan.
     */
    fun onQrDecoded(raw: String) {
        // No open event means no scanner on screen; ignoring is the only correct answer.
        val active = session ?: return

        when (val outcome = pipeline.submit(raw, active.event.id, active.gate)) {
            is ScanOutcome.Decided -> {
                feedback.signal(outcome.verdict)
                show(verdict = outcome.verdict)
            }

            is ScanOutcome.NeedsServer -> {
                feedback.signal(Verdict.Denied(DenyReason.NOT_FOUND))
                show(needsServer = true)
            }

            // A repeat of a badge still in frame, a scan during the cooldown, or empty input.
            // Show nothing and make no sound — beeping at a badge that hasn't moved trains
            // operators to ignore beeps.
            is ScanOutcome.Ignored -> Unit

            // Something broke mid-scan, most importantly the durable record. This is neither
            // an admit nor a refusal: it means "try again", and the operator must be told.
            is ScanOutcome.Failed -> {
                feedback.signal(Verdict.Denied(DenyReason.NOT_FOUND))
                show(failed = true)
            }
        }
    }

    private fun show(
        verdict: Verdict? = null,
        needsServer: Boolean = false,
        failed: Boolean = false,
    ) {
        _state.update {
            it.copy(
                verdict = verdict,
                needsServer = needsServer,
                failed = failed,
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
        _state.update { it.copy(verdict = null, needsServer = false, failed = false, held = false) }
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
    /** Well-formed ticket we cannot confirm — no manifest, no connection. */
    val needsServer: Boolean = false,
    /** The scan broke before it could be recorded. Not a refusal — "try again". */
    val failed: Boolean = false,
    /** True while the operator is holding the overlay open. */
    val held: Boolean = false,
    val admitted: Int = 0,
    val torchOn: Boolean = false,
    val torchAvailable: Boolean = false,
    val useFrontCamera: Boolean = false,
) {
    /** Decoding pauses while anything is on screen — one badge, one scan. */
    val scanningPaused: Boolean get() = verdict != null || needsServer || failed
}

