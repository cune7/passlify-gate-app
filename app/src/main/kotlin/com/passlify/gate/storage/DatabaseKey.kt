package com.passlify.gate.storage

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The event database's SQLCipher key: 32 random bytes, generated per event, stored only **wrapped**
 * by a non-exportable AES-256-GCM key in the **Android Keystore** (`iv(12) ‖ ciphertext+tag` in
 * `noBackupFilesDir`). The raw key exists in memory only while the database opens.
 *
 * [destroy] deletes the wrapped key **and** the Keystore entry, so a copy of the database file taken
 * before close can never be opened afterwards — even with root on this very phone.
 */
@Singleton
class DatabaseKey @Inject constructor(@ApplicationContext context: Context) {

    private val file = File(File(context.noBackupFilesDir, "gate").apply { mkdirs() }, FILE)

    val exists: Boolean get() = file.isFile

    /**
     * The SQLCipher passphrase as a **raw key** literal (`x'<64 hex>'`): skips PBKDF2, so opening
     * costs microseconds rather than a quarter-second of key derivation on every cold start.
     * `null` only when a wrapped key exists that can **never** be unwrapped ([isLost]: the Keystore
     * lost the wrapping key, or the file isn't ours). Any other failure — a busy Keystore daemon, an I/O
     * error — throws, so the database and its queue are kept and the open is retried (CR-13).
     */
    @Synchronized
    fun passphrase(): ByteArray? {
        val raw = if (file.isFile) unwrap() ?: return null else create()
        return try {
            "x'${raw.toHex()}'".toByteArray(Charsets.US_ASCII)
        } finally {
            raw.fill(0)
        }
    }

    @Synchronized
    fun destroy() {
        file.delete()
        File(file.path + ".tmp").delete()
        runCatching { keyStore().deleteEntry(ALIAS) }.onFailure { Log.w(TAG, "keystore delete failed", it) }
    }

    private fun create(): ByteArray {
        val raw = ByteArray(KEY_BYTES).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, wrappingKey()) }
        val sealed = cipher.iv + cipher.doFinal(raw)
        val tmp = File(file.path + ".tmp")
        tmp.outputStream().use { out ->
            out.write(sealed)
            out.fd.sync()
        }
        check(tmp.renameTo(file)) { "could not store the database key" }
        return raw
    }

    private fun unwrap(): ByteArray? = try {
        val bytes = file.readBytes()
        if (bytes.size <= IV_BYTES) throw AEADBadTagException("wrapped key truncated")
        val key = (keyStore().getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey ?: throw WrappingKeyMissing()
        Cipher.getInstance(TRANSFORMATION).run {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
            doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES)
        }
    } catch (e: Exception) {
        if (!isLost(e)) throw e
        Log.w(TAG, "database key lost for good", e)
        null
    }

    private fun keyStore() = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private fun wrappingKey(): SecretKey {
        (keyStore().getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(KEY_BITS)
                    .build(),
            )
        }.generateKey()
    }

    /** The Keystore no longer holds the wrapping key (cleared by the system or a restore). */
    class WrappingKeyMissing : java.security.GeneralSecurityException("no wrapping key")

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    internal companion object {
        /** The wrapped key can never be unwrapped again — the only case in which the database is given up. */
        fun isLost(e: Throwable): Boolean =
            e is AEADBadTagException || e is WrappingKeyMissing ||
                // Invalidated for good (RV2-F07). A bare UnrecoverableKeyException is NOT lost: Android's
                // provider throws it for transient system errors as well (RV3-F2) — that is a retry.
                e is android.security.keystore.KeyPermanentlyInvalidatedException

        const val TAG = "DatabaseKey"
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "passlify_gate_db_key"
        const val FILE = "db.key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        const val KEY_BITS = 256
        const val KEY_BYTES = 32
    }
}
