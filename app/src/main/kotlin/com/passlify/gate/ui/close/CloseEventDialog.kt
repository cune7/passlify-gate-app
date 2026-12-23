package com.passlify.gate.ui.close

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.passlify.gate.R
import com.passlify.gate.scan.SyncState
import com.passlify.gate.ui.components.PrimaryButton
import com.passlify.gate.ui.components.SecondaryButton
import com.passlify.gate.ui.theme.PasslifyColors

/**
 * Closing an event deletes the roster, the manifest and the scan log from the device — the whole
 * privacy model (lifetime, not scope) — so it is the one destructive action in the app and it asks.
 *
 * With unsynced scans it is **blocked** (§9.7): those rows are the only record that those people
 * got in. Discarding them is possible only through a separate, explicitly confirmed step.
 */
@Composable
fun CloseEventDialog(
    sync: SyncState,
    online: Boolean,
    onSyncNow: () -> Unit,
    /** Read the stored queue again (RV3-F5). */
    onReload: () -> Unit,
    onConfirm: () -> Unit,
    /** Close after the operator confirmed deleting the pending scans (OFF-CR-20). */
    onConfirmDiscard: () -> Unit,
    /** Close although the stored queue could never be read — confirmed, offered only then (RVF-F30). */
    onConfirmUnread: () -> Unit,
    onDismiss: () -> Unit,
) {
    var discarding by remember { mutableStateOf(false) }
    var closingUnread by remember { mutableStateOf(false) }
    val blocked = sync.pending > 0

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(PasslifyColors.Surface)
                .border(1.dp, PasslifyColors.Border, RoundedCornerShape(24.dp))
                // The long unread / discard warnings must not push the confirm button off a small screen (VER-CR-23).
                .verticalScroll(rememberScrollState()).padding(22.dp),
        ) {
            val (icon, tint) = when {
                discarding -> Icons.Rounded.DeleteForever to PasslifyColors.Danger
                blocked -> Icons.Rounded.CloudUpload to PasslifyColors.Warning
                else -> Icons.Rounded.DeleteForever to PasslifyColors.Danger
            }
            Box(Modifier.size(48.dp).clip(CircleShape).background(tint.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.close_event_title), style = MaterialTheme.typography.headlineSmall, color = PasslifyColors.Text)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.close_event_body), style = MaterialTheme.typography.bodyMedium, color = PasslifyColors.Text3)

            when {
                // The stored queue couldn't be read yet: the count could be wrong — never offer a close.
                !sync.loaded && closingUnread && sync.canCloseUnread -> {
                    Spacer(Modifier.height(16.dp))
                    // At least what is remembered on disk and what this session queued in memory (OFF-CR-21).
                    Warning(unreadWarning(unreadCount(sync.unsyncedHint, sync.pending)), PasslifyColors.Danger)
                    Spacer(Modifier.height(20.dp))
                    PrimaryButton(stringResource(R.string.close_unread_confirm), onConfirmUnread, container = PasslifyColors.Danger)
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(stringResource(R.string.close_event_cancel), { closingUnread = false }, Modifier.fillMaxWidth())
                }
                !sync.loaded -> {
                    Spacer(Modifier.height(16.dp))
                    Warning(stringResource(R.string.close_event_not_loaded), PasslifyColors.Warning)
                    Spacer(Modifier.height(20.dp))
                    PrimaryButton(stringResource(R.string.storage_retry), onReload, icon = Icons.Rounded.Sync)
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(stringResource(R.string.close_event_cancel), onDismiss, Modifier.fillMaxWidth())
                    if (sync.canCloseUnread) {
                        Spacer(Modifier.height(6.dp))
                        TextButton(onClick = { closingUnread = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.close_unread), color = PasslifyColors.Danger, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                discarding -> {
                    Spacer(Modifier.height(16.dp))
                    Warning(pluralStringResource(R.plurals.close_event_discard_body, sync.pending, sync.pending), PasslifyColors.Danger)
                    Spacer(Modifier.height(20.dp))
                    PrimaryButton(stringResource(R.string.close_event_discard_confirm), onConfirmDiscard, container = PasslifyColors.Danger)
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(stringResource(R.string.close_event_cancel), onDismiss, Modifier.fillMaxWidth())
                }
                blocked -> {
                    Spacer(Modifier.height(16.dp))
                    Warning(
                        pluralStringResource(R.plurals.close_event_blocked, sync.pending, sync.pending) + " " +
                            stringResource(R.string.close_event_blocked_body),
                        PasslifyColors.Warning,
                    )
                    Spacer(Modifier.height(20.dp))
                    PrimaryButton(
                        stringResource(if (online) R.string.close_event_sync else R.string.close_event_go_online),
                        onSyncNow, enabled = online, loading = sync.syncing, icon = Icons.Rounded.Sync,
                    )
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(stringResource(R.string.close_event_cancel), onDismiss, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = { discarding = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(pluralStringResource(R.plurals.close_event_discard, sync.pending, sync.pending), color = PasslifyColors.Danger,
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
                else -> {
                    Spacer(Modifier.height(22.dp))
                    PrimaryButton(stringResource(R.string.close_event_confirm), onConfirm, container = PasslifyColors.Danger)
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(stringResource(R.string.close_event_cancel), onDismiss, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** "This deletes everything … including at least N scans …" — the count is the last one remembered. */
/** The count the close-anyway warning names: at least what is remembered on disk and what memory holds. */
internal fun unreadCount(hint: Int?, pending: Int): Int? = maxOf(hint ?: 0, pending).takeIf { it > 0 }

@Composable
internal fun unreadWarning(count: Int?): String =
    count?.let { pluralStringResource(R.plurals.close_unread_warning, it, it) }
        ?: stringResource(R.string.close_unread_warning_unknown)

@Composable
private fun Warning(text: String, tint: androidx.compose.ui.graphics.Color) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(12.dp)).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Rounded.Warning, null, tint = tint, modifier = Modifier.size(18.dp).padding(top = 1.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text2)
    }
}
