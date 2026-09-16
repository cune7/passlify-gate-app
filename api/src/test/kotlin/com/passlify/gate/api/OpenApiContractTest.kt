package com.passlify.gate.api

import com.passlify.gate.api.dto.ScanDenyReasonDto
import com.passlify.gate.api.dto.ScanRequestDto
import com.passlify.gate.api.dto.ScanResponseDto
import com.passlify.gate.api.dto.ScanResultDto
import com.passlify.gate.api.dto.ScanSummaryResponseDto
import com.passlify.gate.api.dto.TicketInfoDto
import com.passlify.gate.api.dto.TicketStatusDto
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.TicketStatus
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import java.io.File
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.serializer
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * The drift check.
 *
 * The web repos regenerate their typed client from `openapi.json` and fail CI on any diff
 * (DEP-002). Kotlin has no equivalent here, so this reads the contract directly and fails
 * when the hand-written DTOs and the schema disagree **in either direction**:
 *
 * - a field we declare that the backend doesn't have → we're sending or expecting fiction;
 * - a field the backend declares that we don't → we're silently dropping data;
 * - an enum value the backend added that we don't handle → a scan we'd mis-render.
 *
 * That last one is the point. `DEP-029` (un-check-in) is specified to add a `ScanResult`
 * value, and `DEP-030` adds fields to `TicketInfo`. This test is what turns those from a
 * silent runtime surprise into a build failure.
 */
class OpenApiContractTest {

    private val schemas: JsonObject by lazy {
        val file = locateContract()
        Json.parseToJsonElement(file.readText())
            .jsonObject.getValue("components")
            .jsonObject.getValue("schemas")
            .jsonObject
    }

    // --- shapes -------------------------------------------------------------------------

    @Test
    @DisplayName("ScanRequest matches the contract")
    fun scanRequest() = assertMatches<ScanRequestDto>("ScanRequest")

    @Test
    @DisplayName("ScanResponse matches the contract")
    fun scanResponse() = assertMatches<ScanResponseDto>("ScanResponse")

    @Test
    @DisplayName("TicketInfo matches the contract")
    fun ticketInfo() = assertMatches<TicketInfoDto>("TicketInfo")

    @Test
    @DisplayName("ScanSummaryResponse matches the contract")
    fun scanSummary() = assertMatches<ScanSummaryResponseDto>("ScanSummaryResponse")

    @Test
    fun `required request fields are non-nullable in the DTO`() {
        val required = schemas.getValue("ScanRequest").jsonObject["required"]
            ?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()

        val descriptor = serializer<ScanRequestDto>().descriptor
        val nullableRequired = required.filter { name ->
            val i = descriptor.getElementIndex(name)
            i >= 0 && descriptor.getElementDescriptor(i).isNullable
        }

        withClue("contract requires $required; these are nullable in ScanRequestDto") {
            nullableRequired.shouldBeEmpty()
        }
    }

    // --- enums --------------------------------------------------------------------------

    @Test
    fun `ScanResult enum matches the contract`() {
        enumValuesOf("ScanResponse", "result") shouldBe ScanResultDto.entries.map { it.name }.toSet()
    }

    @Test
    fun `ScanDenyReason enum matches the contract`() {
        enumValuesOf("ScanResponse", "reason") shouldBe ScanDenyReasonDto.entries.map { it.name }.toSet()
    }

    @Test
    fun `TicketStatus enum matches the contract`() {
        enumValuesOf("TicketInfo", "status") shouldBe TicketStatusDto.entries.map { it.name }.toSet()
    }

    @Test
    fun `every server deny reason has a domain counterpart the UI can render`() {
        // The wire enum and the domain enum are separate on purpose (the domain adds the
        // client-only NOT_A_TICKET). This is what stops them drifting apart.
        val domain = DenyReason.entries.map { it.name }.toSet()
        domain shouldContainAll enumValuesOf("ScanResponse", "reason")
    }

    @Test
    fun `every contract ticket status has a domain counterpart`() {
        val domain = TicketStatus.entries.map { it.name }.toSet()
        domain shouldContainAll enumValuesOf("TicketInfo", "status")
    }

    // --- helpers ------------------------------------------------------------------------

    private inline fun <reified T> assertMatches(schemaName: String) {
        val schema = schemas[schemaName]?.jsonObject
            ?: error("Schema '$schemaName' is missing from openapi.json — did the backend rename it?")
        val contractFields = schema.getValue("properties").jsonObject.keys
        val dtoFields = serializer<T>().descriptor.fieldNames()

        val weInvented = dtoFields - contractFields
        val weAreMissing = contractFields - dtoFields

        withClue(
            "$schemaName drift — DTO has fields the contract doesn't: $weInvented; " +
                "contract has fields the DTO doesn't: $weAreMissing",
        ) {
            (weInvented + weAreMissing).shouldBeEmpty()
        }
    }

    private fun SerialDescriptor.fieldNames(): Set<String> =
        (0 until elementsCount).map { getElementName(it) }.toSet()

    private fun enumValuesOf(schemaName: String, property: String): Set<String> =
        schemas.getValue(schemaName).jsonObject
            .getValue("properties").jsonObject
            .getValue(property).jsonObject
            .getValue("enum").jsonArray
            .map { it.jsonPrimitive.content }
            .toSet()

    /**
     * Fails loudly rather than skipping. A drift check that quietly does nothing when it
     * can't find the contract is worse than no drift check — it reports green.
     */
    private fun locateContract(): File {
        System.getenv(ENV_OVERRIDE)?.let { path ->
            val f = File(path)
            require(f.isFile) { "$ENV_OVERRIDE points at '$path', which is not a file" }
            return f
        }

        val candidates = listOf(
            File("../../passlify-spec/openapi.json"),  // module dir → workspace sibling
            File("../passlify-spec/openapi.json"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error(
                """
                Could not find passlify-spec/openapi.json.

                This repo expects the documented workspace layout — the Passlify repos side by
                side under one directory (see passlify-spec/WORKSPACE.md). Looked in:
                ${candidates.joinToString("\n                ") { it.absolutePath }}

                Set $ENV_OVERRIDE to an explicit path if your checkout differs. Do not delete
                this test to make the build pass: it is the only thing standing between a
                backend contract change and a silently wrong verdict at a door.
                """.trimIndent(),
            )
    }

    private companion object {
        const val ENV_OVERRIDE = "PASSLIFY_OPENAPI"
    }
}

/** Tiny local `withClue` so the module doesn't pull in kotest-assertions-shared explicitly. */
private inline fun <T> withClue(clue: String, block: () -> T): T =
    try {
        block()
    } catch (e: AssertionError) {
        throw AssertionError("$clue\n\n${e.message}", e)
    }
