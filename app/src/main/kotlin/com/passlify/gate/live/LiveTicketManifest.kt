package com.passlify.gate.live

import android.util.Log
import com.passlify.gate.api.ApiResult
import com.passlify.gate.api.GateApiClient
import com.passlify.gate.api.ManifestMapper
import com.passlify.gate.api.ManifestSnapshot
import com.passlify.gate.domain.ManifestEntry
import com.passlify.gate.domain.ManifestHasher
import com.passlify.gate.domain.TicketManifest
import com.passlify.gate.domain.TicketStatus
import com.passlify.gate.scan.ManifestState
import com.passlify.gate.scan.ManifestSync
import com.passlify.gate.session.AppScope
import com.passlify.gate.session.Connectivity
import com.passlify.gate.session.GateSession
import com.passlify.gate.session.SessionStore
import com.passlify.gate.storage.SecureStore
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The downloaded manifest (DEP-026): the offline allowlist **and** the roster.
 *
 * Keyed by `base64url(SHA-256(uuid16 ‖ salt32))` — a ticket id is hashed on the way in and never
 * stored. Held in memory for O(1) lookups on the scan path, persisted encrypted ([SecureStore]) so
 * a restart mid-shift doesn't need the network, and wiped on close.
 *
 * This device's own admissions live in an overlay ([markLocal]) rather than in the entries: a delta
 * refresh replaces entries wholesale, and must not erase the fact that this phone let someone in a
 * minute ago that the server hasn't heard about yet.
 */
