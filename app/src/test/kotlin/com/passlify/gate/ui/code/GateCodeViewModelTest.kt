package com.passlify.gate.ui.code

import com.passlify.gate.config.DeviceIdentity
import com.passlify.gate.config.ServerConfig
import com.passlify.gate.domain.GateCode
import com.passlify.gate.domain.GateCodeValidation
import com.passlify.gate.domain.GateCredential
import com.passlify.gate.domain.GateGrant
import com.passlify.gate.domain.RedeemError
import com.passlify.gate.session.GateAccess
import com.passlify.gate.session.RedeemException
import com.passlify.gate.session.SessionStore
import com.passlify.gate.testing.grant
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** The code screen: forgiving entry, one redeem per tap, and every failure shown as its own message. */
@OptIn(ExperimentalCoroutinesApi::class)
class GateCodeViewModelTest {

    private var reply: suspend () -> Result<GateGrant> = { Result.success(grant()) }
    private var redeemed = mutableListOf<GateCode>()
    private val access = object : GateAccess {
        override suspend fun redeem(code: GateCode): Result<GateGrant> {
            redeemed += code
            return reply()
        }

        override suspend fun close(credential: GateCredential?) = Unit
    }
    private val session = mockk<SessionStore> { justRun { open(any()) } }
    private lateinit var vm: GateCodeViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        vm = GateCodeViewModel(access, session, mockk<ServerConfig>(), mockk<DeviceIdentity>())
    }

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `typing is normalised and grouped as it goes`() {
        vm.onCodeChanged("7hqz3k")
        vm.state.value.text shouldBe "7HQZ-3K"
        vm.state.value.validation shouldBe GateCodeValidation.TooShort(10)
        vm.state.value.canSubmit shouldBe false
    }

    @Test
    fun `a backspace over an inserted dash removes the character before it`() {
        vm.onCodeChanged("7HQZ3")
        vm.state.value.text shouldBe "7HQZ-3"
        vm.onCodeChanged("7HQZ3") // only the dash went: the 3 before it goes instead
        vm.state.value.text shouldBe "7HQZ"
        vm.onCodeChanged("7HQ") // an ordinary backspace
        vm.state.value.text shouldBe "7HQ"
    }

    @Test
    fun `a valid code redeems once, opens the session and clears the field`() = runTest {
        vm.onCodeChanged("7hqz-3k9m-2xr4-tb8v")
        vm.state.value.canSubmit shouldBe true
        vm.submit()
        vm.submit() // the double tap
        runCurrent()

        redeemed.size shouldBe 1
        verify(exactly = 1) { session.open(any()) }
        vm.state.value shouldBe GateCodeUiState()
    }

    @Test
    fun `a second tap while the first redeem is in flight is ignored`() = runTest {
        val pending = CompletableDeferred<Result<GateGrant>>()
        reply = { pending.await() }
        vm.onCodeChanged("7HQZ3K9M2XR4TB8V")
        vm.submit()
        runCurrent()
        vm.state.value.loading shouldBe true
        vm.state.value.canSubmit shouldBe false
        vm.submit()
        runCurrent()
        redeemed.size shouldBe 1
        pending.complete(Result.failure(RedeemException(RedeemError.CodeRevoked)))
        runCurrent()
        vm.state.value.error shouldBe RedeemError.CodeRevoked
        vm.state.value.loading shouldBe false
    }

    @Test
    fun `an invalid code never reaches the server`() = runTest {
        vm.onCodeChanged("7HQZ")
        vm.submit()
        runCurrent()
        redeemed.size shouldBe 0
    }

    @Test
    fun `a contract error is shown, and cleared as soon as they type`() = runTest {
        reply = { Result.failure(RedeemException(RedeemError.CodeAlreadyUsed)) }
        vm.onCodeChanged("7HQZ3K9M2XR4TB8V")
        vm.submit()
        runCurrent()
        vm.state.value.error shouldBe RedeemError.CodeAlreadyUsed
        verify(exactly = 0) { session.open(any()) }

        vm.onCodeChanged("7HQZ3K9M2XR4TB8")
        vm.state.value.error.shouldBeNull()
    }

    @Test
    fun `an unexpected throw is an error message, never a crash`() = runTest {
        reply = { throw IllegalArgumentException("bad header") }
        vm.onCodeChanged("7HQZ3K9M2XR4TB8V")
        vm.submit()
        runCurrent()
        vm.state.value.error.shouldBeInstanceOf<RedeemError.Unexpected>().code shouldBe "IllegalArgumentException"

        reply = { Result.failure(IllegalStateException()) }
        vm.submit()
        runCurrent()
        vm.state.value.error shouldBe RedeemError.Unexpected(null, "IllegalStateException")
    }

    @Test
    fun `a scanned code QR fills the field and redeems straight away`() = runTest {
        vm.onCodeScanned("https://passlify.com/gate/7HQZ-3K9M-2XR4-TB8V")
        runCurrent()
        redeemed.single().value shouldBe "7HQZ3K9M2XR4TB8V"
    }
}
