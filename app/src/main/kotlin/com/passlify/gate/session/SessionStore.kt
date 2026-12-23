package com.passlify.gate.session

import android.util.Log
import com.passlify.gate.BuildConfig
import com.passlify.gate.domain.AccessLoss
import com.passlify.gate.domain.EventRetention
import com.passlify.gate.domain.GateCredential
import com.passlify.gate.domain.GateEvent
import com.passlify.gate.domain.GateGrant
import com.passlify.gate.storage.GateStorage
import com.passlify.gate.storage.StorageUnrecoverable
import com.passlify.gate.storage.SessionRow
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The one event this device may scan, and the credential that lets it.
 *
 * Exactly one event at a time — that is the whole navigation model. The session is persisted
 * (the SQLCipher event database, [GateStorage]) so an app restart mid-shift lands back on the scanner, not on the code
 * screen with a code that can never be redeemed again.
 *
 * Three states: no event (enter a code), an open event, and **access lost** — the organizer revoked
 * the code, or the gate window closed. Access lost blocks scanning but keeps the event's local data,
 * because unsynced scans are the only record that those people got in; only an explicit close wipes.
 */
@Singleton
class SessionStore @Inject constructor(
    private val wiper: LocalDataWiper,
    private val storage: GateStorage,
    private val scope: AppScope,
    private val doors: DoorMemory,
) {
    private val _state = MutableStateFlow<GateSession>(GateSession.None)
    val state: StateFlow<GateSession> = _state.asStateFlow()

    /** What the network layer authenticates with. Never exposed to the UI. */
    @Volatile
    var credential: GateCredential? = null
        private set

    private var expiresAt: Instant? = null
    private var expiryWatch: Job? = null

    /** Serializes [restore] across the start, the operator's retry, onForeground and background sync (LAST-F20). */
    private val restoreLock = Any()

    init {
        synchronized(restoreLock) { restore() }
    }

    fun open(grant: GateGrant) {
        // An event database that couldn't be opened is still unresolved: nothing may be redeemed over it.
        if (_state.value is GateSession.StorageUnavailable) {
            Log.w(TAG, "ignoring a new event while the stored one can't be opened")
            return
        }
        // A close (or the backstop purge) shut the database for writes; this event may create it again.
        storage.startEvent()
        credential = grant.credential
        expiresAt = grant.expiresAt
        _state.value = GateSession.Open(
            event = grant.event,
            // The door this operator chose for this event before, else the code's label as a suggestion.
            gate = defaultGate(doors.get(grant.event.id), grant.gateLabel),
            scanning = false,
            gateLabel = grant.gateLabel,
            expiresAt = grant.expiresAt,
            debugJwt = grant.credential is GateCredential.DebugJwt,
        )
        persist()
        watchExpiry()
    }

    /** The operator's choice on the setup screen — what every scan from now on sends as `gate`. */
    fun setGate(gate: String?) = mutate {
        if (it is GateSession.Open) {
            val chosen = gate?.trim()?.takeIf(String::isNotEmpty)
            doors.set(it.event.id, chosen)
            it.copy(gate = chosen)
        } else {
            it
        }
    }

    fun startScanning() = mutate {
        if (it is GateSession.Open) it.copy(scanning = true) else it
    }

    /**
     * The server said this device may no longer scan (a 401 on any device call), or the token's
     * window ended. Idempotent; the first reason wins.
     */
    fun accessLost(reason: AccessLoss) = mutate {
        when (it) {
            is GateSession.Open -> GateSession.AccessLost(it.event, it.gate, reason)
            else -> it
        }
    }

    /**
     * Wipe and go back to the code screen.
     *
     * The wipe happens **before** the state clears, so a crash between the two leaves data that
     * the next `close` will still remove — rather than an orphaned roster with no session pointing
     * at it.
     */
    fun close() {
        expiryWatch?.cancel()
        wiper.wipe()
        // Database file + key: the session, the guest list and the queue leave the device together.
        storage.destroy()
        credential = null
        expiresAt = null
        _state.value = GateSession.None
    }

    private inline fun mutate(block: (GateSession) -> GateSession) {
        _state.update(block)
        persist()
    }

    private fun watchExpiry() {
        expiryWatch?.cancel()
        val at = expiresAt ?: return
        expiryWatch = scope.launch {
            while (true) {
                val left = at.toEpochMilli() - System.currentTimeMillis()
                if (left <= 0) break
                delay(left.coerceAtMost(MAX_EXPIRY_POLL_MS))
            }
            // The token now works nowhere; scanning on with only the manifest would admit people
            // the server will refuse to record. Same screen as a server-side GATE_CLOSED.
            accessLost(AccessLoss.GATE_CLOSED)
        }
    }

    // --- persistence -----------------------------------------------------------------------------

    private fun persist() {
        val s = _state.value
        val row = when (s) {
            GateSession.None, is GateSession.StorageUnavailable -> return
            is GateSession.Open -> sessionRow(s.event, s.gate, s.gateLabel, s.scanning, null, credential, expiresAt)
            is GateSession.AccessLost -> sessionRow(s.event, s.gate, null, true, s.reason, credential, expiresAt)
        }
        runCatching { storage.db().session().put(row) }
            .onFailure { Log.e(TAG, "could not persist session", it) }
    }

    /**
     * The 7-day backstop purge (§8, [EventRetention]): an event nobody closed loses its database —
     * guest list, queue, key — a week after its gate window, its end and its last use. Runs at start
     * ([restore]) and whenever the app comes to the foreground.
     */
    fun purgeIfAbandoned(now: Instant = Instant.now()) {
        val s = _state.value
        if (s == GateSession.None) return
        val event = when (s) {
            is GateSession.Open -> s.event
            is GateSession.AccessLost -> s.event
            GateSession.None, is GateSession.StorageUnavailable -> return
        }
        if (EventRetention.isAbandoned(expiresAt, event.endsAt, storage.lastWriteAt(), now)) {
            Log.i(TAG, "event abandoned for over ${EventRetention.BACKSTOP.toDays()} days — purging local data")
            close()
        }
    }

    /**
     * Try the event database again after [GateSession.StorageUnavailable]; the stores reload on success.
     * [byOperator]: only the operator's "Try again" counts toward the start-clean threshold; the app's own
     * retries (foreground, background sync) don't (VER-CR-21). Opens storage, so callers run it off the main
     * thread (LAST-F21); serialized with every other restore, so a failing pass can never overwrite a
     * succeeding one (LAST-F20).
     */
    fun retryStorage(byOperator: Boolean = true) = synchronized(restoreLock) {
        val s = _state.value as? GateSession.StorageUnavailable ?: return
        restore(failedRetries = s.failedRetries + if (byOperator) 1 else 0, storesBuilt = true)
    }


    /**
     * The operator confirmed, on the storage-unavailable screen, that the unreadable event database and
     * everything in it (the warning names the unsynced scans) may go. Only once retrying can't help
     * ([GateSession.StorageUnavailable.canStartClean]); never automatic.
     */
    fun startClean() = synchronized(restoreLock) {
        // Under restoreLock and re-checked: a retry running at the same moment can't undo it (OFF-CR-17).
        val s = _state.value as? GateSession.StorageUnavailable ?: return
        if (!s.canStartClean) return
        Log.w(TAG, "operator started clean over an unreadable event database (${s.unsynced ?: "unknown"} unsynced)")
        wiper.wipe()
        storage.destroy()
        credential = null
        expiresAt = null
        _state.value = GateSession.None
    }

    /** [storesBuilt]: a retry — the in-memory stores exist (at start they are built after this class). */
    private fun restore(failedRetries: Int = 0, storesBuilt: Boolean = false) {
        val lastWrite = storage.lastWriteAt()
        val p = try {
            storage.existing()?.session()?.get()
        } catch (e: Exception) {
            // A retry publishes only while the state is still StorageUnavailable (OFF-CR-17).
            if (storesBuilt && _state.value !is GateSession.StorageUnavailable) return
            // The database is there but can't be opened: block, never fall back to the code screen —
            // a new event would be created over it and its unsynced admissions lost (RV2-F01).
            Log.e(TAG, "event database can't be opened", e)
            _state.value = GateSession.StorageUnavailable(
                failedRetries = failedRetries,
                permanent = generateSequence(e as Throwable) { it.cause }.take(8).any { it is StorageUnrecoverable },
                unsynced = runCatching { storage.unsyncedHint() }.getOrNull(),
            )
            return
        }
        // The operator started clean while this retry read (or the state moved on): drop the result (OFF-CR-17).
        if (storesBuilt && _state.value !is GateSession.StorageUnavailable) return
        if (p == null) {
            _state.value = GateSession.None
            return
        }
        credential = credentialOf(p)
        expiresAt = p.expiresAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
        val event = eventOf(p)
        if (EventRetention.isAbandoned(expiresAt, event.endsAt, lastWrite, Instant.now())) {
            // At start only the database: the in-memory stores are not built yet (they depend on this
            // class), and they load from the — now absent — database when they are.
            Log.i(TAG, "event abandoned for over ${EventRetention.BACKSTOP.toDays()} days — purging local data")
            if (storesBuilt) wiper.wipe()
            storage.destroy()
            credential = null
            expiresAt = null
            _state.value = GateSession.None
            return
        }
        _state.value = p.lost?.let { GateSession.AccessLost(event, p.gate, runCatching { AccessLoss.valueOf(it) }.getOrDefault(AccessLoss.INVALID)) }
            ?: GateSession.Open(event, p.gate, p.scanning, p.gateLabel, expiresAt, credential is GateCredential.DebugJwt)
        if (_state.value is GateSession.Open) watchExpiry()
    }

    private companion object {
        const val TAG = "SessionStore"
        const val MAX_EXPIRY_POLL_MS = 60_000L
    }
}

