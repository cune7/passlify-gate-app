package com.passlify.gate.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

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
    primary = PasslifyColors.Primary,
    onPrimary = PasslifyColors.OnPrimary,
    primaryContainer = PasslifyColors.PrimarySoft,
    onPrimaryContainer = PasslifyColors.PrimarySoftFg,
    secondary = PasslifyColors.PrimarySoftFg,
    onSecondary = PasslifyColors.Background,
    secondaryContainer = PasslifyColors.PrimarySoft,
    onSecondaryContainer = PasslifyColors.PrimarySoftFg,
    tertiary = PasslifyColors.Info,
    background = PasslifyColors.Background,
    onBackground = PasslifyColors.Text,
    surface = PasslifyColors.Surface,
    onSurface = PasslifyColors.Text,
    surfaceVariant = PasslifyColors.Raised,
    onSurfaceVariant = PasslifyColors.Text3,
    surfaceContainerLowest = PasslifyColors.Background,
    surfaceContainerLow = PasslifyColors.BackgroundSubtle,
    surfaceContainer = PasslifyColors.Surface,
    surfaceContainerHigh = PasslifyColors.Raised,
    surfaceContainerHighest = PasslifyColors.Hover,
    error = PasslifyColors.Danger,
    onError = PasslifyColors.Background,
    outline = PasslifyColors.BorderStrong,
    outlineVariant = PasslifyColors.Border,
    scrim = PasslifyColors.Background,
)

/** `--r-sm` 6 · `--r-md` 10 · `--r-lg` 14 · `--r-xl` 20 · `--r-2xl` 28. */
val PasslifyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)
