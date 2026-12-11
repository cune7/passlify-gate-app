package com.passlify.gate.ui.lock

import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.passlify.gate.R
import com.passlify.gate.ui.components.PrimaryButton
import com.passlify.gate.ui.components.SecondaryButton
import com.passlify.gate.ui.theme.PasslifyColors

/**
 * Shown instead of the app while the phone has no screen lock (spec §5.4, §8). The event database
 * holds every attendee's name; Passlify Gate won't open — or keep showing — an event on a phone
 * anyone can pick up and read. Explains why, sends the operator to set one, and clears itself when
 * they come back with a lock set. An open event's data is kept; [onCloseEvent] (only offered when an
 * event is open) wipes it instead.
 */
@Composable
fun ScreenLockRequiredScreen(onCloseEvent: (() -> Unit)?, onCheckAgain: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(
        modifier.fillMaxSize().background(PasslifyColors.Background).safeDrawingPadding().padding(horizontal = 24.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(48.dp))
        Box(Modifier.size(64.dp).clip(CircleShape).background(PasslifyColors.WarningSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Lock, null, tint = PasslifyColors.Warning, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.lock_required_title), style = MaterialTheme.typography.headlineMedium, color = PasslifyColors.Text)
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.lock_required_body), style = MaterialTheme.typography.bodyLarge, color = PasslifyColors.Text2)
        Spacer(Modifier.height(24.dp))
        PrimaryButton(
            stringResource(R.string.lock_required_action),
            onClick = {
                // Straight to "choose a screen lock" where the platform offers it, else Security settings.
                val direct = Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD)
                try {
                    context.startActivity(direct)
                } catch (e: ActivityNotFoundException) {
                    runCatching { context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        SecondaryButton(stringResource(R.string.lock_required_check), onCheckAgain, Modifier.fillMaxWidth())
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(PasslifyColors.Surface)
                .border(1.dp, PasslifyColors.Border, RoundedCornerShape(12.dp)).padding(12.dp),
        ) {
            Icon(Icons.Rounded.Info, null, tint = PasslifyColors.Info, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.lock_required_hint), style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text3)
        }
        if (onCloseEvent != null) {
            Spacer(Modifier.height(20.dp))
            SecondaryButton(stringResource(R.string.lock_required_close), onCloseEvent, Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(24.dp))
    }
}
