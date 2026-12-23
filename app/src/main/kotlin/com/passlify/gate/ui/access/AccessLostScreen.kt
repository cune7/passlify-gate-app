package com.passlify.gate.ui.access

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.passlify.gate.R
import com.passlify.gate.domain.AccessLoss
import com.passlify.gate.domain.GateEvent
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.ui.clock
import com.passlify.gate.ui.components.PrimaryButton
import com.passlify.gate.ui.components.SecondaryButton
import com.passlify.gate.ui.theme.Mono
import com.passlify.gate.ui.theme.PasslifyColors

/**
 * The organizer revoked this phone's code, or the gate window ended. **Scanning is blocked** — a
 * phone the server no longer accepts must not keep admitting people off the manifest.
 *
 * What it must not do is hide the scans that never synced: they are the only record that those
 * people got in, and with the token gone they can no longer be uploaded. So they are listed here,
 * by name, for the operator to hand to the organizer, and closing asks before deleting them.
 */
@Composable
fun AccessLostScreen(
    event: GateEvent,
    reason: AccessLoss,
    unsynced: List<ScanRecord>,
    /** The stored queue was read; until then [unsynced] may be incomplete and closing is not offered. */
    queueLoaded: Boolean,
    /** The queue stayed unreadable: a confirmed close anyway is offered (RVF-F30). */
    canCloseUnread: Boolean,
    unsyncedHint: Int?,
    onReload: () -> Unit,
    onClose: () -> Unit,
    /** Close after the operator confirmed deleting the listed unsynced scans (OFF-CR-20). */
    onCloseDiscard: () -> Unit,
    onCloseUnread: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    val (icon, title, body) = when (reason) {
        AccessLoss.REVOKED -> Triple(Icons.Rounded.Block, R.string.lost_revoked_title, R.string.lost_revoked_body)
        AccessLoss.GATE_CLOSED -> Triple(Icons.Rounded.LockClock, R.string.lost_closed_title, R.string.lost_closed_body)
        AccessLoss.INVALID -> Triple(Icons.Rounded.LinkOff, R.string.lost_invalid_title, R.string.lost_invalid_body)
    }

    // Scrolls like StorageUnavailableScreen: the confirm button must stay reachable on a small phone at a
    // large font, or the event could never be closed (VER-CR-23).
    Column(
        modifier.fillMaxSize().background(PasslifyColors.Background).safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
    ) {
        Spacer(Modifier.height(36.dp))
        Box(Modifier.size(64.dp).clip(CircleShape).background(PasslifyColors.DangerSoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = PasslifyColors.Danger, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(title), style = MaterialTheme.typography.headlineMedium, color = PasslifyColors.Text)
        Spacer(Modifier.height(6.dp))
        Text(event.name, style = MaterialTheme.typography.titleSmall, color = PasslifyColors.PrimarySoftFg)
        Spacer(Modifier.height(10.dp))
        Text(stringResource(body), style = MaterialTheme.typography.bodyLarge, color = PasslifyColors.Text2)
        Spacer(Modifier.height(20.dp))

        if (!queueLoaded) {
            Banner(Icons.Rounded.CloudOff, stringResource(R.string.close_event_not_loaded), PasslifyColors.Warning)
            Spacer(Modifier.height(24.dp))
        } else if (unsynced.isEmpty()) {
            Banner(Icons.Rounded.CloudDone, stringResource(R.string.lost_all_synced), PasslifyColors.Success)
            Spacer(Modifier.height(24.dp))
        } else {
            Banner(
                Icons.Rounded.CloudOff,
                pluralStringResource(R.plurals.lost_unsynced, unsynced.size, unsynced.size) + "\n" + stringResource(R.string.lost_unsynced_body),
                PasslifyColors.Warning,
            )
            Spacer(Modifier.height(10.dp))
            // Every unsynced row stays reachable — they are the names to hand over — in a lazy list of bounded
            // height inside the scrolling screen: only the visible rows are composed (OFF-CR-16).
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = UNSYNCED_LIST_MAX)) {
                items(unsynced, key = { it.id }) { UnsyncedRow(it) }
            }
        }

        Spacer(Modifier.height(12.dp))
        if (!queueLoaded && confirming && canCloseUnread) {
            Text(com.passlify.gate.ui.close.unreadWarning(com.passlify.gate.ui.close.unreadCount(unsyncedHint, unsynced.size)), style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Danger)
            Spacer(Modifier.height(10.dp))
            PrimaryButton(stringResource(R.string.close_unread_confirm), onCloseUnread, container = PasslifyColors.Danger)
            Spacer(Modifier.height(8.dp))
            SecondaryButton(stringResource(R.string.close_event_cancel_short), { confirming = false }, Modifier.fillMaxWidth())
        } else if (!queueLoaded) {
            PrimaryButton(stringResource(R.string.storage_retry), onReload)
            if (canCloseUnread) {
                Spacer(Modifier.height(8.dp))
                SecondaryButton(stringResource(R.string.close_unread), { confirming = true }, Modifier.fillMaxWidth())
            }
        } else if (confirming && unsynced.isNotEmpty()) {
            Text(
                pluralStringResource(R.plurals.lost_close_warning, unsynced.size, unsynced.size),
                style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Danger,
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton(stringResource(R.string.lost_close_confirm), onCloseDiscard, container = PasslifyColors.Danger)
            Spacer(Modifier.height(8.dp))
            SecondaryButton(stringResource(R.string.close_event_cancel_short), { confirming = false }, Modifier.fillMaxWidth())
        } else {
            PrimaryButton(stringResource(R.string.lost_close), { if (unsynced.isEmpty()) onClose() else confirming = true })
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Banner(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, tint: androidx.compose.ui.graphics.Color) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(14.dp)).padding(14.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text2)
    }
}

@Composable
private fun UnsyncedRow(r: ScanRecord) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(r.at.clock(), style = Mono, color = PasslifyColors.Text3)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(r.attendeeName ?: stringResource(R.string.lost_unknown_name), style = MaterialTheme.typography.bodyMedium, color = PasslifyColors.Text)
            Text(listOfNotNull(r.tierName, r.serialSuffix?.let { "…$it" }, r.gate).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3)
        }
    }
}

/** The unsynced list's height inside the scrolling screen: it scrolls on its own beyond this. */
private val UNSYNCED_LIST_MAX = 360.dp
