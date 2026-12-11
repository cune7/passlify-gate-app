package com.passlify.gate.storage

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import java.time.Instant
import org.junit.jupiter.api.Test

/** What 0.2.x wrote to its encrypted files, decrypted — the exact JSON an updated install finds. */
class LegacyImportTest {

    private val now = Instant.parse("2026-12-11T20:00:00Z")

    private val session = """{"eventId":"ev-1","name":"Koncert","gate":"Ulaz A","scanning":true,
        "credentialType":"device","token":"pgd_abc","expiresAt":"2026-12-12T04:00:00Z"}"""

    private val manifest = """{"eventId":"ev-1","version":7,"salt":"c2FsdA","entries":[
        {"h":"H1","tt":"t1","tn":"Parter","s":"VALID","n":"Ana Anić","sn":"A1B2"},
        {"h":"H2","tt":"t1","tn":"Parter","s":"USED","u":"2026-12-11T19:00:00Z","ug":"Ulaz B"}]}"""

    private val scans = """{"records":[
        {"id":"s-1","at":"2026-12-11T19:30:00.123456Z","gate":"Ulaz A","kind":"ADMITTED_OFFLINE","sync":"PENDING","qr":"QR1","h":"H1"},
        {"id":"s-2","at":"2026-12-11T19:31:00Z","kind":"REFUSED","reason":"ALREADY_USED","sync":"NOT_QUEUED"},
        {"id":"bad","at":"not-a-time","kind":"ADMITTED","sync":"NOT_QUEUED"}],
        "confirmed":{"H3":{"at":"2026-12-11T19:20:00Z","gate":"Ulaz A"}}}"""

    @Test
    fun `an open event survives the update - session, manifest and the unsynced queue`() {
        val r = LegacyImport.convert(session, manifest, scans, now).shouldNotBeNull()

        r.session.eventId shouldBe "ev-1"
        r.session.token shouldBe "pgd_abc"
        r.session.scanning shouldBe true
        r.meta.shouldNotBeNull().version shouldBe 7
        r.entries.map { it.entryHash } shouldContainExactlyInAnyOrder listOf("H1", "H2")
        r.entries.first { it.entryHash == "H2" }.serverUsedGate shouldBe "Ulaz B"

        val queued = r.scans.first { it.clientScanId == "s-1" }
        queued.sync shouldBe "PENDING"
        queued.qrToken shouldBe "QR1"
        queued.entryHash shouldBe "H1"
        queued.scannedAt shouldBe "2026-12-11T19:30:00.123456Z"
        queued.toRecord().at shouldBe Instant.parse("2026-12-11T19:30:00.123456Z")
    }

    @Test
    fun `an unreadable row is dropped, not the whole import`() {
        val r = LegacyImport.convert(session, manifest, scans, now).shouldNotBeNull()
        r.scans.map { it.clientScanId } shouldContainExactlyInAnyOrder listOf("s-1", "s-2")
    }

    @Test
    fun `the local overlay is rebuilt - offline admits provisional, online admits confirmed`() {
        val r = LegacyImport.convert(session, manifest, scans, now).shouldNotBeNull()
        r.localUses.first { it.entryHash == "H1" }.confirmed shouldBe false
        r.localUses.first { it.entryHash == "H3" }.confirmed shouldBe true
    }

    @Test
    fun `no session - nothing is imported, the orphaned guest list is dropped`() {
        LegacyImport.convert(null, manifest, scans, now).shouldBeNull()
        LegacyImport.convert("{garbage", manifest, scans, now).shouldBeNull()
    }

    @Test
    fun `a manifest for another event is not imported`() {
        val r = LegacyImport.convert(session, manifest.replace("ev-1", "ev-2"), scans, now).shouldNotBeNull()
        r.meta.shouldBeNull()
        r.entries.shouldBeEmpty()
        r.localUses.shouldBeEmpty()
    }
}
