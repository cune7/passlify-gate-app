package com.passlify.gate.ui.scanner

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import com.passlify.gate.R
import com.passlify.gate.domain.GateEvent
import com.passlify.gate.platform.camera.CameraPreview
import com.passlify.gate.ui.components.GateMode
import com.passlify.gate.ui.components.GateStatusBar
import com.passlify.gate.ui.theme.PasslifyColors
import com.passlify.gate.ui.verdict.VerdictOverlay

/**
 * The only screen that matters.
 *
 * Full-bleed camera, a reticle, a status strip, and a verdict that takes the whole screen.
 * Controls sit in the bottom corners where a thumb reaches one-handed — this is operated
 * standing up, often in the rain, sometimes gloved.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ScannerScreen(
    event: GateEvent,
    gate: String?,
    onOpenRoster: () -> Unit,
    onCloseEvent: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScannerViewModel = hiltViewModel(),
    /** GATE-T1 only: feeds a demo token through the real pipeline. */
    demoTokens: List<String> = emptyList(),
) {
    var confirmingClose by rememberSaveable { mutableStateOf(false) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val cameraPermission = rememberPermissionState(Manifest.permission.CAMERA)

    Box(modifier = modifier.fillMaxSize().background(PasslifyColors.Black)) {
        if (cameraPermission.status.isGranted) {
            CameraPreview(
                onQrDecoded = viewModel::onQrDecoded,
                paused = state.scanningPaused,
                torchOn = state.torchOn,
                useFrontCamera = state.useFrontCamera,
                onTorchAvailability = viewModel::onTorchAvailability,
                modifier = Modifier.fillMaxSize(),
            )
            Reticle(Modifier.align(Alignment.Center))
        } else {
            CameraPermissionPrompt(
                showRationale = cameraPermission.status.shouldShowRationale,
                onGrant = { cameraPermission.launchPermissionRequest() },
                modifier = Modifier.align(Alignment.Center),
            )
        }

        GateStatusBar(
            // P0 has no network layer yet, so the mode is honestly DEGRADED.
            mode = GateMode.DEGRADED,
            eventName = listOfNotNull(event.name, gate).joinToString(" · "),
            admitted = state.admitted,
            total = event.ticketsIssued,
            queued = 0,
            onOpenRoster = onOpenRoster,
            onCloseEvent = { confirmingClose = true },
            modifier = Modifier.align(Alignment.TopCenter),
        )

        ScannerControls(
            torchOn = state.torchOn,
            torchAvailable = state.torchAvailable,
            onToggleTorch = viewModel::toggleTorch,
            onFlipCamera = viewModel::flipCamera,
            debugTokens = demoTokens,
            onDebugScan = viewModel::onQrDecoded,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        if (confirmingClose) {
            CloseEventDialog(
                onConfirm = { confirmingClose = false; onCloseEvent() },
                onDismiss = { confirmingClose = false },
            )
        }

        if (state.scanningPaused) {
            VerdictOverlay(
                verdict = state.verdict,
                needsServer = state.needsServer,
                failed = state.failed,
                held = state.held,
                onHold = viewModel::holdVerdict,
                onDismiss = viewModel::dismissVerdict,
            )
        }
    }
}

/**
 * Corner brackets, not a closed box — a full rectangle fights the camera image and makes the
 * frame harder to aim at, not easier. Drawn rather than bordered so only the corners show.
 */
@Composable
private fun Reticle(modifier: Modifier = Modifier) {
    val color = PasslifyColors.Violet.copy(alpha = 0.6f)

    Canvas(modifier = modifier.size(RETICLE_SIZE)) {
        val stroke = 3.dp.toPx()
        val arm = size.minDimension * 0.22f
        val inset = stroke / 2f
        val right = size.width - inset
        val bottom = size.height - inset

        fun bracket(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(color, Offset(x, y), Offset(x + dx, y), stroke, StrokeCap.Round)
            drawLine(color, Offset(x, y), Offset(x, y + dy), stroke, StrokeCap.Round)
        }

        bracket(inset, inset, arm, arm)            // top-left
        bracket(right, inset, -arm, arm)           // top-right
        bracket(inset, bottom, arm, -arm)          // bottom-left
        bracket(right, bottom, -arm, -arm)         // bottom-right
    }
}

private val RETICLE_SIZE = 260.dp

@Composable
private fun ScannerControls(
    torchOn: Boolean,
    torchAvailable: Boolean,
    onToggleTorch: () -> Unit,
    onFlipCamera: () -> Unit,
    debugTokens: List<String>,
    onDebugScan: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp)) {
        if (debugTokens.isNotEmpty()) {
            DebugScanRow(debugTokens, onDebugScan)
            Spacer(Modifier.height(12.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (torchAvailable) {
                CircleControl(
                    icon = if (torchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                    description = stringResource(
                        if (torchOn) R.string.scanner_torch_off else R.string.scanner_torch_on,
                    ),
                    active = torchOn,
                    onClick = onToggleTorch,
                )
            } else {
                Spacer(Modifier.size(56.dp))
            }

            Text(
                text = stringResource(R.string.scanner_hint),
                style = MaterialTheme.typography.labelMedium,
                color = PasslifyColors.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            )

            CircleControl(
                icon = Icons.Default.Cameraswitch,
                description = stringResource(R.string.scanner_flip_camera),
                active = false,
                onClick = onFlipCamera,
            )
        }
    }
}

/** 56dp — comfortably past the 48dp minimum target, because this is used one-handed. */
@Composable
private fun CircleControl(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(56.dp),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (active) PasslifyColors.Violet else PasslifyColors.Surface.copy(alpha = 0.9f),
            contentColor = if (active) PasslifyColors.Black else PasslifyColors.OnDark,
        ),
    ) {
        Icon(imageVector = icon, contentDescription = description)
    }
}

/** ⚠️ GATE-T1 only. Removed once a real event and manifest exist (P0c/P2). */
@Composable
private fun DebugScanRow(tokens: List<String>, onScan: (String) -> Unit) {
    Column {
        Text(
            text = stringResource(R.string.scanner_simulate),
            style = MaterialTheme.typography.labelMedium,
            color = PasslifyColors.Muted,
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tokens.forEachIndexed { index, token ->
                Button(
                    onClick = { onScan(token) },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = PasslifyColors.Elevated,
                        contentColor = PasslifyColors.OnDark,
                    ),
                ) { Text("#${index + 1}") }
            }
        }
    }
}

@Composable
private fun CameraPermissionPrompt(
    showRationale: Boolean,
    onGrant: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Default.QrCodeScanner,
            contentDescription = null,
            tint = PasslifyColors.Violet,
            modifier = Modifier.size(64.dp),
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.camera_permission_title),
            style = MaterialTheme.typography.titleLarge,
            color = PasslifyColors.OnDark,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(
                if (showRationale) R.string.camera_permission_denied else R.string.camera_permission_body,
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = PasslifyColors.Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onGrant) { Text(stringResource(R.string.camera_permission_grant)) }
    }
}

/**
 * Closing an event deletes the roster and the manifest from the device — that is the whole
 * privacy model (lifetime, not scope), so it is the one destructive action in the app and it
 * asks first. In P3 it also refuses while unsynced scans remain.
 */
@Composable
private fun CloseEventDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.close_event_title)) },
        text = { Text(stringResource(R.string.close_event_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.close_event_confirm), color = PasslifyColors.Denied)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close_event_cancel)) }
        },
        containerColor = PasslifyColors.Surface,
        titleContentColor = PasslifyColors.OnDark,
        textContentColor = PasslifyColors.Muted,
    )
}
