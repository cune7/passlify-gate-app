package com.passlify.gate.ui.code

import android.Manifest
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.passlify.gate.BuildConfig
import com.passlify.gate.R
import com.passlify.gate.domain.GateCode
import com.passlify.gate.domain.GateCodeValidation
import com.passlify.gate.domain.RedeemError
import com.passlify.gate.domain.ScannedGateCode
import com.passlify.gate.platform.camera.CameraPreview
import com.passlify.gate.ui.DemoControls
import com.passlify.gate.ui.clock
import com.passlify.gate.ui.components.PasslifyLogo
import com.passlify.gate.ui.components.PrimaryButton
import com.passlify.gate.ui.components.SecondaryButton
import com.passlify.gate.ui.day
import com.passlify.gate.ui.theme.Mono
import com.passlify.gate.ui.theme.PasslifyColors

/**
 * The way in: one gate code, typed or scanned. No sign-in, no list, no browsing.
 *
 * The organizer generates a code per door in admin; the first phone to redeem it is bound to it for
 * good. The field is deliberately forgiving (see [GateCode]) — lowercase, spaces, dashes, `O`/`0`
 * and `I`/`l` all resolve — because every one of those is what a real person types off a printed
 * sheet in bad light. Every contract error has its own message: "already used" and "revoked" mean
 * different phone calls to the organizer.
 *
 * This is the first thing anyone sees, so it carries the brand glow the old sign-in screen had.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GateCodeScreen(
    demo: DemoControls,
    modifier: Modifier = Modifier,
    viewModel: GateCodeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val prefill by demo.prefillCode.collectAsStateWithLifecycle()
    var scanning by rememberSaveable { mutableStateOf(false) }
    var serverSettings by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(prefill) {
        prefill?.let {
            viewModel.onCodeChanged(it.code)
            if (it.submit) viewModel.submit()
            demo.prefillCode.value = null
        }
    }

    Box(modifier.fillMaxSize().background(PasslifyColors.Background)) {
        Box(
            Modifier.fillMaxWidth().height(420.dp).background(
                Brush.radialGradient(
                    listOf(PasslifyColors.Violet.copy(alpha = 0.34f), PasslifyColors.Pink.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(900f, 120f), radius = 820f,
                ),
            ),
        )
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                // Long-press the logo: the debug Server settings. Nothing happens in release.
                Box(
                    Modifier.combinedClickable(
                        onClick = {},
                        onLongClick = { if (demo.serverSettings != null) serverSettings = true },
                    ),
                ) { PasslifyLogo(height = 26.dp) }
                Spacer(Modifier.weight(1f))
                if (demo.serverSettings != null) ServerChip(viewModel, demo.demoMode) { serverSettings = true }
            }

            Spacer(Modifier.height(48.dp))
            Box(
                Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(PasslifyColors.PrimarySoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Key, null, tint = PasslifyColors.PrimarySoftFg, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.code_title), style = MaterialTheme.typography.displaySmall, color = PasslifyColors.Text)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.code_body), style = MaterialTheme.typography.bodyLarge, color = PasslifyColors.Text3)
            Spacer(Modifier.height(24.dp))

            CodeField(state, viewModel::onCodeChanged, viewModel::submit)
            // The error panel replaces the helper: "looks right" under "code not recognised" is a
            // contradiction the operator would have to resolve.
            state.error?.let {
                Spacer(Modifier.height(14.dp))
                ErrorPanel(it)
            } ?: run {
                Spacer(Modifier.height(10.dp))
                HelperText(state)
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(stringResource(R.string.code_redeem), viewModel::submit, enabled = state.canSubmit, loading = state.loading)
            Spacer(Modifier.height(10.dp))
            SecondaryButton(
                stringResource(R.string.code_scan_qr), { scanning = true }, Modifier.fillMaxWidth(),
                enabled = !state.loading, icon = Icons.Rounded.QrCodeScanner,
            )

            Spacer(Modifier.height(36.dp))

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(PasslifyColors.Surface)
                    .border(1.dp, PasslifyColors.Border, RoundedCornerShape(12.dp)).padding(12.dp),
            ) {
                Icon(Icons.Rounded.Info, null, tint = PasslifyColors.Info, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.code_where), style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3)
            }
            Spacer(Modifier.height(12.dp))
            DeviceNameField(viewModel)
            demo.demoCode?.let { code ->
                TextButton(onClick = { viewModel.onCodeChanged(code) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(stringResource(R.string.code_use_demo), color = PasslifyColors.PrimarySoftFg, style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (scanning) {
        CodeScannerDialog(
            onCode = { raw ->
                scanning = false
                viewModel.onCodeScanned(raw)
            },
            onDismiss = { scanning = false },
        )
    }
    if (serverSettings) demo.serverSettings?.invoke { serverSettings = false }
}

/**
 * How this phone will appear in the organizer's device list. Prefilled from the phone itself; the
 * operator can type a clearer one ("Ulaz A – Marko"). Sent with the next code redeemed.
 */
