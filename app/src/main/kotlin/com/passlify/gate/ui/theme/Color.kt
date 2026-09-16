package com.passlify.gate.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Passlify's palette, dark half only.
 *
 * Taken verbatim from the `.dark` block of `passlify-admin-ui/src/index.css`, which is kept
 * in sync with `passlify-client-ui` on purpose (Q-001). **Do not invent values here** — if
 * something is missing, add it to the shared tokens first and copy it across, so the three
 * clients don't drift.
 */
object PasslifyColors {
    val Black = Color(0xFF0E0B16)         // --background
    val Surface = Color(0xFF17131F)       // --card
    val Elevated = Color(0xFF1E1929)      // --secondary
    val OnDark = Color(0xFFF3F0FA)        // --foreground
    val Muted = Color(0xFF948BA9)         // --muted-foreground
    val Border = Color(0xFF2A2336)        // --border

    val Violet = Color(0xFF8B6BFF)        // --primary
    val VioletLight = Color(0xFF7C5CFF)   // gradient start
    val VioletDeep = Color(0xFF4A2FB8)    // gradient end

    val Allowed = Color(0xFF34C98A)       // --success
    val Provisional = Color(0xFFE0A040)   // --warning
    val Denied = Color(0xFFFF6B6E)        // --destructive

    /** Signature brand wash. Used sparingly — sign-in, empty states. Never behind a verdict. */
    val BrandGradient = Brush.linearGradient(listOf(VioletLight, VioletDeep))
}
