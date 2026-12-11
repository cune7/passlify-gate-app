package com.passlify.gate.ui.verdict

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.passlify.gate.R
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.ScanGate
import com.passlify.gate.domain.ScannedTicket
import com.passlify.gate.domain.Verdict
import com.passlify.gate.ui.ago
import com.passlify.gate.ui.clock
import com.passlify.gate.ui.components.Initials
import com.passlify.gate.ui.theme.PasslifyColors

/**
 * The verdict, filling the whole screen.
 *
 * Full-bleed on purpose: the colour **is** the background. A coloured card floating on a dark
 * ground halves the signal at arm's length, which is the distance this is read from. The one big
 * word — ALLOWED, PROVISIONAL, DENIED — is what a glance takes in; the line under it says what to
 * do; the navy card holds the who and the why for a dispute.
 *
 * Never colour alone — every verdict carries colour **+ icon + word**, the provisional one a
 * cloud-off badge on top, and the ViewModel adds sound and haptics. Operators are colour-blind,
 * phones are in pockets, and doors are loud.
 */
@Composable
fun VerdictOverlay(
    verdict: Verdict?,
    needsServer: Boolean,
    /** The scan broke before it could be recorded — neither an admit nor a refusal. */
    failed: Boolean,
    /** True once the operator has pinned this open; the next tap then clears it. */
    held: Boolean,
    online: Boolean,
    onHold: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = when {
        failed -> VerdictStyle(
            ground = PasslifyColors.Warning,
            icon = Icons.Rounded.Refresh,
            word = stringResource(R.string.verdict_word_retry),
            action = stringResource(R.string.scan_failed_title),
            detail = stringResource(R.string.scan_failed_detail),
        )
        needsServer -> VerdictStyle(
            ground = Color(0xFF9AA8C7),
            icon = Icons.AutoMirrored.Rounded.HelpOutline,
            word = stringResource(R.string.verdict_word_check),
            action = stringResource(R.string.needs_server_title),
            detail = stringResource(R.string.needs_server_detail),
        )
        verdict is Verdict.Allowed -> VerdictStyle(
            ground = PasslifyColors.Success,
            icon = Icons.Rounded.Check,
            word = stringResource(R.string.verdict_word_allowed),
            action = stringResource(R.string.verdict_allowed),
            ticket = verdict.ticket,
            detail = stringResource(R.string.verdict_allowed_note),
            detailIcon = Icons.Rounded.Wifi,
        )
        verdict is Verdict.AllowedProvisional -> VerdictStyle(
            ground = PasslifyColors.Warning,
            icon = Icons.Rounded.Check,
            // The badge is what survives if amber and green don't read apart at a glance.
            badge = Icons.Rounded.CloudOff,
            word = stringResource(R.string.verdict_word_provisional),
            // SEC-G-01: no tokenHash in the manifest (older backend) — on the list, but not proven genuine.
            action = stringResource(if (verdict.verified) R.string.verdict_provisional else R.string.verdict_provisional_unverified),
            detail = stringResource(if (verdict.verified) R.string.verdict_provisional_note else R.string.verdict_provisional_unverified_note),
            detailIcon = Icons.Rounded.CloudOff,
            ticket = verdict.ticket,
        )
        verdict is Verdict.Denied -> deniedStyle(verdict)
        else -> return
    }

    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(style.ground)
            .clickable(interactionSource = interaction, indication = null) {
                if (held) onDismiss() else onHold()
            }
            .semantics {
                liveRegion = LiveRegionMode.Assertive
                contentDescription = listOfNotNull(style.word, style.action, style.ticket?.attendeeName, style.detail)
                    .joinToString(". ")
            },
    ) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ModeChip(online)
            Spacer(Modifier.weight(1f))

            VerdictGlyph(style)
            Spacer(Modifier.height(22.dp))

            Text(
                text = style.word.uppercase(),
                color = PasslifyColors.OnVerdict,
                style = MaterialTheme.typography.displayLarge,
                textAlign = TextAlign.Center,
                maxLines = 1,
                // One line, as big as fits: short words get 64sp, longer ones (PROVISIONAL,
                // PRIVREMENO) or narrow phones shrink instead of being clipped.
                autoSize = TextAutoSize.StepBased(
                    minFontSize = 32.sp,
                    maxFontSize = if (style.word.length <= 8) 64.sp else 46.sp,
                ),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = style.action,
                color = PasslifyColors.OnVerdict.copy(alpha = 0.82f),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.weight(1f))
            DetailCard(style)
            Spacer(Modifier.height(18.dp))
            Countdown(held, key = style)
        }
    }
}

