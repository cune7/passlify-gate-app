package com.passlify.gate.ui

import com.passlify.gate.domain.RosterQuery
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The little UI state that outlives a single screen: which detour from the scanner is open, the
 * close-event modal, and the roster's filter (so an operator who checks "VIP · not in", scans a
 * few people and comes back finds the list where they left it).
 *
 * Not a nav graph. Where you are is still mostly a function of the session (see `GateApp`).
 */
@Singleton
class GateNavigator @Inject constructor() {
    val detour = MutableStateFlow(Detour.NONE)
    val activityTab = MutableStateFlow(ActivityTab.SCANS)
    val closing = MutableStateFlow(false)
    val rosterQuery = MutableStateFlow(RosterQuery())

    fun reset() {
        detour.value = Detour.NONE
        activityTab.value = ActivityTab.SCANS
        closing.value = false
        rosterQuery.value = RosterQuery()
    }
}

enum class Detour { NONE, ROSTER, ACTIVITY }

enum class ActivityTab { SCANS, SYNC, SERVER }
