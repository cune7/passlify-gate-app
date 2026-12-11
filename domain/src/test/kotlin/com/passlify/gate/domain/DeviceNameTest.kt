package com.passlify.gate.domain

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DeviceNameTest {

    @Test
    fun `the operator's own name wins, then the phone's name, then the build`() {
        DeviceName.resolve("Ulaz A telefon", "Marko's Pixel", "Google", "Pixel 8") shouldBe "Ulaz A telefon"
        DeviceName.resolve("   ", "Marko's Pixel", "Google", "Pixel 8") shouldBe "Marko's Pixel"
        DeviceName.resolve(null, null, "Google", "Pixel 8") shouldBe "Pixel 8"
        // Never renamed: the "name" is just the model again — use the tidied build name.
        DeviceName.resolve(null, "SM-S918B", "samsung", "SM-S918B") shouldBe "Samsung SM-S918B"
    }

    @Test
    fun `build names read like a product, not a SKU dump`() {
        DeviceName.fromBuild("Google", "Pixel 8") shouldBe "Pixel 8"
        DeviceName.fromBuild("samsung", "SM-S918B") shouldBe "Samsung SM-S918B"
        DeviceName.fromBuild("Xiaomi", "Redmi Note 12") shouldBe "Redmi Note 12"
        DeviceName.fromBuild("OnePlus", "OnePlus 11") shouldBe "OnePlus 11"
        DeviceName.fromBuild("motorola", "moto g(60)") shouldBe "Motorola moto g(60)"
        DeviceName.fromBuild("Google", "sdk_gphone64_arm64") shouldBe "Android emulator"
        DeviceName.fromBuild(null, "  ") shouldBe "Android"
    }

    @Test
    fun `long names are capped`() {
        DeviceName.resolve("x".repeat(500), null, null, null).length shouldBe DeviceName.MAX_LENGTH
    }
}
