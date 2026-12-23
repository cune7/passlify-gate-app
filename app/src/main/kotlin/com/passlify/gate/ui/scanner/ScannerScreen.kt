package com.passlify.gate.ui.scanner

import android.Manifest
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.NoPhotography
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import com.passlify.gate.R
import com.passlify.gate.domain.GateEvent
import com.passlify.gate.platform.camera.CameraPreview
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.ui.DemoControls
import com.passlify.gate.ui.DemoScanOption
import com.passlify.gate.ui.clock
import com.passlify.gate.ui.components.GateMode
import com.passlify.gate.ui.components.GateStatusBar
import com.passlify.gate.ui.components.PrimaryButton
import com.passlify.gate.ui.theme.PasslifyColors
import com.passlify.gate.ui.verdict.VerdictOverlay
import com.passlify.gate.ui.verdict.copy

/**
 * The only screen that matters.
 *
 * Full-bleed camera, a reticle, a status strip, and a verdict that takes the whole screen.
 * Controls sit at the bottom where a thumb reaches one-handed — this is operated standing up,
 * often in the rain, sometimes gloved.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ScannerScreen(
    event: GateEvent,
    gate: String?,
    demo: DemoControls,
    onOpenRoster: () -> Unit,
    onOpenActivity: () -> Unit,
    onCloseEvent: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScannerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val online by viewModel.online.collectAsStateWithLifecycle()
    val sync by viewModel.syncState.collectAsStateWithLifecycle()
    val records by viewModel.records.collectAsStateWithLifecycle()
    val panelOpen by demo.panelOpen.collectAsStateWithLifecycle()
    val cameraPermission = rememberPermissionState(Manifest.permission.CAMERA)

    // The roster may have admitted or the sync settled something while we were away.
    LaunchedEffect(Unit) { viewModel.refresh() }
    // A bind that failed earlier is tried again whenever the scanner comes back (RVF-F31).
    LifecycleResumeEffect(Unit) {
        viewModel.retryCamera()
        onPauseOrDispose { }
    }

    Box(modifier = modifier.fillMaxSize().background(PasslifyColors.Background)) {
        CameraBackdrop()
        if (cameraPermission.status.isGranted) {
            if (state.cameraAvailable) {
                CameraPreview(
                    onQrDecoded = viewModel::onQrDecoded,
                    paused = state.scanningPaused,
                    torchOn = state.torchOn,
                    useFrontCamera = state.useFrontCamera,
                    onTorchAvailability = viewModel::onTorchAvailability,
                    onCameraAvailability = viewModel::onCameraAvailability,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Reticle(
                state.checking, state.cameraAvailable,
                // Tapping the no-camera hint binds again (RVF-F31).
                Modifier.align(Alignment.Center).offset(y = (-36).dp)
                    .then(if (state.cameraAvailable) Modifier else Modifier.clickable(onClick = viewModel::retryCamera)),
            )
        } else {
            CameraPermissionPrompt(
                showRationale = cameraPermission.status.shouldShowRationale,
                onGrant = { cameraPermission.launchPermissionRequest() },
                modifier = Modifier.align(Alignment.Center),
            )
        }

        GateStatusBar(
            mode = when {
                state.total == 0 -> GateMode.DEGRADED
                online -> GateMode.ONLINE
                else -> GateMode.OFFLINE
            },
            eventName = event.name,
            gate = gate,
            admitted = state.admitted,
            total = state.total,
            queued = sync.pending,
            conflicts = sync.conflicts,
            syncing = sync.syncing,
            onOpenRoster = onOpenRoster,
            onOpenActivity = onOpenActivity,
            onCloseEvent = onCloseEvent,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                .padding(horizontal = 16.dp).padding(bottom = 12.dp),
        ) {
            records.firstOrNull()?.let { LastScan(it, onOpenActivity) }
            Spacer(Modifier.height(12.dp))
            ScannerControls(
                torchOn = state.torchOn,
                torchAvailable = state.torchAvailable,
                demoEnabled = demo.enabled,
                demoLabel = if (demo.demoMode) R.string.scanner_demo else R.string.scanner_debug,
                demoOpen = panelOpen,
                onToggleTorch = viewModel::toggleTorch,
                onFlipCamera = viewModel::flipCamera,
                onToggleDemo = { demo.panelOpen.value = !panelOpen },
            )
            if (demo.enabled && panelOpen) {
                Spacer(Modifier.height(12.dp))
                DemoPanel(demo, online, onScan = viewModel::onQrDecoded)
            }
        }

        if (state.verdict != null || state.needsServer || state.failed) {
            VerdictOverlay(
                verdict = state.verdict,
                needsServer = state.needsServer,
                failed = state.failed,
                held = state.held,
                online = online,
                onHold = viewModel::holdVerdict,
                onDismiss = viewModel::dismissVerdict,
            )
        }
    }
}

/** What shows when there's no camera image yet (or no camera at all): a calm navy vignette. */
@Composable
private fun CameraBackdrop() {
    Box(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(
                listOf(PasslifyColors.Raised, PasslifyColors.Background),
                radius = 1400f,
            ),
        ),
    )
}