@Composable
private fun ModeChip(online: Boolean) {
    Row(
        Modifier.clip(CircleShape).background(PasslifyColors.OnVerdict.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(if (online) Icons.Rounded.Wifi else Icons.Rounded.WifiOff, null,
            tint = PasslifyColors.OnVerdict, modifier = Modifier.size(15.dp))
        Text(
            stringResource(if (online) R.string.verdict_mode_online else R.string.verdict_mode_offline),
            color = PasslifyColors.OnVerdict, style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun VerdictGlyph(style: VerdictStyle) {
    Box(contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(132.dp).clip(CircleShape).background(PasslifyColors.OnVerdict.copy(alpha = 0.10f)),
        )
        Box(
            Modifier.size(104.dp).clip(CircleShape).background(PasslifyColors.OnVerdict),
            contentAlignment = Alignment.Center,
        ) {
            Icon(style.icon, null, tint = style.ground, modifier = Modifier.size(64.dp))
        }
        style.badge?.let {
            Box(
                Modifier.align(Alignment.BottomEnd).offset(x = (-6).dp, y = (-6).dp).size(44.dp).clip(CircleShape)
                    .background(style.ground).padding(4.dp).clip(CircleShape).background(PasslifyColors.OnVerdict),
                contentAlignment = Alignment.Center,
            ) { Icon(it, null, tint = style.ground, modifier = Modifier.size(22.dp)) }
        }
    }
}

@Composable
private fun DetailCard(style: VerdictStyle) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(PasslifyColors.Background)
            .padding(18.dp),
    ) {
        val t = style.ticket
        val name = t?.attendeeName
        if (t != null && name != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Initials(name, size = 48.dp, background = style.ground.copy(alpha = 0.18f), color = style.ground)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, color = PasslifyColors.Text, style = MaterialTheme.typography.headlineMedium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val meta = listOfNotNull(t.ticketTypeName, t.serialSuffix?.let { "…$it" }).joinToString("  ·  ")
                    if (meta.isNotEmpty()) {
                        Text(meta, color = PasslifyColors.Text3, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            if (style.detail != null) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = PasslifyColors.Border)
                Spacer(Modifier.height(14.dp))
            }
        } else if (t?.serialSuffix != null) {
            Text(stringResource(R.string.verdict_ticket_serial, t.serialSuffix.orEmpty()), color = PasslifyColors.Text3, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
        }
        style.detail?.let { detail ->
            Row(verticalAlignment = Alignment.Top) {
                style.detailIcon?.let {
                    Icon(it, null, tint = style.ground, modifier = Modifier.padding(top = 2.dp).size(20.dp))
                    Spacer(Modifier.width(10.dp))
                }
                Text(detail, color = PasslifyColors.Text2, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** How long until the verdict clears itself — or that it won't, because it is held. */
@Composable
private fun Countdown(held: Boolean, key: Any) {
    val progress = remember(key) { Animatable(1f) }
    LaunchedEffect(key, held) {
        if (!held) progress.animateTo(0f, tween(ScanGate.COOLDOWN_MS.toInt(), easing = LinearEasing))
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Rounded.TouchApp, null, tint = PasslifyColors.OnVerdict.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
        Text(
            stringResource(if (held) R.string.verdict_held else R.string.verdict_tap_to_hold),
            color = PasslifyColors.OnVerdict.copy(alpha = 0.75f), style = MaterialTheme.typography.labelMedium,
        )
    }
    Spacer(Modifier.height(10.dp))
    Box(Modifier.fillMaxWidth(0.5f).height(4.dp).clip(CircleShape).background(PasslifyColors.OnVerdict.copy(alpha = 0.15f))) {
        Box(
            Modifier.fillMaxWidth(if (held) 1f else progress.value).height(4.dp).clip(CircleShape)
                .background(PasslifyColors.OnVerdict.copy(alpha = 0.55f)),
        )
    }
}

@Composable
private fun deniedStyle(verdict: Verdict.Denied): VerdictStyle {
    val copy = verdict.reason.copy()
    val detail = when (verdict.reason) {
        DenyReason.ALREADY_USED -> alreadyUsedDetail(verdict.ticket)
        else -> stringResource(copy.detail)
    }
    return VerdictStyle(
        ground = PasslifyColors.Danger,
        icon = Icons.Rounded.Close,
        word = stringResource(R.string.verdict_word_denied),
        action = stringResource(copy.headline),
        detail = detail,
        detailIcon = copy.icon,
        ticket = verdict.ticket,
    )
}

/**
 * "First scan 21:12 at Glavni ulaz B · 23 min ago" — the sentence that settles a dispute.
 * "Already scanned somewhere, sometime" does not.
 */
@Composable
private fun alreadyUsedDetail(ticket: ScannedTicket?): String {
    val usedAt = ticket?.firstUsedAt ?: return stringResource(R.string.deny_already_used_detail_unknown)
    val gate = ticket.firstGate
    return if (gate.isNullOrBlank()) {
        stringResource(R.string.deny_already_used_detail_no_gate, usedAt.clock(), usedAt.ago())
    } else {
        stringResource(R.string.deny_already_used_detail, usedAt.clock(), gate, usedAt.ago())
    }
}

private data class VerdictStyle(
    val ground: Color,
    val icon: ImageVector,
    val word: String,
    val action: String,
    val detail: String? = null,
    val detailIcon: ImageVector? = null,
    val badge: ImageVector? = null,
    val ticket: ScannedTicket? = null,
)
