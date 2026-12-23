package com.passlify.gate.platform.feedback

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.passlify.gate.domain.Verdict
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Audible + haptic verdicts.
 *
 * This is a **functional requirement, not polish** (`GATE_APP_SPEC.md` §9.10). At a real
 * door the operator is looking at people, not at the phone — often with it at hip height,
 * in the dark, in noise. The three verdicts must be distinguishable without looking.
 *
 * Both channels are independently toggleable and the app must stay fully usable with either
 * off, so every call here is best-effort and silently no-ops when unavailable.
 */
@Singleton
class ScanFeedback @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    var soundEnabled: Boolean = true
    var hapticsEnabled: Boolean = true

    private val vibrator: Vibrator? by lazy { resolveVibrator() }

    /**
     * A single [ToneGenerator] is kept for the life of the process. Constructing one per
     * scan is slow enough to be audible as lag at 20 scans a minute, and leaks the
     * underlying AudioTrack if not released.
     */
    private val tones: ToneGenerator? by lazy {
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, TONE_VOLUME) }.getOrNull()
    }

    fun signal(verdict: Verdict) {
        when (verdict) {
            is Verdict.Allowed -> {
                tone(ToneGenerator.TONE_PROP_ACK, ALLOWED_TONE_MS)
                vibrate(PATTERN_ALLOWED)
            }
            is Verdict.AllowedProvisional -> {
                // Same tone as a confirmed admit — the operator's action is identical.
                // The *haptic* is what differs: a double pulse says "this one is pending".
                tone(ToneGenerator.TONE_PROP_ACK, ALLOWED_TONE_MS)
                vibrate(PATTERN_PROVISIONAL)
            }
            is Verdict.Denied -> {
                tone(ToneGenerator.TONE_SUP_ERROR, DENIED_TONE_MS)
                vibrate(PATTERN_DENIED)
            }
        }
    }

    /**
     * "Can't verify" and "scan didn't complete" — neither an admit nor a refusal (constitution II).
     * `DESIGN_SYSTEM.md` *Verdict surfaces*: the low buzzer, but a plain **triple** buzz, not the
     * refusal's long triple — so at hip height a failure never feels like "turn them away" (CR-73).
     */
    fun signalProblem() {
        tone(ToneGenerator.TONE_SUP_ERROR, DENIED_TONE_MS)
        vibrate(PATTERN_PROBLEM)
    }

    private fun tone(type: Int, durationMs: Int) {
        if (!soundEnabled) return
        runCatching { tones?.startTone(type, durationMs) }
    }

    private fun vibrate(pattern: LongArray) {
        if (!hapticsEnabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        runCatching { v.vibrate(VibrationEffect.createWaveform(pattern, NO_REPEAT)) }
    }

    @Suppress("DEPRECATION")
    private fun resolveVibrator(): Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private companion object {
        const val TONE_VOLUME = 90
        const val ALLOWED_TONE_MS = 160
        const val DENIED_TONE_MS = 420
        const val NO_REPEAT = -1

        // Waveforms are {wait, vibrate, wait, vibrate, …}.
        val PATTERN_ALLOWED = longArrayOf(0, 60)
        val PATTERN_PROVISIONAL = longArrayOf(0, 60, 90, 60)
        val PATTERN_DENIED = longArrayOf(0, 130, 80, 130, 80, 130)
        /** Short triple: can't verify / scan didn't complete (DESIGN_SYSTEM.md). */
        val PATTERN_PROBLEM = longArrayOf(0, 50, 70, 50, 70, 50)
    }
}
