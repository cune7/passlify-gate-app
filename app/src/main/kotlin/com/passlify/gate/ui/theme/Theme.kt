package com.passlify.gate.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * There is no light theme and no dynamic colour.
 *
 * Dark-only is a product decision, not an oversight (`GATE_APP_SPEC.md` §9.11): the scanner
 * runs full-screen for hours at a night door, where a white screen is harsh, burns OLED
 * battery, and weakens the verdict colours. Material You dynamic colour is off for the same
 * reason the palette is fixed — the app must look like Passlify on any device, to staff who
 * have never seen the product.
 */
@Composable
fun PasslifyGateTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PasslifyDarkScheme,
        typography = PasslifyTypography,
        shapes = PasslifyShapes,
        content = content,
    )
}

private val PasslifyDarkScheme = darkColorScheme(
    primary = PasslifyColors.Violet,
    onPrimary = PasslifyColors.Black,
    secondary = PasslifyColors.VioletLight,
    onSecondary = PasslifyColors.Black,
    background = PasslifyColors.Black,
    onBackground = PasslifyColors.OnDark,
    surface = PasslifyColors.Surface,
    onSurface = PasslifyColors.OnDark,
    surfaceVariant = PasslifyColors.Elevated,
    onSurfaceVariant = PasslifyColors.Muted,
    error = PasslifyColors.Denied,
    onError = PasslifyColors.Black,
    outline = PasslifyColors.Border,
)

/** `--radius: 0.85rem` from the shared tokens ≈ 14dp. */
private val PasslifyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

/**
 * System typeface on purpose. The storefront's display font is a marketing typeface; it has
 * no business on a utility screen read at a glance, and shipping a font file for five screens
 * is waste.
 */
private val PasslifyTypography = Typography().run {
    copy(
        displayMedium = displayMedium.copy(fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold, fontSize = 40.sp),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 28.sp),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 24.sp),
        bodyLarge = bodyLarge.copy(fontSize = 16.sp),
        labelMedium = labelMedium.copy(fontWeight = FontWeight.Medium, fontSize = 13.sp),
    )
}

/** Counts update live; tabular figures stop them jittering as digits change width. */
val TabularNumbers: TextStyle = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 20.sp)
