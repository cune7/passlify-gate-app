package com.passlify.gate.storage

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The SQL the JVM fakes can only imitate (TST-32/34): the log prune, and a manifest download landing
 * atomically. On SQLCipher, as production runs.
 */
@RunWith(AndroidJUnit4::class)
class DaoTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: GateDatabase

    @Before
    fun setUp() {
        System.loadLibrary("sqlcipher")
        db = Room.inMemoryDatabaseBuilder(context, GateDatabase::class.java)
            .openHelperFactory(SupportOpenHelperFactory("dao-test-key".toByteArray()))
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() = db.close()

    private fun scan(id: String, ms: Long, sync: String) = ScanRow(
        clientScanId = id, scannedAt = "2026-12-11T19:00:00Z", scannedAtMs = ms, kind = if (sync == "PENDING") "ADMITTED_OFFLINE" else "REFUSED",
        sync = sync, qrToken = if (sync == "PENDING") "QR-$id" else null,
    )

    private fun entry(h: String, status: String = "VALID", name: String = "Ana") =
        ManifestEntryRow(h, "tt", "Parter", status, attendeeName = name)

    private fun meta(version: Long) = ManifestMetaRow(eventId = "e1", version = version, salt = "s", fetchedAt = "x")

    @Test
    fun pruneKeepsEveryQueuedRowAndOnlyTheNewestSettledOnes() {
        val scans = db.scans()
        // Queued rows older than everything else — exactly the ones a naive "keep newest N" would drop.
        (0 until 5).forEach { scans.put(scan("q$it", it.toLong(), "PENDING")) }
        (0 until 30).forEach { scans.put(scan("s$it", 1_000L + it, if (it % 3 == 0) "CONFLICT" else "SYNCED")) }

        scans.prune(10)

        val left = scans.all()
        assertEquals(5, left.count { it.sync == "PENDING" })
        assertTrue(left.filter { it.sync == "PENDING" }.all { it.qrToken != null })
        val settled = left.filter { it.sync != "PENDING" }.map { it.clientScanId }.toSet()
        assertEquals((20 until 30).map { "s$it" }.toSet(), settled)
        // Newest first.
        assertEquals(left.sortedByDescending { it.scannedAtMs }, left)
    }

    @Test
    fun pruneWithOnlyQueuedRowsDropsNothing() {
        (0 until 250).forEach { db.scans().put(scan("q$it", it.toLong(), "PENDING")) }
        db.scans().prune(10)
        assertEquals(250, db.scans().all().size)
    }

    @Test
    fun aFullDownloadReplacesTheEntriesAndADeltaAppliesOnTop() {
        val m = db.manifest()
        m.apply(meta(1), full = true, removed = emptyList(), entries = listOf(entry("a"), entry("b"), entry("c")))
        m.putLocalUse(LocalUseRow("a", "2026-12-11T19:30:00Z", "Ulaz A", confirmed = false))

        m.apply(meta(2), full = false, removed = listOf("b"), entries = listOf(entry("c", status = "VOID"), entry("d")))
        assertNull(m.entry("b"))
        assertEquals("VOID", m.entry("c")!!.status)
        assertNotNull(m.entry("d"))
        assertEquals(3, m.count())
        assertEquals(2L, m.meta()!!.version)

        m.apply(meta(3), full = true, removed = emptyList(), entries = listOf(entry("z")))
        assertEquals(listOf("z"), m.entries().map { it.entryHash })
        // A download never erases "this phone let them in".
        assertEquals(1, m.localUses().size)
    }

    @Test
    fun aDownloadsTicketTypesReachTheEntriesItDidNotCarry() {
        val m = db.manifest()
        m.apply(meta(1), full = true, removed = emptyList(), entries = listOf(entry("a"), entry("b")))
        m.applyAndRetype(
            meta(2), full = false, removed = emptyList(), entries = emptyList(),
            types = listOf(TicketTypeRow("tt", "Parter (produženo)", null, "2026-12-21T23:00:00Z")),
        )
        assertEquals(listOf("Parter (produženo)"), m.entries().map { it.ticketTypeName }.distinct())
        assertEquals("2026-12-21T23:00:00Z", m.entry("a")!!.validUntil)

        // RV2-F06: the same types again rewrite no row.
        m.retype("tt", "Parter (produženo)", null, "2026-12-21T23:00:00Z")
        db.query("SELECT changes()", null).use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }

    @Test
    fun aDeltaBiggerThanSqlitesVariableLimitLandsWhole() {
        val m = db.manifest()
        m.apply(meta(1), full = true, removed = emptyList(), entries = (0 until 1_500).map { entry("h$it") })
        m.apply(meta(2), full = false, removed = (0 until 1_200).map { "h$it" }, entries = emptyList())
        assertEquals(300, m.count())
    }

    @Test
    fun aFailedApplyLeavesThePreviousVersion() {
        val m = db.manifest()
        m.apply(meta(1), full = true, removed = emptyList(), entries = listOf(entry("a")))
        try {
            db.runInTransaction {
                m.apply(meta(2), full = true, removed = emptyList(), entries = listOf(entry("b")))
                error("crash mid-apply")
            }
        } catch (_: IllegalStateException) {
        }
        assertEquals(listOf("a"), m.entries().map { it.entryHash })
        assertEquals(1L, m.meta()!!.version)
    }

    @Test
    fun clearAllLeavesNoGuestList() {
        val m = db.manifest()
        m.apply(meta(1), full = true, removed = emptyList(), entries = listOf(entry("a")))
        m.putLocalUse(LocalUseRow("a", "x", null, confirmed = true))
        m.clearAll()
        assertEquals(0, m.count())
        assertNull(m.meta())
        assertTrue(m.localUses().isEmpty())
    }
}
