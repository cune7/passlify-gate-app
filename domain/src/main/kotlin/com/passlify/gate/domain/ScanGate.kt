package com.passlify.gate.domain

/**
 * Admission control for the scan loop: dedup, cooldown, and one-at-a-time.
 *
 * The camera reports the same QR code many times a second while it sits in frame, so
 * something has to decide which of those frames is "a scan". This is that something.
 *
 * Constants are **ported, not re-derived**, from the browser gate that has already been
 * tuned at real doors (`passlify-admin-ui/src/features/events/checkin/useCheckIn.ts`).
 *
 * Not thread-safe by design — drive it from a single scan pipeline. Making it internally
 * synchronised would hide the fact that two verdicts must never race
 * (`GATE_APP_SPEC.md` §9.9, constitution Principle VI).
 */
class ScanGate(
    private val clock: MonotonicClock,
    private val dedupWindowMs: Long = DEDUP_WINDOW_MS,
    private val cooldownMs: Long = COOLDOWN_MS,
) {

    private val lastSeen = HashMap<String, Long>()
    private var cooldownUntil = Long.MIN_VALUE
    private var inFlight = false

    /**
     * Offer a decoded QR string to the gate.
     *
     * On [Admission.Accepted] the caller **must** eventually call [release], or the gate
     * stays busy and the door stops. Use try/finally.
     */
    fun offer(scanned: String?): Admission {
        val token = scanned?.trim().orEmpty()
        if (token.isEmpty()) return Admission.Blank

        val now = clock.elapsedMs()

        // Busy beats cooling-down in precedence: a scan still in flight is the more
        // specific truth, and the caller may want to report it differently.
        if (inFlight) return Admission.Busy
        if (now < cooldownUntil) return Admission.CoolingDown

        prune(now)

        val seenAt = lastSeen[token]
        if (seenAt != null && now - seenAt < dedupWindowMs) return Admission.Duplicate

        lastSeen[token] = now
        inFlight = true
        return Admission.Accepted
    }

    /**
     * Mark the in-flight scan finished and start the cooldown, so one badge presented to
     * the camera produces exactly one verdict.
     */
    fun release() {
        inFlight = false
        cooldownUntil = clock.elapsedMs() + cooldownMs
    }

    /**
     * A verdict that was decided **after** [release] — an online answer that took the server a while —
     * is on screen now: restart [scanned]'s dedup window and the cooldown from this moment, so the badge
     * still in frame when the overlay clears isn't scanned a second time (CR-66). Other badges are
     * unaffected once the cooldown ends.
     */
    fun settle(scanned: String) {
        val token = scanned.trim()
        if (token.isEmpty()) return
        val now = clock.elapsedMs()
        lastSeen[token] = now
        cooldownUntil = maxOf(cooldownUntil, now + cooldownMs)
    }

    /**
     * [scanned] is still in front of the camera as decoding resumes after a pause longer than the dedup
     * window (a held overlay): restart its window now, without a new cooldown (RV2-F15).
     */
    fun touch(scanned: String) {
        val token = scanned.trim()
        if (token.isNotEmpty()) lastSeen[token] = clock.elapsedMs()
    }

    /** True while the camera should skip decoding — the verdict overlay is up. */
    fun isCoolingDown(): Boolean = clock.elapsedMs() < cooldownUntil

    /** Milliseconds until scanning resumes; 0 when it already has. */
    fun cooldownRemainingMs(): Long = (cooldownUntil - clock.elapsedMs()).coerceAtLeast(0)

    /**
     * How many tokens the dedup map is holding. Exists so the pruning behaviour is
     * testable — without it, an unbounded map and a correctly-pruned one look identical
     * from outside.
     */
    internal fun dedupMemorySize(): Int = lastSeen.size

    /** Forget everything. Call when the operator switches event or gate. */
    fun reset() {
        lastSeen.clear()
        cooldownUntil = Long.MIN_VALUE
        inFlight = false
    }

    /**
     * Drop entries that can no longer dedup anything.
     *
     * Without this the map grows for the whole shift — at ~20 scans/minute over 8 hours
     * that is ~10,000 retained token strings, each a few hundred bytes, for no reason.
     */
    private fun prune(now: Long) {
        if (lastSeen.size < PRUNE_THRESHOLD) return
        lastSeen.entries.removeAll { now - it.value >= dedupWindowMs }
    }

    sealed interface Admission {
        /** Go ahead and scan. The caller owes a [release]. */
        data object Accepted : Admission

        /** Same code, still inside the dedup window — the badge simply hasn't moved. */
        data object Duplicate : Admission

        /** A verdict is on screen. Ignore silently; do not beep. */
        data object CoolingDown : Admission

        /** A scan is already in flight. */
        data object Busy : Admission

        /** Empty input (manual entry with nothing typed). */
        data object Blank : Admission
    }

    companion object {
        /**
         * Ignore the same token re-seen inside this window. The camera fires many times a
         * second while a badge is held up; without this every frame is a scan.
         */
        const val DEDUP_WINDOW_MS = 3_500L

        /** After any verdict, pause decoding briefly so one badge = one scan. */
        const val COOLDOWN_MS = 1_400L

        private const val PRUNE_THRESHOLD = 64
    }
}
