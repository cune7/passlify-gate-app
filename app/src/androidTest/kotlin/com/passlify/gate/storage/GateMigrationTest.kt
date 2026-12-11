package com.passlify.gate.storage

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * An app update mid-event must keep the unsynced queue (SEC-G-01 added `manifest_entry.tokenHash`).
 * Runs on SQLCipher, as production does.
 */
@RunWith(AndroidJUnit4::class)
class GateMigrationTest {

    init {
        System.loadLibrary("sqlcipher")
    }

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        GateDatabase::class.java,
        emptyList(),
        SupportOpenHelperFactory("migration-test-key".toByteArray()),
    )

    @Test
    fun v1ToV2KeepsTheQueueAndForcesAFullManifest() {
        helper.createDatabase(DB, 1).use { db ->
            db.execSQL("INSERT INTO session (id, eventId, name, scanning, credentialType, token) VALUES (0, 'e1', 'Neon', 1, 'device', 'pgd_x')")
            db.execSQL("INSERT INTO manifest_meta (id, eventId, version, salt, fetchedAt) VALUES (0, 'e1', 87, 'salt', '2026-12-11T19:00:00Z')")
            db.execSQL("INSERT INTO manifest_entry (entryHash, ticketTypeId, ticketTypeName, status, attendeeName) VALUES ('H1', 't', 'Parter', 'VALID', 'Zorana')")
            db.execSQL("INSERT INTO local_use (entryHash, at, confirmed) VALUES ('H1', '2026-12-11T19:30:00Z', 0)")
            db.execSQL(
                "INSERT INTO scan_queue (clientScanId, scannedAt, scannedAtMs, kind, sync, qrToken, entryHash) " +
                    "VALUES ('s-1', '2026-12-11T19:30:00Z', 1, 'ADMITTED_OFFLINE', 'PENDING', 'QR-1', 'H1')",
            )
        }

        val db = helper.runMigrationsAndValidate(DB, 2, true, GateMigrations.MIGRATION_1_2)

        db.query("SELECT qrToken, sync FROM scan_queue WHERE clientScanId = 's-1'").use {
            assertTrue("queued scan lost", it.moveToFirst())
            assertEquals("QR-1", it.getString(0))
            assertEquals("PENDING", it.getString(1))
        }
        db.query("SELECT token FROM session WHERE id = 0").use {
            assertTrue(it.moveToFirst())
            assertEquals("pgd_x", it.getString(0))
        }
        db.query("SELECT version FROM manifest_meta WHERE id = 0").use {
            assertTrue(it.moveToFirst())
            assertTrue("manifest version must be cleared to force a full download", it.isNull(0))
        }
        db.query("SELECT tokenHash, attendeeName FROM manifest_entry WHERE entryHash = 'H1'").use {
            assertTrue(it.moveToFirst())
            assertTrue(it.isNull(0))
            assertEquals("Zorana", it.getString(1))
        }
        db.query("SELECT COUNT(*) FROM local_use").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
        db.close()
    }

    private companion object {
        const val DB = "gate-migration-test.db"
    }
}