/**
 * Corner brackets, not a closed box — a full rectangle fights the camera image. Drawn in the
 * dark-theme primary; it turns into a spinner ring while the server is being asked.
 */
@Composable
private fun Reticle(checking: Boolean, cameraAvailable: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.size(RETICLE), contentAlignment = Alignment.Center) {
        val color = PasslifyColors.Primary
        Canvas(Modifier.size(RETICLE)) {
            val stroke = 4.dp.toPx()
            val arm = size.minDimension * 0.18f
            val inset = stroke / 2f
            val right = size.width - inset
            val bottom = size.height - inset
            fun bracket(x: Float, y: Float, dx: Float, dy: Float) {
                drawLine(color, Offset(x, y), Offset(x + dx, y), stroke, StrokeCap.Round)
                drawLine(color, Offset(x, y), Offset(x, y + dy), stroke, StrokeCap.Round)
            }
            bracket(inset, inset, arm, arm)
            bracket(right, inset, -arm, arm)
            bracket(inset, bottom, arm, -arm)
            bracket(right, bottom, -arm, -arm)
        }
        when {
            checking -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = PasslifyColors.Primary, strokeWidth = 3.dp, modifier = Modifier.size(40.dp))
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.scanner_checking), color = PasslifyColors.Text2,
                    style = MaterialTheme.typography.labelLarge)
            }
            !cameraAvailable -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.QrCodeScanner, null, tint = PasslifyColors.Primary.copy(alpha = 0.55f),
                    modifier = Modifier.size(72.dp))
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.scanner_hint), color = PasslifyColors.Text3,
                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 36.dp))
            }
        }
    }
}

private val RETICLE = 264.dp

/** The previous scan, one line — so the operator can glance back without leaving the camera. */
@Composable
private fun LastScan(record: ScanRecord, onClick: () -> Unit) {
    val (tint, icon) = record.toneAndIcon()
    val title = record.attendeeName ?: record.reason?.let { stringResource(it.copy().headline) }
        ?: stringResource(if (record.kind == ScanRecord.Kind.FAILED) R.string.scan_failed_title else R.string.needs_server_title)
    val sub = listOfNotNull(
        if (record.attendeeName != null) record.reason?.let { stringResource(it.copy().headline) } ?: record.tierName else null,
        record.at.clock(),
    ).joinToString("  ·  ")

    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(PasslifyColors.Surface.copy(alpha = 0.94f))
            .border(1.dp, PasslifyColors.Border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.scanner_last_scan).uppercase(), style = MaterialTheme.typography.labelSmall,
                color = PasslifyColors.Text4)
            Text(title, style = MaterialTheme.typography.titleSmall, color = PasslifyColors.Text, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
        Text(sub, style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3, maxLines = 1)
    }
}

/** Colour + icon for a log row; shared with the activity screen. */
fun ScanRecord.toneAndIcon(): Pair<Color, ImageVector> = when (kind) {
    ScanRecord.Kind.ADMITTED -> PasslifyColors.Success to Icons.Rounded.Check
    ScanRecord.Kind.ADMITTED_OFFLINE -> PasslifyColors.Warning to Icons.Rounded.CloudOff
    ScanRecord.Kind.REFUSED -> PasslifyColors.Danger to Icons.Rounded.Close
    ScanRecord.Kind.CANT_VERIFY -> PasslifyColors.Text3 to Icons.AutoMirrored.Rounded.HelpOutline
    ScanRecord.Kind.FAILED -> PasslifyColors.Warning to Icons.Rounded.Refresh
}

@Composable
private fun ScannerControls(
    torchOn: Boolean,
    torchAvailable: Boolean,
    demoEnabled: Boolean,
    @androidx.annotation.StringRes demoLabel: Int,
    demoOpen: Boolean,
    onToggleTorch: () -> Unit,
    onFlipCamera: () -> Unit,
    onToggleDemo: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        CircleControl(
            icon = if (torchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
            description = stringResource(if (torchOn) R.string.scanner_torch_off else R.string.scanner_torch_on),
            active = torchOn,
            enabled = torchAvailable,
            onClick = onToggleTorch,
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (demoEnabled) {
                Row(
                    Modifier.clip(CircleShape).background(PasslifyColors.Surface.copy(alpha = 0.94f))
                        .border(1.dp, PasslifyColors.BorderStrong, CircleShape)
                        .clickable(onClick = onToggleDemo).padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(if (demoOpen) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.Science, null,
                        tint = PasslifyColors.PrimarySoftFg, modifier = Modifier.size(17.dp))
                    Text(stringResource(demoLabel), color = PasslifyColors.PrimarySoftFg,
                        style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Text(stringResource(R.string.scanner_hint), style = MaterialTheme.typography.bodySmall,
                    color = PasslifyColors.Text3, textAlign = TextAlign.Center)
            }
        }
        CircleControl(Icons.Rounded.Cameraswitch, stringResource(R.string.scanner_flip_camera), active = false,
            onClick = onFlipCamera)
    }
}

/** 56dp — comfortably past the 48dp minimum target, because this is used one-handed. */
@Composable
private fun CircleControl(icon: ImageVector, description: String, active: Boolean, onClick: () -> Unit, enabled: Boolean = true) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(56.dp).border(1.dp, PasslifyColors.Border, CircleShape),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (active) PasslifyColors.Primary else PasslifyColors.Surface.copy(alpha = 0.94f),
            contentColor = if (active) PasslifyColors.OnPrimary else PasslifyColors.Text,
            disabledContainerColor = PasslifyColors.Surface.copy(alpha = 0.7f),
            disabledContentColor = PasslifyColors.Text4,
        ),
    ) { Icon(icon, contentDescription = description) }
}

