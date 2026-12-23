package com.passlify.gate.session

import io.kotest.matchers.collections.shouldContainExactly
import com.passlify.gate.domain.AccessLoss
import com.passlify.gate.domain.GateCredential
import com.passlify.gate.storage.SessionRow
import com.passlify.gate.testing.EVENT
import com.passlify.gate.testing.FakeStorage
import com.passlify.gate.testing.grant
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** The session: open, access lost (revoked / closed / expired), close wipes, and the 7-day purge. */
class SessionStoreTest {

    private val fs = FakeStorage(exists = false)
    private val wipes = mutableListOf<String>()
    private val wiper = LocalDataWiper { wipes += "memory" }
    private val remembered = HashMap<String, String?>()
    private val doors = mockk<DoorMemory>().also { d ->
        every { d.get(any()) } answers { remembered[firstArg<String>()] }
        every { d.set(any(), any()) } answers { remembered[firstArg<String>()] = secondArg<String?>().orEmpty() }
    }
    private val now = Instant.now()

    private fun TestScope.store() = SessionStore(wiper, fs.storage, AppScope(backgroundScope.coroutineContext), doors)

    private fun row(
        lost: String? = null,
        type: String? = "device",
        token: String? = "pgd_x",
        expiresAt: Instant? = now.plus(Duration.ofHours(4)),
        endsAt: Instant? = null,
    ) = SessionRow(
        eventId = EVENT.id, name = EVENT.name, gate = "VIP", gateLabel = "Ulaz A", scanning = true, lost = lost,
        credentialType = type, token = token, expiresAt = expiresAt?.toString(), endsAt = endsAt?.toString(),
    )

    // --- open ------------------------------------------------------------------------------------

    @Test
    fun `a redeemed code opens the event, suggests the code's label as the door, and persists the token`() = runTest {
        val s = store()
        s.open(grant(expiresAt = now.plus(Duration.ofHours(4))))

        s.state.value.shouldBeInstanceOf<GateSession.Open>().apply {
            event shouldBe EVENT
            gate shouldBe "Ulaz A"
            scanning shouldBe false
            debugJwt shouldBe false
        }
        s.credential shouldBe GateCredential.DeviceToken("pgd_test")
        fs.session.row.shouldNotBeNull().apply {
            credentialType shouldBe "device"
            token shouldBe "pgd_test"
            lost.shouldBeNull()
        }
    }

    @Test
    fun `the door chosen before for this event wins, and the choice is remembered`() = runTest {
        remembered[EVENT.id] = "VIP"
        val s = store()
        s.open(grant())
        (s.state.value as GateSession.Open).gate shouldBe "VIP"

        s.setGate("  Bočni ulaz ")
        (s.state.value as GateSession.Open).gate shouldBe "Bočni ulaz"
        remembered[EVENT.id] shouldBe "Bočni ulaz"

        s.setGate("   ")
        (s.state.value as GateSession.Open).gate.shouldBeNull()
        remembered[EVENT.id] shouldBe ""

        s.startScanning()
        (s.state.value as GateSession.Open).scanning shouldBe true
        fs.session.row!!.scanning shouldBe true
    }

    @Test
    fun `a debug JWT session is flagged`() = runTest {
        val s = store()
        s.open(grant(credential = GateCredential.DebugJwt("eyJ")))
        (s.state.value as GateSession.Open).debugJwt shouldBe true
        fs.session.row!!.credentialType shouldBe "jwt"
    }

    // --- access lost -----------------------------------------------------------------------------

    @Test
    fun `revoked or closed blocks scanning, keeps the data, and the first reason wins`() = runTest {
        val s = store()
        s.open(grant())
        s.accessLost(AccessLoss.REVOKED)
        s.accessLost(AccessLoss.GATE_CLOSED)

        s.state.value shouldBe GateSession.AccessLost(EVENT, "Ulaz A", AccessLoss.REVOKED)
        fs.session.row!!.lost shouldBe "REVOKED"
        fs.destroyed shouldBe 0
        wipes shouldBe emptyList()
        s.credential.shouldNotBeNull() // still needed to show what is unsynced; only close drops it
    }

