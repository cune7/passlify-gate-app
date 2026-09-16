package com.passlify.gate.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.passlify.gate.R
import com.passlify.gate.ui.theme.PasslifyColors

/**
 * The persistent strip across the top: mode, event, counts, and the two places an operator
 * ever needs to go from the scanner — the roster and the way out.
 *
 * Deliberately **never a modal**. A dialog in front of a queue of people is a failure; the
 * operator needs to know the state without being interrupted by it.
 */
@Composable
fun GateStatusBar(
    mode: GateMode,
    eventName: String,
    admitted: Int,
    total: Int?,
    queued: Int,
    onOpenRoster: () -> Unit,
    onCloseEvent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(PasslifyColors.Surface.copy(alpha = 0.85f))
            .statusBarsPadding()
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "${mode.glyph} $eventName",
                style = MaterialTheme.typography.labelMedium,
                color = mode.tint,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildList {
                    if (queued > 0) add(stringResource(R.string.status_queued, queued))
                    add(
                        if (total != null) "$admitted / $total ${stringResource(R.string.status_in)}"
                        else stringResource(R.string.status_admitted, admitted),
                    )
                }.joinToString(" · "),
                // Tabular figures so a live count doesn't shuffle the layout as digits change.
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                color = PasslifyColors.Muted,
                maxLines = 1,
            )
        }

        IconButton(onClick = onOpenRoster, modifier = Modifier.size(48.dp)) {
            Icon(
                Icons.Default.People,
                contentDescription = stringResource(R.string.status_open_roster),
                tint = PasslifyColors.OnDark,
            )
        }
        IconButton(onClick = onCloseEvent, modifier = Modifier.size(48.dp)) {
            Icon(
                Icons.AutoMirrored.Filled.ExitToApp,
                contentDescription = stringResource(R.string.status_close_event),
                tint = PasslifyColors.Muted,
            )
        }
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
