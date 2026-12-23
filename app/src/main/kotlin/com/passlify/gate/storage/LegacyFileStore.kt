package com.passlify.gate.storage

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The **pre-database** store (0.2.x): one AES-256-GCM file per thing — `session.bin`, `manifest.bin`,
 * `scans.bin` — under a Keystore key. Kept only so [GateStorage] can carry an open event across the
 * app update into the database ([LegacyImport]), then [destroy] it. Nothing writes here any more
 * except tests that fake an old install.
 *
 * Each file is `iv(12) ‖ ciphertext+tag`, written to a temp file, fsynced and renamed.
 */
@Singleton
class LegacyFileStore @Inject constructor(@ApplicationContext context: Context) {

    private val dir = File(context.noBackupFilesDir, "gate").apply { mkdirs() }

    @Synchronized
    fun write(name: String, plaintext: ByteArray) {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val sealed = cipher.iv + cipher.doFinal(plaintext)
        val target = File(dir, name)
        val tmp = File(dir, "$name.tmp")
        tmp.outputStream().use { out ->
            out.write(sealed)
            out.fd.sync()
        }
        if (!tmp.renameTo(target)) {
            tmp.delete()
            error("could not replace $name")
        }
    }

    fun writeText(name: String, text: String) = write(name, text.toByteArray(Charsets.UTF_8))

    /**
     * `null` when the file doesn't exist or can **never** be decrypted (the key was wiped) — only then is
     * it deleted. Any other failure throws and the file stays for the next start (CR-13).
     */
    @Synchronized
    fun read(name: String): ByteArray? {
        val f = File(dir, name)
        if (!f.isFile) return null
        return try {
            open(f.readBytes(), ::key)
        } catch (e: Exception) {
            if (!isUndecryptable(e)) throw e
            Log.w(TAG, "undecryptable $name — discarding", e)
            f.delete()
            null
        }
    }

    fun readText(name: String): String? = read(name)?.toString(Charsets.UTF_8)

    @Synchronized
    fun delete(vararg names: String) {
        names.forEach { File(dir, it).delete(); File(dir, "$it.tmp").delete() }
    }

    /** Any of the old files still on disk — i.e. this install was updated from the file store. */
    fun hasAny(): Boolean = FILES.any { File(dir, it).isFile }

    /** The files and their Keystore key, gone. */
    @Synchronized
    fun destroy() {
        delete(*FILES.toTypedArray())
        runCatching { KeyStore.getInstance(KEYSTORE).apply { load(null) }.deleteEntry(ALIAS) }
            .onFailure { Log.w(TAG, "keystore delete failed", it) }
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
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

    companion object {
        /**
         * Only contents that can't be authenticated (a failed GCM tag — wrong key, a truncated or foreign
         * file). Never a Keystore error of any kind: those keep the file and block until a retry (RV3-F2).
         */
        internal fun isUndecryptable(e: Throwable): Boolean = e is javax.crypto.AEADBadTagException

        /** `iv(12) ‖ ciphertext+tag` → plaintext. */
        internal fun open(bytes: ByteArray, key: () -> SecretKey): ByteArray {
            // Shorter than its IV: never decryptable — the same rule as DatabaseKey (RV2-F08).
            if (bytes.size <= IV_BYTES) throw javax.crypto.AEADBadTagException("${bytes.size} bytes — truncated")
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
            return cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES)
        }

        private const val TAG = "LegacyFileStore"
        private const val KEYSTORE = "AndroidKeyStore"
        private const val ALIAS = "passlify_gate_event_data"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12
        private const val TAG_BITS = 128
        private const val KEY_BITS = 256
        const val SESSION = "session.bin"
        const val MANIFEST = "manifest.bin"
        const val SCANS = "scans.bin"
        val FILES = listOf(SESSION, MANIFEST, SCANS)
    }
}
