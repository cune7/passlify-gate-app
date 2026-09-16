package com.passlify.gate.ui.roster

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passlify.gate.domain.Roster
import com.passlify.gate.domain.RosterQuery
import com.passlify.gate.domain.RosterView
import com.passlify.gate.domain.TicketManifest
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * The roster is a **query over the local manifest**, not a fetch.
 *
 * That is why it behaves identically online and offline, and why it needs no endpoint of its
 * own. Resist any future urge to fetch it separately: a second source would drift from the
 * one the scanner trusts, and the two would disagree in front of an operator.
 */
@HiltViewModel
class RosterViewModel @Inject constructor(
    private val manifest: TicketManifest,
) : ViewModel() {

    private val _query = MutableStateFlow(RosterQuery())
    val query: StateFlow<RosterQuery> = _query.asStateFlow()

    /**
     * Bumped to force a re-read. The manifest is not reactive — P2 backs it with Room, which
     * is — so until then the screen re-reads on resume, after a scan, and on every query
     * change. Without this the roster silently goes stale the moment someone is admitted
     * while it's open, which is exactly when an operator is looking at it.
     */
    private val refreshes = MutableStateFlow(0)

    val view: StateFlow<RosterView> =
        combine(_query, refreshes) { query, _ -> Roster.build(manifest.all(), query) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = Roster.build(emptyList()),
            )

    fun refresh() = refreshes.update { it + 1 }

    fun onSearchChanged(search: String) = _query.update { it.copy(search = search) }

    fun onTierSelected(ticketTypeId: String?) = _query.update {
        // Tapping the selected chip clears the filter — the "All" chip stays for discoverability.
        it.copy(ticketTypeId = if (it.ticketTypeId == ticketTypeId) null else ticketTypeId)
    }

    fun toggleNotArrivedOnly() = _query.update { it.copy(onlyNotArrived = !it.onlyNotArrived) }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
