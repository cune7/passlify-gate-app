package com.passlify.gate.ui.activity

import androidx.compose.foundation.background
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.scan.SyncState
import com.passlify.gate.scan.SyncStatus
import com.passlify.gate.ui.ActivityTab
import com.passlify.gate.ui.ago
import com.passlify.gate.ui.clock
import com.passlify.gate.ui.clockSeconds
import com.passlify.gate.ui.components.Eyebrow
import com.passlify.gate.ui.components.PrimaryButton
import com.passlify.gate.ui.components.StatusPill
import com.passlify.gate.ui.scanner.toneAndIcon
import com.passlify.gate.ui.theme.Numbers
import com.passlify.gate.ui.theme.PasslifyColors
import com.passlify.gate.ui.verdict.copy

/**
 * This phone's scans (§9.9 — the native app persists the log and shows the last 50) and its sync
 * queue with conflicts (§7.3). Conflicts are surfaced plainly; hiding them would be worse than
 * the problem.
 */
@Composable
fun ActivityScreen(
    eventId: String,
    gate: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ActivityViewModel = hiltViewModel(),
) {
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val records by viewModel.records.collectAsStateWithLifecycle()
    val sync by viewModel.syncState.collectAsStateWithLifecycle()
    val online by viewModel.online.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()

    Column(modifier.fillMaxSize().background(PasslifyColors.Background).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.roster_back), tint = PasslifyColors.Text)
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.activity_title), style = MaterialTheme.typography.titleLarge, color = PasslifyColors.Text)
                Text(stringResource(R.string.activity_this_device, gate ?: "—"), style = MaterialTheme.typography.bodySmall,
                    color = PasslifyColors.Text3)
            }
        }
        Tabs(tab, sync) { viewModel.tab.value = it }
        when (tab) {
            ActivityTab.SCANS -> ScansTab(records, filter) { viewModel.filter.value = it }
            ActivityTab.SYNC -> SyncTab(records, sync, online, viewModel::syncNow)
            ActivityTab.SERVER -> {
                val server by viewModel.server.collectAsStateWithLifecycle()
                LaunchedEffect(eventId) { viewModel.loadServer(eventId, gate) }
                ServerTab(server) { viewModel.loadServer(eventId, gate) }
            }
        }
    }
}

@Composable
private fun Tabs(tab: ActivityTab, sync: SyncState, onChange: (ActivityTab) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        listOf(
            ActivityTab.SCANS to R.string.activity_tab_scans,
            ActivityTab.SYNC to R.string.activity_tab_sync,
            ActivityTab.SERVER to R.string.activity_tab_server,
        ).forEach { (t, label) ->
            val selected = t == tab
            Column(Modifier.weight(1f).clickable { onChange(t) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(label), style = MaterialTheme.typography.labelLarge,
                        color = if (selected) PasslifyColors.Text else PasslifyColors.Text3)
                    if (t == ActivityTab.SYNC && (sync.pending > 0 || sync.conflicts > 0)) {
                        Spacer(Modifier.width(8.dp))
                        val (n, c) = if (sync.conflicts > 0 && sync.pending == 0) sync.conflicts to PasslifyColors.Danger
                        else sync.pending to PasslifyColors.Warning
                        Box(Modifier.clip(CircleShape).background(c.copy(alpha = 0.18f)).padding(horizontal = 7.dp, vertical = 1.dp)) {
                            Text("$n", style = Numbers, fontSize = 12.sp, color = c)
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(2.dp).background(if (selected) PasslifyColors.Primary else PasslifyColors.Border))
            }
        }
    }
}

@Composable
private fun ScansTab(records: List<ScanRecord>, filter: LogFilter, onFilter: (LogFilter) -> Unit) {
    val shown = records.filter(filter::matches).take(MAX_SHOWN)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            val admitted = records.count(LogFilter.ADMITTED::matches)
            val refused = records.count(LogFilter.REFUSED::matches)
            val problems = records.count(LogFilter.PROBLEMS::matches)
            LazyRow(contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { FilterChip(stringResource(R.string.activity_filter_all), records.size, PasslifyColors.Text2, filter == LogFilter.ALL) { onFilter(LogFilter.ALL) } }
                item { FilterChip(stringResource(R.string.activity_filter_admitted), admitted, PasslifyColors.Success, filter == LogFilter.ADMITTED) { onFilter(LogFilter.ADMITTED) } }
                item { FilterChip(stringResource(R.string.activity_filter_refused), refused, PasslifyColors.Danger, filter == LogFilter.REFUSED) { onFilter(LogFilter.REFUSED) } }
                item { FilterChip(stringResource(R.string.activity_filter_problems), problems, PasslifyColors.Warning, filter == LogFilter.PROBLEMS) { onFilter(LogFilter.PROBLEMS) } }
            }
        }
        if (shown.isEmpty()) {
            item {
                Text(stringResource(R.string.activity_empty), color = PasslifyColors.Text3, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(40.dp))
            }
        }
        items(shown, key = { it.id }) { r ->
            LogRow(r)
            HorizontalDivider(color = PasslifyColors.Border.copy(alpha = 0.6f), modifier = Modifier.padding(start = 68.dp))
        }
    }
}

