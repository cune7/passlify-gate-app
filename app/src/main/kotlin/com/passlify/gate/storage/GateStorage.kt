package com.passlify.gate.storage

import android.content.Context
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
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
 * open session, the guest list and the unsynced queue. They are never imported over a database that
 * already holds a session; once a new event's database exists they are deleted unread.
 *
 * **Can't open** (cold start): [existing] / [db] throw — a transient failure, or [StorageUnrecoverable]
 * when the file can never be read. The session layer blocks on that ("storage unavailable — retry")
 * instead of starting a new event over it; only the operator's explicit "start clean" ([destroy])
 * gives the data up.
 */
@Singleton
class GateStorage @Inject constructor(
    @ApplicationContext private val context: Context,
    private val key: DatabaseKey,
    private val legacy: LegacyFileStore,
) {
    @Volatile private var open: GateDatabase? = null
    private var migrated = false

    /**
     * Set by [destroy], cleared by [startEvent]. While set nothing may create the database again: a
     * download or a server answer that was in flight when the event closed would otherwise write the
     * closed event's guest list or scans into a fresh database with a fresh key (CR-67).
     */
    @Volatile private var closed = false

    /** The database, created if this event has none yet. Throws after [destroy] until [startEvent]. */
    @Synchronized
    fun db(): GateDatabase {
        check(!closed) { "event database closed — no event is open" }
        migrateLegacy()
        open?.let { return it }
        return openOrRecreate().also { open = it }
    }

    /** The database if one exists on disk (or an old install's files were just imported), else `null`. */
    @Synchronized
    fun existing(): GateDatabase? {
        if (closed) return null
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

    /**
     * How many admissions were unsynced when last counted, kept as a plain number **outside** the
     * database (no ticket or attendee data), so the "start clean" warning can say what would be lost
     * even when the database itself can't be opened. `null` when unknown.
     */
    fun unsyncedHint(): Int? = runCatching { hintFile.takeIf { it.isFile }?.readText()?.trim()?.toInt() }.getOrNull()

    /**
     * See [unsyncedHint]. Written only when the number changes, and only while an event database is
     * open: never after a close (a cancelled sync's late recount would bring the file back) and never
     * when there is no event (RV3-F6). Callers keep it off the scan path (RV3-F7). Guarded by its own
     * lock, never this class's monitor, so the file I/O can't hold up a scan's [db] (RVF-F33). The count
     * can lag the newest admissions, so the warning says "at least N" (RVF-F32).
     */
    fun recordUnsynced(count: () -> Int) {
        synchronized(hintLock) {
            // Read inside the lock: two writers can't write an older count after a newer one (LAST-F19).
            val count = count()
            if (closed || open == null || count == lastHint) return
            runCatching { hintFile.writeText(count.toString()) }.onSuccess { lastHint = count }
        }
    }

    private val hintLock = Any()

    private var lastHint: Int? = null
    private val hintFile by lazy { File(File(context.noBackupFilesDir, "gate").apply { mkdirs() }, HINT_FILE) }

    /** An event is being opened (a redeemed code): the database may be created again. */
    @Synchronized
    fun startEvent() {
        closed = false
        // A new event's database is about to exist: old 0.2.x files may never be imported over it.
        if (legacy.hasAny()) legacy.destroy()
    }

    /** Close-event wipe: database, WAL/SHM and key, all gone. The next event starts a new key. */
    @Synchronized
    fun destroy() {
        closed = true
        open?.let { runCatching { it.close() }.onFailure { e -> Log.w(TAG, "close failed", e) } }
        open = null
        context.deleteDatabase(NAME)
        key.destroy()
        legacy.destroy()
        synchronized(hintLock) {
            runCatching { hintFile.delete() }
            lastHint = null
        }
        Log.i(TAG, "event database wiped")
    }

    private fun openOrRecreate(): GateDatabase = openOrStartClean(
        passphrase = key::passphrase,
        open = { pass -> build(pass).also { it.openHelper.writableDatabase } },
        startClean = {
            context.deleteDatabase(NAME)
            key.destroy()
        },
        hasData = { context.getDatabasePath(NAME).isFile },
    )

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

    /**
     * Old 0.2.x files → rows, in one transaction, and only then delete the files.
     *
     * - **Never imported over an event database** (RV2-F02/F04): once a database with a session exists,
     *   the old files are history and are deleted unread.
     * - Files that can't be read **right now** (a Keystore hiccup, I/O) throw, like a database that can't
     *   be opened: the caller blocks (storage unavailable, retry) and nothing creates a new event's
     *   database meanwhile. Files that can never be decrypted are dropped by [LegacyFileStore.read].
     */
    private fun migrateLegacy() {
        if (migrated) return
        if (!legacy.hasAny()) {
            migrated = true
            return
        }
        if (context.getDatabasePath(NAME).isFile) {
            val db = open ?: openOrRecreate().also { open = it }
            if (db.session().get() != null) {
                // Deliberate, documented automatic deletion (GATE_APP_SPEC §8, RV3-F16): one event at a time,
                // and these files belong to an event no longer open here. Say what they held, when readable.
                val unsynced = runCatching {
                    LegacyImport.convert(
                        session = legacy.readText(LegacyFileStore.SESSION),
                        manifest = null,
                        scans = legacy.readText(LegacyFileStore.SCANS),
                    )?.scans?.count { it.sync == "PENDING" }
                }.getOrNull()
                Log.w(TAG, "event database already holds a session — old 0.2.x files dropped, not imported " +
                    "(unsynced scans in them: ${unsynced ?: "unknown"})")
                legacy.destroy()
                migrated = true
                return
            }
        }
        val result = LegacyImport.convert(
            session = legacy.readText(LegacyFileStore.SESSION),
            manifest = legacy.readText(LegacyFileStore.MANIFEST),
            scans = legacy.readText(LegacyFileStore.SCANS),
        )
        if (result == null) {
            Log.i(TAG, "legacy store had no session — dropped")
            legacy.destroy()
            migrated = true
            return
        }
        val db = open ?: openOrRecreate().also { open = it }
        // A failure rolls back and throws; the files stay and the next attempt imports them.
        db.runInTransaction {
            db.session().put(result.session)
            result.meta?.let { meta ->
                db.manifest().apply(meta, full = true, removed = emptyList(), entries = result.entries)
                result.localUses.forEach(db.manifest()::putLocalUse)
            }
            db.scans().putAll(result.scans)
        }
        legacy.destroy()
        migrated = true
        Log.i(TAG, "imported legacy store: ${result.entries.size} entries, ${result.scans.size} scans")
    }

    internal companion object {
        const val TAG = "GateStorage"
        const val NAME = "gate_event.db"
        const val HINT_FILE = "unsynced.count"
    }
}

/**
 * Opens the event database. When nobody can ever open what is there ([isUnreadable], or a lost key) and
 * [hasData] — it may hold the only record of offline admissions — this throws [StorageUnrecoverable]:
 * giving it up is the operator's explicit call ("start clean"), never an automatic wipe (RV2-F01). With
 * no database file there is nothing to lose, and a new key and database are started. Any other failure
 * propagates: the data stays and the open is retried. Pure so the rule is tested on the JVM.
 */
internal fun <T> openOrStartClean(
    passphrase: () -> ByteArray?,
    open: (ByteArray) -> T,
    startClean: () -> Unit,
    hasData: () -> Boolean,
): T {
    val pass = passphrase()
    val unreadable: Throwable? = if (pass != null) {
        try {
            return open(pass)
        } catch (e: Exception) {
            if (!isUnreadable(e)) throw e
            e
        }
    } else {
        null
    }
    if (hasData()) throw StorageUnrecoverable(unreadable ?: IllegalStateException("database key lost"))
    Log.i(GateStorage.TAG, "no event database to keep — starting a new key")
    startClean()
    return open(checkNotNull(passphrase()))
}

/** The event database exists but can never be opened (wrong or lost key, corrupt file). */
class StorageUnrecoverable(cause: Throwable?) : IllegalStateException("event database can never be opened", cause)

internal fun isUnreadable(e: Throwable): Boolean =
    generateSequence(e) { it.cause.takeIf { c -> c !== it } }.take(MAX_CAUSES).any {
        it is net.zetetic.database.sqlcipher.SQLiteNotADatabaseException ||
            it is android.database.sqlite.SQLiteDatabaseCorruptException
    }

private const val MAX_CAUSES = 8
