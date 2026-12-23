package com.passlify.gate.storage

import android.content.Context
import android.database.sqlite.SQLiteDatabaseLockedException
import android.database.sqlite.SQLiteDiskIOException
import android.database.sqlite.SQLiteFullException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import java.security.KeyStoreException
import java.security.ProviderException
import javax.crypto.AEADBadTagException
import net.zetetic.database.sqlcipher.SQLiteNotADatabaseException
import org.junit.jupiter.api.Test

/**
 * CR-13: the event database (and with it the unsynced queue — the only record of offline admissions)
 * is given up only when nobody can ever open it again: a wrong or lost key. Everything else — a full
 * disk, a locked file, an I/O error, a failed migration, a Keystore hiccup — fails the open and is
 * retried, with the data still on disk.
 */
class GateStorageRecoveryTest {

    private val pass = "x'00'".toByteArray()
    private var cleaned = 0

    private fun openWith(vararg failures: Exception): String {
        val queue = ArrayDeque(failures.toList())
        return openOrStartClean(
            passphrase = { pass },
            open = { queue.removeFirstOrNull()?.let { throw it }; "db" },
            startClean = { cleaned++ },
            hasData = { false }, // nothing to lose: the automatic paths below only ever see no data
        )
    }

    @Test
    fun `with no data to keep, a key that does not open the file starts clean`() {
        openWith(SQLiteNotADatabaseException("file is not a database")) shouldBe "db"
        cleaned shouldBe 1
    }

    @Test
    fun `a full disk during a migration keeps the database and fails the open`() {
        shouldThrow<SQLiteFullException> { openWith(SQLiteFullException("database or disk is full")) }
        cleaned shouldBe 0
    }

    @Test
    fun `a locked file, an I-O error or a failed migration keep the database too`() {
        shouldThrow<SQLiteDatabaseLockedException> { openWith(SQLiteDatabaseLockedException("locked")) }
        shouldThrow<SQLiteDiskIOException> { openWith(SQLiteDiskIOException("disk I/O error")) }
        shouldThrow<IllegalStateException> { openWith(IllegalStateException("Migration didn't properly handle: scan_queue")) }
        cleaned shouldBe 0
    }

    @Test
    fun `a wrong key wrapped in another exception is still recognised (no data to keep)`() {
        openWith(RuntimeException("open failed", SQLiteNotADatabaseException("file is not a database"))) shouldBe "db"
        cleaned shouldBe 1
    }

    @Test
    fun `only an unwrap that can never succeed counts as a lost database key`() {
        DatabaseKey.isLost(AEADBadTagException("Tag mismatch")) shouldBe true
        DatabaseKey.isLost(DatabaseKey.WrappingKeyMissing()) shouldBe true
        DatabaseKey.isLost(KeyStoreException("keystore daemon busy")) shouldBe false
        DatabaseKey.isLost(ProviderException("Keystore operation failed")) shouldBe false
        DatabaseKey.isLost(IOException("read failed")) shouldBe false
    }

    @Test
    fun `an old install's file is discarded only when it can never be decrypted`() {
        LegacyFileStore.isUndecryptable(AEADBadTagException("Tag mismatch")) shouldBe true
        LegacyFileStore.isUndecryptable(KeyStoreException("keystore daemon busy")) shouldBe false
        LegacyFileStore.isUndecryptable(IOException("read failed")) shouldBe false
    }

    @Test
    fun `RV2-F01 a wrong or lost key over existing data is reported, never wiped automatically`() {
        shouldThrow<StorageUnrecoverable> {
            openOrStartClean(
                passphrase = { pass },
                open = { throw SQLiteNotADatabaseException("file is not a database") },
                startClean = { cleaned++ },
                hasData = { true },
            )
        }
        shouldThrow<StorageUnrecoverable> {
            openOrStartClean(passphrase = { null }, open = { "db" }, startClean = { cleaned++ }, hasData = { true })
        }
        cleaned shouldBe 0
    }

    @Test
    fun `RV2-F01 with no database file a lost key simply starts a new one — nothing to lose`() {
        openOrStartClean(passphrase = { if (cleaned == 0) null else pass }, open = { "db" }, startClean = { cleaned++ }, hasData = { false }) shouldBe "db"
        cleaned shouldBe 1
    }

