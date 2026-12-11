package com.passlify.gate.session

import android.util.Log
import com.passlify.gate.BuildConfig
import com.passlify.gate.domain.AccessLoss
import com.passlify.gate.domain.EventRetention
import com.passlify.gate.domain.GateCredential
import com.passlify.gate.domain.GateEvent
import com.passlify.gate.domain.GateGrant
import com.passlify.gate.storage.GateStorage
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

    init {
        restore()
    }

    fun open(grant: GateGrant) {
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
            GateSession.None -> return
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
            GateSession.None -> return
        }
        if (EventRetention.isAbandoned(expiresAt, event.endsAt, storage.lastWriteAt(), now)) {
            Log.i(TAG, "event abandoned for over ${EventRetention.BACKSTOP.toDays()} days — purging local data")
            close()
        }
    }

    private fun restore() {
        val lastWrite = storage.lastWriteAt()
        val p = runCatching { storage.existing()?.session()?.get() }
            .onFailure { Log.e(TAG, "could not read session", it) }.getOrNull() ?: return
        credential = credentialOf(p)
        expiresAt = p.expiresAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
        val event = eventOf(p)
        if (EventRetention.isAbandoned(expiresAt, event.endsAt, lastWrite, Instant.now())) {
            // Only the database here: the in-memory stores are not built yet (they depend on this
            // class), and they load from the — now absent — database when they are.
            Log.i(TAG, "event abandoned for over ${EventRetention.BACKSTOP.toDays()} days — purging local data")
            storage.destroy()
            credential = null
            expiresAt = null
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
