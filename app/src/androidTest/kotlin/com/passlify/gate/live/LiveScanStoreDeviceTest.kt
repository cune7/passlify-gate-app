package com.passlify.gate.live

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.passlify.gate.api.GateApiClient
import com.passlify.gate.config.DeviceIdentity
import com.passlify.gate.domain.Admission
import com.passlify.gate.domain.ManifestHasher
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.scan.SyncStatus
import com.passlify.gate.session.AppScope
import com.passlify.gate.session.Connectivity
import com.passlify.gate.session.DoorMemory
import com.passlify.gate.session.GateSession
import com.passlify.gate.session.SessionStore
import com.passlify.gate.storage.DatabaseKey
import com.passlify.gate.storage.GateStorage
import com.passlify.gate.storage.LegacyFileStore
import com.passlify.gate.storage.ManifestEntryRow
import com.passlify.gate.storage.ManifestMetaRow
import com.passlify.gate.storage.SessionRow
import java.time.Instant
import java.util.Base64
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TST-32 on the real thing: an offline admission is on the encrypted disk when `recordAdmission`
 * returns, and a process death right after the green screen loses nothing — the queue row, its token
 * and "this phone let them in" all come back.
 */
@RunWith(AndroidJUnit4::class)
class LiveScanStoreDeviceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val key = DatabaseKey(context)
    private val legacy = LegacyFileStore(context)
    private val salt = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32) { it.toByte() })
    private val ticket = "11111111-1111-1111-1111-111111111111"
    private val hash = ManifestHasher.fromWire(salt).hash(ticket)!!
    private val offline = object : Connectivity {
        override val online = MutableStateFlow(false)
    }
    private val scopes = mutableListOf<AppScope>()
    private lateinit var storage: GateStorage

    private class World(val storage: GateStorage, val session: SessionStore, val manifest: LiveTicketManifest, val store: LiveScanStore)

    private fun world(storage: GateStorage): World {
        val scope = AppScope().also(scopes::add)
        // Nothing listens there: with the device offline nothing is sent anyway.
        val api = GateApiClient(OkHttpClient(), { "http://127.0.0.1:9" }, { null }, "test")
        val session = SessionStore({ }, storage, scope, DoorMemory(context))
        val manifest = LiveTicketManifest(api, session, storage, offline, scope)
        val store = LiveScanStore(api, manifest, session, offline, DeviceIdentity(context), ServerClock(), storage, scope, com.passlify.gate.scan.SyncScheduler.None)
        return World(storage, session, manifest, store)
    }

    @Before
    fun setUp() {
        storage = GateStorage(context, key, legacy)
        storage.destroy()
        storage = GateStorage(context, key, legacy)
        val db = storage.db()
        db.session().put(SessionRow(eventId = "e1", name = "Koncert", scanning = true, credentialType = "device", token = "pgd_x"))
        db.manifest().apply(
            ManifestMetaRow(eventId = "e1", version = 1, salt = salt, fetchedAt = "2026-12-11T18:00:00Z"),
            full = true, removed = emptyList(),
            entries = listOf(ManifestEntryRow(hash, "tt", "Parter", "VALID", attendeeName = "Ana")),
        )
    }

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
        storage.destroy()
    }

    @Test
    fun anOfflineAdmissionSurvivesAProcessDeathRightAfterTheGreenScreen() {
        val first = world(storage)
        assertTrue(first.session.state.value is GateSession.Open)
        val at = Instant.parse("2026-12-11T19:30:00Z")
        first.store.recordAdmission(Admission(scanId = "s-1", ticketId = ticket, qrToken = "QR-1", gate = "Ulaz A", at = at))

        // What a process death does: the connection goes, nothing else runs.
        storage.closeConnection()
        scopes.forEach { it.cancel() }

        val second = world(GateStorage(context, key, legacy).also { storage = it })
        val record = second.store.records.value.single()
        assertEquals("s-1", record.id)
        assertEquals(ScanRecord.Kind.ADMITTED_OFFLINE, record.kind)
        assertEquals(SyncStatus.PENDING, record.sync)
        assertEquals(1, second.store.state.value.pending)
        val row = storage.existing()!!.scans().get("s-1")!!
        assertEquals("QR-1", row.qrToken)
        assertEquals(hash, row.entryHash)

        // A second scan of the same badge, still offline, is refused from the manifest.
        val entry = second.manifest.lookup(ticket)
        assertNotNull(entry)
        assertEquals(at, entry!!.localUsedAt)
        assertTrue(entry.isUsed)
    }
}
