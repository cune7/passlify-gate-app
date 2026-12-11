package com.passlify.gate.storage

import com.passlify.gate.scan.ScanRecord
import java.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Turns the 0.2.x file store's JSON (`session.bin`, `manifest.bin`, `scans.bin`, already decrypted)
 * into database rows — so an app update mid-event keeps the session, the guest list and, above all,
 * the **unsynced queue**: those rows are the only record that those people got in.
 *
 * Pure (no Android), so the mapping is unit-tested on the JVM. The JSON shapes below are frozen
 * copies of what 0.2.x wrote; never change them.
 */
object LegacyImport {

    data class Result(
        val session: SessionRow,
        val meta: ManifestMetaRow?,
        val entries: List<ManifestEntryRow>,
        val localUses: List<LocalUseRow>,
        val scans: List<ScanRow>,
    )

    /**
     * `null` when there is no readable session: a manifest or queue without a session is exactly the
     * orphaned data the wipe-on-close rule exists to prevent, so it is dropped, not imported.
     */
    fun convert(session: String?, manifest: String?, scans: String?, now: Instant = Instant.now()): Result? {
        val s = session?.let { runCatching { JSON.decodeFromString(PSession.serializer(), it) }.getOrNull() } ?: return null
        val m = manifest?.let { runCatching { JSON.decodeFromString(PManifest.serializer(), it) }.getOrNull() }
            ?.takeIf { it.eventId == s.eventId }
        val q = scans?.let { runCatching { JSON.decodeFromString(PScans.serializer(), it) }.getOrNull() }

        val scanRows = q?.records.orEmpty().mapNotNull { r ->
            runCatching {
                val at = Instant.parse(r.at)
                // Validate the enums now rather than fail on read later.
                ScanRecord.Kind.valueOf(r.kind)
                ScanRow(
                    clientScanId = r.id, scannedAt = r.at, scannedAtMs = at.toEpochMilli(), gate = r.gate, kind = r.kind,
                    reason = r.reason, attendeeName = r.name, tierName = r.tier, serialSuffix = r.serial,
                    firstUsedAt = r.firstAt, firstGate = r.firstGate, sync = com.passlify.gate.scan.SyncStatus.valueOf(r.sync).name,
                    conflictAt = r.conflictAt, conflictGate = r.conflictGate, qrToken = r.qr, entryHash = r.h,
                )
            }.getOrNull()
        }

        // The old store rebuilt this overlay on every start; the database keeps it as a table.
        val uses = LinkedHashMap<String, LocalUseRow>()
        if (m != null) {
            q?.records.orEmpty().filter { it.h != null && it.kind == ScanRecord.Kind.ADMITTED_OFFLINE.name }.forEach {
                uses.putIfAbsent(it.h!!, LocalUseRow(it.h, it.at.orNow(now), it.gate, confirmed = false))
            }
            q?.confirmed.orEmpty().forEach { (h, c) -> uses[h] = LocalUseRow(h, c.at.orNow(now), c.gate, confirmed = true) }
        }

        return Result(
            session = SessionRow(
                eventId = s.eventId, publicId = s.publicId, name = s.name, startsAt = s.startsAt, endsAt = s.endsAt,
                venueName = s.venueName, city = s.city, status = s.status, capacity = s.capacity, ticketsIssued = s.ticketsIssued,
                gate = s.gate, gateLabel = s.gateLabel, scanning = s.scanning, lost = s.lost,
                credentialType = s.credentialType, token = s.token, expiresAt = s.expiresAt,
            ),
            meta = m?.let { ManifestMetaRow(eventId = it.eventId, version = it.version, salt = it.salt, fetchedAt = now.toString()) },
            entries = m?.entries.orEmpty().map {
                ManifestEntryRow(
                    entryHash = it.h, ticketTypeId = it.tt, ticketTypeName = it.tn, status = it.s, attendeeName = it.n,
                    serialSuffix = it.sn, validFrom = it.vf, validUntil = it.vu, serverUsedAt = it.u, serverUsedGate = it.ug,
                )
            },
            localUses = uses.values.toList(),
            scans = scanRows,
        )
    }

    private fun String.orNow(now: Instant) = runCatching { Instant.parse(this).toString() }.getOrDefault(now.toString())

    private val JSON = Json { ignoreUnknownKeys = true }

    @Serializable
    internal data class PSession(
        val eventId: String,
        val publicId: String? = null,
        val name: String,
        val startsAt: String? = null,
        val endsAt: String? = null,
        val venueName: String? = null,
        val city: String? = null,
        val status: String? = null,
        val capacity: Int? = null,
        val ticketsIssued: Int? = null,
        val gate: String? = null,
        val gateLabel: String? = null,
        val scanning: Boolean = false,
        val lost: String? = null,
        val credentialType: String? = null,
        val token: String? = null,
        val expiresAt: String? = null,
    )

    @Serializable
    internal data class PManifest(val eventId: String, val version: Long?, val salt: String, val entries: List<PEntry>)

    @Serializable
    internal data class PEntry(
        val h: String,
        val tt: String,
        val tn: String,
        val s: String,
        val n: String? = null,
        val sn: String? = null,
        val vf: String? = null,
        val vu: String? = null,
        val u: String? = null,
        val ug: String? = null,
    )

    @Serializable
    internal data class PConfirmed(val at: String, val gate: String? = null)

    @Serializable
    internal data class PScans(val records: List<PRecord>, val confirmed: Map<String, PConfirmed> = emptyMap())

    @Serializable
    internal data class PRecord(
        val id: String,
        val at: String,
        val gate: String? = null,
        val kind: String,
        val reason: String? = null,
        val name: String? = null,
        val tier: String? = null,
        val serial: String? = null,
        val firstAt: String? = null,
        val firstGate: String? = null,
        val sync: String,
        val conflictAt: String? = null,
        val conflictGate: String? = null,
        val qr: String? = null,
        val h: String? = null,
    )
}
