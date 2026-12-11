package com.passlify.gate.ui.event

import com.passlify.gate.BuildConfig
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.QrCodeScanner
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.passlify.gate.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.passlify.gate.domain.GateEvent
import com.passlify.gate.scan.ManifestState
import com.passlify.gate.scan.ManifestSync
import com.passlify.gate.session.GateSession
import kotlinx.coroutines.flow.StateFlow
import com.passlify.gate.domain.Roster
import com.passlify.gate.domain.RosterView
import com.passlify.gate.domain.TicketManifest
import com.passlify.gate.ui.clock
import com.passlify.gate.ui.components.PasslifyMark
import com.passlify.gate.ui.components.PrimaryButton
import com.passlify.gate.ui.components.grouped
import com.passlify.gate.ui.day
import com.passlify.gate.ui.theme.Mono
import com.passlify.gate.ui.theme.Numbers
import com.passlify.gate.ui.theme.PasslifyColors
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * The code was redeemed: confirm the event, download its guest list, name the door, start scanning.
 *
 * The event card exists so an operator catches a wrong code **here** rather than by refusing forty
 * people at the door with `WRONG_EVENT`. The door name defaults to the one this phone chose for the
 * event before (remembered per event, spec §9.3), else to the label the organizer put on the code;
 * whatever the operator leaves here is what every scan sends as `gate` — empty sends none.
 * Scanning can start before the manifest finishes — **never block a scan on a download** — it just
 * runs online-only until the list arrives.
 */
@Composable
fun GateSetupScreen(
    session: GateSession.Open,
    onStart: (gate: String?) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GateSetupViewModel = hiltViewModel(),
) {
    val event = session.event
    // Pre-filled by the session: the door chosen for this event before, else the code's label.
    var gate by remember { mutableStateOf(session.gate.orEmpty()) }
    val manifest by viewModel.manifest.collectAsStateWithLifecycle()
    val roster = remember(manifest) { viewModel.roster() }

    Column(
        modifier.fillMaxSize().background(PasslifyColors.Background).safeDrawingPadding().imePadding()
            .padding(horizontal = 20.dp),
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(12.dp))
            EventHero(event)
            Spacer(Modifier.height(12.dp))
            Stats(event, roster)
            Spacer(Modifier.height(12.dp))
            ManifestCard(manifest, viewModel::retry)
            session.expiresAt?.let {
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.gate_setup_open_until, "${it.day()} ${it.clock()}"),
                    style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3)
            }
            if (BuildConfig.DEBUG && session.debugJwt) {
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.gate_setup_debug_jwt), style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Warning)
            }
            Spacer(Modifier.height(26.dp))

            Text(stringResource(R.string.gate_setup_label), style = MaterialTheme.typography.headlineSmall, color = PasslifyColors.Text)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.gate_setup_label_why), style = MaterialTheme.typography.bodyMedium, color = PasslifyColors.Text3)
            Spacer(Modifier.height(14.dp))
            val choices = listOfNotNull(session.gateLabel) +
                event.gates.ifEmpty { stringArrayResource(R.array.gate_setup_default_gates).toList() }
            GateChoices(choices.distinctBy { it.lowercase() }, gate) { gate = it }
            Spacer(Modifier.height(12.dp))
            GateField(gate, { gate = it.take(MAX_GATE_LENGTH) }) { onStart(gate) }
            Spacer(Modifier.height(16.dp))
        }

        PrimaryButton(stringResource(R.string.gate_setup_start), { onStart(gate) }, icon = Icons.Rounded.QrCodeScanner)
        TextButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.gate_setup_wrong_event), color = PasslifyColors.Text3, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun EventHero(event: GateEvent) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(PasslifyColors.BrandGradient).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PasslifyMark(height = 16.dp, white = true)
            Spacer(Modifier.weight(1f))
            event.status?.takeIf { it != "PUBLISHED" }?.let {
                Text(it, style = Mono, fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(event.name, style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(12.dp))
        event.startsAt?.let {
            HeroLine(Icons.Rounded.CalendarMonth, "${it.day()} · ${it.clock()}${event.endsAt?.let { e -> "–${e.clock()}" } ?: ""}")
        }
        val place = listOfNotNull(event.venueName, event.city).joinToString(", ")
        if (place.isNotEmpty()) HeroLine(Icons.Rounded.Place, place)
    }
}

@Composable
private fun HeroLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.92f))
    }
}

