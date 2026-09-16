package com.passlify.gate.ui.event

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passlify.gate.domain.CodeValidation
import com.passlify.gate.domain.EventCode
import com.passlify.gate.domain.EventLookupError
import com.passlify.gate.session.EventLookupException
import com.passlify.gate.session.EventResolver
import com.passlify.gate.session.SessionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class EventCodeViewModel @Inject constructor(
    private val resolver: EventResolver,
    private val session: SessionStore,
) : ViewModel() {

    private val _state = MutableStateFlow(EventCodeUiState())
    val state: StateFlow<EventCodeUiState> = _state.asStateFlow()

    private var lookup: Job? = null

    fun onCodeChanged(raw: String) {
        _state.update {
            it.copy(
                raw = raw,
                validation = EventCode.validate(raw),
                // Clear a stale "not found" the moment they start correcting it — leaving it
                // up makes a valid retry look like it failed again.
                error = null,
            )
        }
    }

    fun submit() {
        val code = (_state.value.validation as? CodeValidation.Valid)?.code ?: return
        if (lookup?.isActive == true) return // guard the double-tap

        lookup = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }

            val result = resolver.resolve(code)

            result.fold(
                onSuccess = { event ->
                    _state.update { it.copy(loading = false) }
                    session.open(event)
                },
                onFailure = { t ->
                    val error = (t as? EventLookupException)?.error ?: EventLookupError.Unexpected(t)
                    _state.update { it.copy(loading = false, error = error) }
                },
            )
        }
    }

    fun clear() = _state.update { EventCodeUiState() }
}

data class EventCodeUiState(
    val raw: String = "",
    val validation: CodeValidation = CodeValidation.Empty,
    val loading: Boolean = false,
    val error: EventLookupError? = null,
) {
    val canSubmit: Boolean get() = validation is CodeValidation.Valid && !loading
}
