package com.passlify.gate.ui.event

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.passlify.gate.R
import com.passlify.gate.domain.CodeValidation
import com.passlify.gate.domain.EventCode
import com.passlify.gate.domain.EventLookupError
import com.passlify.gate.ui.theme.PasslifyColors

/**
 * The way into an event: one field, one code.
 *
 * No list, no browsing, no hierarchy — door staff are handed a code for the door they are
 * working. The field is deliberately forgiving (see `EventCode`): lowercase, spaces, dashes
 * and the O/0 and I/l confusions all resolve, because every one of those is what a real
 * person types off a printed sheet in bad light.
 */
@Composable
fun EventCodeScreen(
    modifier: Modifier = Modifier,
    viewModel: EventCodeViewModel = hiltViewModel(),
    /** GATE-T1 only: the demo code, so the flow can be walked with no backend. */
    demoCode: String? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Box(modifier = modifier.fillMaxSize().background(PasslifyColors.Black)) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .imePadding()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Default.QrCode2,
                contentDescription = null,
                tint = PasslifyColors.Violet,
                modifier = Modifier.size(56.dp),
            )

            Spacer(Modifier.height(20.dp))

            Text(
                text = stringRes(R.string.event_code_title),
                style = MaterialTheme.typography.titleLarge,
                color = PasslifyColors.OnDark,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringRes(R.string.event_code_body),
                style = MaterialTheme.typography.bodyLarge,
                color = PasslifyColors.Muted,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(28.dp))

            OutlinedTextField(
                value = state.raw,
                onValueChange = viewModel::onCodeChanged,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !state.loading,
                isError = state.error != null,
                // Monospace + wide tracking: a 26-character code is read back character by
                // character when something goes wrong, and proportional type makes that worse.
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 18.sp,
                    letterSpacing = 1.5.sp,
                    textAlign = TextAlign.Center,
                ),
                placeholder = {
                    Text(
                        text = stringRes(R.string.event_code_placeholder),
                        style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 18.sp),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(onGo = { viewModel.submit() }),
            )

            Spacer(Modifier.height(10.dp))
            HelperText(state)

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = viewModel::submit,
                enabled = state.canSubmit,
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                if (state.loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = PasslifyColors.Black,
                    )
                } else {
                    Text(stringRes(R.string.event_code_open))
                }
            }

            if (demoCode != null) {
                Spacer(Modifier.height(20.dp))
                TextButton(onClick = { viewModel.onCodeChanged(demoCode) }) {
                    Text(
                        text = stringRes(R.string.event_code_use_demo),
                        color = PasslifyColors.Muted,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

/**
 * One line under the field. It reports progress while typing and only accuses the operator of
 * a mistake once there is actually one to report — a red "invalid code" on the third
 * character is noise, not help.
 */
@Composable
private fun HelperText(state: EventCodeUiState) {
    val (text, color) = when {
        state.error != null -> errorText(state.error) to PasslifyColors.Denied

        else -> when (val v = state.validation) {
            is CodeValidation.Empty ->
                stringRes(R.string.event_code_hint_length, EventCode.LENGTH) to PasslifyColors.Muted

            is CodeValidation.TooShort ->
                stringRes(R.string.event_code_hint_remaining, v.missing) to PasslifyColors.Muted

            is CodeValidation.TooLong ->
                stringRes(R.string.event_code_hint_too_long, v.extra) to PasslifyColors.Provisional

            is CodeValidation.BadCharacters ->
                stringRes(
                    R.string.event_code_hint_bad_chars,
                    v.characters.joinToString(" "),
                ) to PasslifyColors.Provisional

            is CodeValidation.Valid -> v.code.formatted() to PasslifyColors.Allowed
        }
    }

    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * `NotFound` covers both "no such event" and "you may not scan it" — the backend refuses to
 * distinguish them so the endpoint can't be used to probe which codes exist, and the client
 * must not helpfully undo that.
 */
@Composable
private fun errorText(error: EventLookupError): String = when (error) {
    EventLookupError.NotFound -> stringRes(R.string.event_code_error_not_found)
    EventLookupError.Unauthorized -> stringRes(R.string.event_code_error_unauthorized)
    EventLookupError.Offline -> stringRes(R.string.event_code_error_offline)
    is EventLookupError.Unexpected -> stringRes(R.string.event_code_error_unexpected)
}

@Composable
private fun stringRes(id: Int, vararg args: Any): String =
    if (args.isEmpty()) androidx.compose.ui.res.stringResource(id)
    else androidx.compose.ui.res.stringResource(id, *args)