    @Test
    fun `access lost with no event is a no-op`() = runTest {
        val s = store()
        s.accessLost(AccessLoss.INVALID)
        s.state.value shouldBe GateSession.None
        fs.session.row.shouldBeNull()
    }

    @Test
    fun `a token whose window has already ended is access lost, gate closed`() = runTest {
        val s = store()
        s.open(grant(expiresAt = now.minusSeconds(1)))
        runCurrent()
        s.state.value shouldBe GateSession.AccessLost(EVENT, "Ulaz A", AccessLoss.GATE_CLOSED)
    }

    @Test
    fun `a token still inside its window keeps the event open`() = runTest {
        val s = store()
        s.open(grant(expiresAt = now.plus(Duration.ofHours(2))))
        runCurrent()
        s.state.value.shouldBeInstanceOf<GateSession.Open>()
    }

    // --- close -----------------------------------------------------------------------------------

    @Test
    fun `close wipes memory, then the database and key, then forgets the credential`() = runTest {
        val order = mutableListOf<String>()
        val storage = fs.storage
        every { storage.destroy() } answers { order += "database"; fs.session.row = null }
        val s = SessionStore({ order += "memory" }, storage, AppScope(backgroundScope.coroutineContext), doors)
        s.open(grant())
        s.close()

        order shouldBe listOf("memory", "database")
        s.state.value shouldBe GateSession.None
        s.credential.shouldBeNull()
        fs.session.row.shouldBeNull()
    }

    @Test
    fun `close from access lost wipes too`() = runTest {
        val s = store()
        s.open(grant())
        s.accessLost(AccessLoss.REVOKED)
        s.close()
        s.state.value shouldBe GateSession.None
        fs.destroyed shouldBe 1
        wipes shouldBe listOf("memory")
    }

    @Test
    fun `an expiry watch doesn't outlive the close`() = runTest {
        val s = store()
        s.open(grant(expiresAt = now.plusMillis(10)))
        s.close()
        runCurrent()
        s.state.value shouldBe GateSession.None
    }

    // --- restore ---------------------------------------------------------------------------------

    @Test
    fun `a restart lands back on the open event with its credential`() = runTest {
        fs.session.row = row()
        val fresh = FakeStorage(exists = true).also { it.session.row = row() }
        val s = SessionStore(wiper, fresh.storage, AppScope(backgroundScope.coroutineContext), doors)
        s.state.value.shouldBeInstanceOf<GateSession.Open>().apply {
            gate shouldBe "VIP"
            scanning shouldBe true
            gateLabel shouldBe "Ulaz A"
        }
        s.credential shouldBe GateCredential.DeviceToken("pgd_x")
    }

    @Test
    fun `a restart after a revoke stays blocked, and an unknown reason reads as INVALID`() = runTest {
        val a = FakeStorage(exists = true).also { it.session.row = row(lost = "REVOKED") }
        SessionStore(wiper, a.storage, AppScope(backgroundScope.coroutineContext), doors).state.value shouldBe
            GateSession.AccessLost(EVENT, "VIP", AccessLoss.REVOKED)

        val b = FakeStorage(exists = true).also { it.session.row = row(lost = "SOMETHING_NEW") }
        SessionStore(wiper, b.storage, AppScope(backgroundScope.coroutineContext), doors).state.value shouldBe
            GateSession.AccessLost(EVENT, "VIP", AccessLoss.INVALID)
    }

    @Test
    fun `a restart after the window ended blocks scanning`() = runTest {
        val a = FakeStorage(exists = true, lastWrite = now).also { it.session.row = row(expiresAt = now.minusSeconds(60)) }
        val s = SessionStore(wiper, a.storage, AppScope(backgroundScope.coroutineContext), doors)
        runCurrent()
        s.state.value shouldBe GateSession.AccessLost(EVENT, "VIP", AccessLoss.GATE_CLOSED)
    }

