package com.passlify.gate.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.passlify.gate.session.GateSession
import com.passlify.gate.ui.event.EventCodeScreen
import com.passlify.gate.ui.event.GateSetupScreen
import com.passlify.gate.ui.roster.RosterScreen
import com.passlify.gate.ui.scanner.ScannerScreen

/**
 * The whole navigation model: **one open event, four screens.**
 *
 * No nav graph, no back stack, no deep links. Where you are is a function of the session —
 * no event → enter a code; event but not started → name the gate; started → scan. The roster
 * is the one genuinely modal detour, so it is the one piece of local UI state.
 *
 * This is deliberately smaller than Navigation Compose. Every screen a tired operator has to
 * navigate past at 01:00 is a cost, and a back stack in an app with four screens is a source
 * of states nobody tested rather than a feature.
 */
@Composable
fun GateApp(
    demoCode: String? = null,
    viewModel: GateAppViewModel = hiltViewModel(),
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    var showRoster by rememberSaveable { mutableStateOf(false) }

    when (val current = session) {
        is GateSession.None -> {
            // Leaving the roster flag set across a close would drop the next event straight
            // into a stale roster. A side effect, so LaunchedEffect — not remember, which
            // would run during composition and is not a place to mutate state.
            LaunchedEffect(Unit) { showRoster = false }
            EventCodeScreen(demoCode = demoCode)
        }

        is GateSession.Open -> when {
            !current.scanning -> GateSetupScreen(
                event = current.event,
                initialGate = current.gate,
                onStart = viewModel::startScanning,
                onClose = viewModel::closeEvent,
            )

            showRoster -> RosterScreen(onBack = { showRoster = false })

            else -> ScannerScreen(
                event = current.event,
                gate = current.gate,
                onOpenRoster = { showRoster = true },
                onCloseEvent = viewModel::closeEvent,
                demoTokens = viewModel.demoTokens,
            )
        }
    }
}
