package com.passlify.gate.domain

import java.text.Normalizer
import java.time.Instant

/**
 * "Who's arrived and who hasn't", built entirely from the local manifest.
 *
 * No endpoint of its own and no second source of truth: the manifest already holds every
 * name, tier, status and admission time, and local scans update it. That is why the roster
 * behaves identically online and offline, and why it must never be fetched separately — a
 * second source would drift from the one the scanner trusts.
 */
object Roster {

    fun build(entries: List<ManifestEntry>, query: RosterQuery = RosterQuery()): RosterView {
        // A refunded ticket is not an expected guest. Counting it would make the door look
        // permanently short of the number the organizer is watching.
        val live = entries.filter { it.status != TicketStatus.VOID }

        // One tier per ticket type id — the roster's tier strip keys on it. A type renamed mid-event can
        // briefly carry two names across its entries; the one most of them carry wins (ties: the later
        // name alphabetically, so the choice is stable).
        val tiers = live
            .groupBy { it.ticketTypeId }
            .map { (typeId, group) ->
                TierCount(
                    ticketTypeId = typeId,
                    name = group.groupingBy { it.ticketTypeName }.eachCount()
                        .entries.maxWith(compareBy<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).key,
                    admitted = group.count { it.isUsed },
                    total = group.size,
                )
            }
            .sortedBy { it.name.lowercase() }

        val rows = live
            .asSequence()
            .filter { query.ticketTypeId == null || it.ticketTypeId == query.ticketTypeId }
            .filter { !query.onlyNotArrived || !it.isUsed }
            .filter { !query.onlyArrived || it.isUsed }
            .filter { matches(it, query.search) }
            .map { entry ->
                RosterRow(
                    id = entry.id,
                    attendeeName = entry.attendeeName,
                    tierName = entry.ticketTypeName,
                    serialSuffix = entry.serialSuffix,
                    admittedAt = entry.usedAt,
                    gate = entry.usedGate,
                )
            }
            // Alphabetical, because the roster is used to FIND a specific person. "Who just
            // came in" is the recent-scan log's job, not this one. Nameless tickets sort last
            // so they never push a searchable name off the top of the list.
            .sortedWith(compareBy(nullsLast(String.CASE_INSENSITIVE_ORDER)) { it.attendeeName })
            .toList()

        return RosterView(
            tiers = tiers,
            totalAdmitted = live.count { it.isUsed },
            total = live.size,
            rows = rows,
        )
    }

    /**
     * Matches a name or a serial suffix.
     *
     * **Diacritic-insensitive**, which matters a great deal here: an operator under pressure
     * types "petrovic", and "Petrović" has to match. Requiring the accent would make search
     * useless for most of the guest list on a Serbian event.
     */
    private fun matches(entry: ManifestEntry, search: String?): Boolean {
        val needle = search?.trim()?.takeIf { it.isNotEmpty() }?.let(::fold) ?: return true
        val name = entry.attendeeName?.let(::fold).orEmpty()
        val serial = entry.serialSuffix?.let(::fold).orEmpty()
        return name.contains(needle) || serial.contains(needle)
    }

    /** Strip accents and case so "Petrović", "petrovic" and "PETROVIC" all compare equal. */
    private fun fold(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(COMBINING_MARKS, "")
            .replace("đ", "d").replace("Đ", "D") // NFD doesn't decompose these
            .lowercase()

    private val COMBINING_MARKS = Regex("\\p{Mn}+")
}

/** What the operator has filtered the roster down to. */
data class RosterQuery(
    val search: String? = null,
    val ticketTypeId: String? = null,
    val onlyNotArrived: Boolean = false,
    /** "Who's in" — the complement of [onlyNotArrived]. Setting both yields nobody, honestly. */
    val onlyArrived: Boolean = false,
)

data class RosterView(
    val tiers: List<TierCount>,
    val totalAdmitted: Int,
    val total: Int,
    val rows: List<RosterRow>,
)

/** "VIP 312/400" — the number an organizer asks for at 21:00. */
data class TierCount(
    val ticketTypeId: String,
    val name: String,
    val admitted: Int,
    val total: Int,
)

data class RosterRow(
    val id: String,
    val attendeeName: String?,
    val tierName: String,
    val serialSuffix: String?,
    val admittedAt: Instant?,
    val gate: String?,
) {
    val hasArrived: Boolean get() = admittedAt != null
}
