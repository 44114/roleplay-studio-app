package com.roleplaystudio.app.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.roleplaystudio.app.PinRecord
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/** Encrypts the API key at rest with an Android Keystore AES-GCM key. */
object ApiKeyCipher {
    private const val KEY_ALIAS = "roleplay_studio_api_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val AAD = "roleplay-studio-api-key"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    fun encrypt(plain: String): String {
        if (plain.isEmpty()) return ""
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        cipher.updateAAD(AAD.toByteArray(Charsets.UTF_8))
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    fun decrypt(raw: String): String {
        if (raw.isEmpty()) return ""
        return try {
            val bytes = Base64.decode(raw, Base64.NO_WRAP)
            if (bytes.size <= IV_BYTES) return ""
            val iv = bytes.copyOfRange(0, IV_BYTES)
            val payload = bytes.copyOfRange(IV_BYTES, bytes.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getExistingKey() ?: return "", GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(AAD.toByteArray(Charsets.UTF_8))
            String(cipher.doFinal(payload), Charsets.UTF_8)
        } catch (_: Throwable) {
            ""
        }
    }

    private fun keyStore(): KeyStore =
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun getExistingKey(): SecretKey? {
        val entry = keyStore().getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        return entry?.secretKey
    }

    private fun getOrCreateKey(): SecretKey {
        getExistingKey()?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }
}

/** Six-digit PIN hashing (PBKDF2-HMAC-SHA256 with a random salt). */
object PinHasher {
    private const val ALGORITHM = "pbkdf2-sha256"
    private const val ITERATIONS = 120_000
    private const val HASH_BITS = 256
    private const val SALT_BYTES = 16

    fun create(pin: String): PinRecord {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = derive(pin, salt, ITERATIONS, HASH_BITS)
        return PinRecord(
            algorithm = ALGORITHM,
            iterations = ITERATIONS,
            salt = Base64.encodeToString(salt, Base64.NO_WRAP),
            hash = Base64.encodeToString(hash, Base64.NO_WRAP),
        )
    }

    fun verify(pin: String, record: PinRecord): Boolean {
        if (record.algorithm != ALGORITHM) return false
        if (record.iterations < 10_000 || record.iterations > 2_000_000) return false
        return try {
            val salt = Base64.decode(record.salt, Base64.NO_WRAP)
            val expected = Base64.decode(record.hash, Base64.NO_WRAP)
            if (expected.isEmpty()) return false
            val actual = derive(pin, salt, record.iterations, expected.size * 8)
            MessageDigest.isEqual(expected, actual)
        } catch (_: Throwable) {
            false
        }
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int, bits: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, bits)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }
}
