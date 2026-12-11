package com.passlify.gate.ui.roster

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.passlify.gate.R
import com.passlify.gate.domain.RosterQuery
import com.passlify.gate.domain.RosterRow
import com.passlify.gate.domain.RosterView
import com.passlify.gate.domain.TierCount
import com.passlify.gate.ui.clock
import com.passlify.gate.ui.components.Initials
import com.passlify.gate.ui.components.Meter
import com.passlify.gate.ui.components.grouped
import com.passlify.gate.ui.theme.Numbers
import com.passlify.gate.ui.theme.PasslifyColors

/**
 * Who's in and who isn't, by tier.
 *
 * Reads the local manifest, so it is identical online and offline. Two things it deliberately
 * does **not** have: a refresh-from-server button (this *is* the source the scanner uses) and an
 * export. The device holds a full guest list while the event is open; there is no share sheet,
 * no copy, no CSV — by design.
 */
@Composable
fun RosterScreen(
    eventName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RosterViewModel = hiltViewModel(),
) {
    val view by viewModel.view.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }

    Column(modifier.fillMaxSize().background(PasslifyColors.Background).safeDrawingPadding()) {
        Header(eventName, onBack)
        val v = view
        if (v == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PasslifyColors.Primary)
            }
            return@Column
        }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Summary(v) }
            item {
                TierStrip(v.tiers, v, query.ticketTypeId, viewModel::onTierSelected)
                Spacer(Modifier.height(14.dp))
            }
            item {
                Segmented(query.arrival, viewModel::onArrivalFilter)
                Spacer(Modifier.height(12.dp))
                SearchField(query.search.orEmpty(), viewModel::onSearchChanged)
                Spacer(Modifier.height(10.dp))
                ListCaption(v, query)
            }
            if (v.rows.isEmpty()) {
                item { EmptyState(!query.search.isNullOrBlank() || query.ticketTypeId != null || query.arrival != ArrivalFilter.ALL) }
            } else {
                items(v.rows, key = { it.id }) { row ->
                    AttendeeRow(row)
                    HorizontalDivider(color = PasslifyColors.Border.copy(alpha = 0.6f), modifier = Modifier.padding(start = 72.dp))
                }
            }
        }
    }
}

@Composable
private fun Header(eventName: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.roster_back), tint = PasslifyColors.Text)
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.roster_title), style = MaterialTheme.typography.titleLarge, color = PasslifyColors.Text)
            Text(eventName, style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The headline: "1,284 / 1,500 checked in" — the number everyone at the door asks for. */
@Composable
private fun Summary(v: RosterView) {
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(PasslifyColors.Surface).border(1.dp, PasslifyColors.Border, RoundedCornerShape(18.dp))
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(v.totalAdmitted.grouped(), style = Numbers, fontSize = 40.sp, color = PasslifyColors.Text,
                letterSpacing = (-1).sp)
            Text(" / ${v.total.grouped()}", style = Numbers, fontWeight = FontWeight.Medium, fontSize = 20.sp,
                color = PasslifyColors.Text4, modifier = Modifier.padding(bottom = 5.dp))
            Spacer(Modifier.weight(1f))
            val pct = if (v.total > 0) v.totalAdmitted * 100 / v.total else 0
            Text("$pct%", style = Numbers, fontSize = 20.sp, color = PasslifyColors.Primary, modifier = Modifier.padding(bottom = 5.dp))
        }
        Text(stringResource(R.string.roster_checked_in), style = MaterialTheme.typography.bodyMedium, color = PasslifyColors.Text3)
        Spacer(Modifier.height(14.dp))
        Meter(if (v.total > 0) v.totalAdmitted.toFloat() / v.total else 0f, PasslifyColors.Primary, height = 8.dp)
        Spacer(Modifier.height(10.dp))
        Text((v.total - v.totalAdmitted).let { pluralStringResource(R.plurals.roster_not_arrived_count, it, it.grouped()) },
            style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text2)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Lock, null, tint = PasslifyColors.Text4, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(5.dp))
            Text(stringResource(R.string.roster_private), style = MaterialTheme.typography.bodySmall,
                color = PasslifyColors.Text4, fontSize = 11.sp)
        }
    }
    Spacer(Modifier.height(14.dp))
}