/**
 * What the server recorded from this phone (`GET /events/{id}/scans`, DEP-028) — the check that a
 * synced admission really landed, and the only view of this device's log that survives a wipe of
 * the phone. Loaded on open, never cached.
 */
@Composable
private fun ServerTab(state: ServerLog, onRetry: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Text(stringResource(R.string.activity_server_note), style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3,
                modifier = Modifier.padding(16.dp))
        }
        when (state) {
            ServerLog.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PasslifyColors.Primary)
                }
            }
            is ServerLog.Failed -> item {
                Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.activity_server_error), color = PasslifyColors.Text3, textAlign = TextAlign.Center)
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.gate_setup_retry), color = PasslifyColors.PrimarySoftFg) }
                }
            }
            is ServerLog.Loaded -> {
                if (state.rows.isEmpty()) item {
                    Text(stringResource(R.string.activity_server_empty), color = PasslifyColors.Text3, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(40.dp))
                }
                items(state.rows, key = { it.id }) { r ->
                    LogRow(r)
                    HorizontalDivider(color = PasslifyColors.Border.copy(alpha = 0.6f), modifier = Modifier.padding(start = 68.dp))
                }
            }
        }
    }
}

@Composable
private fun FilterChip(label: String, count: Int, dot: Color, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier.clip(shape).background(if (selected) PasslifyColors.PrimarySoft else PasslifyColors.Surface)
            .border(1.dp, if (selected) PasslifyColors.Primary else PasslifyColors.Border, shape)
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) PasslifyColors.PrimarySoftFg else PasslifyColors.Text2)
        Text("$count", style = Numbers, fontSize = 12.sp, color = PasslifyColors.Text4)
    }
}

@Composable
private fun LogRow(r: ScanRecord) {
    val (tint, icon) = r.toneAndIcon()
    val reason = r.reason?.copy()
    val title = r.attendeeName ?: reason?.let { stringResource(it.headline) }
        ?: stringResource(if (r.kind == ScanRecord.Kind.FAILED) R.string.scan_failed_title else R.string.needs_server_title)
    val subtitle = when {
        r.reason == com.passlify.gate.domain.DenyReason.ALREADY_USED && r.firstUsedAt != null ->
            r.firstGate?.let { stringResource(R.string.activity_already_used_at, stringResource(reason!!.headline), r.firstUsedAt.clock(), it) }
                ?: stringResource(R.string.activity_already_used_no_gate, stringResource(reason!!.headline), r.firstUsedAt.clock())
        r.attendeeName != null && reason != null -> stringResource(reason.headline)
        reason != null -> stringResource(reason.detail)
        r.kind == ScanRecord.Kind.FAILED -> stringResource(R.string.scan_failed_detail)
        r.kind == ScanRecord.Kind.CANT_VERIFY -> stringResource(R.string.activity_cant_verify_detail)
        else -> listOfNotNull(r.tierName, r.serialSuffix?.let { "…$it" }).joinToString("  ·  ")
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(tint.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = PasslifyColors.Text, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(r.at.clock(), style = Numbers, fontSize = 14.sp, color = PasslifyColors.Text2)
            when (r.sync) {
                SyncStatus.PENDING -> SyncTag(stringResource(R.string.activity_pending), PasslifyColors.Warning)
                SyncStatus.CONFLICT -> SyncTag(stringResource(R.string.activity_conflict), PasslifyColors.Danger)
                SyncStatus.SYNCED -> SyncTag(stringResource(R.string.activity_synced), PasslifyColors.Text3)
                SyncStatus.NOT_QUEUED -> Unit
            }
        }
    }
}

@Composable
private fun SyncTag(text: String, color: Color) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = color, letterSpacing = 0.sp, fontSize = 11.sp)
}