@Composable
private fun DeviceNameField(viewModel: GateCodeViewModel) {
    var name by rememberSaveable { mutableStateOf(viewModel.identity.customName) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(PasslifyColors.Surface)
            .border(1.dp, PasslifyColors.Border, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Smartphone, null, tint = PasslifyColors.Text3, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.code_device_name), style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3)
            Box {
                if (name.isEmpty()) {
                    Text(viewModel.identity.automaticName, style = MaterialTheme.typography.bodyLarge, color = PasslifyColors.Text2, maxLines = 1)
                }
                BasicTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(com.passlify.gate.domain.DeviceName.MAX_LENGTH)
                        viewModel.identity.setDeviceName(name)
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = PasslifyColors.Text),
                    cursorBrush = SolidColor(PasslifyColors.Primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Debug builds: where this build is pointed, always visible, so nobody tests against the wrong box. */
@Composable
private fun ServerChip(viewModel: GateCodeViewModel, demoMode: Boolean, onClick: () -> Unit) {
    val label = if (demoMode) stringResource(R.string.server_chip_demo) else viewModel.server.baseUrl.substringAfter("://")
    Row(
        Modifier.clip(CircleShape).background(PasslifyColors.Surface).border(1.dp, PasslifyColors.Border, CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Dns, null, tint = PasslifyColors.Warning, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = Mono, fontSize = 11.sp, color = PasslifyColors.Text2, maxLines = 1)
    }
}

/**
 * Monospace + wide tracking, grouped as they type: a code is read back character by character when
 * something goes wrong, and proportional type makes that worse.
 */
@Composable
private fun CodeField(state: GateCodeUiState, onChange: (String) -> Unit, onGo: () -> Unit) {
    val border = when {
        state.error != null -> PasslifyColors.Danger
        state.validation is GateCodeValidation.Valid -> PasslifyColors.Success.copy(alpha = 0.7f)
        else -> PasslifyColors.BorderStrong
    }
    Box(
        Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(14.dp)).background(PasslifyColors.Surface)
            .border(1.5.dp, border, RoundedCornerShape(14.dp)).padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (state.text.isEmpty()) {
            Text(
                stringResource(R.string.code_placeholder), style = Mono, fontSize = 20.sp, letterSpacing = 2.sp,
                color = PasslifyColors.Text4, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            )
        }
        BasicTextField(
            // The cursor always sits at the end: the field re-formats on every key.
            value = TextFieldValue(state.text, TextRange(state.text.length)),
            onValueChange = { onChange(it.text) },
            enabled = !state.loading,
            singleLine = true,
            textStyle = Mono.copy(fontSize = 20.sp, letterSpacing = 2.sp, color = PasslifyColors.Text, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(PasslifyColors.Primary),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Go,
            ),
            keyboardActions = KeyboardActions(onGo = { onGo() }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Progress while typing; only accuses the operator of a mistake once there actually is one. */
@Composable
private fun HelperText(state: GateCodeUiState) {
    val (text, color) = when (val v = state.validation) {
        is GateCodeValidation.Empty ->
            pluralStringResource(R.plurals.event_code_hint_length, GateCode.LENGTH, GateCode.LENGTH) to PasslifyColors.Text4
        is GateCodeValidation.TooShort -> pluralStringResource(R.plurals.event_code_hint_remaining, v.missing, v.missing) to PasslifyColors.Text3
        is GateCodeValidation.TooLong -> pluralStringResource(R.plurals.event_code_hint_too_long, v.extra, v.extra) to PasslifyColors.Warning
        is GateCodeValidation.BadCharacters ->
            stringResource(R.string.event_code_hint_bad_chars, v.characters.joinToString(" ")) to PasslifyColors.Warning
        is GateCodeValidation.Valid -> stringResource(R.string.code_hint_valid) to PasslifyColors.Success
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        if (state.validation is GateCodeValidation.Valid) {
            Icon(Icons.Rounded.CheckCircle, null, tint = PasslifyColors.Success, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, textAlign = TextAlign.Center)
    }
}

/** One card per contract error: what happened, and what to do about it. */
@Composable
private fun ErrorPanel(error: RedeemError) {
    val (icon, title, body) = errorCopy(error)
    val tint = when (error) {
        RedeemError.Offline, RedeemError.RateLimited, is RedeemError.GateNotOpenYet -> PasslifyColors.Warning
        else -> PasslifyColors.Danger
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.4f), RoundedCornerShape(14.dp)).padding(14.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = PasslifyColors.Text)
            Spacer(Modifier.height(2.dp))
            Text(body, style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text2)
        }
    }
}

@Composable
private fun errorCopy(error: RedeemError): Triple<ImageVector, String, String> = when (error) {
    RedeemError.CodeInvalid -> Triple(
        Icons.Rounded.SearchOff, stringResource(R.string.code_error_invalid_title), stringResource(R.string.code_error_invalid_body),
    )
    RedeemError.CodeAlreadyUsed -> Triple(
        Icons.Rounded.Block, stringResource(R.string.code_error_used_title), stringResource(R.string.code_error_used_body),
    )
    RedeemError.CodeRevoked -> Triple(
        Icons.Rounded.Block, stringResource(R.string.code_error_revoked_title), stringResource(R.string.code_error_revoked_body),
    )
    is RedeemError.GateNotOpenYet -> Triple(
        Icons.Rounded.HourglassTop,
        stringResource(R.string.code_error_not_open_title),
        error.opensAt?.let { stringResource(R.string.code_error_not_open_body, "${it.day()} ${it.clock()}") }
            ?: stringResource(R.string.code_error_not_open_body_unknown),
    )
    RedeemError.GateClosed -> Triple(
        Icons.Rounded.LockClock, stringResource(R.string.code_error_closed_title), stringResource(R.string.code_error_closed_body),
    )
    RedeemError.EventNotActive -> Triple(
        Icons.Rounded.EventBusy, stringResource(R.string.code_error_not_active_title), stringResource(R.string.code_error_not_active_body),
    )
    RedeemError.RateLimited -> Triple(
        Icons.Rounded.HourglassTop, stringResource(R.string.code_error_rate_title), stringResource(R.string.code_error_rate_body),
    )
    RedeemError.Offline -> Triple(
        Icons.Rounded.CloudOff, stringResource(R.string.code_error_offline_title), stringResource(R.string.code_error_offline_body),
    )
    is RedeemError.Unexpected -> Triple(
        Icons.Rounded.ErrorOutline,
        stringResource(R.string.code_error_unexpected_title),
        stringResource(R.string.code_error_unexpected_body, listOfNotNull(error.status?.toString(), error.code).joinToString(" ").ifEmpty { "—" }),
    )
}

/**
 * Point the camera at the code's QR (`https://passlify.com/gate/XXXX-…`, or the bare code). A ticket
 * QR pointed at it by mistake is ignored with a hint, not "redeemed".
 */
/** Passlify's QR hosts plus the build's extra ones ([BuildConfig.GATE_CODE_HOSTS]). */
private fun codeHosts(): Set<String> =
    GateCode.DEFAULT_HOSTS + BuildConfig.GATE_CODE_HOSTS.split(',').map { it.trim() }.filter { it.isNotEmpty() }

@OptIn(ExperimentalPermissionsApi::class)
@Composable
private fun CodeScannerDialog(onCode: (String) -> Unit, onDismiss: () -> Unit) {
    val permission = rememberPermissionState(Manifest.permission.CAMERA)
    var rejected by remember { mutableStateOf<ScannedGateCode?>(null) }
    LaunchedEffect(Unit) { if (!permission.status.isGranted) permission.launchPermissionRequest() }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(PasslifyColors.Background)) {
            if (permission.status.isGranted) {
                CameraPreview(
                    onQrDecoded = { raw ->
                        // SEC-G-07: only Passlify's own hosts (and the bare code) — a planted poster
                        // must not bind this phone to somebody else's event.
                        when (val scanned = GateCode.classifyScan(raw, codeHosts(), allowHttp = BuildConfig.DEBUG)) {
                            is ScannedGateCode.Code -> onCode(scanned.code.value)
                            else -> rejected = scanned
                        }
                    },
                    paused = false, torchOn = false, useFrontCamera = false, modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                Modifier.align(Alignment.Center).size(250.dp).border(3.dp, PasslifyColors.Primary, RoundedCornerShape(24.dp)),
            )
            Column(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().safeDrawingPadding().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.DoorFront, null, tint = PasslifyColors.PrimarySoftFg)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.code_qr_title), style = MaterialTheme.typography.titleMedium,
                        color = PasslifyColors.Text, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.code_qr_cancel), tint = PasslifyColors.Text)
                    }
                }
                if (!permission.status.isGranted) {
                    Spacer(Modifier.height(24.dp))
                    Text(stringResource(R.string.camera_permission_body), color = PasslifyColors.Text3,
                        style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                }
            }
            rejected?.let { r ->
                Text(
                    if (r is ScannedGateCode.ForeignHost) stringResource(R.string.code_qr_foreign_host, r.host)
                    else stringResource(R.string.code_qr_not_a_code),
                    style = MaterialTheme.typography.labelLarge, color = PasslifyColors.Warning,
                    modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(32.dp)
                        .clip(RoundedCornerShape(12.dp)).background(PasslifyColors.Surface).padding(14.dp),
                )
            }
        }
    }
}
