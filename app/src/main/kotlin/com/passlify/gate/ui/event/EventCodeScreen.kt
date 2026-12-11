package com.passlify.gate.ui.event

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.passlify.gate.R
import com.passlify.gate.domain.CodeValidation
import com.passlify.gate.domain.EventCode
import com.passlify.gate.domain.EventLookupError
import com.passlify.gate.session.Operator
import com.passlify.gate.ui.DemoControls
import com.passlify.gate.ui.components.Initials
import com.passlify.gate.ui.components.PasslifyLogo
import com.passlify.gate.ui.components.PrimaryButton
import com.passlify.gate.ui.theme.Mono
import com.passlify.gate.ui.theme.PasslifyColors

/**
 * The way into an event: one field, one code.
 *
 * No list, no browsing, no hierarchy — door staff are handed a code for the door they are
 * working. The field is deliberately forgiving (see `EventCode`): lowercase, spaces, dashes and
 * the O/0 and I/l confusions all resolve, because every one of those is what a real person types
 * off a printed sheet in bad light.
 */
@Composable
fun EventCodeScreen(
    operator: Operator?,
    demo: DemoControls,
    modifier: Modifier = Modifier,
    viewModel: EventCodeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val prefill by demo.prefillCode.collectAsStateWithLifecycle()
    LaunchedEffect(prefill) {
        prefill?.let {
            viewModel.onCodeChanged(it)
            demo.prefillCode.value = null
        }
    }

    Column(modifier.fillMaxSize().background(PasslifyColors.Background).safeDrawingPadding().imePadding().padding(horizontal = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            PasslifyLogo(height = 26.dp)
            Spacer(Modifier.weight(1f))
            if (operator != null) OperatorChip(operator)
        }

        Spacer(Modifier.weight(0.7f))

        Box(Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(PasslifyColors.PrimarySoft),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.ConfirmationNumber, null, tint = PasslifyColors.PrimarySoftFg, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.event_code_title), style = MaterialTheme.typography.displaySmall, color = PasslifyColors.Text)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.event_code_body), style = MaterialTheme.typography.bodyLarge, color = PasslifyColors.Text3)
        Spacer(Modifier.height(24.dp))

        CodeField(state, viewModel::onCodeChanged, viewModel::submit)
        Spacer(Modifier.height(10.dp))
        HelperText(state)
        Spacer(Modifier.height(22.dp))
        PrimaryButton(stringResource(R.string.event_code_open), viewModel::submit, enabled = state.canSubmit, loading = state.loading)

        Spacer(Modifier.weight(1f))

        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(PasslifyColors.Surface)
            .border(1.dp, PasslifyColors.Border, RoundedCornerShape(12.dp)).padding(12.dp)) {
            Icon(Icons.Rounded.Info, null, tint = PasslifyColors.Info, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.event_code_where), style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3)
        }
        demo.demoCode?.let { code ->
            TextButton(onClick = { viewModel.onCodeChanged(code) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(stringResource(R.string.event_code_use_demo), color = PasslifyColors.PrimarySoftFg,
                    style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun OperatorChip(operator: Operator) {
    Row(
        Modifier.clip(CircleShape).background(PasslifyColors.Surface).border(1.dp, PasslifyColors.Border, CircleShape)
            .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Initials(operator.name, size = 28.dp)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(operator.name, style = MaterialTheme.typography.labelMedium, color = PasslifyColors.Text)
            operator.organization?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, fontSize = 11.sp, color = PasslifyColors.Text4)
            }
        }
    }
}

/**
 * Monospace + wide tracking: a 26-character code is read back character by character when
 * something goes wrong, and proportional type makes that worse.
 */
@Composable
private fun CodeField(state: EventCodeUiState, onChange: (String) -> Unit, onGo: () -> Unit) {
    val border = when {
        state.error != null -> PasslifyColors.Danger
        state.validation is CodeValidation.Valid -> PasslifyColors.Success.copy(alpha = 0.7f)
        else -> PasslifyColors.BorderStrong
    }
    Box(
        Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(14.dp)).background(PasslifyColors.Surface)
            .border(1.5.dp, border, RoundedCornerShape(14.dp)).padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (state.raw.isEmpty()) {
            Text(stringResource(R.string.event_code_placeholder), style = Mono, fontSize = 18.sp, letterSpacing = 2.sp,
                color = PasslifyColors.Text4, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
        BasicTextField(
            value = state.raw,
            onValueChange = onChange,
            enabled = !state.loading,
            singleLine = true,
            textStyle = Mono.copy(fontSize = 17.sp, letterSpacing = 1.sp, color = PasslifyColors.Text, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(PasslifyColors.Primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false,
                imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onGo() }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * One line under the field. It reports progress while typing and only accuses the operator of a
 * mistake once there is actually one — a red "invalid code" on the third character is noise.
 */
@Composable
private fun HelperText(state: EventCodeUiState) {
    val (text, color) = when {
        state.error != null -> errorText(state.error) to PasslifyColors.Danger
        else -> when (val v = state.validation) {
            is CodeValidation.Empty -> pluralStringResource(R.plurals.event_code_hint_length, EventCode.LENGTH, EventCode.LENGTH) to PasslifyColors.Text4
            is CodeValidation.TooShort -> pluralStringResource(R.plurals.event_code_hint_remaining, v.missing, v.missing) to PasslifyColors.Text3
            is CodeValidation.TooLong -> pluralStringResource(R.plurals.event_code_hint_too_long, v.extra, v.extra) to PasslifyColors.Warning
            is CodeValidation.BadCharacters ->
                stringResource(R.string.event_code_hint_bad_chars, v.characters.joinToString(" ")) to PasslifyColors.Warning
            is CodeValidation.Valid -> v.code.formatted() to PasslifyColors.Success
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        if (state.error == null && state.validation is CodeValidation.Valid) {
            Icon(Icons.Rounded.CheckCircle, null, tint = PasslifyColors.Success, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = if (state.validation is CodeValidation.Valid && state.error == null) Mono.copy(fontSize = 13.sp)
            else MaterialTheme.typography.labelMedium, color = color, textAlign = TextAlign.Center)
    }
}

/**
 * `NotFound` covers both "no such event" and "you may not scan it" — the backend refuses to
 * distinguish them so the endpoint can't be used to probe which codes exist, and the client must
 * not helpfully undo that.
 */
@Composable
private fun errorText(error: EventLookupError): String = when (error) {
    EventLookupError.NotFound -> stringResource(R.string.event_code_error_not_found)
    EventLookupError.Unauthorized -> stringResource(R.string.event_code_error_unauthorized)
    EventLookupError.Offline -> stringResource(R.string.event_code_error_offline)
    is EventLookupError.Unexpected -> stringResource(R.string.event_code_error_unexpected)
}
