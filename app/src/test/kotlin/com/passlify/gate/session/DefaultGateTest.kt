package com.passlify.gate.session

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DefaultGateTest {

    @Test
    fun `the door chosen for the event before wins over the code label`() {
        defaultGate(remembered = "VIP", codeLabel = "Agent – app flow") shouldBe "VIP"
    }

    @Test
    fun `an explicit no-door choice stays empty`() {
        defaultGate(remembered = "", codeLabel = "Agent – app flow") shouldBe null
    }

    @Test
    fun `never chosen - the code label is only the suggestion`() {
        defaultGate(remembered = null, codeLabel = " Ulaz A ") shouldBe "Ulaz A"
        defaultGate(remembered = null, codeLabel = null) shouldBe null
    }
}