@Composable
private fun Stats(event: GateEvent, roster: RosterView) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Stat(stringResource(R.string.gate_setup_tickets), (event.ticketsIssued ?: roster.total).grouped(), Modifier.weight(1f))
        Stat(stringResource(R.string.gate_setup_in), roster.totalAdmitted.grouped(), Modifier.weight(1f))
        Stat(stringResource(R.string.gate_setup_tiers), roster.tiers.size.toString(), Modifier.weight(1f))
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(PasslifyColors.Surface)
        .border(1.dp, PasslifyColors.Border, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(value, style = Numbers, fontSize = 22.sp, color = PasslifyColors.Text)
        Text(label, style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3)
    }
}

/** The guest list's download state — what decides whether this phone can work offline. */
@Composable
private fun ManifestCard(state: ManifestState, onRetry: () -> Unit) {
    val (tint, icon) = when (state) {
        is ManifestState.Ready -> PasslifyColors.Success to Icons.Rounded.CloudDone
        is ManifestState.Failed -> PasslifyColors.Warning to Icons.Rounded.CloudOff
        else -> PasslifyColors.Info to Icons.Rounded.CloudDownload
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.3f), RoundedCornerShape(14.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state is ManifestState.Downloading || state is ManifestState.Idle) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = tint)
        } else {
            Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            when (state) {
                is ManifestState.Ready -> {
                    Text(stringResource(R.string.gate_setup_offline_title), style = MaterialTheme.typography.titleSmall, color = PasslifyColors.Text)
                    Text(pluralStringResource(R.plurals.gate_setup_offline_body, state.entries, state.entries.grouped()),
                        style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text2)
                }
                is ManifestState.Failed -> {
                    Text(stringResource(R.string.gate_setup_manifest_failed_title), style = MaterialTheme.typography.titleSmall, color = PasslifyColors.Text)
                    Text(
                        stringResource(
                            when {
                                state.entries > 0 -> R.string.gate_setup_manifest_stale
                                state.offline -> R.string.gate_setup_manifest_failed_offline
                                else -> R.string.gate_setup_manifest_failed_body
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text2,
                    )
                }
                else -> {
                    Text(stringResource(R.string.gate_setup_manifest_downloading), style = MaterialTheme.typography.titleSmall, color = PasslifyColors.Text)
                    Text(stringResource(R.string.gate_setup_manifest_downloading_body), style = MaterialTheme.typography.bodySmall,
                        color = PasslifyColors.Text2)
                }
            }
        }
        if (state is ManifestState.Failed) {
            TextButton(onClick = onRetry) { Text(stringResource(R.string.gate_setup_retry), color = PasslifyColors.PrimarySoftFg) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GateChoices(gates: List<String>, selected: String, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        gates.forEach { g ->
            val on = g.equals(selected, ignoreCase = true)
            Row(
                Modifier.clip(RoundedCornerShape(12.dp))
                    .background(if (on) PasslifyColors.PrimarySoft else PasslifyColors.Surface)
                    .border(if (on) 1.5.dp else 1.dp, if (on) PasslifyColors.Primary else PasslifyColors.Border, RoundedCornerShape(12.dp))
                    .clickable { onSelect(g) }.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.DoorFront, null, tint = if (on) PasslifyColors.Primary else PasslifyColors.Text3,
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(g, style = MaterialTheme.typography.labelLarge, color = if (on) PasslifyColors.PrimarySoftFg else PasslifyColors.Text)
            }
        }
    }
}

@Composable
private fun GateField(value: String, onChange: (String) -> Unit, onGo: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp)).background(PasslifyColors.Surface)
            .border(1.dp, PasslifyColors.Border, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(stringResource(R.string.gate_setup_placeholder), style = MaterialTheme.typography.bodyLarge, color = PasslifyColors.Text4)
        }
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = PasslifyColors.Text),
            cursorBrush = SolidColor(PasslifyColors.Primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onGo() }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Reads the downloaded manifest so the operator sees what they are about to scan against. */
@HiltViewModel
class GateSetupViewModel @Inject constructor(
    private val tickets: TicketManifest,
    private val sync: ManifestSync,
) : ViewModel() {
    val manifest: StateFlow<ManifestState> = sync.state
    fun roster(): RosterView = Roster.build(tickets.all())
    fun retry() = sync.refresh()
}

private const val MAX_GATE_LENGTH = 80 // matches the backend's ScanRequest constraint
