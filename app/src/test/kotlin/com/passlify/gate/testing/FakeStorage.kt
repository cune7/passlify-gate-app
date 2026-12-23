package com.passlify.gate.testing

import com.passlify.gate.storage.GateDatabase
import com.passlify.gate.storage.GateStorage
import com.passlify.gate.storage.LocalUseRow
import com.passlify.gate.storage.ManifestDao
import com.passlify.gate.storage.ManifestEntryRow
import com.passlify.gate.storage.ManifestMetaRow
import com.passlify.gate.storage.ScanDao
import com.passlify.gate.storage.ScanRow
import com.passlify.gate.storage.SessionDao
import com.passlify.gate.storage.SessionRow
import io.mockk.every
import io.mockk.mockk
import java.time.Instant
import java.util.concurrent.Callable

/**
 * The event database for JVM tests: in-memory DAOs behind a mocked [GateDatabase] and [GateStorage].
 * Transactions are real in the one way that matters here — a throw inside one rolls every table back.
 * The SQL itself (prune, apply) is checked against Room on the device (`androidTest/.../DaoTest`).
 */
class FakeScanDao : ScanDao {
    val rows = LinkedHashMap<String, ScanRow>()

    /** Set to make every write throw — a full disk, a closed database. */
    var failWrites = false
    var pruneCalls = 0

    /** Set to make reading the log throw — a transient SQLite error on the first read. */
    var failReads = false
    /** Full reads of the log so far. */
    var reads = 0
    override fun all(): List<ScanRow> {
        reads++
        check(!failReads) { "disk I/O error" }
        return rows.values.sortedByDescending { it.scannedAtMs }
    }
    override fun get(id: String): ScanRow? = rows[id]
    override fun put(row: ScanRow) {
        check(!failWrites) { "disk full" }
        rows[row.clientScanId] = row
    }

    override fun putAll(rows: List<ScanRow>) = rows.forEach(::put)

    override fun prune(keep: Int) {
        pruneCalls++
        val keepIds = rows.values.filter { it.sync != "PENDING" }.sortedByDescending { it.scannedAtMs }.take(keep).map { it.clientScanId }.toSet()
        rows.values.removeAll { it.sync != "PENDING" && it.clientScanId !in keepIds }
    }
}

class FakeManifestDao : ManifestDao {
    var meta: ManifestMetaRow? = null
    val entries = LinkedHashMap<String, ManifestEntryRow>()
    val localUses = LinkedHashMap<String, LocalUseRow>()
    var failLocalUse = false
    /** Set to make a manifest download's write throw — a full disk, a database closed underneath. */
    var failApply = false
    /** Runs while [entries] is being read, after the rows were taken — a write racing the read. */
    var onEntriesRead: () -> Unit = {}
    var applyCalls = 0

    override fun meta(): ManifestMetaRow? = meta
    override fun putMeta(row: ManifestMetaRow) {
        meta = row
    }

    override fun entry(hash: String): ManifestEntryRow? = entries[hash]
    override fun entries(): List<ManifestEntryRow> {
        val read = entries.values.toList()
        onEntriesRead()
        return read
    }
    override fun count(): Int = entries.size
    /** Entry rows written by downloads (inserts, upserts and re-typed rows). */
    var entryRowWrites = 0
    var retypeCalls = 0
    override fun putEntries(rows: List<ManifestEntryRow>) = rows.forEach {
        entryRowWrites++
        entries[it.entryHash] = it
    }
    override fun removeEntries(hashes: List<String>) = hashes.forEach { entries.remove(it) }
    override fun clearEntries() = entries.clear()
    /** Set to make reading the local admissions throw — an I/O error during restore. */
    var failLocalUsesRead = false
    /** Runs while local admissions are read — something racing a restore. */
    var onLocalUsesRead: () -> Unit = {}
    override fun localUses(): List<LocalUseRow> {
        onLocalUsesRead()
        check(!failLocalUsesRead) { "disk I/O error" }
        return localUses.values.toList()
    }
    override fun putLocalUse(row: LocalUseRow) {
        check(!failLocalUse) { "disk full" }
        localUses[row.entryHash] = row
    }

