package com.passlify.gate.storage

import android.content.Context
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/**
 * Owns the event database (`GATE_APP_SPEC.md` §8): Room on **SQLCipher**, keyed by [DatabaseKey]
 * (a random per-event key, wrapped by the Android Keystore).
 *
 * Lifecycle — one database per event:
 * - **Created** when a session is first persisted ([db]); nothing is created just by starting the
 *   app ([existing] returns `null` when there is no file).
 * - **Destroyed** on close ([destroy]): the connection closes, the database, its WAL and SHM files
 *   are deleted, and the key — wrapped file and Keystore entry — is deleted with them.
 *
 * Durability: WAL with `synchronous = FULL`, so a committed transaction is fsynced before the call
 * returns — the "queue before you show green" write is on disk before the verdict exists.
 *
 * **Upgrading from 0.2.x** (encrypted files, [LegacyFileStore]): on first access the old files are
 * imported in one transaction ([LegacyImport]) and only then deleted — an update mid-event keeps the
 * open session, the guest list and the unsynced queue.
 */
@Singleton
class GateStorage @Inject constructor(
    @ApplicationContext private val context: Context,
    private val key: DatabaseKey,
    private val legacy: LegacyFileStore,
) {
    @Volatile private var open: GateDatabase? = null
    private var migrated = false

    /** The database, created if this event has none yet. */
    @Synchronized
    fun db(): GateDatabase {
        migrateLegacy()
        open?.let { return it }
        return openOrRecreate().also { open = it }
    }

    /** The database if one exists on disk (or an old install's files were just imported), else `null`. */
    @Synchronized
    fun existing(): GateDatabase? {
        migrateLegacy()
        open?.let { return it }
        if (!context.getDatabasePath(NAME).isFile) return null
        return db()
    }

    /**
     * When the event database was last written (the newest of the file and its WAL), or `null` when
     * there is none. Feeds the 7-day backstop purge.
     */
    fun lastWriteAt(): java.time.Instant? {
        val main = context.getDatabasePath(NAME)
        if (!main.isFile) return null
        val newest = listOf(main, java.io.File(main.path + "-wal")).filter { it.isFile }.maxOf { it.lastModified() }
        return java.time.Instant.ofEpochMilli(newest)
    }

    /** Closes the connection without deleting anything — what a process death does. Tests only. */
    @VisibleForTesting
    @Synchronized
    fun closeConnection() {
        open?.close()
        open = null
        migrated = false
    }

    /** Close-event wipe: database, WAL/SHM and key, all gone. The next event starts a new key. */
    @Synchronized
    fun destroy() {
        open?.let { runCatching { it.close() }.onFailure { e -> Log.w(TAG, "close failed", e) } }
        open = null
        context.deleteDatabase(NAME)
        key.destroy()
        legacy.destroy()
        Log.i(TAG, "event database wiped")
    }

    private fun openOrRecreate(): GateDatabase {
        val pass = key.passphrase()
        if (pass != null) {
            try {
                return build(pass).also { it.openHelper.writableDatabase }
            } catch (e: Exception) {
                // A key that doesn't open the file can't be fixed by retrying: whatever is in there is
                // unreadable to everyone, including us. Start clean rather than crash at the door.
                Log.e(TAG, "event database unreadable — starting clean", e)
            }
        } else {
            Log.e(TAG, "database key lost — starting clean")
        }
        context.deleteDatabase(NAME)
        key.destroy()
        return build(checkNotNull(key.passphrase())).also { it.openHelper.writableDatabase }
    }

    private fun build(passphrase: ByteArray): GateDatabase {
        System.loadLibrary("sqlcipher")
        return Room.databaseBuilder(context, GateDatabase::class.java, NAME)
            .openHelperFactory(SupportOpenHelperFactory(passphrase))
            // The scan path is synchronous by contract — see GateDatabase.
            .allowMainThreadQueries()
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            // Upgrades go through real migrations — an update mid-event must keep the unsynced queue.
            // Only a downgrade (never shipped) may drop the tables.
            .addMigrations(*GateMigrations.ALL)
            .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
            .addCallback(
                object : RoomDatabase.Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        db.query("PRAGMA synchronous = FULL").use { it.moveToFirst() }
                    }
                },
            )
            .build()
    }

    /** Old files → rows, in one transaction, and only then delete the files. At most once per process. */
    private fun migrateLegacy() {
        if (migrated) return
        migrated = true
        if (!legacy.hasAny()) return
        val result = runCatching {
            LegacyImport.convert(
                session = legacy.readText(LegacyFileStore.SESSION),
                manifest = legacy.readText(LegacyFileStore.MANIFEST),
                scans = legacy.readText(LegacyFileStore.SCANS),
            )
        }.onFailure { Log.e(TAG, "legacy store unreadable", it) }.getOrNull()
        if (result == null) {
            Log.i(TAG, "legacy store had no session — dropped")
            legacy.destroy()
            return
        }
        val db = open ?: openOrRecreate().also { open = it }
        try {
            db.runInTransaction {
                db.session().put(result.session)
                result.meta?.let { meta ->
                    db.manifest().apply(meta, full = true, removed = emptyList(), entries = result.entries)
                    result.localUses.forEach(db.manifest()::putLocalUse)
                }
                db.scans().putAll(result.scans)
            }
        } catch (e: Exception) {
            // Rolled back; the files stay for the next start to try again.
            Log.e(TAG, "legacy import failed", e)
            return
        }
        legacy.destroy()
        Log.i(TAG, "imported legacy store: ${result.entries.size} entries, ${result.scans.size} scans")
    }

    internal companion object {
        const val TAG = "GateStorage"
        const val NAME = "gate_event.db"
    }
}