    @Test
    fun `no database, no session - and nothing is created`() = runTest {
        val s = store()
        s.state.value shouldBe GateSession.None
        verify(exactly = 0) { fs.storage.db() }
    }

    @Test
    fun `credentials read back from a row`() {
        credentialOf(row(type = "device")) shouldBe GateCredential.DeviceToken("pgd_x")
        credentialOf(row(type = "device", token = null)).shouldBeNull()
        credentialOf(row(type = "demo")) shouldBe GateCredential.Demo
        credentialOf(row(type = null)).shouldBeNull()
        credentialOf(row(type = "telepathy")).shouldBeNull()
        // Debug unit tests run the debug BuildConfig: a pasted JWT is honoured there only.
        credentialOf(row(type = "jwt", token = "eyJ")) shouldBe GateCredential.DebugJwt("eyJ")
    }

    // --- 7-day purge -----------------------------------------------------------------------------

    @Test
    fun `an event abandoned for over a week is purged at start, before anything loads it`() = runTest {
        val old = now.minus(Duration.ofDays(8))
        val a = FakeStorage(exists = true, lastWrite = old).also { it.session.row = row(expiresAt = old, endsAt = old) }
        val s = SessionStore(wiper, a.storage, AppScope(backgroundScope.coroutineContext), doors)
        s.state.value shouldBe GateSession.None
        s.credential.shouldBeNull()
        a.destroyed shouldBe 1
    }

    @Test
    fun `six days after the event is not abandoned yet`() = runTest {
        val recent = now.minus(Duration.ofDays(6))
        val a = FakeStorage(exists = true, lastWrite = recent).also { it.session.row = row(expiresAt = recent, endsAt = recent) }
        val s = SessionStore(wiper, a.storage, AppScope(backgroundScope.coroutineContext), doors)
        runCurrent()
        s.state.value.shouldBeInstanceOf<GateSession.AccessLost>() // expired window → blocked, but kept
        a.destroyed shouldBe 0
    }

    @Test
    fun `back in the foreground after a week away, the open event is purged and wiped`() = runTest {
        val s = store()
        s.open(grant(expiresAt = now.plus(Duration.ofHours(1))))
        fs.lastWrite = now

        s.purgeIfAbandoned(now.plus(Duration.ofDays(3)))
        s.state.value.shouldBeInstanceOf<GateSession.Open>()

        s.purgeIfAbandoned(now.plus(Duration.ofDays(8)))
        s.state.value shouldBe GateSession.None
        wipes shouldBe listOf("memory")
        fs.destroyed shouldBe 1
    }

    @Test
    fun `an access-lost event is purged by the same rule, and no event means nothing to purge`() = runTest {
        val s = store()
        s.purgeIfAbandoned(now.plus(Duration.ofDays(30)))
        fs.destroyed shouldBe 0

        s.open(grant(expiresAt = now))
        s.accessLost(AccessLoss.REVOKED)
        fs.lastWrite = now
        s.purgeIfAbandoned(now.plus(Duration.ofDays(8)))
        s.state.value shouldBe GateSession.None
    }

    @Test
    fun `a session that can't be written doesn't take the door down`() = runTest {
        fs.session.failWrites = true
        val s = store()
        s.open(grant())
        s.state.value.shouldBeInstanceOf<GateSession.Open>()
    }

    @Test
    fun `CR-67 after a close the next redeemed code can create the database again`() = runTest {
        val s = store()
        s.open(grant())
        s.close()
        fs.closed shouldBe true

        s.open(grant())

        fs.closed shouldBe false
        fs.session.row.shouldNotBeNull().eventId shouldBe EVENT.id
    }

    // --- RV2-F01..F04: an event database that exists but can't be opened at start ----------------