/** ⚠️ Debug builds only: scan without a ticket, and flip the network. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DemoPanel(demo: DemoControls, online: Boolean, onScan: (String) -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(PasslifyColors.Surface.copy(alpha = 0.97f))
            .border(1.dp, PasslifyColors.Border, RoundedCornerShape(18.dp)).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(if (demo.demoMode) R.string.scanner_demo_title else R.string.scanner_debug_title), style = MaterialTheme.typography.titleSmall,
                color = PasslifyColors.Text, modifier = Modifier.weight(1f))
            if (demo.demoMode) NetworkToggle(online, demo::setOnline)
        }
        Spacer(Modifier.height(10.dp))
        ManualEntry(onScan)
        if (demo.scanOptions.isNotEmpty()) Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            demo.scanOptions.forEach { option ->
                val tint = when (option.tone) {
                    DemoScanOption.Tone.ADMIT -> PasslifyColors.Success
                    DemoScanOption.Tone.REFUSE -> PasslifyColors.Danger
                    DemoScanOption.Tone.PROBLEM -> PasslifyColors.Text3
                }
                Row(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(PasslifyColors.Raised)
                        .clickable { onScan(option.produce()) }.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(tint))
                    Text(stringResource(option.label), style = MaterialTheme.typography.labelMedium, color = PasslifyColors.Text2)
                }
            }
        }
    }
}

/** Debug: paste a real ticket's QR token — the emulator has no ticket to point a camera at. */
@Composable
private fun ManualEntry(onScan: (String) -> Unit) {
    var raw by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(PasslifyColors.Raised).padding(10.dp),
        ) {
            if (raw.isEmpty()) {
                Text(stringResource(R.string.scanner_debug_manual), style = MaterialTheme.typography.labelMedium, color = PasslifyColors.Text4)
            }
            BasicTextField(
                value = raw, onValueChange = { raw = it }, singleLine = true,
                textStyle = MaterialTheme.typography.labelMedium.copy(color = PasslifyColors.Text),
                cursorBrush = SolidColor(PasslifyColors.Primary), modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(R.string.scanner_debug_scan), style = MaterialTheme.typography.labelLarge, color = PasslifyColors.PrimarySoftFg,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = raw.isNotBlank()) {
                onScan(raw.trim())
                raw = ""
            }.padding(10.dp),
        )
    }
}

@Composable
private fun NetworkToggle(online: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.clip(CircleShape).background(PasslifyColors.Background).padding(3.dp)) {
        listOf(true to R.string.status_online, false to R.string.status_offline).forEach { (value, label) ->
            val selected = online == value
            val tint = if (value) PasslifyColors.Success else PasslifyColors.Warning
            Row(
                Modifier.clip(CircleShape).background(if (selected) tint.copy(alpha = 0.18f) else Color.Transparent)
                    .clickable { onChange(value) }.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(if (value) Icons.Rounded.Sensors else Icons.Rounded.CloudOff, null,
                    tint = if (selected) tint else PasslifyColors.Text4, modifier = Modifier.size(14.dp))
                Text(stringResource(label), style = MaterialTheme.typography.labelMedium,
                    color = if (selected) tint else PasslifyColors.Text4)
            }
        }
    }
}

@Composable
private fun CameraPermissionPrompt(showRationale: Boolean, onGrant: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(88.dp).clip(CircleShape).background(PasslifyColors.PrimarySoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.NoPhotography, null, tint = PasslifyColors.PrimarySoftFg, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.camera_permission_title), style = MaterialTheme.typography.headlineSmall,
            color = PasslifyColors.Text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(if (showRationale) R.string.camera_permission_denied else R.string.camera_permission_body),
            style = MaterialTheme.typography.bodyMedium, color = PasslifyColors.Text3, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        PrimaryButton(stringResource(R.string.camera_permission_grant), onGrant)
    }
}
