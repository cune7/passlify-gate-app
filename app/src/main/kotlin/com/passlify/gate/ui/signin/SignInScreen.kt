package com.passlify.gate.ui.signin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.passlify.gate.R
import com.passlify.gate.ui.components.PasslifyLogo
import com.passlify.gate.ui.components.PrimaryButton
import com.passlify.gate.ui.components.grouped
import com.passlify.gate.ui.theme.Mono
import com.passlify.gate.ui.theme.Numbers
import com.passlify.gate.ui.theme.PasslifyColors

/**
 * Sign in, once per shift (§9.1). The one screen that is allowed to be a **brand moment**: the
 * gradient ticket, the glow. Everything after it is a working tool.
 */
@Composable
fun SignInScreen(modifier: Modifier = Modifier, viewModel: SignInViewModel = hiltViewModel()) {
    val loading by viewModel.loading.collectAsStateWithLifecycle()

    Box(modifier.fillMaxSize().background(PasslifyColors.Background)) {
        // Orchid glow behind the showcase — the brand gradient, softened, top of screen only.
        Box(
            Modifier.fillMaxWidth().height(520.dp).background(
                Brush.radialGradient(
                    listOf(PasslifyColors.Violet.copy(alpha = 0.42f), PasslifyColors.Pink.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(820f, 380f), radius = 900f,
                ),
            ),
        )
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(18.dp))
            PasslifyLogo(height = 30.dp)
            Spacer(Modifier.height(26.dp))
            Showcase(Modifier.fillMaxWidth().weight(1f))
            Text(stringResource(R.string.signin_eyebrow).uppercase(), style = MaterialTheme.typography.labelSmall,
                color = PasslifyColors.PrimarySoftFg)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.signin_title), style = MaterialTheme.typography.displaySmall, color = PasslifyColors.Text)
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.signin_body), style = MaterialTheme.typography.bodyLarge, color = PasslifyColors.Text3)
            Spacer(Modifier.height(26.dp))
            PrimaryButton(stringResource(R.string.signin_button), viewModel::signIn, loading = loading, icon = Icons.AutoMirrored.Rounded.Login)
            viewModel.demoOperator?.let { name ->
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.signin_demo_note, name),
                    style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Text4,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** The admin login showcase's cards, phone-sized: the ticket, a door scan, the occupancy ring. */
@Composable
private fun Showcase(modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(400.dp)) {
        val w = maxWidth
        // Ticket (brand gradient).
        Column(
            Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp).width(w * 0.64f).rotate(4f)
                .clip(RoundedCornerShape(18.dp)).background(PasslifyColors.BrandGradient).padding(16.dp),
        ) {
            Text(stringResource(R.string.signin_showcase_ticket_kind).uppercase(), style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f), fontSize = 10.sp)
            Spacer(Modifier.height(4.dp))
            Text("Neon noć — Mira Vale live", style = MaterialTheme.typography.titleLarge, color = Color.White,
                fontWeight = FontWeight.Bold, lineHeight = 24.sp)
            Text(stringResource(R.string.signin_showcase_meta), style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.82f))
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.35f)))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("NEON-7Q4K21-002", style = Mono, fontSize = 11.sp, color = Color.White)
                    Text(stringResource(R.string.signin_showcase_ticket_tier), style = MaterialTheme.typography.bodySmall, fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.8f))
                }
                Box(Modifier.size(50.dp).clip(RoundedCornerShape(9.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.QrCodeScanner, null, tint = PasslifyColors.Background, modifier = Modifier.size(38.dp))
                }
            }
        }

        // Door scan toast.
        Row(
            Modifier.align(Alignment.TopStart).offset(y = 196.dp).width(w * 0.86f).clip(RoundedCornerShape(14.dp))
                .background(PasslifyColors.Raised.copy(alpha = 0.96f))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(14.dp)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(PasslifyColors.SuccessSoft), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Verified, null, tint = PasslifyColors.Success, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(stringResource(R.string.signin_showcase_valid), style = MaterialTheme.typography.titleSmall, color = Color.White)
                Text(stringResource(R.string.signin_showcase_scan), style = MaterialTheme.typography.bodySmall,
                    color = PasslifyColors.Text3, maxLines = 1)
            }
        }

        // Occupancy ring.
        Row(
            Modifier.align(Alignment.TopEnd).offset(y = 296.dp).clip(RoundedCornerShape(14.dp))
                .background(PasslifyColors.Surface.copy(alpha = 0.96f))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val checkedIn = 1284
            val capacity = 1500
            Canvas(Modifier.size(44.dp)) {
                val stroke = 5.dp.toPx()
                val inset = stroke / 2
                val arc = Size(size.width - stroke, size.height - stroke)
                drawArc(Color.White.copy(alpha = 0.08f), 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
                drawArc(PasslifyColors.Primary, -90f, 360f * checkedIn / capacity, false, Offset(inset, inset), arc,
                    style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Column {
                Text(stringResource(R.string.signin_showcase_checked_in), style = MaterialTheme.typography.bodySmall,
                    color = PasslifyColors.Text3)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(checkedIn.grouped(), style = Numbers, fontSize = 20.sp, color = Color.White)
                    Text(" / ${capacity.grouped()}", style = Numbers, fontWeight = FontWeight.Medium, fontSize = 13.sp,
                        color = PasslifyColors.Text4, modifier = Modifier.padding(bottom = 2.dp))
                }
            }
        }
    }
    }
}
