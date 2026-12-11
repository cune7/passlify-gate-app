package com.passlify.gate.demo

import com.passlify.gate.domain.ManifestEntry
import com.passlify.gate.domain.TicketStatus
import com.passlify.gate.scan.Conflict
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.scan.SyncStatus
import com.passlify.gate.domain.DenyReason
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Base64
import kotlin.random.Random

/**
 * ⚠️ **DEMO ONLY — replaced by the downloaded manifest (DEP-026) and the Room journal (P3).**
 *
 * A believable night at the door, generated deterministically: the showcase event
 * ("Neon noć — Mira Vale live", Hala Ciklon, 1,500 capacity — the same event the admin login
 * showcase shows at 1,284 / 1,500), Serbian names, three gates, and a scan log that exercises
 * every verdict and deny reason the domain models.
 *
 * Times are **relative to when the app started**, so "admitted 23 minutes ago" is always true:
 * doors opened a couple of hours ago, the show is on, and this phone at Glavni ulaz A lost its
 * connection twelve minutes ago.
 */
class DemoDataset(val now: Instant = Instant.now().truncatedTo(ChronoUnit.SECONDS)) {

    private val rnd = Random(SEED)
    private val zone: ZoneId = ZoneId.systemDefault()

    /** Doors: the top of the hour two hours back. Show: an hour after doors. */
    val doorsAt: Instant = now.atZone(zone).truncatedTo(ChronoUnit.HOURS).minusHours(2).toInstant()
    val startsAt: Instant = doorsAt.plus(Duration.ofHours(1))
    val endsAt: Instant = startsAt.plus(Duration.ofMinutes(270))

    /** When this phone's Wi-Fi dropped — everything it admitted since is queued. */
    val offlineSince: Instant = now.minus(Duration.ofMinutes(12))

    /** The last successful sync, just before the outage (it is what surfaced the first conflict). */
    val lastSyncedAt: Instant = offlineSince.minus(Duration.ofSeconds(40))

    val tiers = listOf(
        Tier("tt-early", "Early bird", total = 100, admitted = 97),
        Tier("tt-regular", "Regular", total = 1_190, admitted = 1_018),
        Tier("tt-vip", "VIP", total = 150, admitted = 131),
        // Valid from 00:30 — the OUTSIDE_VALIDITY case. Nobody is in yet, honestly.
        Tier("tt-after", "Afterparty", total = 60, admitted = 0,
            validFrom = startsAt.plus(Duration.ofMinutes(210))),
    )

    val entries: MutableList<ManifestEntry> = mutableListOf()

    /** Pristine ticket ids by role, for the scanner's demo buttons and the scripted log. */
    val notArrived = mutableListOf<String>()
    val notArrivedVip = mutableListOf<String>()
    val afterparty = mutableListOf<String>()
    val voided = mutableListOf<String>()
    val usedAtOtherGate = mutableListOf<String>()

    /**
     * Queued scans the server will reject on sync, keyed by record id: the other door admitted the
     * same ticket first while both were offline (§7.3). Only the server can know this.
     */
    val conflictsOnSync = mutableMapOf<String, Conflict>()

    val journal: MutableList<ScanRecord> = mutableListOf()

    init {
        buildManifest()
        buildJournal()
    }

    // --- manifest ------------------------------------------------------------------------

