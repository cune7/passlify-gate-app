package com.passlify.gate.domain

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ManifestHasherTest {

    private val salt = ByteArray(32) { it.toByte() } // 00 01 … 1f

    @Test
    fun `matches the backend's pinned test vector`() {
        ManifestHasher(salt).hash("0f8c2a4e-1b3d-4c5e-8f60-718293a4b5c6") shouldBe
            "YvN6r6dre4vUubNgubIzFVb3iT8mnKdO6wazFWa2T1I"
    }

    @Test
    fun `reads the salt in its wire form, padded or not`() {
        val wire = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(salt)
        ManifestHasher.fromWire(wire).hash("0f8c2a4e-1b3d-4c5e-8f60-718293a4b5c6") shouldBe
            "YvN6r6dre4vUubNgubIzFVb3iT8mnKdO6wazFWa2T1I"
        ManifestHasher.fromWire("$wire=").hash("0F8C2A4E-1B3D-4C5E-8F60-718293A4B5C6") shouldBe
            "YvN6r6dre4vUubNgubIzFVb3iT8mnKdO6wazFWa2T1I"
    }

    @Test
    fun `a non-UUID ticket id has no hash rather than a wrong one`() {
        ManifestHasher(salt).hash("neon-regular-0001") shouldBe null
    }
}