    private fun TestScope.storeOver(disk: FakeStorage) = SessionStore(wiper, disk.storage, AppScope(backgroundScope.coroutineContext), doors)

    @Test
    fun `RV2-F01 a database that can't be opened at start blocks, instead of showing the code screen`() = runTest {
        val disk = FakeStorage(exists = true).also {
            it.session.row = row()
            it.failOpen = java.security.KeyStoreException("keystore daemon busy")
            it.hint = 2
        }
        val s = storeOver(disk)

        s.state.value.shouldBeInstanceOf<GateSession.StorageUnavailable>().apply {
            unsynced shouldBe 2
            permanent shouldBe false
            canStartClean shouldBe false
        }
        // Nothing redeems a new code over it, and nothing was deleted.
        s.open(grant(event = EVENT.copy(id = "44444444-4444-4444-4444-444444444444")))
        s.state.value.shouldBeInstanceOf<GateSession.StorageUnavailable>()
        disk.session.row.shouldNotBeNull().eventId shouldBe EVENT.id
        disk.destroyed shouldBe 0
    }

    @Test
    fun `RV2-F01 a successful retry restores the open event`() = runTest {
        val disk = FakeStorage(exists = true).also {
            it.session.row = row()
            it.failOpen = java.io.IOException("disk I/O error")
        }
        val s = storeOver(disk)
        s.retryStorage()
        s.state.value.shouldBeInstanceOf<GateSession.StorageUnavailable>().failedRetries shouldBe 1

        disk.failOpen = null
        s.retryStorage()

        s.state.value.shouldBeInstanceOf<GateSession.Open>().event.id shouldBe EVENT.id
        s.credential shouldBe GateCredential.DeviceToken("pgd_x")
    }

    @Test
    fun `RV2-F01 start clean is offered only after repeated failures, and wipes only when confirmed`() = runTest {
        val disk = FakeStorage(exists = true).also {
            it.session.row = row()
            it.failOpen = java.io.IOException("disk I/O error")
        }
        val s = storeOver(disk)
        s.startClean() // not offered yet: ignored
        disk.destroyed shouldBe 0

        repeat(GateSession.StorageUnavailable.MAX_RETRIES) { s.retryStorage() }
        s.state.value.shouldBeInstanceOf<GateSession.StorageUnavailable>().canStartClean shouldBe true

        s.startClean()
        disk.destroyed shouldBe 1
        wipes shouldContainExactly listOf("memory")
        s.state.value shouldBe GateSession.None
    }

    @Test
    fun `RV2-F07 a key that can never be read again offers start clean at once — never an automatic wipe`() = runTest {
        val disk = FakeStorage(exists = true).also {
            it.session.row = row()
            it.failOpen = com.passlify.gate.storage.StorageUnrecoverable(android.security.keystore.KeyPermanentlyInvalidatedException("invalidated"))
        }
        val s = storeOver(disk)

        s.state.value.shouldBeInstanceOf<GateSession.StorageUnavailable>().apply {
            permanent shouldBe true
            canStartClean shouldBe true
        }
        disk.destroyed shouldBe 0
    }

    @Test
    fun `OFF-CR-17 a retry that opens the database while the operator starts clean never undoes the start clean`() = runTest {
        val disk = FakeStorage(exists = true).also {
            it.session.row = row()
            it.failOpen = com.passlify.gate.storage.StorageUnrecoverable(null)
        }
        val s = storeOver(disk)
        s.state.value.shouldBeInstanceOf<GateSession.StorageUnavailable>().canStartClean shouldBe true

        // The retry's open succeeds just as the operator confirms Start clean.
        every { disk.storage.existing() } answers {
            s.startClean()
            disk.session.row = row() // the retry had read the session before the destroy
            disk.db
        }
        s.retryStorage(byOperator = false)

        s.state.value shouldBe GateSession.None
        disk.destroyed shouldBe 1
    }
}