internal fun eventOf(p: SessionRow) = GateEvent(
    id = p.eventId, publicId = p.publicId, name = p.name,
    startsAt = p.startsAt?.let { runCatching { Instant.parse(it) }.getOrNull() },
    endsAt = p.endsAt?.let { runCatching { Instant.parse(it) }.getOrNull() },
    venueName = p.venueName, city = p.city, status = p.status, capacity = p.capacity, ticketsIssued = p.ticketsIssued,
)

internal fun credentialOf(p: SessionRow): GateCredential? = when (p.credentialType) {
    "device" -> p.token?.let(GateCredential::DeviceToken)
    // A pasted organizer JWT is a debug-build tool; a release build never honours one (SEC-G-04).
    "jwt" -> if (BuildConfig.DEBUG) p.token?.let(GateCredential::DebugJwt) else null
    "demo" -> GateCredential.Demo
    else -> null
}

internal fun sessionRow(
    e: GateEvent, gate: String?, gateLabel: String?, scanning: Boolean, lost: AccessLoss?,
    c: GateCredential?, expiresAt: Instant?,
) = SessionRow(
    eventId = e.id, publicId = e.publicId, name = e.name,
    startsAt = e.startsAt?.toString(), endsAt = e.endsAt?.toString(),
    venueName = e.venueName, city = e.city, status = e.status, capacity = e.capacity, ticketsIssued = e.ticketsIssued,
    gate = gate, gateLabel = gateLabel, scanning = scanning, lost = lost?.name,
    credentialType = when (c) {
        is GateCredential.DeviceToken -> "device"
        is GateCredential.DebugJwt -> "jwt"
        GateCredential.Demo -> "demo"
        null -> null
    },
    token = when (c) {
        is GateCredential.DeviceToken -> c.token
        is GateCredential.DebugJwt -> c.token
        else -> null
    },
    expiresAt = expiresAt?.toString(),
)

