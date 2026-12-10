package com.passlify.gate.ui.roster

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passlify.gate.domain.Roster
import com.passlify.gate.domain.RosterQuery
import com.passlify.gate.domain.RosterView
import com.passlify.gate.domain.TicketManifest
import com.passlify.gate.ui.GateNavigator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * The roster is a **query over the local manifest**, not a fetch.
 *
 * That is why it behaves identically online and offline, and why it needs no endpoint of its
 * own. Resist any future urge to fetch it separately: a second source would drift from the one
 * the scanner trusts, and the two would disagree in front of an operator.
 */
@HiltViewModel
class RosterViewModel @Inject constructor(
    private val manifest: TicketManifest,
    navigator: GateNavigator,
) : ViewModel() {

    /** Lives in the navigator so the filter survives a trip back to the scanner. */
    private val _query = navigator.rosterQuery
    val query: StateFlow<RosterQuery> = _query

    /**
     * Bumped to force a re-read. The manifest is not reactive — P2 backs it with Room, which is —
     * so until then the screen re-reads on open and on every query change.
     */
    private val refreshes = MutableStateFlow(0)

    val view: StateFlow<RosterView?> =
        combine(_query, refreshes) { query, _ -> Roster.build(manifest.all(), query) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun refresh() = refreshes.update { it + 1 }

    fun onSearchChanged(search: String) = _query.update { it.copy(search = search) }

    fun onTierSelected(ticketTypeId: String?) = _query.update {
        // Tapping the selected tier clears it — the "All tiers" card stays for discoverability.
        it.copy(ticketTypeId = if (it.ticketTypeId == ticketTypeId) null else ticketTypeId)
    }

    fun onArrivalFilter(filter: ArrivalFilter) = _query.update {
        it.copy(onlyArrived = filter == ArrivalFilter.IN, onlyNotArrived = filter == ArrivalFilter.NOT_IN)
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

enum class ArrivalFilter { ALL, IN, NOT_IN }

val RosterQuery.arrival: ArrivalFilter
    get() = when {
        onlyArrived -> ArrivalFilter.IN
        onlyNotArrived -> ArrivalFilter.NOT_IN
        else -> ArrivalFilter.ALL
    }
