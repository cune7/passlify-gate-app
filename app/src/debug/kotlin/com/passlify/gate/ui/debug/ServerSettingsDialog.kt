package com.passlify.gate.ui.debug

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.passlify.gate.BuildConfig
import com.passlify.gate.R
import com.passlify.gate.config.BackendMode
import com.passlify.gate.config.ServerConfig
import com.passlify.gate.domain.EventLookupError
import com.passlify.gate.live.DebugJwtAccess
import com.passlify.gate.session.SessionStore
import com.passlify.gate.ui.components.PrimaryButton
import com.passlify.gate.ui.components.SecondaryButton
import com.passlify.gate.ui.theme.Mono
import com.passlify.gate.ui.theme.PasslifyColors
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.system.exitProcess
import kotlinx.coroutines.launch

/**
 * ⚠️ **DEBUG BUILDS ONLY** (long-press the logo on the code screen). Release builds never show it:
 * the entry point checks [ServerConfig.editable], and [ServerConfig] ignores every setter in release.
 *
 * - **Server URL** — `http://10.0.2.2:8081` (the host, from the emulator) by default; a laptop's
 *   LAN address for a real phone on the same Wi-Fi.
 * - **Backend** — live, or the in-memory demo night. Switching restarts the app.
 * - **Open with a JWT** — debug fallback: an organizer's Keycloak access token plus the event's
 *   code (`publicId`), for testing without generating a gate code.
 *
 * English only on purpose (`translatable="false"`): this is a developer tool, not door copy.
 */
@Composable
fun ServerSettingsDialog(onDismiss: () -> Unit, viewModel: ServerSettingsViewModel = hiltViewModel()) {
    if (!BuildConfig.DEBUG) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(viewModel.config.baseUrl) }
    var urlError by remember { mutableStateOf(false) }
    var jwt by remember { mutableStateOf("") }
    var eventCode by remember { mutableStateOf("") }
    var jwtBusy by remember { mutableStateOf(false) }
    var jwtError by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 640.dp).clip(RoundedCornerShape(24.dp)).background(PasslifyColors.Surface)
                .border(1.dp, PasslifyColors.Border, RoundedCornerShape(24.dp)).verticalScroll(rememberScrollState()).padding(22.dp),
        ) {
            Text(stringResource(R.string.server_title), style = MaterialTheme.typography.headlineSmall, color = PasslifyColors.Text)
            Text(stringResource(R.string.server_debug_only), style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Warning)
            Spacer(Modifier.height(16.dp))

            Label(stringResource(R.string.server_url))
            Field(url, { url = it; urlError = false }, "http://10.0.2.2:8081", KeyboardType.Uri)
            if (urlError) Text(stringResource(R.string.server_url_invalid), color = PasslifyColors.Danger, style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.server_url_hint), style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(stringResource(R.string.server_reset), {
                    viewModel.config.resetUrl()
                    url = viewModel.config.baseUrl
                }, Modifier.weight(1f))
                SecondaryButton(stringResource(R.string.server_save), {
                    if (viewModel.config.setBaseUrl(url)) onDismiss() else urlError = true
                }, Modifier.weight(1f), content = PasslifyColors.PrimarySoftFg)
            }

            Spacer(Modifier.height(20.dp))
            Label(stringResource(R.string.server_mode))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BackendMode.entries.forEach { mode ->
                    val on = viewModel.config.mode == mode
                    SecondaryButton(
                        stringResource(if (mode == BackendMode.LIVE) R.string.server_mode_live else R.string.server_mode_demo),
                        { if (!on) viewModel.switchMode(context, mode) },
                        Modifier.weight(1f),
                        content = if (on) PasslifyColors.Primary else PasslifyColors.Text3,
                    )
                }
            }
            Text(stringResource(R.string.server_mode_restart), style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3)

            if (viewModel.config.mode == BackendMode.LIVE) {
                Spacer(Modifier.height(20.dp))
                Label(stringResource(R.string.server_jwt_title))
                Text(stringResource(R.string.server_jwt_body), style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3)
                Spacer(Modifier.height(8.dp))
                Field(jwt, { jwt = it; jwtError = null }, "eyJhbGciOi…", KeyboardType.Ascii, maxLines = 3)
                Spacer(Modifier.height(8.dp))
                Field(eventCode, { eventCode = it; jwtError = null }, "01M9JGMAH0VD7T1F0VP9GCGH14", KeyboardType.Ascii)
                jwtError?.let { Text(it, color = PasslifyColors.Danger, style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(10.dp))
                PrimaryButton(stringResource(R.string.server_jwt_open), {
                    jwtBusy = true
                    scope.launch {
                        jwtError = viewModel.openWithJwt(jwt, eventCode)
                        jwtBusy = false
                        if (jwtError == null) onDismiss()
                    }
                }, enabled = jwt.isNotBlank() && eventCode.isNotBlank(), loading = jwtBusy)
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.server_close), color = PasslifyColors.Text3)
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = PasslifyColors.Text)
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, placeholder: String, type: KeyboardType, maxLines: Int = 1) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(PasslifyColors.Raised)
            .border(1.dp, PasslifyColors.BorderStrong, RoundedCornerShape(12.dp)).padding(12.dp),
    ) {
        if (value.isEmpty()) Text(placeholder, style = Mono, fontSize = 13.sp, color = PasslifyColors.Text4, maxLines = 1)
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = maxLines == 1, maxLines = maxLines,
            textStyle = Mono.copy(fontSize = 13.sp, color = PasslifyColors.Text),
            cursorBrush = SolidColor(PasslifyColors.Primary),
            keyboardOptions = KeyboardOptions(keyboardType = type, autoCorrectEnabled = false, capitalization = KeyboardCapitalization.None),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@HiltViewModel
class ServerSettingsViewModel @Inject constructor(
    val config: ServerConfig,
    private val jwtAccess: DebugJwtAccess,
    private val session: SessionStore,
) : ViewModel() {

    /** `null` on success; otherwise a one-line reason. */
    suspend fun openWithJwt(jwt: String, eventCode: String): String? =
        jwtAccess.open(jwt, eventCode).fold(
            onSuccess = {
                session.open(it)
                null
            },
            onFailure = { t ->
                when ((t as? DebugJwtAccess.LookupFailed)?.error) {
                    EventLookupError.NotFound -> "No event for that code, or this account can't scan it (404)."
                    EventLookupError.Unauthorized -> "Token rejected (401/403) — expired, or not an organizer's."
                    EventLookupError.Offline -> "Can't reach ${config.baseUrl}."
                    else -> "Failed: ${t.message}"
                }
            },
        )

    /** Wipes whatever is open (a demo session is meaningless to the live backend) and restarts. */
    fun switchMode(context: Context, mode: BackendMode) {
        session.close()
        config.setMode(mode)
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        exitProcess(0)
    }
}
