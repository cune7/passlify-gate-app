package com.passlify.gate.domain

import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** A hand-cranked clock — dedup and cooldown are time-dependent, so time must be a test input. */
private class FakeClock(var now: Long = 0L) : MonotonicClock {
    override fun elapsedMs(): Long = now
    fun advance(ms: Long) { now += ms }
}

class ScanGateTest {

    private val clock = FakeClock()
    private val gate = ScanGate(clock)

    /** Accept a scan and immediately finish it, the way the real loop does. */
    private fun scan(token: String): ScanGate.Admission =
        gate.offer(token).also { if (it is ScanGate.Admission.Accepted) gate.release() }

    @Test
    fun `first sighting of a code is accepted`() {
        gate.offer("abc") shouldBe ScanGate.Admission.Accepted
    }

    @Test
    fun `blank input is rejected without consuming the gate`() {
        gate.offer("   ") shouldBe ScanGate.Admission.Blank
        gate.offer("abc") shouldBe ScanGate.Admission.Accepted
    }

    @Test
    fun `a second scan while one is in flight is refused`() {
        gate.offer("abc") shouldBe ScanGate.Admission.Accepted
        gate.offer("def") shouldBe ScanGate.Admission.Busy
    }

    @Test
    fun `the camera is paused for the cooldown after a verdict`() {
        scan("abc")

        gate.isCoolingDown() shouldBe true
        gate.offer("def") shouldBe ScanGate.Admission.CoolingDown

        clock.advance(ScanGate.COOLDOWN_MS)
        gate.isCoolingDown() shouldBe false
        gate.offer("def") shouldBe ScanGate.Admission.Accepted
    }

    @Test
    fun `cooldownRemainingMs counts down and never goes negative`() {
        scan("abc")
        gate.cooldownRemainingMs() shouldBe ScanGate.COOLDOWN_MS

        clock.advance(400)
        gate.cooldownRemainingMs() shouldBe ScanGate.COOLDOWN_MS - 400

        clock.advance(ScanGate.COOLDOWN_MS)
        gate.cooldownRemainingMs() shouldBe 0
    }

    @Test
    fun `the same badge left in frame is deduped, not rescanned`() {
        scan("abc")

        // Past the cooldown but still inside the dedup window — the badge simply hasn't moved.
        clock.advance(ScanGate.COOLDOWN_MS + 100)
        gate.offer("abc") shouldBe ScanGate.Admission.Duplicate
    }

    @Test
    fun `the same badge presented again after the dedup window is a new scan`() {
        scan("abc")

        clock.advance(ScanGate.DEDUP_WINDOW_MS)
        gate.offer("abc") shouldBe ScanGate.Admission.Accepted
    }

    @Test
    fun `dedup is per token — a different badge scans straight after the cooldown`() {
        scan("abc")

        clock.advance(ScanGate.COOLDOWN_MS)
        gate.offer("def") shouldBe ScanGate.Admission.Accepted
    }

    @Test
    fun `whitespace around a token does not defeat dedup`() {
        scan("abc")

        clock.advance(ScanGate.COOLDOWN_MS)
        gate.offer("  abc  ") shouldBe ScanGate.Admission.Duplicate
    }

    @Test
    fun `reset clears dedup, cooldown and the in-flight flag`() {
        gate.offer("abc") shouldBe ScanGate.Admission.Accepted

        gate.reset()

        gate.isCoolingDown() shouldBe false
        gate.offer("abc") shouldBe ScanGate.Admission.Accepted
    }

    @Test
    fun `dedup memory stays bounded over a long shift`() {
        // ~20 scans/minute for 8 hours is ~10k distinct tokens. Retaining them all is pure
        // waste, and the leak would only show up late in a festival night — the worst time.
        repeat(5_000) { i ->
            clock.advance(ScanGate.DEDUP_WINDOW_MS)
            scan("token-$i")
        }

        // Only tokens that can still dedup something are worth keeping.
        gate.dedupMemorySize() shouldBeLessThan 100

        // …and expiry still works: the oldest token scans as new, not as a duplicate.
        clock.advance(ScanGate.DEDUP_WINDOW_MS)
        gate.offer("token-0") shouldBe ScanGate.Admission.Accepted
    }

    @Test
    fun `pruning never drops a token that is still inside its dedup window`() {
        // The real gate's cooldown (1400ms) is shorter than its dedup window (3500ms), so at
        // most two or three tokens are ever live at once — not enough to reach the prune
        // threshold. Widen the window and drop the cooldown so many entries stay live, and
        // check pruning is discriminating rather than just clearing the map.
        val wide = ScanGate(clock, dedupWindowMs = 60_000, cooldownMs = 0)

        repeat(200) { i ->
            wide.offer("token-$i") shouldBe ScanGate.Admission.Accepted
            wide.release()
            clock.advance(1)
        }

        wide.offer("token-0") shouldBe ScanGate.Admission.Duplicate
        wide.offer("token-199") shouldBe ScanGate.Admission.Duplicate
    }

    @Test
    fun `CR-66 a verdict settled late restarts that badge's dedup window and the cooldown`() {
        scan("abc") shouldBe ScanGate.Admission.Accepted
        clock.advance(2_300) // the server took 2.3 s
        gate.settle("abc")
        clock.advance(ScanGate.COOLDOWN_MS - 1)
        gate.offer("def") shouldBe ScanGate.Admission.CoolingDown
        clock.advance(2)
        // 3.7 s after the first offer, past the original 3.5 s window — still the same badge in frame.
        gate.offer("abc") shouldBe ScanGate.Admission.Duplicate
        gate.offer("def") shouldBe ScanGate.Admission.Accepted
    }

    @Test
    fun `RV2-F15 touch restarts a token's dedup window without a new cooldown`() {
        scan("abc") shouldBe ScanGate.Admission.Accepted
        clock.advance(10_000)
        gate.touch("abc")
        gate.offer("abc") shouldBe ScanGate.Admission.Duplicate
        gate.offer("def") shouldBe ScanGate.Admission.Accepted
    }
}
