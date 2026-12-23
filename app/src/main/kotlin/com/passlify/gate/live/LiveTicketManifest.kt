package com.passlify.gate.live

import android.util.Log
import androidx.annotation.VisibleForTesting
import com.passlify.gate.api.ApiResult
import com.passlify.gate.api.GateApiClient
import com.passlify.gate.api.ManifestMapper
import com.passlify.gate.api.ManifestSnapshot
import com.passlify.gate.api.ManifestTicketType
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
import com.passlify.gate.storage.TicketTypeRow
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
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

    /**
     * The ticket types as last written into the entries. A poll re-types only the types that changed —
     * otherwise every 60 s delta would rewrite the whole table under SQLite's only writer (RV2-F06).
     */
    @Volatile private var appliedTypes: Map<String, ManifestTicketType> = emptyMap()

    /** The roster snapshot for [all]; `null` = re-read from the database on next use. */
    @Volatile private var cache: List<ManifestEntry>? = null

    /**
     * Bumped (under [cacheLock]) whenever the table changes. A read that started before a change must
     * not put its older rows back into [cache] after the change cleared it (CR-80).
     */
    private var cacheGeneration = 0L
    private val cacheLock = Any()
    private val overlay = ConcurrentHashMap<String, LocalUse>()

    private val _state = MutableStateFlow<ManifestState>(ManifestState.Idle)
    override val state: StateFlow<ManifestState> = _state.asStateFlow()

    private val mutex = Mutex()
    private var poll: Job? = null

    /**
     * Bumped by [wipe]. A download that started before a close and returns after it must write nothing:
     * checked after the network call and again on the IO thread right before the write (CR-67). The
     * storage refuses writes after a close as well ([GateStorage.destroy]).
     */
    @Volatile private var closes = 0L

    /** Where a download is written. Tests swap in their scheduler so a refresh completes deterministically. */
    @VisibleForTesting
    internal var io: CoroutineDispatcher = Dispatchers.IO

    /**
     * Whether [restore] has read what the database holds. Until it has, nothing here may clear or
     * overwrite a row — the database may hold the open event's guest list and this phone's own
     * admissions (RV2-F05). Retried on every access while it fails.
     */
    @Volatile private var loaded = false
    private val loadLock = Any()

    init {
        ensureLoaded()
        // Storage that was unavailable at start became available (a retry): load what it holds now.
        scope.launch {
            // Off the main thread (LAST-F21).
            session.state.collect { if (it is GateSession.Open || it is GateSession.AccessLost) withContext(io) { ensureLoaded() } }
        }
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
        // Not loaded = this phone's own admissions aren't known yet: no answer at all ("try again"),
        // never one that could admit the same ticket twice.
        check(ensureLoaded()) { "stored manifest not loaded yet" }
        val h = hashOf(ticketId) ?: return null
        return storage.existing()?.manifest()?.entry(h)?.toDomain()?.withOverlay()
    }

    override fun all(): List<ManifestEntry> {
        if (!ensureLoaded() || hasher == null) return emptyList()
        val base = cache ?: run {
            val readAt = synchronized(cacheLock) { cacheGeneration }
            val read = storage.existing()?.manifest()?.entries().orEmpty().map(ManifestEntryRow::toDomain)
            synchronized(cacheLock) { if (cacheGeneration == readAt) cache = read }
            read
        }
        return base.map { it.withOverlay() }
    }

    fun hashOf(ticketId: String): String? = hasher?.hash(ticketId)

    /** SEC-G-01: same per-event salt as the entry key, as sent on the wire. */
    override fun tokenHash(rawQr: String): String? = salt?.let { TokenHasher.hash(it, rawQr) }

    /**
     * Record that this device admitted [hash]; [confirmed] when the server said ALLOWED online. Its own
     * write, so committed when it returns; throws on failure.
     */
    fun markLocal(hash: String, at: Instant, gate: String?, confirmed: Boolean) {
        persistLocal(hash, at, gate, confirmed)?.let { commitLocal(hash, it) }
    }

    /**
     * The database half of [markLocal], for a caller that runs it **inside its own transaction** (the
     * offline admission writes it with the queue row): writes the row and returns what the overlay must
     * become, or `null` when nothing changes. The caller passes it to [commitLocal] only after the
     * transaction committed — a rolled-back admission must not leave the ticket looking used (CR-69).
     */
    internal fun persistLocal(hash: String, at: Instant, gate: String?, confirmed: Boolean): LocalUse? {
        val merged = mergeLocalUse(overlay[hash], LocalUse(at, gate, confirmed))
        if (merged == overlay[hash]) return null
        storage.db().manifest().putLocalUse(LocalUseRow(hash, merged.at.toString(), merged.gate, merged.confirmed))
        return merged
    }

    /** The memory half: [use] is committed to the database. */
    internal fun commitLocal(hash: String, use: LocalUse) {
        overlay.merge(hash, use) { old, new -> mergeLocalUse(old, new) }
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

    /**
     * Runs in [AppScope], which has no exception handler: anything thrown here would kill the process
     * at the door (CR-68). A download that can't be written — full disk, a database closed underneath —
     * is a failed download; the manifest we had stays.
     */
    private suspend fun refreshNow() = mutex.withLock {
        val generation = closes
        try {
            download(generation)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "manifest refresh failed", e)
            if (generation == closes) fail(offline = false)
        }
    }

    private suspend fun download(generation: Long) {
        val open = session.state.value as? GateSession.Open ?: return
        // Storage reads run on the IO dispatcher, never the main-thread poll (OFF-CR-18).
        if (!withContext(io) { ensureLoaded() }) {
            fail(offline = false)
            return
        }
        if (open.event.id != eventId) withContext(io) { reset(open.event.id) }
        if (count == 0) _state.value = ManifestState.Downloading

        var since = version
        repeat(2) { // a 409 earns exactly one full retry
            val r = api.manifest(open.event.id, since)
            // Closed while we waited: nothing of this event may be written or reported any more.
            if (generation != closes) return
            when (r) {
                is ApiResult.Ok -> {
                    val snap = ManifestMapper.toSnapshot(r.value)
                    if (snap == null || snap.eventId != open.event.id) {
                        fail(offline = false)
                        return
                    }
                    if (!snap.full && snap.salt != salt) {
                        // A delta against a different salt can't be applied. Never mix them.
                        since = null
                        return@repeat
                    }
                    apply(snap, generation)
                    return
                }
                is ApiResult.HttpError -> {
                    if (r.status == 409 && since != null) {
                        Log.i(TAG, "manifest v$since ahead of server (${r.problem?.currentVersion}) — full re-download")
                        since = null
                        return@repeat
                    }
                    fail(offline = false)
                    return
                }
                is ApiResult.NetworkError -> {
                    fail(offline = true)
                    return
                }
                is ApiResult.DecodeError -> {
                    Log.e(TAG, "unreadable manifest", r.cause)
                    fail(offline = false)
                    return
                }
            }
        }
        fail(offline = false)
    }

    private suspend fun apply(snap: ManifestSnapshot, generation: Long) {
        val held = withContext(io) {
            if (generation != closes) return@withContext null
            val dao = storage.db().manifest()
            dao.applyAndRetype(
                meta = ManifestMetaRow(eventId = snap.eventId, version = snap.version, salt = snap.salt, fetchedAt = Instant.now().toString()),
                full = snap.full,
                removed = snap.removed,
                entries = snap.entries.map(ManifestEntryRow::from),
                // A full download writes every entry with its type's current fields already.
                types = if (snap.full) emptyList() else snap.ticketTypes.filter { appliedTypes[it.id] != it }
                    .map { TicketTypeRow(it.id, it.name, it.validFrom?.toString(), it.validUntil?.toString()) },
            )
            dao.count()
        }
        if (held == null || generation != closes) return
        appliedTypes = snap.ticketTypes.associateBy { it.id }
        // Committed: only now does the scan path see the new version (and, for a new salt, new hashes).
        invalidateCache()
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

    /**
     * A different event than the rows held: start from nothing. Clears only when a manifest of **another**
     * event is stored — never the open event's rows, and never `local_use` when there is no meta at all
     * (RV2-F05, RV3-F1). A failure to clear throws, so nothing is downloaded on top of another event's.
     */
    private fun reset(newEventId: String) {
        val dao = storage.existing()?.manifest()
        // Read everything first, change memory last: a failed read throws before eventId moves, so the next
        // refresh resets again instead of running without this phone's admissions (VER-CR-26).
        val held = dao?.meta()?.eventId
        val uses = if (held == null || held == newEventId) dao?.localUses().orEmpty() else emptyList()
        if (held != null && held != newEventId) dao.clearAll()
        clearMemory()
        // Whatever this phone admitted for this event stays in force (no meta: after an unreadable salt).
        uses.forEach { overlay[it.entryHash] = LocalUse(parseOr(it.at), it.gate, it.confirmed) }
        eventId = newEventId
    }

    private fun invalidateCache() = synchronized(cacheLock) {
        cacheGeneration++
        cache = null
    }

    private fun clearMemory() {
        invalidateCache()
        appliedTypes = emptyMap()
        count = 0
        overlay.clear()
        version = null
        salt = null
        hasher = null
    }

    /** Close-event wipe of what this holds in memory; the rows go with the database ([GateStorage.destroy]). */
    fun wipe() = synchronized(loadLock) {
        // Under loadLock: a restore on another thread finishes first (and drops its now-stale result) —
        // it can't repopulate memory after this (OFF-CR-19).
        closes++
        poll?.cancel()
        // Memory is now exactly the (deleted) database: empty, and nothing to reload.
        clearMemory()
        eventId = null
        loaded = true
        _state.value = ManifestState.Idle
    }

    // --- persistence -------------------------------------------------------------------------------

    /** True once what the database holds is in memory; `false` while storage is unavailable or reading fails. */
    private fun ensureLoaded(): Boolean = synchronized(loadLock) {
        if (loaded) return true
        if (session.state.value is GateSession.StorageUnavailable) return false
        try {
            restore()
            loaded = true
        } catch (e: Exception) {
            // Built by Hilt at start: a throw here would crash every launch (CR-68). Leave the rows and
            // memory as they are and try again on the next access (RV2-F05).
            Log.e(TAG, "could not load the stored manifest — will retry", e)
        }
        loaded
    }

    /** Reads everything first and changes memory only at the end, so a failure leaves nothing half-applied. */
    private fun restore() {
        // A close during this restore makes its result stale: it must not bring the event back (OFF-CR-19).
        val generation = closes
        val wanted = when (val open = session.state.value) {
            is GateSession.Open -> open.event.id
            is GateSession.AccessLost -> open.event.id
            GateSession.None -> null
            is GateSession.StorageUnavailable -> error("storage unavailable")
        }
        val dao = storage.existing()?.manifest() ?: return
        val meta = dao.meta()
        if (meta == null) {
            // No manifest yet — or its meta was dropped with an unreadable salt (RV2-F12). This phone's
            // own admissions for the open event still count, and belong to it (RV3-F1).
            if (wanted != null) {
                val uses = dao.localUses()
                if (generation != closes) return
                eventId = wanted
                uses.forEach { overlay[it.entryHash] = LocalUse(parseOr(it.at), it.gate, it.confirmed) }
            }
            return
        }
        if (meta.eventId != wanted) {
            // The database opened and holds no session for this manifest: exactly the orphaned guest
            // list the wipe-on-close rule exists to prevent.
            dao.clearAll()
            return
        }
        val uses = dao.localUses()
        if (generation != closes) return
        val storedHasher = runCatching { ManifestHasher.fromWire(meta.salt) }.getOrNull()
        if (storedHasher == null) {
            // Every entry hash depends on a salt we can't read: drop the entries and meta (the next
            // refresh is a full download) but keep this phone's own admissions (RV2-F12).
            Log.e(TAG, "stored manifest has an unreadable salt — entries dropped, local admissions kept")
            dao.clearManifest()
            eventId = meta.eventId
            uses.forEach { overlay[it.entryHash] = LocalUse(parseOr(it.at), it.gate, it.confirmed) }
            return
        }
        val held = dao.count()
        if (generation != closes) return
        eventId = meta.eventId
        version = meta.version
        salt = meta.salt
        hasher = storedHasher
        count = held
        uses.forEach { overlay[it.entryHash] = LocalUse(parseOr(it.at), it.gate, it.confirmed) }
        invalidateCache()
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
