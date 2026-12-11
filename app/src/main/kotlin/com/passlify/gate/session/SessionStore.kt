package com.passlify.gate.session

import android.util.Log
import com.passlify.gate.domain.AccessLoss
import com.passlify.gate.domain.GateCredential
import com.passlify.gate.domain.GateEvent
import com.passlify.gate.domain.GateGrant
import com.passlify.gate.storage.SecureStore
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
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The one event this device may scan, and the credential that lets it.
 *
 * Exactly one event at a time — that is the whole navigation model. The session is persisted
 * (encrypted, [SecureStore]) so an app restart mid-shift lands back on the scanner, not on the code
 * screen with a code that can never be redeemed again.
 *
 * Three states: no event (enter a code), an open event, and **access lost** — the organizer revoked
 * the code, or the gate window closed. Access lost blocks scanning but keeps the event's local data,
 * because unsynced scans are the only record that those people got in; only an explicit close wipes.
 */
@Singleton
class SessionStore @Inject constructor(
    private val wiper: LocalDataWiper,
    private val store: SecureStore,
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
        store.delete(FILE)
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
        val record = when (s) {
            GateSession.None -> return
            is GateSession.Open -> Persisted.from(s.event, s.gate, s.gateLabel, s.scanning, null, credential, expiresAt)
            is GateSession.AccessLost -> Persisted.from(s.event, s.gate, null, true, s.reason, credential, expiresAt)
        }
        runCatching { store.writeText(FILE, JSON.encodeToString(Persisted.serializer(), record)) }
            .onFailure { Log.e(TAG, "could not persist session", it) }
    }

    private fun restore() {
        val text = store.readText(FILE) ?: return
        val p = runCatching { JSON.decodeFromString(Persisted.serializer(), text) }.getOrNull() ?: run {
            store.delete(FILE)
            return
        }
        credential = p.credential()
        expiresAt = p.expiresAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
        val event = p.event()
        _state.value = p.lost?.let { GateSession.AccessLost(event, p.gate, runCatching { AccessLoss.valueOf(it) }.getOrDefault(AccessLoss.INVALID)) }
            ?: GateSession.Open(event, p.gate, p.scanning, p.gateLabel, expiresAt, credential is GateCredential.DebugJwt)
        if (_state.value is GateSession.Open) watchExpiry()
    }

    @Serializable
    private data class Persisted(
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
    ) {
        fun event() = GateEvent(
            id = eventId, publicId = publicId, name = name,
            startsAt = startsAt?.let(Instant::parse), endsAt = endsAt?.let(Instant::parse),
            venueName = venueName, city = city, status = status, capacity = capacity, ticketsIssued = ticketsIssued,
        )

        fun credential(): GateCredential? = when (credentialType) {
            "device" -> token?.let(GateCredential::DeviceToken)
            "jwt" -> token?.let(GateCredential::DebugJwt)
            "demo" -> GateCredential.Demo
            else -> null
        }

        companion object {
            fun from(
                e: GateEvent, gate: String?, gateLabel: String?, scanning: Boolean, lost: AccessLoss?,
                c: GateCredential?, expiresAt: Instant?,
            ) = Persisted(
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
        }
    }

    private companion object {
        const val TAG = "SessionStore"
        const val FILE = "session.bin"
        const val MAX_EXPIRY_POLL_MS = 60_000L
        val JSON = Json { ignoreUnknownKeys = true }
    }
}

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
