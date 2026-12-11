package com.passlify.gate.storage

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Schema migrations for [GateDatabase]. An update can arrive mid-event; the session, the guest list
 * and — above all — the unsynced scan queue must come through it intact.
 */
object GateMigrations {

    /**
     * v1 → v2 (SEC-G-01): `manifest_entry.tokenHash`. Existing entries have none, so the stored
     * manifest version is cleared: the next refresh is a **full** download that fills every entry's
     * hash (a delta would only fill the ones that changed). The queue, the session and this device's
     * own admissions (`local_use`) are untouched.
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `manifest_entry` ADD COLUMN `tokenHash` TEXT")
            db.execSQL("UPDATE `manifest_meta` SET `version` = NULL")
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2)
}