    override fun clearLocalUses() = localUses.clear()
    /** Like the SQL: rewrites only the rows of the type whose values differ. */
    override fun retype(ticketTypeId: String, name: String, validFrom: String?, validUntil: String?) {
        retypeCalls++
        entries.replaceAll { _, e ->
            if (e.ticketTypeId == ticketTypeId && (e.ticketTypeName != name || e.validFrom != validFrom || e.validUntil != validUntil)) {
                entryRowWrites++
                e.copy(ticketTypeName = name, validFrom = validFrom, validUntil = validUntil)
            } else {
                e
            }
        }
    }
    override fun clearMeta() {
        meta = null
    }

    override fun apply(meta: ManifestMetaRow, full: Boolean, removed: List<String>, entries: List<ManifestEntryRow>) {
        applyCalls++
        check(!failApply) { "disk full" }
        super.apply(meta, full, removed, entries)
    }
}

class FakeSessionDao : SessionDao {
    var row: SessionRow? = null
    var failWrites = false
    override fun get(): SessionRow? = row
    override fun put(row: SessionRow) {
        check(!failWrites) { "disk full" }
        this.row = row
    }
}

class FakeStorage(
    /** Whether the database file exists before anything is written (an event was open at start). */
    exists: Boolean = true,
    var lastWrite: Instant? = null,
) {
    val scans = FakeScanDao()
    val manifest = FakeManifestDao()
    val session = FakeSessionDao()
    var onDisk = exists
        private set
    var destroyed = 0
        private set

    /** Like [GateStorage]: after [GateStorage.destroy] nothing creates the database until [GateStorage.startEvent]. */
    var closed = false
        private set

    /** Set to make opening the database throw — a busy Keystore, a failed migration, a lost key. */
    var failOpen: Exception? = null
    var hint: Int? = null

    /** Set to make every transaction fail at commit, after its body ran — an fsync that fails. */
    var failCommit = false

    val db: GateDatabase = mockk {
        every { scans() } returns scans
        every { manifest() } returns manifest
        every { session() } returns session
        every { runInTransaction(any<Runnable>()) } answers { transaction { firstArg<Runnable>().run() } }
        every { runInTransaction(any<Callable<Any?>>()) } answers { transaction { firstArg<Callable<Any?>>().call() } }
    }

    val storage: GateStorage = mockk {
        every { db() } answers {
            check(!closed) { "event database closed — no event is open" }
            failOpen?.let { throw it }
            onDisk = true
            db
        }
        every { existing() } answers {
            if (onDisk && !closed) failOpen?.let { throw it }
            if (onDisk && !closed) db else null
        }
        every { unsyncedHint() } answers { hint }
        every { recordUnsynced(any()) } answers { hint = firstArg<() -> Int>()() }
        every { startEvent() } answers { closed = false }
        every { lastWriteAt() } answers { if (onDisk) lastWrite else null }
        every { destroy() } answers {
            destroyed++
            hint = null
            closed = true
            onDisk = false
            scans.rows.clear()
            manifest.entries.clear()
            manifest.localUses.clear()
            manifest.meta = null
            session.row = null
        }
    }

    private fun <T> transaction(body: () -> T): T {
        val scanSnap = LinkedHashMap(scans.rows)
        val useSnap = LinkedHashMap(manifest.localUses)
        val entrySnap = LinkedHashMap(manifest.entries)
        val metaSnap = manifest.meta
        val sessionSnap = session.row
        try {
            return body().also { check(!failCommit) { "commit failed" } }
        } catch (e: Throwable) {
            scans.rows.clear(); scans.rows.putAll(scanSnap)
            manifest.localUses.clear(); manifest.localUses.putAll(useSnap)
            manifest.entries.clear(); manifest.entries.putAll(entrySnap)
            manifest.meta = metaSnap
            session.row = sessionSnap
            throw e
        }
    }
}
