package com.passlify.gate.domain

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID

/**
 * The manifest's entry key, pinned by the backend (`GATE_APP_INTEGRATION.md`, "As implemented"):
 *
 * ```
 * h = base64url_nopad( SHA-256( uuid16 ‖ salt32 ) )
 * ```
 *
 * where `uuid16` is the ticket UUID's 16 raw bytes, **big-endian** (most significant long first —
 * `java.util.UUID` order), and `salt32` the event's 32-byte salt (sent as unpadded base64url).
 *
 * Getting this wrong does not crash anything: every offline scan silently comes back "not in the
 * manifest". That is why the backend's test vector is pinned in a unit test.
 */
class ManifestHasher(private val salt: ByteArray) {

    init {
        require(salt.isNotEmpty()) { "empty manifest salt" }
    }

    /** `null` when [ticketId] isn't a UUID — such a token can't be in any real manifest. */
    fun hash(ticketId: String): String? {
        val uuid = runCatching { UUID.fromString(ticketId.trim()) }.getOrNull() ?: return null
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(ByteBuffer.allocate(UUID_BYTES).putLong(uuid.mostSignificantBits).putLong(uuid.leastSignificantBits).array())
        digest.update(salt)
        return ENCODER.encodeToString(digest.digest())
    }

    companion object {
        private const val UUID_BYTES = 16
        private val ENCODER: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()

        /** The salt as the manifest sends it: unpadded base64url. Tolerates padding anyway. Throws on anything else. */
        fun fromWire(salt: String): ManifestHasher = ManifestHasher(Base64.getUrlDecoder().decode(salt.trim().trimEnd('=')))

        /** True when [fromWire] accepts [salt]: base64url that decodes to at least one byte. */
        fun isWireSalt(salt: String): Boolean = runCatching { fromWire(salt) }.isSuccess
    }
}
