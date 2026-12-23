package com.passlify.gate.domain

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import java.time.Instant
import org.junit.jupiter.api.Test

class RosterTest {

    private val at: Instant = Instant.parse("2026-09-18T19:04:00Z")

    private val entries = listOf(
        manifestEntry(id = "1", attendeeName = "Marko Petrović", ticketTypeId = "vip", ticketTypeName = "VIP",
            localUsedAt = at, localUsedGate = "Main"),
        manifestEntry(id = "2", attendeeName = "Ana Jovanović", ticketTypeId = "ga", ticketTypeName = "General"),
        manifestEntry(id = "3", attendeeName = "Stefan Ilić", ticketTypeId = "vip", ticketTypeName = "VIP"),
        manifestEntry(id = "4", attendeeName = "Jelena Kostić", ticketTypeId = "ga", ticketTypeName = "General",
            serverUsedAt = at, status = TicketStatus.USED),
        manifestEntry(id = "5", attendeeName = "Nikola Marković", ticketTypeId = "vip", ticketTypeName = "VIP",
            status = TicketStatus.VOID),
    )

    private fun view(query: RosterQuery = RosterQuery()) = Roster.build(entries, query)

    @Test
    fun `a refunded ticket is not an expected guest and is excluded from the counts`() {
        // Counting a voided ticket would leave the door permanently short of the number the
        // organizer is watching, with nobody able to explain the gap.
        val v = view()

        v.total shouldBe 4
        v.totalAdmitted shouldBe 2
        v.rows.map { it.id } shouldContainExactly listOf("2", "4", "1", "3")
    }

    @Test
    fun `per-tier counts are what an organizer asks for at 21-00`() {
        view().tiers shouldContainExactly listOf(
            TierCount("ga", "General", admitted = 1, total = 2),
            TierCount("vip", "VIP", admitted = 1, total = 2),
        )
    }

    @Test
    fun `rows are alphabetical — the roster is used to FIND a person, not to watch arrivals`() {
        view().rows.map { it.attendeeName } shouldContainExactly
            listOf("Ana Jovanović", "Jelena Kostić", "Marko Petrović", "Stefan Ilić")
    }

    @Test
    fun `a nameless ticket sorts last so it never pushes a searchable name off the top`() {
        val v = Roster.build(entries + manifestEntry(id = "6", attendeeName = null, ticketTypeId = "ga", ticketTypeName = "General"))

        v.rows.last().attendeeName shouldBe null
    }

    @Test
    fun `search ignores diacritics — an operator under pressure types petrovic`() {
        // Requiring the accent would make search useless for most of a Serbian guest list.
        Roster.build(entries, RosterQuery(search = "petrovic")).rows
            .map { it.attendeeName } shouldContainExactly listOf("Marko Petrović")
    }

    @Test
    fun `search ignores case and matches a partial name`() {
        Roster.build(entries, RosterQuery(search = "JOVAN")).rows
            .map { it.attendeeName } shouldContainExactly listOf("Ana Jovanović")
    }

    @Test
    fun `the Serbian d-with-stroke folds too — NFD does not decompose it`() {
        val list = listOf(manifestEntry(id = "x", attendeeName = "Đorđe Đurić"))

        Roster.build(list, RosterQuery(search = "dordje")).rows.size shouldBe 0
        Roster.build(list, RosterQuery(search = "dorde")).rows.size shouldBe 1
        Roster.build(list, RosterQuery(search = "Đurić")).rows.size shouldBe 1
    }

    @Test
    fun `search also matches the serial suffix — the answer to I lost my ticket`() {
        val list = listOf(
            manifestEntry(id = "a", attendeeName = "Ana", serialSuffix = "0042"),
            manifestEntry(id = "b", attendeeName = "Bojan", serialSuffix = "0099"),
        )

        Roster.build(list, RosterQuery(search = "0099")).rows
            .map { it.attendeeName } shouldContainExactly listOf("Bojan")
    }

    @Test
    fun `filtering by tier narrows the rows but not the tier counts`() {
        val v = view(RosterQuery(ticketTypeId = "vip"))

        v.rows.map { it.attendeeName } shouldContainExactly listOf("Marko Petrović", "Stefan Ilić")
        v.tiers.size shouldBe 2       // the chips still show every tier
        v.total shouldBe 4            // …and the headline count stays the event's
    }

    @Test
    fun `not-yet-arrived filter answers who are we still waiting for`() {
        val v = view(RosterQuery(onlyNotArrived = true))

        v.rows.map { it.attendeeName } shouldContainExactly listOf("Ana Jovanović", "Stefan Ilić")
        v.rows.none { it.hasArrived } shouldBe true
    }

    @Test
    fun `arrived filter answers who is already in`() {
        val v = view(RosterQuery(onlyArrived = true))

        v.rows.map { it.attendeeName } shouldContainExactly listOf("Jelena Kostić", "Marko Petrović")
        v.rows.all { it.hasArrived } shouldBe true
        v.total shouldBe 4 // the headline stays the event's, not the filter's
    }

    @Test
    fun `a ticket admitted before download carries the server's gate, not a blank`() {
        val e = manifestEntry(id = "9", attendeeName = "Ivana Đorđević", serverUsedAt = at,
            serverUsedGate = "Glavni ulaz B", status = TicketStatus.USED)

        Roster.build(listOf(e)).rows.single().gate shouldBe "Glavni ulaz B"
    }

    @Test
    fun `filters combine`() {
        Roster.build(entries, RosterQuery(ticketTypeId = "vip", onlyNotArrived = true)).rows
            .map { it.attendeeName } shouldContainExactly listOf("Stefan Ilić")
    }

    @Test
    fun `an arrived row carries when and where, for a dispute`() {
        val row = view().rows.single { it.attendeeName == "Marko Petrović" }

        row.hasArrived shouldBe true
        row.admittedAt shouldBe at
        row.gate shouldBe "Main"
    }

    @Test
    fun `an empty manifest is an empty roster, not a crash`() {
        val v = Roster.build(emptyList())

        v.total shouldBe 0
        v.totalAdmitted shouldBe 0
        v.tiers.size shouldBe 0
        v.rows.size shouldBe 0
    }

    @Test
    fun `blank search is treated as no search`() {
        Roster.build(entries, RosterQuery(search = "   ")).rows.size shouldBe 4
    }

    @Test
    fun `CR-71 one ticket type under two names is still one tier, so the roster's tier keys stay unique`() {
        // A tier renamed mid-event: older entries carry the old name, a newly sold ticket the new one.
        val renamed = listOf(
            manifestEntry(id = "1", attendeeName = "Ana", ticketTypeId = "vip", ticketTypeName = "VIP"),
            manifestEntry(id = "2", attendeeName = "Bojan", ticketTypeId = "vip", ticketTypeName = "VIP Lounge",
                localUsedAt = at),
            manifestEntry(id = "3", attendeeName = "Cica", ticketTypeId = "vip", ticketTypeName = "VIP Lounge"),
        )

        val tiers = Roster.build(renamed).tiers

        tiers.map { it.ticketTypeId } shouldContainExactly listOf("vip")
        tiers.single().apply {
            total shouldBe 3
            admitted shouldBe 1
            name shouldBe "VIP Lounge" // the name most of the tier's tickets carry
        }
    }
}
