package com.passlify.gate.ui.code

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passlify.gate.config.DeviceIdentity
import com.passlify.gate.config.ServerConfig
import com.passlify.gate.domain.GateCode
import com.passlify.gate.domain.GateCodeValidation
import com.passlify.gate.domain.RedeemError
import com.passlify.gate.session.GateAccess
import com.passlify.gate.session.RedeemException
import com.passlify.gate.session.SessionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class GateCodeViewModel @Inject constructor(
    private val access: GateAccess,
    private val session: SessionStore,
    val server: ServerConfig,
    /** The name this phone redeems under — shown, and editable, on the code screen. */
    val identity: DeviceIdentity,
) : ViewModel() {

    private val _state = MutableStateFlow(GateCodeUiState())
    val state: StateFlow<GateCodeUiState> = _state.asStateFlow()

    private var redeeming: Job? = null

    /**
     * [raw] is whatever the field now holds. Re-formats as they type; a backspace that only removed
     * a dash we inserted removes the character before it instead, or the dash would come straight back.
     */
    fun onCodeChanged(raw: String) {
        val previous = _state.value.text
        var normalized = GateCode.normalize(raw)
        if (raw.length < previous.length && normalized == GateCode.normalize(previous)) normalized = normalized.dropLast(1)
        val text = GateCode.formatPartial(normalized)
        _state.update {
            // Clear a stale error the moment they start correcting it — leaving it up makes a valid
            // retry look like it failed again.
            it.copy(text = text, validation = GateCode.validate(normalized), error = null)
        }
    }

    /** The code's QR was scanned: fill it in and redeem straight away. */
    fun onCodeScanned(raw: String) {
        onCodeChanged(raw)
        submit()
    }

    fun submit() {
        val code = (_state.value.validation as? GateCodeValidation.Valid)?.code ?: return
        if (redeeming?.isActive == true) return // guard the double-tap

        redeeming = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            // Never let an unexpected throw take the app down on the code screen (SEC-G-02).
            val result = try {
                access.redeem(code)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            result.fold(
                onSuccess = { grant ->
                    _state.update { GateCodeUiState() }
                    session.open(grant)
                },
                onFailure = { t ->
                    val error = (t as? RedeemException)?.error ?: RedeemError.Unexpected(null, t.javaClass.simpleName)
                    _state.update { it.copy(loading = false, error = error) }
                },
            )
        }
    }
}

data class GateCodeUiState(
    val text: String = "",
    val validation: GateCodeValidation = GateCodeValidation.Empty,
    val loading: Boolean = false,
    val error: RedeemError? = null,
) {
    val canSubmit: Boolean get() = validation is GateCodeValidation.Valid && !loading
}
