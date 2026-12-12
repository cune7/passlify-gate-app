package com.passlify.gate.live

import android.util.Log
import androidx.annotation.VisibleForTesting
import com.passlify.gate.api.ApiResult
import com.passlify.gate.api.GateApiClient
import com.passlify.gate.api.ManifestMapper
import com.passlify.gate.api.ManifestSnapshot
import com.passlify.gate.domain.ManifestEntry
import com.passlify.gate.domain.ManifestHasher
import com.passlify.gate.domain.TicketManifest
import com.passlify.gate.domain.TicketStatus
import com.passlify.gate.domain.TokenHasher
import com.passlify.gate.scan.ManifestState
import com.passlify.gate.scan.ManifestSync
import com.passlify.gate.session.AppScope
import com.passlify.gate.session.Connectivity
import com.passlify.gate.session.GateSession
import com.passlify.gate.session.SessionStore
import com.passlify.gate.storage.GateStorage
import com.passlify.gate.storage.LocalUseRow
import com.passlify.gate.storage.ManifestEntryRow
import com.passlify.gate.storage.ManifestMetaRow
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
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

/**
 * The downloaded manifest (DEP-026): the offline allowlist **and** the roster.
 *
 * Keyed by `base64url(SHA-256(uuid16 ‖ salt32))` — a ticket id is hashed on the way in and never
 * stored. Lives in the SQLCipher event database ([GateStorage], table `manifest_entry`): every scan
 * is one primary-key lookup there, so a restart mid-shift doesn't need the network, and the whole
 * thing is wiped on close. [all] (the roster, the status bar counts) is served from a snapshot
 * cached in memory and dropped whenever a download changes the table.
 *
 * This device's own admissions live in an overlay ([markLocal]) rather than in the entries: a delta
 * refresh replaces entries wholesale, and must not erase the fact that this phone let someone in a
 * minute ago that the server hasn't heard about yet.
 */
