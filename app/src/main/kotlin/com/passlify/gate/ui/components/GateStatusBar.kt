package com.passlify.gate.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.passlify.gate.R
import com.passlify.gate.ui.theme.Numbers
import com.passlify.gate.ui.theme.PasslifyColors

/**
 * The persistent strip across the top: who/where, mode, counts, queue — and the three places an
 * operator ever goes from the scanner: the roster, the scan log/sync, and the way out.
 *
 * Deliberately **never a modal**. A dialog in front of a queue of people is a failure; the
 * operator needs to know the state without being interrupted by it.
 */
@Composable
fun GateStatusBar(
    mode: GateMode,
    eventName: String,
    gate: String?,
    admitted: Int,
    total: Int,
    queued: Int,
    conflicts: Int,
    syncing: Boolean,
    onOpenRoster: () -> Unit,
    onOpenActivity: () -> Unit,
    onCloseEvent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().background(PasslifyColors.Background.copy(alpha = 0.92f)).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PasslifyMark(height = 18.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    eventName, style = MaterialTheme.typography.titleSmall, color = PasslifyColors.Text,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (gate != null) {
                    Text(gate, style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3, maxLines = 1)
                }
            }
            BarIcon(Icons.Rounded.Groups, stringResource(R.string.status_open_roster), onOpenRoster)
            Box {
                BarIcon(Icons.Rounded.History, stringResource(R.string.status_open_activity), onOpenActivity)
                val dot = when {
                    conflicts > 0 -> PasslifyColors.Danger
                    queued > 0 -> PasslifyColors.Warning
                    else -> null
                }
                if (dot != null) {
                    Box(Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 12.dp).size(9.dp).clip(CircleShape)
                        .background(PasslifyColors.Background).padding(1.5.dp).clip(CircleShape).background(dot))
                }
            }
            BarIcon(Icons.AutoMirrored.Rounded.Logout, stringResource(R.string.status_close_event), onCloseEvent,
                tint = PasslifyColors.Text3)
        }

        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusPill(stringResource(mode.label), mode.tint, icon = mode.icon)
            when {
                syncing -> StatusPill(stringResource(R.string.status_syncing), PasslifyColors.Info, icon = Icons.Rounded.CloudSync)
                queued > 0 -> StatusPill(pluralStringResource(R.plurals.status_queued, queued, queued), PasslifyColors.Warning)
            }
            Spacer(Modifier.weight(1f))
            Text(admitted.grouped(), style = Numbers, fontSize = 18.sp, color = PasslifyColors.Text)
            Text(
                " / ${total.grouped()} ${stringResource(R.string.status_in)}",
                style = Numbers, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = PasslifyColors.Text4,
            )
        }
        Meter(
            fraction = if (total > 0) admitted.toFloat() / total else 0f,
            color = PasslifyColors.Primary,
            height = 2.dp,
            track = PasslifyColors.Border,
            modifier = Modifier.clip(androidx.compose.ui.graphics.RectangleShape),
        )
    }
}

@Composable
private fun BarIcon(icon: ImageVector, description: String, onClick: () -> Unit, tint: Color = PasslifyColors.Text) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(23.dp))
    }
}

/**
 * Connectivity, from the operator's point of view. Decided per scan, not per session — one
 * failed call drops that scan offline and the next one retries.
 */
enum class GateMode(val label: Int, val tint: Color, val icon: ImageVector) {
    /** Server reachable. Verdicts are authoritative. */
    ONLINE(R.string.status_online, PasslifyColors.Success, Icons.Rounded.Sensors),

    /** No connection. Verdicts come from the manifest and are provisional. */
    OFFLINE(R.string.status_offline, PasslifyColors.Warning, Icons.Rounded.CloudOff),

    /** No manifest — an outage here stops the door. */
    DEGRADED(R.string.status_degraded, PasslifyColors.Warning, Icons.Rounded.Warning),
}
