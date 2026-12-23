package com.passlify.gate.storage

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert

/**
 * The open event's data — session, manifest (the guest list), local admissions, scan log + queue.
 * SQLCipher-encrypted, opened through [GateStorage], deleted file-and-key on close.
 *
 * DAOs are **synchronous** on purpose: the scan path is synchronous end to end (the queue row must be
 * on disk before the verdict exists), so the database allows main-thread queries. Every hot-path
 * statement is a primary-key read or a one-row write.
 *
 * **Migrations are real** ([GateMigrations]): the database lives for one event, but an app update can
 * land mid-event with an unsynced queue in it, and that queue must survive. Every [version] bump
 * ships a Migration and an exported schema (`app/schemas/`).
 */
@Database(
    entities = [SessionRow::class, ManifestMetaRow::class, ManifestEntryRow::class, LocalUseRow::class, ScanRow::class],
    version = 2,
    exportSchema = true,
)
abstract class GateDatabase : RoomDatabase() {
    abstract fun session(): SessionDao
    abstract fun manifest(): ManifestDao
    abstract fun scans(): ScanDao
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM session WHERE id = 0")
    fun get(): SessionRow?

    @Upsert
    fun put(row: SessionRow)
}

@Dao
interface ManifestDao {
    @Query("SELECT * FROM manifest_meta WHERE id = 0")
    fun meta(): ManifestMetaRow?

    @Upsert
    fun putMeta(row: ManifestMetaRow)

    /** The hot path: one primary-key lookup per scan. */
    @Query("SELECT * FROM manifest_entry WHERE entryHash = :hash")
    fun entry(hash: String): ManifestEntryRow?

    @Query("SELECT * FROM manifest_entry")
    fun entries(): List<ManifestEntryRow>

    @Query("SELECT COUNT(*) FROM manifest_entry")
    fun count(): Int

    @Upsert
    fun putEntries(rows: List<ManifestEntryRow>)

    @Query("DELETE FROM manifest_entry WHERE entryHash IN (:hashes)")
    fun removeEntries(hashes: List<String>)

    @Query("DELETE FROM manifest_entry")
    fun clearEntries()

    @Query("SELECT * FROM local_use")
    fun localUses(): List<LocalUseRow>

    @Upsert
    fun putLocalUse(row: LocalUseRow)

    @Query("DELETE FROM local_use")
    fun clearLocalUses()

    @Query("DELETE FROM manifest_meta")
    fun clearMeta()

    /** A different event, or a manifest with no session: nothing of the old guest list stays. */
    @Transaction
    fun clearAll() {
        clearEntries()
        clearLocalUses()
        clearMeta()
    }

    /**
     * The guest list and its meta, but **not** this device's own admissions (`local_use`): they are the
     * only record of whom this phone let in before the server heard of it (RV2-F12).
     */
    @Transaction
    fun clearManifest() {
        clearEntries()
        clearMeta()
    }

    /** One delta (or full download) lands atomically: a crash mid-apply leaves the previous version. */
    @Transaction
    fun apply(meta: ManifestMetaRow, full: Boolean, removed: List<String>, entries: List<ManifestEntryRow>) {
        if (full) clearEntries()
        removed.chunked(MAX_VARS).forEach(::removeEntries)
        entries.chunked(MAX_VARS).forEach(::putEntries)
        putMeta(meta)
    }

    /**
     * A ticket type's fields, copied into every one of its entries (CR-70). Only rows whose values differ
     * are rewritten: SQLite rewrites a row even when an UPDATE sets the same values (RV2-F06).
     */
    @Query(
        """UPDATE manifest_entry SET ticketTypeName = :name, validFrom = :validFrom, validUntil = :validUntil
           WHERE ticketTypeId = :ticketTypeId
             AND (ticketTypeName IS NOT :name OR validFrom IS NOT :validFrom OR validUntil IS NOT :validUntil)""",
    )
    fun retype(ticketTypeId: String, name: String, validFrom: String?, validUntil: String?)

    /** [apply], then the download's current ticket types onto every entry held — in one transaction. */
    @Transaction
    fun applyAndRetype(meta: ManifestMetaRow, full: Boolean, removed: List<String>, entries: List<ManifestEntryRow>, types: List<TicketTypeRow>) {
        apply(meta, full, removed, entries)
        types.forEach { retype(it.id, it.name, it.validFrom, it.validUntil) }
    }
}

/** Below SQLite's bound-parameter limit. */
private const val MAX_VARS = 500

@Dao
interface ScanDao {
    @Query("SELECT * FROM scan_queue ORDER BY scannedAtMs DESC")
    fun all(): List<ScanRow>

    @Query("SELECT * FROM scan_queue WHERE clientScanId = :id")
    fun get(id: String): ScanRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun put(row: ScanRow)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun putAll(rows: List<ScanRow>)

    /** The log keeps every queued row and the newest [keep] of the rest. */
    @Query(
        """DELETE FROM scan_queue WHERE sync != 'PENDING' AND clientScanId NOT IN
           (SELECT clientScanId FROM scan_queue WHERE sync != 'PENDING' ORDER BY scannedAtMs DESC LIMIT :keep)""",
    )
    fun prune(keep: Int)
}