@Singleton
class LiveTicketManifest @Inject constructor(
    private val api: GateApiClient,
    private val session: SessionStore,
    private val storage: GateStorage,
    private val connectivity: Connectivity,
    private val scope: AppScope,
) : TicketManifest, ManifestSync {

    @Volatile private var eventId: String? = null
    @Volatile private var version: Long? = null
    @Volatile private var salt: String? = null
    @Volatile private var hasher: ManifestHasher? = null
    @Volatile private var count = 0

    /** The roster snapshot for [all]; `null` = re-read from the database on next use. */
    @Volatile private var cache: List<ManifestEntry>? = null
    private val overlay = ConcurrentHashMap<String, LocalUse>()

    private val _state = MutableStateFlow<ManifestState>(ManifestState.Idle)
    override val state: StateFlow<ManifestState> = _state.asStateFlow()

    private val mutex = Mutex()
    private var poll: Job? = null

    /** Where a download is written. Tests swap in their scheduler so a refresh completes deterministically. */
    @VisibleForTesting
    internal var io: CoroutineDispatcher = Dispatchers.IO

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
        return storage.existing()?.manifest()?.entry(h)?.toDomain()?.withOverlay()
    }

    override fun all(): List<ManifestEntry> {
        if (hasher == null) return emptyList()
        val base = cache ?: (storage.existing()?.manifest()?.entries().orEmpty().map(ManifestEntryRow::toDomain)).also { cache = it }
        return base.map { it.withOverlay() }
    }

    fun hashOf(ticketId: String): String? = hasher?.hash(ticketId)

    /** SEC-G-01: same per-event salt as the entry key, as sent on the wire. */
    override fun tokenHash(rawQr: String): String? = salt?.let { TokenHasher.hash(it, rawQr) }

    /**
     * Record that this device admitted [hash]; [confirmed] when the server said ALLOWED online.
     * Written to the database (throws on failure — the admission path runs it inside the queue
     * row's transaction), then to the in-memory overlay.
     */
    fun markLocal(hash: String, at: Instant, gate: String?, confirmed: Boolean) {
        val merged = mergeLocalUse(overlay[hash], LocalUse(at, gate, confirmed))
        if (merged == overlay[hash]) return
        storage.db().manifest().putLocalUse(LocalUseRow(hash, merged.at.toString(), merged.gate, merged.confirmed))
        overlay[hash] = merged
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
        if (count == 0) _state.value = ManifestState.Downloading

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
        val held = withContext(io) {
            val dao = storage.db().manifest()
            dao.apply(
                meta = ManifestMetaRow(eventId = snap.eventId, version = snap.version, salt = snap.salt, fetchedAt = Instant.now().toString()),
                full = snap.full,
                removed = snap.removed,
                entries = snap.entries.map(ManifestEntryRow::from),
            )
            dao.count()
        }
        // Committed: only now does the scan path see the new version (and, for a new salt, new hashes).
        cache = null
        count = held
        version = snap.version
        if (salt != snap.salt) {
            salt = snap.salt
            hasher = ManifestHasher.fromWire(snap.salt)
        }
        Log.i(TAG, "manifest v${snap.version} ${if (snap.full) "full" else "delta"}: ${snap.entries.size} entries, ${snap.removed.size} removed → $held held")
        _state.value = ManifestState.Ready(version, held, Instant.now())
    }

    private fun fail(offline: Boolean) {
        // Keep scanning against what we have; say it may be stale only where it matters.
        _state.value = ManifestState.Failed(count, offline)
    }

    private fun reset(newEventId: String) {
        runCatching { storage.existing()?.manifest()?.clearAll() }.onFailure { Log.e(TAG, "could not clear manifest", it) }
        clearMemory()
        eventId = newEventId
    }

    private fun clearMemory() {
        cache = null
        count = 0
        overlay.clear()
        version = null
        salt = null
        hasher = null
    }

    /** Close-event wipe of what this holds in memory; the rows go with the database ([GateStorage.destroy]). */
    fun wipe() {
        poll?.cancel()
        clearMemory()
        eventId = null
        _state.value = ManifestState.Idle
    }

    // --- persistence -------------------------------------------------------------------------------

    private fun load() {
        val wanted = when (val open = session.state.value) {
            is GateSession.Open -> open.event.id
            is GateSession.AccessLost -> open.event.id
            GateSession.None -> null
        }
        val dao = runCatching { storage.existing()?.manifest() }.onFailure { Log.e(TAG, "could not open manifest", it) }.getOrNull() ?: return
        val meta = dao.meta() ?: return
        if (meta.eventId != wanted) {
            // A manifest for an event we no longer hold a session for is exactly the orphaned guest
            // list the wipe-on-close rule exists to prevent.
            dao.clearAll()
            return
        }
        eventId = meta.eventId
        version = meta.version
        salt = meta.salt
        hasher = ManifestHasher.fromWire(meta.salt)
        count = dao.count()
        dao.localUses().forEach { overlay[it.entryHash] = LocalUse(parseOr(it.at), it.gate, it.confirmed) }
        _state.value = ManifestState.Ready(version, count, Instant.now())
    }

    private fun parseOr(at: String) = runCatching { Instant.parse(at) }.getOrDefault(Instant.now())

    internal data class LocalUse(val at: Instant, val gate: String?, val confirmed: Boolean)

    private companion object {
        const val TAG = "LiveManifest"
        /**
         * Delta poll while online (GATE_APP_SPEC.md §5.6 `MANIFEST_REFRESH_MS`). 60 s: a ticket sold
         * at the box office or on the phone in the queue is in the manifest within a minute, so an
         * offline fallback rarely meets an unknown ticket; a delta is a few hundred bytes.
         */
        const val POLL_MS = 60_000L
    }
}

/** A server-confirmed admission replaces a provisional one; otherwise the first admission stands. */
internal fun mergeLocalUse(old: LiveTicketManifest.LocalUse?, new: LiveTicketManifest.LocalUse): LiveTicketManifest.LocalUse =
    if (old == null || (new.confirmed && !old.confirmed)) new else old
