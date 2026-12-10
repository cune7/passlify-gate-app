package com.passlify.gate.demo

import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.Roster
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.scan.SyncStatus
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * The demo night is a story the screenshots and the admin showcase tell together. Pin it, so a
 * tweak to the generator can't quietly turn "1,284 / 1,500" into something else.
 */
class DemoDatasetTest {

    private val data = DemoDataset()

    @Test
    fun `the headline matches the admin login showcase — 1,284 of 1,500`() {
        val view = Roster.build(data.entries)
        view.total shouldBe 1_500
        view.totalAdmitted shouldBe 1_284
    }

    @Test
    fun `nobody is in on the afterparty tier yet — it is not valid until later`() {
        Roster.build(data.entries).tiers.single { it.name == "Afterparty" }.admitted shouldBe 0
    }

    @Test
    fun `the log exercises every deny reason the domain models`() {
        data.journal.mapNotNull { it.reason }.toSet() shouldContainAll DenyReason.entries.toSet()
    }

    @Test
    fun `the log has both kinds of non-verdict problem`() {
        data.journal.map { it.kind }.toSet() shouldContainAll setOf(ScanRecord.Kind.CANT_VERIFY, ScanRecord.Kind.FAILED)
    }

    @Test
    fun `seven offline admits are queued, one past conflict is shown, one more conflicts on sync`() {
        data.journal.count { it.sync == SyncStatus.PENDING } shouldBe DemoDataset.PENDING
        data.journal.count { it.sync == SyncStatus.CONFLICT } shouldBe 1
        data.conflictsOnSync.size shouldBe 1
        data.journal.single { it.id in data.conflictsOnSync }.sync shouldBe SyncStatus.PENDING
    }

    @Test
    fun `it is the same night every time`() {
        DemoDataset(data.now).entries.map { it.attendeeName } shouldBe data.entries.map { it.attendeeName }
    }
}
