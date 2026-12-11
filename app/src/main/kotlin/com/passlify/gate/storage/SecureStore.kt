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
 * Encrypted-at-rest files for everything about the open event: the session (device token), the
 * manifest (the full guest list) and the scan queue.
 *
 * AES-256-GCM with a non-exportable key in the **Android Keystore**; each file is
 * `iv(12) ‖ ciphertext+tag`, written to a temp file, fsynced and renamed, so a crash mid-write
 * leaves the previous version rather than half a queue. Files live in `noBackupFilesDir`, and the
 * manifest's backup rules exclude everything anyway — nothing here leaves the device.
 *
 * ⚠️ Interim storage. The spec's target is Room + SQLCipher (`GATE_APP_SPEC.md` §8), which also
 * gives O(1) lookups without holding the manifest in memory; this is the honest version that ships
 * now — encrypted, durable, wiped on close — for manifests up to tens of thousands of entries.
 */
@Singleton
class SecureStore @Inject constructor(@ApplicationContext context: Context) {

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

    /** `null` when the file doesn't exist or can't be decrypted (e.g. the key was wiped). */
    @Synchronized
    fun read(name: String): ByteArray? {
        val f = File(dir, name)
        if (!f.isFile) return null
        return try {
            val bytes = f.readBytes()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
            cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES)
        } catch (e: Exception) {
            Log.w(TAG, "unreadable $name — discarding", e)
            f.delete()
            null
        }
    }

    fun readText(name: String): String? = read(name)?.toString(Charsets.UTF_8)

    @Synchronized
    fun delete(vararg names: String) {
        names.forEach { File(dir, it).delete(); File(dir, "$it.tmp").delete() }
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

    private companion object {
        const val TAG = "SecureStore"
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "passlify_gate_event_data"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        const val KEY_BITS = 256
    }
}