@Singleton
class LiveTicketManifest @Inject constructor(
    private val api: GateApiClient,
    private val session: SessionStore,
    private val store: SecureStore,
    private val connectivity: Connectivity,
    private val scope: AppScope,
) : TicketManifest, ManifestSync {

    @Volatile private var eventId: String? = null
    @Volatile private var version: Long? = null
    @Volatile private var salt: String? = null
    @Volatile private var hasher: ManifestHasher? = null
    private val entries = ConcurrentHashMap<String, ManifestEntry>()
    private val overlay = ConcurrentHashMap<String, LocalUse>()

    private val _state = MutableStateFlow<ManifestState>(ManifestState.Idle)
    override val state: StateFlow<ManifestState> = _state.asStateFlow()

    private val mutex = Mutex()
    private var poll: Job? = null

    init {
        load()
        scope.launch {
            session.state.map { (it as? GateSession.Open)?.event?.id }.distinctUntilChanged().collect { open ->
                poll?.cancel()
                if (open == null) return@collect
                poll = scope.launch {
                    // First open → full download; afterwards a delta every minute while online, and
                    // right away whenever the connection comes back.
                    refreshNow()
                    launch { connectivity.online.drop(1).collect { if (it) refreshNow() } }
                    while (true) {
                        delay(POLL_MS)
                        if (connectivity.online.value) refreshNow()
                    }
                }
            }
        }
    }

    // --- TicketManifest ----------------------------------------------------------------------------

    override fun lookup(ticketId: String): ManifestEntry? {
        val h = hashOf(ticketId) ?: return null
        return entries[h]?.withOverlay()
    }

    override fun all(): List<ManifestEntry> = entries.values.map { it.withOverlay() }

    fun hashOf(ticketId: String): String? = hasher?.hash(ticketId)

    /** Record that this device admitted [hash]; [confirmed] when the server said ALLOWED online. */
    fun markLocal(hash: String, at: Instant, gate: String?, confirmed: Boolean) {
        overlay.merge(hash, LocalUse(at, gate, confirmed)) { old, new -> if (new.confirmed && !old.confirmed) new else old }
    }

    private fun ManifestEntry.withOverlay(): ManifestEntry {
        val local = overlay[id] ?: return this
        return when {
            serverUsedAt != null -> this
            local.confirmed -> copy(status = TicketStatus.USED, serverUsedAt = local.at, serverUsedGate = local.gate)
            else -> copy(localUsedAt = local.at, localUsedGate = local.gate)
        }
    }

    // --- ManifestSync ------------------------------------------------------------------------------

    override fun refresh() {
        scope.launch { refreshNow() }
    }

    private suspend fun refreshNow() = mutex.withLock {
        val open = session.state.value as? GateSession.Open ?: return@withLock
        if (open.event.id != eventId) reset(open.event.id)
        if (entries.isEmpty()) _state.value = ManifestState.Downloading

        var since = version
        repeat(2) { // a 409 earns exactly one full retry
            when (val r = api.manifest(open.event.id, since)) {
                is ApiResult.Ok -> {
                    val snap = ManifestMapper.toSnapshot(r.value)
                    if (snap == null || snap.eventId != open.event.id) {
                        fail(offline = false)
                        return@withLock
                    }
                    if (!snap.full && snap.salt != salt) {
                        // A delta against a different salt can't be applied. Never mix them.
                        since = null
                        return@repeat
                    }
                    apply(snap)
                    return@withLock
                }
                is ApiResult.HttpError -> {
                    if (r.status == 409 && since != null) {
                        Log.i(TAG, "manifest v$since ahead of server (${r.problem?.currentVersion}) — full re-download")
                        since = null
                        return@repeat
                    }
                    fail(offline = false)
                    return@withLock
                }
                is ApiResult.NetworkError -> {
                    fail(offline = true)
                    return@withLock
                }
                is ApiResult.DecodeError -> {
                    Log.e(TAG, "unreadable manifest", r.cause)
                    fail(offline = false)
                    return@withLock
                }
            }
        }
        fail(offline = false)
    }

    private suspend fun apply(snap: ManifestSnapshot) {
        if (snap.full) entries.clear()
        snap.removed.forEach(entries::remove)
        snap.entries.forEach { entries[it.id] = it }
        version = snap.version
        if (salt != snap.salt) {
            salt = snap.salt
            hasher = ManifestHasher.fromWire(snap.salt)
        }
        Log.i(TAG, "manifest v${snap.version} ${if (snap.full) "full" else "delta"}: ${snap.entries.size} entries, ${snap.removed.size} removed → ${entries.size} held")
        _state.value = ManifestState.Ready(version, entries.size, Instant.now())
        withContext(Dispatchers.IO) { persist() }
    }

    private fun fail(offline: Boolean) {
        _state.value = if (entries.isNotEmpty()) {
            // Keep scanning against what we have; say it may be stale only where it matters.
            ManifestState.Failed(entries.size, offline)
        } else {
            ManifestState.Failed(0, offline)
        }
    }

    private fun reset(newEventId: String) {
        entries.clear()
        overlay.clear()
        version = null
        salt = null
        hasher = null
        eventId = newEventId
    }

    /** Close-event wipe: the guest list leaves the device now, not on a timer. */
    fun wipe() {
        poll?.cancel()
        reset(newEventId = "")
        eventId = null
        store.delete(FILE)
        _state.value = ManifestState.Idle
    }

    // --- persistence -------------------------------------------------------------------------------

    private fun persist() {
        val id = eventId ?: return
        val s = salt ?: return
        val p = Persisted(id, version, s, entries.values.map(PEntry::from))
        runCatching { store.writeText(FILE, JSON.encodeToString(Persisted.serializer(), p)) }
            .onFailure { Log.e(TAG, "could not persist manifest", it) }
    }

    private fun load() {
        val open = session.state.value
        val wanted = when (open) {
            is GateSession.Open -> open.event.id
            is GateSession.AccessLost -> open.event.id
            GateSession.None -> null
        }
        val text = store.readText(FILE) ?: return
        val p = runCatching { JSON.decodeFromString(Persisted.serializer(), text) }.getOrNull()
        if (p == null || p.eventId != wanted) {
            // A manifest for an event we no longer hold a session for is exactly the orphaned guest
            // list the wipe-on-close rule exists to prevent.
            store.delete(FILE)
            return
        }
        eventId = p.eventId
        version = p.version
        salt = p.salt
        hasher = ManifestHasher.fromWire(p.salt)
        p.entries.forEach { entries[it.h] = it.toDomain() }
        _state.value = ManifestState.Ready(version, entries.size, Instant.now())
    }

    private data class LocalUse(val at: Instant, val gate: String?, val confirmed: Boolean)

    @Serializable
    private data class Persisted(val eventId: String, val version: Long?, val salt: String, val entries: List<PEntry>)

    @Serializable
    private data class PEntry(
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
    ) {
        fun toDomain() = ManifestEntry(
            id = h, ticketTypeId = tt, ticketTypeName = tn,
            status = runCatching { TicketStatus.valueOf(s) }.getOrDefault(TicketStatus.VOID),
            attendeeName = n, serialSuffix = sn,
            validFrom = vf?.let(Instant::parse), validUntil = vu?.let(Instant::parse),
            serverUsedAt = u?.let(Instant::parse), serverUsedGate = ug,
        )

        companion object {
            fun from(e: ManifestEntry) = PEntry(
                h = e.id, tt = e.ticketTypeId, tn = e.ticketTypeName, s = e.status.name, n = e.attendeeName, sn = e.serialSuffix,
                vf = e.validFrom?.toString(), vu = e.validUntil?.toString(), u = e.serverUsedAt?.toString(), ug = e.serverUsedGate,
            )
        }
    }

    private companion object {
        const val TAG = "LiveManifest"
        const val FILE = "manifest.bin"
        const val POLL_MS = 60_000L
        val JSON = Json { ignoreUnknownKeys = true }
    }
}
