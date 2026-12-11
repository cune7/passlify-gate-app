package com.passlify.gate.ui

import android.app.KeyguardManager
import android.content.Context
import com.passlify.gate.domain.AccessLoss
import com.passlify.gate.domain.GateCode
import com.passlify.gate.domain.GateCredential
import com.passlify.gate.domain.GateGrant
import com.passlify.gate.scan.ScanJournal
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.scan.SyncEngine
import com.passlify.gate.scan.SyncState
import com.passlify.gate.session.AppScope
import com.passlify.gate.session.DeviceLock
import com.passlify.gate.session.DoorMemory
import com.passlify.gate.session.GateAccess
import com.passlify.gate.session.GateSession
import com.passlify.gate.session.SessionStore
import com.passlify.gate.testing.EVENT
import com.passlify.gate.testing.FakeConnectivity
import com.passlify.gate.testing.FakeStorage
import com.passlify.gate.testing.grant
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** The screen-lock gate, the close-event path and the foreground checks. */
class GateAppTest {

    // --- screen-lock gate (spec §5.4/§8) -------------------------------------------------------------

    private val open = GateSession.Open(EVENT, null, scanning = true)
    private val lost = GateSession.AccessLost(EVENT, null, AccessLoss.REVOKED)

    @Test
    fun `no screen lock blocks the code screen and an open event`() {
        screenLockRequired(secure = false, demoMode = false, session = GateSession.None) shouldBe true
        screenLockRequired(secure = false, demoMode = false, session = open) shouldBe true
    }

    @Test
    fun `access lost stays reachable without a lock - it only hands over unsynced scans and closes`() {
        screenLockRequired(secure = false, demoMode = false, session = lost) shouldBe false
    }

    @Test
    fun `a locked phone or the demo night is never blocked`() {
        listOf(GateSession.None, open, lost).forEach { s ->
            screenLockRequired(secure = true, demoMode = false, session = s) shouldBe false
            screenLockRequired(secure = false, demoMode = true, session = s) shouldBe false
        }
    }

    @Test
    fun `the lock state comes from the keyguard and is re-read on return from Settings`() {
        val keyguard = mockk<KeyguardManager> { every { isDeviceSecure } returns false }
        val context = mockk<Context> { every { getSystemService(KeyguardManager::class.java) } returns keyguard }
        val lock = DeviceLock(context)
        lock.secure.value shouldBe false

        every { keyguard.isDeviceSecure } returns true
        lock.refresh()
        lock.secure.value shouldBe true
    }

    @Test
    fun `no keyguard, or one that throws, reads as not secure`() {
        DeviceLock(mockk { every { getSystemService(KeyguardManager::class.java) } returns null }).secure.value shouldBe false
        DeviceLock(mockk { every { getSystemService(KeyguardManager::class.java) } throws SecurityException() }).secure.value shouldBe false
    }

    // --- GateAppViewModel ----------------------------------------------------------------------------

    private val fs = FakeStorage(exists = false)
    private val closedWith = mutableListOf<GateCredential?>()
    private val access = object : GateAccess {
        override suspend fun redeem(code: GateCode): Result<GateGrant> = error("not used")
        override suspend fun close(credential: GateCredential?) {
            closedWith += credential
        }
    }
    private var wiped = 0
    private val doors = mockk<DoorMemory>(relaxed = true)
    private val deviceLock = mockk<DeviceLock>(relaxed = true) { every { secure } returns MutableStateFlow(true) }
    private val syncs = mutableListOf<Unit>()
    private val sync = object : SyncEngine {
        override val state = MutableStateFlow(SyncState())
        override fun syncNow() {
            syncs += Unit
        }
    }
    private val journal = object : ScanJournal {
        override val records = MutableStateFlow<List<ScanRecord>>(emptyList())
        override fun log(record: ScanRecord) = Unit
    }
    private val navigator = GateNavigator()

    private fun TestScope.setUp(): Pair<SessionStore, GateAppViewModel> {
        val scope = AppScope(backgroundScope.coroutineContext)
        val session = SessionStore({ wiped++ }, fs.storage, scope, doors)
        return session to GateAppViewModel(session, access, sync, journal, FakeConnectivity(), scope, navigator, DemoControls.None, deviceLock)
    }

    @Test
    fun `close tells the server, wipes everything local and resets the navigation`() = runTest {
        val (session, vm) = setUp()
        session.open(grant())
        vm.startScanning("VIP")
        navigator.detour.value = Detour.ROSTER
        navigator.closing.value = true

        vm.closeEvent()
        runCurrent()

        closedWith shouldBe listOf(GateCredential.DeviceToken("pgd_test"))
        session.state.value shouldBe GateSession.None
        session.credential.shouldBeNull()
        wiped shouldBe 1
        fs.destroyed shouldBe 1
        navigator.detour.value shouldBe Detour.NONE
        navigator.closing.value shouldBe false
    }

    @Test
    fun `closing after access was lost doesn't call the server with a dead token`() = runTest {
        val (session, vm) = setUp()
        session.open(grant())
        session.accessLost(AccessLoss.REVOKED)
        vm.closeEvent()
        runCurrent()

        closedWith shouldBe listOf(null)
        session.state.value shouldBe GateSession.None
        fs.destroyed shouldBe 1
    }

    @Test
    fun `starting to scan records the door and the started state`() = runTest {
        val (session, vm) = setUp()
        session.open(grant())
        vm.startScanning(" VIP ")
        session.state.value shouldBe GateSession.Open(EVENT, "VIP", scanning = true, gateLabel = "Ulaz A")
        vm.syncNow()
        syncs.size shouldBe 1
    }

    @Test
    fun `coming to the foreground re-checks the lock and runs the 7-day purge`() = runTest {
        val (session, vm) = setUp()
        session.open(grant(expiresAt = Instant.now().minus(Duration.ofDays(9))))
        fs.lastWrite = Instant.now().minus(Duration.ofDays(9))
        vm.onForeground()
        verify { deviceLock.refresh() }
        session.state.value shouldBe GateSession.None
    }
}
