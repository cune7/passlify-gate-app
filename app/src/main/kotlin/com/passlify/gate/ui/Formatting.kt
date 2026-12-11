package com.passlify.gate.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.passlify.gate.R
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The locale numbers and dates are formatted in — the app's language (per-app language on
 * Android 13+, the device's below).
 *
 * Serbian is translated in Latin script only, so any `sr` locale formats in Latin too: a bare `sr`
 * resolves to Cyrillic in CLDR and would print "чет 11. дец" under a Latin UI.
 */
fun formatLocale(): Locale {
    val locale = Locale.getDefault()
    return if (locale.language == "sr" && locale.script != "Latn") {
        Locale.Builder().setLocale(locale).setScript("Latn").build()
    } else {
        locale
    }
}

// Door times are always 24-hour: "21:12", never "9:12 PM".
private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val CLOCK_SECONDS: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

fun Instant.clock(): String = CLOCK.withZone(ZoneId.systemDefault()).format(this)
fun Instant.clockSeconds(): String = CLOCK_SECONDS.withZone(ZoneId.systemDefault()).format(this)

/** "Fri, Dec 11" / "pet 11. dec" — weekday, day and month in the locale's own order. */
fun Instant.day(): String {
    val locale = formatLocale()
    val pattern = DateFormat.getBestDateTimePattern(locale, "EEEdMMM")
    return DateTimeFormatter.ofPattern(pattern, locale).withZone(ZoneId.systemDefault()).format(this)
}

@Composable
fun Instant.ago(now: Instant = Instant.now()): String {
    val minutes = Duration.between(this, now).toMinutes()
    return when {
        minutes < 1 -> stringResource(R.string.time_just_now)
        minutes < 60 -> minutes.toInt().let { pluralStringResource(R.plurals.time_minutes_ago, it, it) }
        minutes < 120 -> (minutes - 60).toInt().let { pluralStringResource(R.plurals.time_hour_minutes_ago, it, it) }
        else -> (minutes / 60).toInt().let { pluralStringResource(R.plurals.time_hours_ago, it, it) }
    }
}
