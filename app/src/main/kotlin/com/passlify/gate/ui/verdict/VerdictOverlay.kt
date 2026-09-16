package com.passlify.gate.ui.verdict

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.passlify.gate.R
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.ScannedTicket
import com.passlify.gate.domain.Verdict
import com.passlify.gate.ui.theme.PasslifyColors
import java.time.Duration
import java.time.Instant

/**
 * The verdict, filling the whole screen.
 *
 * Full-bleed on purpose: the colour **is** the background. A coloured card floating on a
 * dark ground halves the signal at arm's length, which is the distance this is actually
 * read from.
 *
 * Never colour alone — every verdict carries colour **+ icon + text**, and the ViewModel
 * adds sound and haptics. Five channels, because operators are colour-blind, phones are in
 * pockets, and doors are loud.
 */
@Composable
fun VerdictOverlay(
    verdict: Verdict?,
    needsServer: Boolean,
    /** The scan broke before it could be recorded — neither an admit nor a refusal. */
    failed: Boolean,
    /** True once the operator has pinned this open; the next tap then clears it. */
    held: Boolean,
    onHold: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = when {
        failed -> VerdictStyle(
            background = PasslifyColors.Provisional,
            icon = Icons.Default.Refresh,
            headline = stringResource(R.string.scan_failed_title),
            detail = stringResource(R.string.scan_failed_detail),
        )
        needsServer -> VerdictStyle(
            background = PasslifyColors.Muted,
            icon = Icons.Default.HelpOutline,
            headline = stringResource(R.string.needs_server_title),
            detail = stringResource(R.string.needs_server_detail),
        )
        verdict is Verdict.Allowed -> VerdictStyle(
            background = PasslifyColors.Allowed,
            icon = Icons.Default.Check,
            headline = stringResource(R.string.verdict_allowed),
            ticket = verdict.ticket,
        )
        verdict is Verdict.AllowedProvisional -> VerdictStyle(
            background = PasslifyColors.Provisional,
            icon = Icons.Default.Check,
            // The badge is what survives if the colours don't read at a glance.
            badge = Icons.Default.CloudOff,
            headline = stringResource(R.string.verdict_allowed_provisional),
            detail = stringResource(R.string.verdict_provisional_note),
            ticket = verdict.ticket,
        )
        verdict is Verdict.Denied -> deniedStyle(verdict)
        else -> return
    }

    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(style.background)
            .clickable(interactionSource = interaction, indication = null) {
                if (held) onDismiss() else onHold()
            }
            .semantics {
                liveRegion = LiveRegionMode.Assertive
                contentDescription = listOfNotNull(style.headline, style.ticket?.attendeeName, style.detail)
                    .joinToString(". ")
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                Icon(
                    imageVector = style.icon,
                    contentDescription = null,
                    tint = PasslifyColors.Black,
                    modifier = Modifier.size(96.dp),
                )
                style.badge?.let {
                    Icon(
                        imageVector = it,
                        contentDescription = null,
                        tint = PasslifyColors.Black,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = style.headline,
                style = MaterialTheme.typography.displayMedium,
                color = PasslifyColors.Black,
                textAlign = TextAlign.Center,
            )

            style.ticket?.attendeeName?.let { name ->
                Spacer(Modifier.height(12.dp))
                Text(
                    text = name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = PasslifyColors.Black,
                    textAlign = TextAlign.Center,
                )
            }

            val meta = listOfNotNull(
                style.ticket?.ticketTypeName,
                style.ticket?.serialSuffix?.let { stringResource(R.string.verdict_serial, it) },
            ).joinToString(" · ")

            if (meta.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodyLarge,
                    color = PasslifyColors.Black.copy(alpha = 0.75f),
                    textAlign = TextAlign.Center,
                )
            }

            style.detail?.let { detail ->
                Spacer(Modifier.height(16.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyLarge,
                    color = PasslifyColors.Black.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Deny copy tells the operator **what to do**, never the name of the enum. "VOID" means
 * nothing at a door; "refunded — send them to the box office" ends the conversation.
 */
@Composable
private fun deniedStyle(verdict: Verdict.Denied): VerdictStyle {
    val headline = when (verdict.reason) {
        DenyReason.ALREADY_USED -> R.string.deny_already_used
        DenyReason.VOID -> R.string.deny_void
        DenyReason.WRONG_EVENT -> R.string.deny_wrong_event
        DenyReason.BAD_SIGNATURE -> R.string.deny_bad_signature
        DenyReason.NOT_FOUND -> R.string.deny_not_found
        DenyReason.OUTSIDE_VALIDITY -> R.string.deny_outside_validity
        DenyReason.NOT_A_TICKET -> R.string.deny_not_a_ticket
    }

    val detail = when (verdict.reason) {
        DenyReason.ALREADY_USED -> alreadyUsedDetail(verdict.ticket)
        DenyReason.VOID -> stringResource(R.string.deny_void_detail)
        DenyReason.WRONG_EVENT -> stringResource(R.string.deny_wrong_event_detail)
        DenyReason.BAD_SIGNATURE -> stringResource(R.string.deny_bad_signature_detail)
        DenyReason.NOT_FOUND -> stringResource(R.string.deny_not_found_detail)
        DenyReason.OUTSIDE_VALIDITY -> stringResource(R.string.deny_outside_validity_detail)
        DenyReason.NOT_A_TICKET -> stringResource(R.string.deny_not_a_ticket_detail)
    }

    return VerdictStyle(
        background = PasslifyColors.Denied,
        icon = Icons.Default.Close,
        headline = stringResource(headline),
        detail = detail,
        ticket = verdict.ticket,
    )
}

/**
 * "Already admitted 4 minutes ago at Gate B" — the sentence that settles a dispute.
 * "Already scanned somewhere, sometime" does not.
 */
@Composable
private fun alreadyUsedDetail(ticket: ScannedTicket?): String {
    val usedAt = ticket?.firstUsedAt ?: return stringResource(R.string.deny_already_used_detail_unknown)
    val ago = relativeTime(usedAt)
    val gate = ticket.firstGate
    return if (gate.isNullOrBlank()) {
        stringResource(R.string.deny_already_used_detail_no_gate, ago)
    } else {
        stringResource(R.string.deny_already_used_detail, ago, gate)
    }
}

// TODO(GATE-T6): localise via plurals when the SR locale lands.
private fun relativeTime(instant: Instant): String {
    val minutes = Duration.between(instant, Instant.now()).toMinutes()
    return when {
        minutes < 1 -> "just now"
        minutes == 1L -> "1 minute ago"
        minutes < 60 -> "$minutes minutes ago"
        minutes < 120 -> "1 hour ago"
        else -> "${minutes / 60} hours ago"
    }
}

private data class VerdictStyle(
    val background: Color,
    val icon: ImageVector,
    val headline: String,
    val detail: String? = null,
    val badge: ImageVector? = null,
    val ticket: ScannedTicket? = null,
)
