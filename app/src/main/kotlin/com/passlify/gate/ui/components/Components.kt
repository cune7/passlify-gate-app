package com.passlify.gate.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.passlify.gate.ui.theme.PasslifyColors
import com.passlify.gate.ui.formatLocale
import java.text.NumberFormat

/** A navy card with the 1px border the admin and storefront use. */
@Composable
fun NavyCard(
    modifier: Modifier = Modifier,
    color: Color = PasslifyColors.Surface,
    border: Color = PasslifyColors.Border,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(color)
            .border(1.dp, border, RoundedCornerShape(16.dp))
            .padding(padding),
        content = content,
    )
}

/** Small rounded status pill: soft tinted ground, solid tinted text. Status colours only for status. */
@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    dot: Boolean = false,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (dot) Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(13.dp))
        Text(text, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp, maxLines = 1)
    }
}

/** Uppercase eyebrow label (`--tracking-caps`). */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = PasslifyColors.Text3) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = color, modifier = modifier)
}

/** Thin rounded progress track. */
@Composable
fun Meter(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    track: Color = Color.White.copy(alpha = 0.07f),
) {
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(height).clip(CircleShape).background(color))
    }
}

/** Initials in a soft-primary circle — the roster's and the log's face for a name. */
@Composable
fun Initials(name: String?, modifier: Modifier = Modifier, color: Color = PasslifyColors.PrimarySoftFg,
             background: Color = PasslifyColors.PrimarySoft, size: Dp = 40.dp) {
    val letters = name?.split(' ')?.filter { it.isNotBlank() }?.take(2)?.joinToString("") { it.take(1) } ?: "?"
    Box(modifier.size(size).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        Text(letters.uppercase(), color = color, style = MaterialTheme.typography.labelLarge, fontSize = (size.value * 0.36f).sp)
    }
}

/** The one primary action per view: solid `--primary`, navy text. Never a gradient. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    container: Color = PasslifyColors.Primary,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = PasslifyColors.OnPrimary,
            disabledContainerColor = PasslifyColors.Raised,
            disabledContentColor = PasslifyColors.Text4,
        ),
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = PasslifyColors.OnPrimary)
        } else {
            if (icon != null) {
                Icon(icon, null, Modifier.size(20.dp))
                Box(Modifier.size(8.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, fontSize = 16.sp)
        }
    }
}

/** Secondary = surface + border. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    content: Color = PasslifyColors.Text,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, PasslifyColors.BorderStrong),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = PasslifyColors.Raised,
            contentColor = content,
            disabledContentColor = PasslifyColors.Text4,
        ),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp))
            Box(Modifier.size(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun LabeledRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, content = content)
}

/** "1,284" in English, "1.284" in Serbian. */
private val numberFormat: NumberFormat get() = NumberFormat.getIntegerInstance(formatLocale())

fun Int.grouped(): String = numberFormat.format(this)