    @Test
    fun `RV2-F02 an old install's files that can't be read right now block the storage instead of being skipped`() {
        val dir = java.nio.file.Files.createTempDirectory("gate").toFile()
        val storage = GateStorage(
            context = mockk<Context>(relaxed = true) { every { getDatabasePath(any()) } answers { java.io.File(dir, firstArg<String>()) } },
            key = mockk<DatabaseKey>(relaxed = true),
            legacy = mockk<LegacyFileStore>(relaxed = true) {
                every { hasAny() } returns true
                every { readText(any()) } throws KeyStoreException("keystore daemon busy")
            },
        )

        // Not "no event here" (the code screen, then a new event the next start would import over).
        shouldThrow<KeyStoreException> { storage.existing() }
        shouldThrow<KeyStoreException> { storage.db() }
    }

    @Test
    fun `RV3-F6 the unsynced-count hint is not written back after a close, nor without an event`() {
        val dir = java.nio.file.Files.createTempDirectory("gate").toFile()
        val storage = GateStorage(
            context = mockk<Context>(relaxed = true) {
                every { noBackupFilesDir } returns dir
                every { getDatabasePath(any()) } answers { java.io.File(dir, firstArg<String>()) }
            },
            key = mockk<DatabaseKey>(relaxed = true),
            legacy = mockk<LegacyFileStore>(relaxed = true) { every { hasAny() } returns false },
        )
        val hint = java.io.File(java.io.File(dir, "gate"), GateStorage.HINT_FILE)

        storage.recordUnsynced { 0 } // no event database open: nothing to warn about
        hint.exists() shouldBe false

        storage.destroy()
        storage.recordUnsynced { 0 } // a cancelled sync's late recount after the close
        hint.exists() shouldBe false
    }

    @Test
    fun `CR-67 after a close the database is not silently recreated by a late write`() {
        val storage = GateStorage(
            context = mockk<Context>(relaxed = true),
            key = mockk<DatabaseKey>(relaxed = true) { every { passphrase() } returns pass },
            legacy = mockk<LegacyFileStore>(relaxed = true) { every { hasAny() } returns false },
        )
        storage.destroy()

        shouldThrow<IllegalStateException> { storage.db() }.message shouldContain "closed"
    }
}

/** RV2-F07 / RV2-F08: which key and file failures can never heal. */
class KeyLossTest {

    private val aes: javax.crypto.SecretKey = javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test
    fun `RV2-F08 an old-install file shorter than its IV is undecryptable, like a truncated database key`() {
        val e = shouldThrow<Exception> { LegacyFileStore.open(ByteArray(5)) { aes } }
        LegacyFileStore.isUndecryptable(e) shouldBe true
    }

    @Test
    fun `RV2-F08 a file sealed under another key is undecryptable`() {
        val e = shouldThrow<Exception> { LegacyFileStore.open(ByteArray(40) { 7 }) { aes } }
        LegacyFileStore.isUndecryptable(e) shouldBe true
    }

    @Test
    fun `RV2-F07 RV3-F2 only a key that is gone for good counts as lost — a Keystore error does not`() {
        DatabaseKey.isLost(android.security.keystore.KeyPermanentlyInvalidatedException("invalidated")) shouldBe true
        DatabaseKey.isLost(DatabaseKey.WrappingKeyMissing()) shouldBe true
        // Android's provider throws a bare UnrecoverableKeyException for transient system errors too.
        DatabaseKey.isLost(java.security.UnrecoverableKeyException("Failed to obtain information about key")) shouldBe false
        DatabaseKey.isLost(KeyStoreException("busy")) shouldBe false
        // An old install's file is dropped only when its contents can't be authenticated — never on a
        // Keystore error of any kind.
        LegacyFileStore.isUndecryptable(java.security.UnrecoverableKeyException("Key not found")) shouldBe false
        LegacyFileStore.isUndecryptable(android.security.keystore.KeyPermanentlyInvalidatedException("invalidated")) shouldBe false
        LegacyFileStore.isUndecryptable(javax.crypto.AEADBadTagException("tag mismatch")) shouldBe true
    }
}
