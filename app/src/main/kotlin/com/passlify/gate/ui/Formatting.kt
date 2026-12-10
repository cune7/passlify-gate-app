package com.passlify.gate.ui

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val CLOCK_SECONDS: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM")

fun Instant.clock(): String = CLOCK.withZone(ZoneId.systemDefault()).format(this)
fun Instant.clockSeconds(): String = CLOCK_SECONDS.withZone(ZoneId.systemDefault()).format(this)
fun Instant.day(): String = DAY.withZone(ZoneId.systemDefault()).format(this)

// TODO(GATE-T6): localise via plurals when the SR locale lands.
fun Instant.ago(now: Instant = Instant.now()): String {
    val minutes = Duration.between(this, now).toMinutes()
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 120 -> "1 h ${minutes - 60} min ago"
        else -> "${minutes / 60} h ago"
    }
}