    private fun buildManifest() {
        var serialBase = 0x1A2B3C
        tiers.forEach { tier ->
            val admittedSet = (0 until tier.total).shuffled(rnd).take(tier.admitted).toSet()
            var i = 0
            while (i < tier.total) {
                // Orders of 1–4: friends and families arrive on one order with one surname.
                val orderSize = minOf(tier.total - i, ORDER_SIZES.random(rnd))
                val surname = SURNAMES.random(rnd)
                serialBase += 1 + rnd.nextInt(0x3F7)
                val order = "%06X".format(serialBase and 0xFFFFFF)
                repeat(orderSize) { n ->
                    val idx = i + n
                    val id = "neon-${tier.id.removePrefix("tt-")}-%04d".format(idx)
                    val female = rnd.nextBoolean()
                    val first = (if (female) FEMALE else MALE).random(rnd)
                    val last = if (female) feminine(surname) else surname
                    val serial = "NEON-$order-%03d".format(n + 1)
                    val used = idx in admittedSet
                    val usedAt = if (used) arrivalTime() else null
                    val gate = if (used) gateFor(tier) else null
                    entries += ManifestEntry(
                        id = id,
                        ticketTypeId = tier.id,
                        ticketTypeName = tier.name,
                        status = if (used) TicketStatus.USED else TicketStatus.VALID,
                        attendeeName = "$first $last",
                        serialSuffix = serial.replace("-", "").takeLast(SERIAL_TAIL),
                        validFrom = tier.validFrom,
                        serverUsedAt = usedAt,
                        serverUsedGate = gate,
                    )
                    when {
                        tier.validFrom != null -> afterparty += id
                        !used && tier.id == "tt-vip" -> notArrivedVip += id
                        !used -> notArrived += id
                        used && gate != HOME_GATE && usedAt!!.isAfter(now.minus(Duration.ofMinutes(40))) ->
                            usedAtOtherGate += id
                    }
                }
                i += orderSize
            }
        }

        // Refunds: twelve tickets that will never come through the door (excluded from counts).
        repeat(VOIDED) { n ->
            val id = "neon-void-%04d".format(n)
            val tier = if (n % 3 == 0) tiers[0] else tiers[1]
            entries += ManifestEntry(
                id = id,
                ticketTypeId = tier.id,
                ticketTypeName = tier.name,
                status = TicketStatus.VOID,
                attendeeName = "${FEMALE.random(rnd)} ${feminine(SURNAMES.random(rnd))}",
                serialSuffix = "R%03d".format(n + 1),
            )
            voided += id
        }
    }

    /** Arrivals bunch up just before the show starts, with a long tail either side. */
    private fun arrivalTime(): Instant {
        val window = Duration.between(doorsAt, now.minus(Duration.ofMinutes(13))).seconds.toDouble()
        val peak = Duration.between(doorsAt, startsAt.minus(Duration.ofMinutes(12))).seconds / window
        val u = (rnd.nextDouble() + rnd.nextDouble() + rnd.nextDouble()) / 3.0 // ~bell, 0..1
        val skewed = if (u < 0.5) u / 0.5 * peak else peak + (u - 0.5) / 0.5 * (1 - peak)
        return doorsAt.plusSeconds((skewed.coerceIn(0.0, 1.0) * window).toLong())
    }

    private fun gateFor(tier: Tier): String = when {
        tier.id == "tt-vip" && rnd.nextDouble() < 0.86 -> "VIP ulaz"
        rnd.nextDouble() < 0.58 -> HOME_GATE
        else -> "Glavni ulaz B"
    }

    // --- this phone's scan log -----------------------------------------------------------

