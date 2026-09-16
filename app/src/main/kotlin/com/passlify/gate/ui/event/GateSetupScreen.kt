package com.passlify.gate.ui.event

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.passlify.gate.R
import com.passlify.gate.domain.GateEvent
import com.passlify.gate.ui.theme.PasslifyColors
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Confirm the event, name the door, start scanning.
 *
 * The event card exists so an operator catches a mistyped code **here** rather than by
 * refusing forty people at the door with `WRONG_EVENT`.
 */
@Composable
fun GateSetupScreen(
    event: GateEvent,
    initialGate: String?,
    onStart: (gate: String?) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var gate by remember { mutableStateOf(initialGate.orEmpty()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PasslifyColors.Black)
            .safeDrawingPadding()
            .imePadding()
            .padding(20.dp),
    ) {
        Spacer(Modifier.height(8.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = PasslifyColors.Surface),
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    text = event.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = PasslifyColors.OnDark,
                )
                Spacer(Modifier.height(8.dp))

                val meta = listOfNotNull(
                    event.startsAt?.let {
                        DATE_FORMAT.withZone(ZoneId.systemDefault()).format(it)
                    },
                    listOfNotNull(event.venueName, event.city).joinToString(", ").takeIf { it.isNotEmpty() },
                    event.ticketsIssued?.let { stringResource(R.string.gate_setup_tickets, it) },
                ).joinToString("  ·  ")

                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodyLarge,
                    color = PasslifyColors.Muted,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = event.code.formatted(),
                    style = MaterialTheme.typography.labelMedium,
                    color = PasslifyColors.Violet,
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        Text(
            text = stringResource(R.string.gate_setup_label),
            style = MaterialTheme.typography.titleLarge,
            color = PasslifyColors.OnDark,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.gate_setup_label_why),
            style = MaterialTheme.typography.bodyLarge,
            color = PasslifyColors.Muted,
        )

        Spacer(Modifier.height(14.dp))

        OutlinedTextField(
            value = gate,
            onValueChange = { gate = it.take(MAX_GATE_LENGTH) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.gate_setup_placeholder)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onStart(gate) }),
        )

        Spacer(Modifier.height(12.dp))

        // Typing a door name one-handed is tedious; most venues use the same handful.
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SUGGESTED_GATES.size) { i ->
                val suggestion = SUGGESTED_GATES[i]
                FilterChip(
                    selected = gate.equals(suggestion, ignoreCase = true),
                    onClick = { gate = suggestion },
                    label = { Text(suggestion) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = PasslifyColors.Elevated,
                        labelColor = PasslifyColors.OnDark,
                        selectedContainerColor = PasslifyColors.Violet,
                        selectedLabelColor = PasslifyColors.Black,
                    ),
                )
            }
        }

        Spacer(Modifier.weight(1f))

        Button(
            onClick = { onStart(gate) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            Text(stringResource(R.string.gate_setup_start))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onClose) {
                Text(
                    text = stringResource(R.string.gate_setup_wrong_event),
                    color = PasslifyColors.Muted,
                )
            }
        }
    }
}

private const val MAX_GATE_LENGTH = 80 // matches the backend's ScanRequest constraint
private val SUGGESTED_GATES = listOf("Main", "North", "South", "VIP", "Staff")
private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM, HH:mm")
