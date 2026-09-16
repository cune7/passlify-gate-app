package com.passlify.gate.platform

import android.os.SystemClock
import com.passlify.gate.domain.MonotonicClock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Monotonic time for dedup and cooldown.
 *
 * `elapsedRealtime()` deliberately, not `currentTimeMillis()`: wall-clock jumps when the
 * device syncs NTP or an operator changes the time, which would either wedge the cooldown
 * for hours or collapse the dedup window mid-shift.
 */
@Singleton
class AndroidMonotonicClock @Inject constructor() : MonotonicClock {
    override fun elapsedMs(): Long = SystemClock.elapsedRealtime()
}
