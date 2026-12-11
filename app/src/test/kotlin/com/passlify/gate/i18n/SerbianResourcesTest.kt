package com.passlify.gate.i18n

import io.kotest.matchers.shouldBe
import java.io.File
import org.junit.jupiter.api.Test

/**
 * Android reads bare `sr` as Cyrillic, so an `sr-Latn` locale never falls back to `values-sr/` —
 * the Latin translation has to live in both `values-sr/` and `values-b+sr+Latn/`. This keeps the
 * two copies from drifting apart.
 */
class SerbianResourcesTest {
    @Test
    fun `values-sr and values-b+sr+Latn are the same translation`() {
        val res = File("src/main/res")
        val sr = File(res, "values-sr/strings.xml").readText()
        val latn = File(res, "values-b+sr+Latn/strings.xml").readText()
        latn shouldBe sr
    }
}
