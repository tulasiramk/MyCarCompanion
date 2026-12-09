package com.carcoststats.app.data.backup

import java.io.File
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Authenticated AES-256-GCM encryption for optional passphrase-protected backups.
 *
 * Formats (the header is always magic (7 bytes) || salt (16) || iv (12), then ciphertext+tag):
 *  - "MCCENC1": PBKDF2-HMAC-SHA256 with 120,000 iterations (written by app versions up to 1.9.2; still readable).
 *  - "MCCENC2": PBKDF2-HMAC-SHA256 with 600,000 iterations (written from 1.9.3).
 *
 * Both a byte-array API (small payloads, tests) and a streaming API (large backups with receipts) are
 * provided; they produce and accept exactly the same bytes.
 */
object BackupCrypto {
    private val MAGIC_V1 = "MCCENC1".toByteArray(Charsets.US_ASCII)
    private val MAGIC_V2 = "MCCENC2".toByteArray(Charsets.US_ASCII)
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val TAG_BITS = 128
    private const val ITERATIONS_V1 = 120_000
    private const val ITERATIONS_V2 = 600_000
    private val HEADER_LEN = MAGIC_V2.size + SALT_LEN + IV_LEN

    private fun iterationsFor(header: ByteArray): Int? = when {
        header.size >= MAGIC_V2.size && header.copyOfRange(0, MAGIC_V2.size).contentEquals(MAGIC_V2) -> ITERATIONS_V2
        header.size >= MAGIC_V1.size && header.copyOfRange(0, MAGIC_V1.size).contentEquals(MAGIC_V1) -> ITERATIONS_V1
        else -> null
    }

    fun isEncrypted(header: ByteArray, len: Int): Boolean {
        if (len < MAGIC_V1.size) return false
        return iterationsFor(header.copyOf(minOf(len, header.size))) != null
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)
        try {
            return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun newEncryptingCipher(passphrase: String, header: ByteArray): Cipher {
        val salt = header.copyOfRange(MAGIC_V2.size, MAGIC_V2.size + SALT_LEN)
        val iv = header.copyOfRange(MAGIC_V2.size + SALT_LEN, HEADER_LEN)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(passphrase, salt, ITERATIONS_V2), GCMParameterSpec(TAG_BITS, iv))
        return cipher
    }

    private fun newHeader(): ByteArray {
        val rng = SecureRandom()
        val header = ByteArray(HEADER_LEN)
        System.arraycopy(MAGIC_V2, 0, header, 0, MAGIC_V2.size)
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
        System.arraycopy(salt, 0, header, MAGIC_V2.size, SALT_LEN)
        System.arraycopy(iv, 0, header, MAGIC_V2.size + SALT_LEN, IV_LEN)
        return header
    }

    fun encrypt(plain: ByteArray, passphrase: String): ByteArray {
        val header = newHeader()
        val ct = newEncryptingCipher(passphrase, header).doFinal(plain)
        return header + ct
    }

    /** Streams [source] into [target] encrypted, without holding the whole backup in memory. */
    fun encryptFile(source: File, target: OutputStream, passphrase: String) {
        val header = newHeader()
        val cipher = newEncryptingCipher(passphrase, header)
        target.write(header)
        CipherOutputStream(target, cipher).use { out ->
            source.inputStream().use { it.copyTo(out, 64 * 1024) }
        }
    }

    private fun decryptingCipher(header: ByteArray, passphrase: String): Cipher {
        val iterations = iterationsFor(header) ?: throw BackupException("The encrypted backup file is damaged.")
        val salt = header.copyOfRange(MAGIC_V1.size, MAGIC_V1.size + SALT_LEN)
        val iv = header.copyOfRange(MAGIC_V1.size + SALT_LEN, MAGIC_V1.size + SALT_LEN + IV_LEN)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(passphrase, salt, iterations), GCMParameterSpec(TAG_BITS, iv))
        return cipher
    }

    fun decrypt(encrypted: ByteArray, passphrase: String): ByteArray {
        val minLen = MAGIC_V1.size + SALT_LEN + IV_LEN + 16
        if (encrypted.size < minLen || !isEncrypted(encrypted, encrypted.size)) {
            throw BackupException("The encrypted backup file is damaged.")
        }
        val header = encrypted.copyOfRange(0, MAGIC_V1.size + SALT_LEN + IV_LEN)
        val ct = encrypted.copyOfRange(header.size, encrypted.size)
        return try {
            decryptingCipher(header, passphrase).doFinal(ct)
        } catch (_: AEADBadTagException) {
            throw BackupException("Wrong passphrase or damaged encrypted backup.")
        }
    }

    /**
     * Streams an encrypted file into [target] decrypted. GCM only releases the final block after the tag
     * verifies, so a wrong passphrase or damaged file throws; the caller must discard [target] then.
     */
    fun decryptFile(source: File, target: File, passphrase: String) {
        val minLen = (MAGIC_V1.size + SALT_LEN + IV_LEN + 16).toLong()
        if (source.length() < minLen) throw BackupException("The encrypted backup file is damaged.")
        source.inputStream().use { input ->
            val header = ByteArray(MAGIC_V1.size + SALT_LEN + IV_LEN)
            var read = 0
            while (read < header.size) {
                val n = input.read(header, read, header.size - read)
                if (n < 0) throw BackupException("The encrypted backup file is damaged.")
                read += n
            }
            if (iterationsFor(header) == null) throw BackupException("The encrypted backup file is damaged.")
            try {
                CipherInputStream(input, decryptingCipher(header, passphrase)).use { plain ->
                    target.outputStream().use { out -> plain.copyTo(out, 64 * 1024) }
                }
            } catch (_: AEADBadTagException) {
                target.delete()
                throw BackupException("Wrong passphrase or damaged encrypted backup.")
            } catch (e: java.io.IOException) {
                target.delete()
                // CipherInputStream wraps a failed tag check in an IOException on some platforms.
                if (e.cause is AEADBadTagException || e.cause is javax.crypto.BadPaddingException) {
                    throw BackupException("Wrong passphrase or damaged encrypted backup.")
                }
                throw e
            }
        }
    }
}