/** Per-tier cards — "VIP 131/150" is the number an organizer asks for at 21:00. */
@Composable
private fun TierStrip(tiers: List<TierCount>, v: RosterView, selected: String?, onSelect: (String?) -> Unit) {
    val palette = listOf(Color(0xFF12B8A6), PasslifyColors.Primary, PasslifyColors.Pink, Color(0xFFFFC51B), Color(0xFF3F7AE0))
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            TierCard(stringResource(R.string.roster_all_tiers), v.totalAdmitted, v.total, PasslifyColors.Text2,
                selected == null) { onSelect(null) }
        }
        // Biggest tier first: it is the one the door is mostly dealing with.
        val ordered = tiers.sortedByDescending { it.total }
        items(ordered, key = { it.ticketTypeId }) { t ->
            val color = palette[ordered.indexOf(t) % palette.size]
            TierCard(t.name, t.admitted, t.total, color, selected == t.ticketTypeId) { onSelect(t.ticketTypeId) }
        }
    }
}

@Composable
private fun TierCard(name: String, admitted: Int, total: Int, color: Color, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.width(132.dp).clip(shape)
            .background(if (selected) PasslifyColors.PrimarySoft else PasslifyColors.Surface)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) PasslifyColors.Primary else PasslifyColors.Border, shape)
            .clickable(onClick = onClick).padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(6.dp))
            Text(name, style = MaterialTheme.typography.labelMedium, color = PasslifyColors.Text2, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(admitted.grouped(), style = Numbers, fontSize = 20.sp, color = PasslifyColors.Text)
            Text(" / ${total.grouped()}", style = Numbers, fontWeight = FontWeight.Medium, fontSize = 12.sp,
                color = PasslifyColors.Text4, modifier = Modifier.padding(bottom = 3.dp))
        }
        Spacer(Modifier.height(8.dp))
        Meter(if (total > 0) admitted.toFloat() / total else 0f, color, height = 4.dp)
    }
}

@Composable
private fun Segmented(value: ArrivalFilter, onChange: (ArrivalFilter) -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(PasslifyColors.Surface).border(1.dp, PasslifyColors.Border, RoundedCornerShape(12.dp)).padding(3.dp),
    ) {
        listOf(
            ArrivalFilter.ALL to R.string.roster_filter_all,
            ArrivalFilter.IN to R.string.roster_filter_in,
            ArrivalFilter.NOT_IN to R.string.roster_filter_not_in,
        ).forEach { (filter, label) ->
            val selected = filter == value
            Box(
                Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(9.dp))
                    .background(if (selected) PasslifyColors.Raised else Color.Transparent)
                    .clickable { onChange(filter) },
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(label), style = MaterialTheme.typography.labelLarge, fontSize = 14.sp,
                    color = if (selected) PasslifyColors.Text else PasslifyColors.Text3)
            }
        }
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp))
            .background(PasslifyColors.Surface).border(1.dp, PasslifyColors.Border, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = PasslifyColors.Text3, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(stringResource(R.string.roster_search_placeholder), color = PasslifyColors.Text4,
                    style = MaterialTheme.typography.bodyLarge)
            }
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = PasslifyColors.Text),
                cursorBrush = SolidColor(PasslifyColors.Primary), modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            IconButton(onClick = { onChange("") }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Close, null, tint = PasslifyColors.Text3, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ListCaption(v: RosterView, query: RosterQuery) {
    Text(
        pluralStringResource(R.plurals.roster_showing, v.rows.size, v.rows.size.grouped()).uppercase(),
        style = MaterialTheme.typography.labelSmall, color = PasslifyColors.Text4,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
    )
}

@Composable
private fun AttendeeRow(row: RosterRow) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (row.hasArrived) {
            Initials(row.attendeeName, background = PasslifyColors.SuccessSoft, color = PasslifyColors.Success)
        } else {
            Initials(row.attendeeName, background = PasslifyColors.Raised, color = PasslifyColors.Text3)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(row.attendeeName ?: stringResource(R.string.roster_no_name), style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = if (row.attendeeName != null) PasslifyColors.Text else PasslifyColors.Text3, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(row.tierName, row.serialSuffix?.let { "…$it" }).joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3)
        }
        Column(horizontalAlignment = Alignment.End) {
            val at = row.admittedAt
            if (at != null) {
                Text(at.clock(), style = Numbers, fontSize = 15.sp, color = PasslifyColors.Success)
                row.gate?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3, maxLines = 1) }
            } else {
                Text(stringResource(R.string.roster_not_arrived), style = MaterialTheme.typography.bodySmall,
                    color = PasslifyColors.Text4)
            }
        }
    }
}

@Composable
private fun EmptyState(filtered: Boolean) {
    Text(
        stringResource(if (filtered) R.string.roster_empty_filtered else R.string.roster_empty),
        style = MaterialTheme.typography.bodyLarge, color = PasslifyColors.Text3, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(40.dp),
    )
}