@Composable
private fun SyncTab(records: List<ScanRecord>, sync: SyncState, online: Boolean, onSyncNow: () -> Unit) {
    val pending = records.filter { it.sync == SyncStatus.PENDING }
    val conflicts = records.filter { it.sync == SyncStatus.CONFLICT }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { SyncStatusCard(sync, online, onSyncNow) }
        item {
            Column {
                Eyebrow(stringResource(R.string.sync_conflicts_title))
                Spacer(Modifier.height(8.dp))
                if (conflicts.isEmpty()) {
                    Text(stringResource(R.string.sync_conflict_none), style = MaterialTheme.typography.bodyMedium, color = PasslifyColors.Text3)
                } else {
                    Text(
                        pluralStringResource(R.plurals.sync_conflicts_summary, conflicts.size, conflicts.size),
                        style = MaterialTheme.typography.titleMedium, color = PasslifyColors.Text,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.sync_conflicts_body), style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3)
                }
            }
        }
        items(conflicts, key = { "c" + it.id }) { ConflictCard(it) }
        if (pending.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Eyebrow("${stringResource(R.string.sync_queue_title)} · ${pending.size}")
            }
            item {
                Column(Modifier.clip(RoundedCornerShape(16.dp)).background(PasslifyColors.Surface)
                    .border(1.dp, PasslifyColors.Border, RoundedCornerShape(16.dp))) {
                    pending.forEachIndexed { i, r ->
                        if (i > 0) HorizontalDivider(color = PasslifyColors.Border.copy(alpha = 0.6f))
                        LogRow(r)
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncStatusCard(sync: SyncState, online: Boolean, onSyncNow: () -> Unit) {
    val tint = if (online) PasslifyColors.Success else PasslifyColors.Warning
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(PasslifyColors.Surface)
        .border(1.dp, PasslifyColors.Border, RoundedCornerShape(18.dp)).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(tint.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                Icon(
                    when { sync.syncing -> Icons.Rounded.CloudSync; online -> Icons.Rounded.Sensors; else -> Icons.Rounded.CloudOff },
                    null, tint = tint, modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(if (online) R.string.sync_online_title else R.string.sync_offline_title),
                    style = MaterialTheme.typography.titleMedium, color = PasslifyColors.Text)
                sync.lastSyncedAt?.let {
                    Text(stringResource(R.string.sync_last, "${it.clock()} · ${it.ago()}"), style = MaterialTheme.typography.bodySmall,
                        color = PasslifyColors.Text3)
                }
            }
            StatusPill(stringResource(if (online) R.string.status_online else R.string.status_offline), tint, dot = true)
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${sync.pending}", style = Numbers, fontSize = 34.sp,
                color = if (sync.pending > 0) PasslifyColors.Warning else PasslifyColors.Text)
            Spacer(Modifier.width(10.dp))
            Text(
                if (sync.pending > 0) pluralStringResource(R.plurals.sync_pending_label, sync.pending)
                else stringResource(R.string.sync_none_pending),
                style = MaterialTheme.typography.bodyMedium, color = PasslifyColors.Text2, modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        if (!online) {
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.sync_offline_hint), style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3)
        }
        Spacer(Modifier.height(14.dp))
        PrimaryButton(
            text = stringResource(if (sync.syncing) R.string.sync_syncing else R.string.sync_now),
            onClick = onSyncNow,
            enabled = online && sync.pending > 0,
            loading = sync.syncing,
            icon = Icons.Rounded.Sync,
        )
    }
}

@Composable
private fun ConflictCard(r: ScanRecord) {
    val c = r.conflict
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(PasslifyColors.Surface)
        .border(1.dp, PasslifyColors.Danger.copy(alpha = 0.45f), RoundedCornerShape(16.dp)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.CallSplit, null, tint = PasslifyColors.Danger, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(r.attendeeName ?: "—", style = MaterialTheme.typography.titleMedium, color = PasslifyColors.Text)
                Text(listOfNotNull(r.tierName, r.serialSuffix?.let { "…$it" }).joinToString("  ·  "),
                    style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3)
            }
            StatusPill(stringResource(R.string.activity_conflict), PasslifyColors.Danger)
        }
        Spacer(Modifier.height(14.dp))
        if (c != null) {
            ConflictLine(stringResource(R.string.sync_conflict_first), c.winnerAt.clockSeconds(), c.winnerGate, PasslifyColors.Success, Icons.Rounded.CloudDone)
            Spacer(Modifier.height(8.dp))
        }
        ConflictLine(stringResource(R.string.sync_conflict_this_phone), r.at.clockSeconds(), r.gate, PasslifyColors.Warning, Icons.Rounded.CloudOff,
            note = stringResource(com.passlify.gate.R.string.deny_already_used))
    }
}

@Composable
private fun ConflictLine(label: String, time: String, gate: String?, tint: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, note: String? = null) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(PasslifyColors.Raised).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = PasslifyColors.Text2)
            Text(listOfNotNull(gate, note).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3)
        }
        Text(time, style = Numbers, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PasslifyColors.Text)
    }
}

private const val MAX_SHOWN = 50
