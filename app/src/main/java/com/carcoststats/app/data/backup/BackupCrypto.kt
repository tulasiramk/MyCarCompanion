package com.carcoststats.app.data.backup

import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Authenticated AES-256-GCM encryption for optional passphrase-protected backups.
 * Format: "MCCENC1" (7 bytes) || salt (16 bytes) || iv (12 bytes) || ciphertext+tag.
 */
object BackupCrypto {
    private val MAGIC = "MCCENC1".toByteArray(Charsets.US_ASCII)
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val TAG_BITS = 128
    private const val ITERATIONS = 120_000

    fun isEncrypted(header: ByteArray, len: Int): Boolean {
        if (len < MAGIC.size) return false
        for (i in MAGIC.indices) {
            if (header[i] != MAGIC[i]) return false
        }
        return true
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, 256)
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    fun encrypt(plain: ByteArray, passphrase: String): ByteArray {
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val ct = cipher.doFinal(plain)
        return ByteArray(MAGIC.size + SALT_LEN + IV_LEN + ct.size).apply {
            System.arraycopy(MAGIC, 0, this, 0, MAGIC.size)
            System.arraycopy(salt, 0, this, MAGIC.size, SALT_LEN)
            System.arraycopy(iv, 0, this, MAGIC.size + SALT_LEN, IV_LEN)
            System.arraycopy(ct, 0, this, MAGIC.size + SALT_LEN + IV_LEN, ct.size)
        }
    }

    fun decrypt(encrypted: ByteArray, passphrase: String): ByteArray {
        val minLen = MAGIC.size + SALT_LEN + IV_LEN + 16
        if (encrypted.size < minLen || !isEncrypted(encrypted, encrypted.size)) {
            throw BackupException("The encrypted backup file is damaged.")
        }
        val salt = encrypted.copyOfRange(MAGIC.size, MAGIC.size + SALT_LEN)
        val iv = encrypted.copyOfRange(MAGIC.size + SALT_LEN, MAGIC.size + SALT_LEN + IV_LEN)
        val ct = encrypted.copyOfRange(MAGIC.size + SALT_LEN + IV_LEN, encrypted.size)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        return try {
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            cipher.doFinal(ct)
        } catch (_: AEADBadTagException) {
            throw BackupException("Wrong passphrase or damaged encrypted backup.")
        }
    }
}
