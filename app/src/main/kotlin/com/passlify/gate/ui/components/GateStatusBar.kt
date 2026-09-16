package com.passlify.gate.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.passlify.gate.ui.theme.PasslifyColors

/**
 * The persistent strip across the top: what mode we're in, how fresh the manifest is, how
 * much is queued, how many are in.
 *
 * Deliberately **never a modal**. A dialog in front of a queue of people is a failure — the
 * operator needs to know the state without being interrupted by it.
 */
@Composable
fun GateStatusBar(
    mode: GateMode,
    eventName: String,
    admitted: Int,
    total: Int?,
    queued: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(PasslifyColors.Surface.copy(alpha = 0.85f))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "${mode.glyph} $eventName",
            style = MaterialTheme.typography.labelMedium,
            color = mode.tint,
            fontWeight = FontWeight.Medium,
        )

        val right = buildList {
            if (queued > 0) add("$queued queued")
            add(if (total != null) "$admitted / $total in" else "$admitted in")
        }.joinToString(" · ")

        Text(
            text = right,
            style = MaterialTheme.typography.labelMedium,
            color = PasslifyColors.Muted,
        )
    }
}

/**
 * Connectivity, from the operator's point of view. Decided per scan, not per session — one
 * failed call drops that scan offline and the next one retries.
 */
enum class GateMode(val glyph: String, val tint: Color) {
    /** Server reachable. Verdicts are authoritative. */
    ONLINE("●", PasslifyColors.Allowed),

    /** No connection. Verdicts come from the manifest and are provisional. */
    OFFLINE("◐", PasslifyColors.Provisional),

    /** Online but no manifest — an outage here stops the door. P2 removes this state. */
    DEGRADED("⚠", PasslifyColors.Provisional),
}
