package com.passlify.gate.ui.storage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Storage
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
import com.passlify.gate.session.GateSession
import com.passlify.gate.ui.components.PrimaryButton
import com.passlify.gate.ui.components.SecondaryButton
import com.passlify.gate.ui.theme.PasslifyColors

/**
 * The event's data is on this phone but can't be opened right now (RV2-F01..F04). A **blocking state**,
 * not navigation: no code can be entered and nothing is created or deleted until a retry opens it.
 *
 * When retrying can't help — the key or file can never be read again, or several retries failed —
 * "start clean" is offered, and only after a confirmation that says how many unsynced scans go with it.
 * Never an automatic wipe: those scans may be the only record that people got in.
 */
@Composable
fun StorageUnavailableScreen(
    state: GateSession.StorageUnavailable,
    onRetry: () -> Unit,
    onStartClean: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    // Scrolls like ScreenLockRequiredScreen: on a small phone at a large font the confirmation must stay
    // reachable — a clipped "start clean" button would leave the phone stuck here (RV3-F3).
    Column(
        modifier.fillMaxSize().background(PasslifyColors.Background).safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
    ) {
        Spacer(Modifier.height(36.dp))
        Box(Modifier.size(64.dp).clip(CircleShape).background(PasslifyColors.WarningSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Storage, null, tint = PasslifyColors.Warning, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.storage_unavailable_title), style = MaterialTheme.typography.headlineMedium, color = PasslifyColors.Text)
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(if (state.permanent) R.string.storage_unavailable_permanent else R.string.storage_unavailable_body),
            style = MaterialTheme.typography.bodyLarge, color = PasslifyColors.Text2,
        )
        Spacer(Modifier.height(28.dp))

        if (confirming && state.canStartClean) {
            Text(
                state.unsynced?.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.storage_start_clean_warning, it, it) }
                    ?: stringResource(R.string.storage_start_clean_warning_unknown),
                style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Danger,
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton(stringResource(R.string.storage_start_clean_confirm), onStartClean, container = PasslifyColors.Danger)
            Spacer(Modifier.height(8.dp))
            SecondaryButton(stringResource(R.string.close_event_cancel_short), { confirming = false }, Modifier.fillMaxWidth())
        } else {
            PrimaryButton(stringResource(R.string.storage_retry), onRetry)
            if (state.canStartClean) {
                Spacer(Modifier.height(8.dp))
                SecondaryButton(stringResource(R.string.storage_start_clean), { confirming = true }, Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
