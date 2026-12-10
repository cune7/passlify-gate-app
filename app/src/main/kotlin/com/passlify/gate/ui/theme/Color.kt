package com.passlify.gate.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Passlify's palette — **Orchid on navy**, dark half only.
 *
 * Taken verbatim from `passlify-spec/shared/design/ui-v2/tokens.css` (`:root` brand tokens and
 * the `.theme-dark` block) and `shared/brand/`. **Do not invent values here** — if something is
 * missing, add it to the shared tokens first and copy it across, so the clients don't drift.
 */
object PasslifyColors {
    // --- ground -------------------------------------------------------------------------
    val Background = Color(0xFF07142E)    // --bg            navy-950
    val BackgroundSubtle = Color(0xFF0A1733) // --bg-subtle
    val Surface = Color(0xFF0D1B3A)       // --surface       navy-900, cards
    val Raised = Color(0xFF13254B)        // --surface-raised
    val Hover = Color(0xFF15294F)         // --surface-hover
    val Border = Color(0xFF1D3158)        // --border
    val BorderStrong = Color(0xFF36517F)  // --border-strong

    // --- text ---------------------------------------------------------------------------
    val Text = Color(0xFFF7F9FD)          // --text
    val Text2 = Color(0xFFC9D2E6)         // --text-2   secondary
    val Text3 = Color(0xFFAAB6D0)         // --text-3   muted, captions
    val Text4 = Color(0xFF7F8CAA)         // --text-4   placeholders, disabled only

    // --- brand --------------------------------------------------------------------------
    val Primary = Color(0xFFD978EC)       // --primary (dark)  navy text 6.8:1
    val PrimaryHover = Color(0xFFE592F3)
    val OnPrimary = Background            // --primary-fg
    val PrimarySoft = Color(0xFF2A1A4A)   // --primary-soft    selected chips, active rows
    val PrimarySoftFg = Color(0xFFEBB2F5) // --primary-soft-fg
    val Violet = Color(0xFF9C20B6)        // --brand-violet
    val Mid = Color(0xFFC4279F)           // --brand-mid
    val Pink = Color(0xFFFF3D6E)          // --brand-pink

    // --- status (never decorative) ------------------------------------------------------
    val Success = Color(0xFF34C98A)       // --success   ALLOWED
    val Warning = Color(0xFFE6A812)       // --warning   PROVISIONAL
    val Danger = Color(0xFFFF6B6B)        // --danger    DENIED
    val Info = Color(0xFF6C9CF0)          // --info

    val SuccessSoft = Success.copy(alpha = 0.14f)
    val WarningSoft = Warning.copy(alpha = 0.14f)
    val DangerSoft = Danger.copy(alpha = 0.14f)
    val InfoSoft = Info.copy(alpha = 0.14f)

    /** Text on a verdict ground: navy, not white — it hits contrast and reads as intentional. */
    val OnVerdict = Background

    /**
     * `--brand-gradient: linear-gradient(135deg, #9C20B6, #FF3D6E)`.
     *
     * **Brand moments only** — sign-in, the event header, the launcher. Never on a button,
     * never behind a verdict, never as decoration on a working screen.
     */
    val BrandGradient: Brush = Brush.linearGradient(
        colors = listOf(Violet, Pink),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
    )
}