    private fun buildJournal() {
        val byId = entries.associateBy { it.id }
        fun take(list: MutableList<String>) = list.removeAt(rnd.nextInt(list.size))
        var seq = 0
        fun rec(
            minutesAgo: Double,
            kind: ScanRecord.Kind,
            id: String? = null,
            reason: DenyReason? = null,
            sync: SyncStatus = SyncStatus.NOT_QUEUED,
            conflict: Conflict? = null,
            firstAt: Instant? = null,
            firstGate: String? = null,
        ) {
            val e = id?.let(byId::get)
            journal += ScanRecord(
                id = "demo-scan-%03d".format(seq++),
                at = now.minusSeconds((minutesAgo * 60).toLong()),
                gate = HOME_GATE,
                kind = kind,
                reason = reason,
                attendeeName = e?.attendeeName,
                tierName = e?.ticketTypeName,
                serialSuffix = e?.serialSuffix,
                firstUsedAt = firstAt,
                firstGate = firstGate,
                sync = sync,
                conflict = conflict,
            )
        }

        /** A ticket this phone admits in the log: mark it used in the manifest at that moment. */
        fun admit(minutesAgo: Double, offline: Boolean, sync: SyncStatus = if (offline) SyncStatus.PENDING else SyncStatus.NOT_QUEUED): String {
            val id = take(notArrived)
            val at = now.minusSeconds((minutesAgo * 60).toLong())
            val i = entries.indexOfFirst { it.id == id }
            entries[i] = entries[i].let {
                if (offline) it.copy(status = TicketStatus.VALID, localUsedAt = at, localUsedGate = HOME_GATE)
                else it.copy(status = TicketStatus.USED, serverUsedAt = at, serverUsedGate = HOME_GATE)
            }
            rec(minutesAgo, if (offline) ScanRecord.Kind.ADMITTED_OFFLINE else ScanRecord.Kind.ADMITTED, id, sync = sync)
            return id
        }

        // 45 → 25 minutes ago: online, the queue moving at ~1 a minute, a few of the usual refusals.
        // Fixed counts, jittered times: the headline must land on exactly 1,284 / 1,500.
        repeat(ONLINE_EARLY) { n -> admit(46.0 - n * 20.0 / ONLINE_EARLY - rnd.nextDouble() * 0.5, offline = false) }
        val used1 = usedAtOtherGate.removeAt(0).let(byId::getValue)
        rec(41.3, ScanRecord.Kind.REFUSED, used1.id, DenyReason.ALREADY_USED,
            firstAt = used1.serverUsedAt, firstGate = used1.serverUsedGate)
        rec(37.8, ScanRecord.Kind.REFUSED, reason = DenyReason.WRONG_EVENT)
        rec(33.2, ScanRecord.Kind.REFUSED, take(voided), DenyReason.VOID)
        rec(30.4, ScanRecord.Kind.REFUSED, reason = DenyReason.NOT_A_TICKET)
        rec(28.9, ScanRecord.Kind.REFUSED, reason = DenyReason.BAD_SIGNATURE)
        rec(27.4, ScanRecord.Kind.REFUSED, reason = DenyReason.NOT_CURRENT_QR)

        // 25 → 14 minutes ago: still online. The earlier outage's sync surfaced one conflict:
        // this phone admitted someone offline whom Glavni ulaz B had admitted 2 minutes earlier.
        val conflicted = take(notArrived)
        run {
            val mine = now.minus(Duration.ofMinutes(58))
            val theirs = mine.minus(Duration.ofSeconds(134))
            val i = entries.indexOfFirst { it.id == conflicted }
            entries[i] = entries[i].copy(status = TicketStatus.USED, serverUsedAt = theirs, serverUsedGate = "Glavni ulaz B")
            rec(58.0, ScanRecord.Kind.ADMITTED_OFFLINE, conflicted, sync = SyncStatus.CONFLICT,
                conflict = Conflict(theirs, "Glavni ulaz B"))
        }
        repeat(ONLINE_LATE) { n -> admit(25.0 - n * 12.0 / ONLINE_LATE - rnd.nextDouble() * 0.5, offline = false) }
        rec(22.6, ScanRecord.Kind.REFUSED, reason = DenyReason.NOT_FOUND)
        val vipUsed = usedAtOtherGate.firstOrNull { byId[it]?.ticketTypeName == "VIP" }
            ?: usedAtOtherGate.first()
        usedAtOtherGate.remove(vipUsed)
        byId.getValue(vipUsed).let {
            rec(19.1, ScanRecord.Kind.REFUSED, it.id, DenyReason.ALREADY_USED,
                firstAt = it.serverUsedAt, firstGate = it.serverUsedGate)
        }
        rec(16.5, ScanRecord.Kind.REFUSED, afterparty.first(), DenyReason.OUTSIDE_VALIDITY)

        // 12 minutes ago the Wi-Fi dropped. Seven offline admits are queued since — one of them
        // will turn out, on sync, to have been admitted at Glavni ulaz B a minute earlier.
        repeat(PENDING) { n ->
            admit(11.4 - n * 1.45 - rnd.nextDouble() * 0.4, offline = true)
            if (n == 3) conflictsOnSync[journal.last().id] = Conflict(journal.last().at.minusSeconds(71), "Glavni ulaz B")
        }
        rec(9.3, ScanRecord.Kind.CANT_VERIFY)
        rec(6.1, ScanRecord.Kind.FAILED)
        val used2 = usedAtOtherGate.removeAt(0).let(byId::getValue)
        rec(4.4, ScanRecord.Kind.REFUSED, used2.id, DenyReason.ALREADY_USED,
            firstAt = used2.serverUsedAt, firstGate = used2.serverUsedGate)

        journal.sortByDescending { it.at }
    }

