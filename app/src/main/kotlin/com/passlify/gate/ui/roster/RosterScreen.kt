package com.passlify.gate.ui.roster

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.passlify.gate.R
import com.passlify.gate.domain.RosterRow
import com.passlify.gate.domain.RosterView
import com.passlify.gate.domain.TierCount
import com.passlify.gate.ui.theme.PasslifyColors
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Who's arrived and who hasn't.
 *
 * Reads the local manifest, so it is identical online and offline. Two things it deliberately
 * does **not** have: a refresh-from-server button (there is nothing to refresh from — this
 * *is* the source the scanner uses) and an export. The device holds a full guest list while
 * the event is open; there is no share sheet and no CSV, by design.
 */
@Composable
fun RosterScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RosterViewModel = hiltViewModel(),
) {
    val view by viewModel.view.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PasslifyColors.Black)
            .safeDrawingPadding(),
    ) {
        Header(view, onBack)

        OutlinedTextField(
            value = query.search.orEmpty(),
            onValueChange = viewModel::onSearchChanged,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text(stringResource(R.string.roster_search_placeholder)) },
        )

        Spacer(Modifier.height(12.dp))

        TierChips(
            tiers = view.tiers,
            selected = query.ticketTypeId,
            notArrivedOnly = query.onlyNotArrived,
            onTierSelected = viewModel::onTierSelected,
            onToggleNotArrived = viewModel::toggleNotArrivedOnly,
        )

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = PasslifyColors.Border)

        if (view.rows.isEmpty()) {
            EmptyState(hasQuery = !query.search.isNullOrBlank() || query.onlyNotArrived)
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(view.rows, key = { it.id }) { row ->
                    AttendeeRow(row)
                    HorizontalDivider(color = PasslifyColors.Border.copy(alpha = 0.4f))
                }
            }
        }
    }
}

@Composable
private fun Header(view: RosterView, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                Icons.Default.ArrowBack,
                contentDescription = stringResource(R.string.roster_back),
                tint = PasslifyColors.OnDark,
            )
        }
        Spacer(Modifier.size(4.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.roster_title),
                style = MaterialTheme.typography.titleLarge,
                color = PasslifyColors.OnDark,
            )
            Text(
                // Tabular figures so the number doesn't jitter as people are admitted.
                text = stringResource(R.string.roster_admitted, view.totalAdmitted, view.total),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                color = PasslifyColors.Muted,
            )
        }
    }
}

@Composable
private fun TierChips(
    tiers: List<TierCount>,
    selected: String?,
    notArrivedOnly: Boolean,
    onTierSelected: (String?) -> Unit,
    onToggleNotArrived: () -> Unit,
) {
    LazyRow(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Chip(
                label = stringResource(R.string.roster_filter_not_arrived),
                selected = notArrivedOnly,
                onClick = onToggleNotArrived,
            )
        }
        item {
            Chip(
                label = stringResource(R.string.roster_filter_all),
                selected = selected == null,
                onClick = { onTierSelected(null) },
            )
        }
        items(tiers, key = { it.ticketTypeId }) { tier ->
            // "VIP 312/400" — the number an organizer asks for at 21:00.
            Chip(
                label = "${tier.name}  ${tier.admitted}/${tier.total}",
                selected = selected == tier.ticketTypeId,
                onClick = { onTierSelected(tier.ticketTypeId) },
            )
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = PasslifyColors.Elevated,
            labelColor = PasslifyColors.OnDark,
            selectedContainerColor = PasslifyColors.Violet,
            selectedLabelColor = PasslifyColors.Black,
        ),
    )
}

@Composable
private fun AttendeeRow(row: RosterRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp) // comfortably past the 48dp target; used one-handed
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (row.hasArrived) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = stringResource(
                if (row.hasArrived) R.string.roster_arrived else R.string.roster_not_arrived,
            ),
            tint = if (row.hasArrived) PasslifyColors.Allowed else PasslifyColors.Muted,
            modifier = Modifier.size(22.dp),
        )

        Spacer(Modifier.size(14.dp))

        Column(Modifier.weight(1f)) {
            Text(
                text = row.attendeeName ?: stringResource(R.string.roster_no_name),
                style = MaterialTheme.typography.bodyLarge,
                color = if (row.attendeeName != null) PasslifyColors.OnDark else PasslifyColors.Muted,
            )
            val sub = listOfNotNull(
                row.tierName,
                row.serialSuffix?.let { "…$it" },
                row.gate,
            ).joinToString(" · ")
            Text(
                text = sub,
                style = MaterialTheme.typography.labelMedium,
                color = PasslifyColors.Muted,
            )
        }

        row.admittedAt?.let {
            Text(
                text = TIME_FORMAT.withZone(ZoneId.systemDefault()).format(it),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                color = PasslifyColors.Allowed,
            )
        }
    }
}

@Composable
private fun EmptyState(hasQuery: Boolean) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(
                if (hasQuery) R.string.roster_empty_filtered else R.string.roster_empty,
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = PasslifyColors.Muted,
            textAlign = TextAlign.Center,
        )
    }
}

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
