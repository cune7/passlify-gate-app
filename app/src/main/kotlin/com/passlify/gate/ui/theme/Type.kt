package com.passlify.gate.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.passlify.gate.R

/**
 * Inter for everything the operator reads (`--font-ui`).
 *
 * The brand's display face is **Satoshi**, which is Fontshare-licensed and must not be
 * committed or shipped. `--font-display` falls back to Inter in the shared tokens too, so
 * [Display] is Inter ExtraBold/Bold with the display tracking (`--tracking-display: -0.035em`).
 * Inter is OFL — the licence ships in `assets/licenses/`.
 */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_extrabold, FontWeight.ExtraBold),
)

/** Stand-in for Satoshi (see above). */
val Display = Inter

/** `font-feature-settings: "tnum"` — counts update live and must not jitter as digits change. */
private const val TABULAR = "tnum"

val PasslifyTypography: Typography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 60.sp,
            lineHeight = 62.sp, letterSpacing = (-0.035).em),
        displayMedium = displayMedium.copy(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp,
            lineHeight = 48.sp, letterSpacing = (-0.035).em),
        displaySmall = displaySmall.copy(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 32.sp,
            lineHeight = 36.sp, letterSpacing = (-0.03).em),
        headlineMedium = headlineMedium.copy(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 26.sp,
            lineHeight = 31.sp, letterSpacing = (-0.02).em),
        headlineSmall = headlineSmall.copy(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp,
            lineHeight = 27.sp, letterSpacing = (-0.02).em),
        titleLarge = titleLarge.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 20.sp,
            lineHeight = 26.sp, letterSpacing = (-0.01).em),
        titleMedium = titleMedium.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
            lineHeight = 22.sp, letterSpacing = 0.sp),
        titleSmall = titleSmall.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
            lineHeight = 20.sp, letterSpacing = 0.sp),
        bodyLarge = bodyLarge.copy(fontFamily = Inter, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.sp),
        bodyMedium = bodyMedium.copy(fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.sp),
        bodySmall = bodySmall.copy(fontFamily = Inter, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.sp),
        labelLarge = labelLarge.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
            letterSpacing = 0.sp),
        labelMedium = labelMedium.copy(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 13.sp,
            letterSpacing = 0.sp),
        labelSmall = labelSmall.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 11.sp,
            letterSpacing = 0.08.em), // --tracking-caps, for eyebrow labels
    )
}

/** Live counts: tabular Inter, never monospace — a monospace "1,284" reads as a code, not a number. */
val Numbers = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontFeatureSettings = TABULAR)

/** IDs, serials and event codes (`--font-mono`): read back character by character. */
val Mono = TextStyle(fontFamily = FontFamily.Monospace, fontFeatureSettings = TABULAR)

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = TABULAR)