    // --- tokens ----------------------------------------------------------------------------

    fun token(ticketId: String, eventId: String = EVENT_ID, signature: String = GOOD_SIGNATURE): String {
        val serial = entries.firstOrNull { it.id == ticketId }?.serialSuffix ?: "0000"
        val payload = """{"tid":"$ticketId","ev":"$eventId","sn":"NEON-DEMO-$serial"}"""
        val enc = Base64.getUrlEncoder().withoutPadding()
        return enc.encodeToString(payload.toByteArray()) + "." + enc.encodeToString(signature.toByteArray())
    }

    data class Tier(
        val id: String,
        val name: String,
        val total: Int,
        val admitted: Int,
        val validFrom: Instant? = null,
    )

    companion object {
        const val EVENT_ID = "a1c5cad0-5fa9-4833-b350-7427ebb30713"
        const val OTHER_EVENT_ID = "5e0b7a52-2d1c-4a8e-9f3b-6c1d2e3f4a5b" // last month's festival
        const val EVENT_NAME = "Neon noć — Mira Vale live"
        const val VENUE = "Hala Ciklon"
        const val CITY = "Beograd"
        const val HOME_GATE = "Glavni ulaz A"
        val GATES = listOf("Glavni ulaz A", "Glavni ulaz B", "VIP ulaz")
        const val GOOD_SIGNATURE = "demo-signature"
        const val PENDING = 7
        private const val ONLINE_EARLY = 22
        private const val ONLINE_LATE = 8
        private const val VOIDED = 12
        private const val SEED = 20261114
        private const val SERIAL_TAIL = 4
        private val ORDER_SIZES = listOf(1, 1, 1, 2, 2, 2, 2, 3, 4)

        private val MALE = listOf(
            "Marko", "Stefan", "Nikola", "Lazar", "Luka", "Filip", "Miloš", "Nemanja", "Vuk", "Aleksa",
            "Uroš", "Dušan", "Jovan", "Petar", "Andrej", "Đorđe", "Vladimir", "Ivan", "Milan", "Zoran",
            "Bojan", "Dejan", "Strahinja", "Ognjen", "Mihajlo", "Vasilije", "Relja", "Radovan", "Igor", "Srđan",
            "Dragan", "Goran", "Branko", "Pavle", "Danilo", "Matija", "Konstantin", "Viktor", "Teodor", "Nenad",
        )
        private val FEMALE = listOf(
            "Ana", "Jelena", "Milica", "Jovana", "Marija", "Teodora", "Sara", "Ivana", "Katarina", "Tijana",
            "Nina", "Maja", "Dunja", "Lena", "Hana", "Anđela", "Natalija", "Tamara", "Dragana", "Snežana",
            "Mina", "Iva", "Kristina", "Sofija", "Isidora", "Nevena", "Vesna", "Bojana", "Aleksandra", "Jana",
            "Nađa", "Vanja", "Mila", "Ksenija", "Danica", "Olivera", "Tea", "Andrea", "Biljana", "Marina",
        )
        private val SURNAMES = listOf(
            "Petrović", "Jovanović", "Nikolić", "Marković", "Đorđević", "Stojanović", "Ilić", "Stanković",
            "Pavlović", "Milošević", "Popović", "Kostić", "Mladenović", "Tomić", "Lazić", "Obradović",
            "Ristić", "Simić", "Perić", "Vuković", "Janković", "Novaković", "Gajić", "Dimitrijević",
            "Radović", "Živković", "Todorović", "Savić", "Kovačević", "Lukić", "Babić", "Stevanović",
            "Milenković", "Vasić", "Filipović", "Jakovljević", "Cvetković", "Radosavljević", "Zdravković",
            "Bogdanović", "Mitrović", "Antić", "Vučković", "Krstić", "Đurić", "Ivanović", "Marinković",
            "Aleksić", "Šarić", "Matić", "Bošković", "Nedeljković", "Ćirić", "Veljković", "Mihajlović",
            "Grujić", "Sretenović", "Pešić", "Ranković", "Kecman", "Bulatović", "Despotović", "Zorić",
        )

        /** Serbian surnames don't inflect for gender; kept as a seam for ones that would. */
        private fun feminine(surname: String) = surname
    }
}