/**
 * The door pre-filled on the setup screen: the one remembered for the event (an empty memory means the
 * operator chose none), else the code's label. Only a suggestion — the operator's pick is what scans send.
 */
internal fun defaultGate(remembered: String?, codeLabel: String?): String? =
    if (remembered != null) remembered.takeIf(String::isNotEmpty) else codeLabel?.trim()?.takeIf(String::isNotEmpty)

sealed interface GateSession {
    /** No event — the code screen. */
    data object None : GateSession

    data class Open(
        val event: GateEvent,
        val gate: String?,
        val scanning: Boolean,
        /** The label the organizer put on the code, offered as the default door name. */
        val gateLabel: String? = null,
        val expiresAt: Instant? = null,
        /** ⚠️ Debug: the session runs on a pasted Keycloak JWT, not a gate code. */
        val debugJwt: Boolean = false,
    ) : GateSession

    /**
     * Revoked, or the gate window closed. Scanning is blocked; queued scans stay visible until the
     * operator closes the event.
     */
    data class AccessLost(
        val event: GateEvent,
        val gate: String?,
        val reason: AccessLoss,
    ) : GateSession

    /**
     * An event database is on this phone but could not be opened at start (RV2-F01..F04). Blocks
     * everything: no code can be redeemed, and nothing creates, overwrites or clears the database, until
     * a retry opens it — or, when retrying can't help, the operator explicitly starts clean.
     */
    data class StorageUnavailable(
        val failedRetries: Int,
        /** The key or the file can never be read again ([com.passlify.gate.storage.StorageUnrecoverable]). */
        val permanent: Boolean,
        /** Unsynced offline admissions last counted on this phone, or `null` when unknown. */
        val unsynced: Int?,
    ) : GateSession {
        /** "Start clean" is offered once retrying can't help, or after [MAX_RETRIES] failed retries. */
        val canStartClean: Boolean get() = permanent || failedRetries >= MAX_RETRIES

        companion object {
            const val MAX_RETRIES = 3
        }
    }
}

/**
 * Removes everything about the current event from the device.
 *
 * While an event is open the device holds a full attendee roster; the privacy guarantee is
 * **lifetime, not scope** — so this is a delete on the way out, not a scheduled purge.
 */
fun interface LocalDataWiper {
    fun wipe()
}
