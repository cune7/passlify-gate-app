package com.passlify.gate.storage

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.security.KeyStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The real thing on a device: SQLCipher, the Keystore, the files on disk. */
@RunWith(AndroidJUnit4::class)
class GateStorageTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val legacy = LegacyFileStore(context)
    private val key = DatabaseKey(context)
    private lateinit var storage: GateStorage

    private val dbFile get() = context.getDatabasePath(GateStorage.NAME)
    private val keyFile get() = File(File(context.noBackupFilesDir, "gate"), DatabaseKey.FILE)

    @Before
    fun setUp() {
        storage = GateStorage(context, key, legacy)
        storage.destroy()
        storage = GateStorage(context, key, legacy)
    }

    @After
    fun tearDown() = storage.destroy()

    private fun queued(id: String) = ScanRow(
        clientScanId = id, scannedAt = "2026-12-11T19:30:00Z", scannedAtMs = 1, kind = "ADMITTED_OFFLINE",
        sync = "PENDING", qrToken = "QR-$id", entryHash = "H-$id", attendeeName = "Zorana Plaintext",
    )

    @Test
    fun nothingIsCreatedUntilAnEventIsOpened() {
        assertNull(storage.existing())
        assertFalse(dbFile.exists())
    }

    @Test
    fun aQueuedScanSurvivesAProcessDeath() {
        storage.db().scans().put(queued("s-1"))
        storage.closeConnection()

        val reopened = GateStorage(context, key, legacy)
        val row = reopened.existing()?.scans()?.get("s-1")
        assertNotNull(row)
        assertEquals("QR-s-1", row!!.qrToken)
        reopened.closeConnection()
    }

    @Test
    fun theFileOnDiskIsEncrypted() {
        storage.db().scans().put(queued("s-1"))
        storage.db().manifest().putEntries(listOf(ManifestEntryRow("H1", "t", "Parter", "VALID", attendeeName = "Zorana Plaintext")))
        storage.closeConnection()

        val bytes = dbFile.readBytes()
        assertFalse("plain SQLite header", String(bytes, 0, 15, Charsets.US_ASCII) == "SQLite format 3")
        assertFalse("attendee name in clear", String(bytes, Charsets.ISO_8859_1).contains("Zorana Plaintext"))
    }

    @Test
    fun closeWipesTheDatabaseAndItsKey() {
        storage.db().scans().put(queued("s-1"))
        assertTrue(dbFile.exists())
        assertTrue(keyFile.exists())

        storage.destroy()

        assertFalse(dbFile.exists())
        assertFalse(File(dbFile.path + "-wal").exists())
        assertFalse(File(dbFile.path + "-shm").exists())
        assertFalse(keyFile.exists())
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        assertFalse(ks.containsAlias(DatabaseKey.ALIAS))
        assertNull(GateStorage(context, key, legacy).existing())
    }

    @Test
    fun anOldInstallsOpenEventIsImportedAndTheFilesDeleted() {
        legacy.writeText(LegacyFileStore.SESSION, """{"eventId":"ev-1","name":"Koncert","credentialType":"device","token":"pgd_x"}""")
        legacy.writeText(LegacyFileStore.MANIFEST, """{"eventId":"ev-1","version":3,"salt":"c2FsdA","entries":[{"h":"H1","tt":"t","tn":"Parter","s":"VALID"}]}""")
        legacy.writeText(
            LegacyFileStore.SCANS,
            """{"records":[{"id":"s-1","at":"2026-12-11T19:30:00Z","kind":"ADMITTED_OFFLINE","sync":"PENDING","qr":"QR1","h":"H1"}]}""",
        )

        val db = storage.existing()
        assertNotNull(db)
        assertEquals("pgd_x", db!!.session().get()?.token)
        assertNotNull(db.manifest().entry("H1"))
        assertEquals("QR1", db.scans().get("s-1")?.qrToken)
        assertEquals(1, db.manifest().localUses().size)
        assertFalse(legacy.hasAny())
    }

    @Test
    fun anOldInstallsOrphanedFilesAreDroppedNotImported() {
        legacy.writeText(LegacyFileStore.MANIFEST, """{"eventId":"ev-1","version":3,"salt":"c2FsdA","entries":[]}""")
        assertNull(storage.existing())
        assertFalse(legacy.hasAny())
    }

    // --- TST-35: a key that no longer opens the database is a clean reset, never a crash -------------

    private fun writeThenDie() {
        storage.db().scans().put(queued("s-1"))
        storage.db().session().put(SessionRow(eventId = "ev-1", name = "Koncert", credentialType = "device", token = "pgd_x"))
        storage.closeConnection()
    }

    private fun assertCleanReset() {
        val reopened = GateStorage(context, key, legacy)
        val db = reopened.existing()
        assertNotNull("a database file exists, so a (fresh) database is returned", db)
        assertNull("nothing of the unreadable event survives", db!!.session().get())
        assertTrue(db.scans().all().isEmpty())
        // And the fresh one works, with a fresh key.
        db.scans().put(queued("s-2"))
        assertEquals("QR-s-2", db.scans().get("s-2")?.qrToken)
        assertTrue(keyFile.exists())
        reopened.closeConnection()
    }

    @Test
    fun aKeystoreThatLostTheWrappingKeyStartsClean() {
        writeThenDie()
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(DatabaseKey.ALIAS)
        assertCleanReset()
    }

    @Test
    fun aCorruptedWrappedKeyStartsClean() {
        writeThenDie()
        keyFile.writeBytes(ByteArray(60) { 7 })
        assertCleanReset()
    }

    @Test
    fun aDatabaseFromAnotherKeyStartsClean() {
        writeThenDie()
        // The key is gone but the file stayed (a crash between the two deletes): a new key can't open it.
        key.destroy()
        assertCleanReset()
    }
}
