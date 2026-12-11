package com.passlify.gate.live

import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.scan.SyncStatus
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import java.time.Instant
import org.junit.jupiter.api.Test

class StoreRulesTest {

    private val t0 = Instant.parse("2026-12-11T19:00:00Z")

    private fun rec(i: Int, sync: SyncStatus) =
        ScanRecord("s-$i", t0.plusSeconds(i.toLong()), null, ScanRecord.Kind.ADMITTED, sync = sync)

    @Test
    fun `the log cap never drops a queued row`() {
        val queued = (0 until 5).map { rec(it, SyncStatus.PENDING) }
        val settled = (5 until 50).map { rec(it, SyncStatus.SYNCED) }
        val kept = capped(queued + settled, keep = 10)
        kept shouldHaveSize 15
        kept.count { it.sync == SyncStatus.PENDING } shouldBe 5
        kept.first().id shouldBe "s-49"
    }

    @Test
    fun `a confirmed admission replaces a provisional one, never the other way`() {
        val provisional = LiveTicketManifest.LocalUse(t0, "A", confirmed = false)
        val confirmed = LiveTicketManifest.LocalUse(t0.plusSeconds(5), "B", confirmed = true)
        mergeLocalUse(null, provisional) shouldBe provisional
        mergeLocalUse(provisional, confirmed) shouldBe confirmed
        mergeLocalUse(confirmed, provisional) shouldBe confirmed
        mergeLocalUse(provisional, provisional.copy(at = t0.plusSeconds(9))) shouldBe provisional
    }
}
