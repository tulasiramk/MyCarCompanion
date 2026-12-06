package com.carcoststats.app.data.backup

import com.carcoststats.app.data.backup.BackupCrypto
import com.carcoststats.app.data.backup.BackupException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupCryptoTest {

    @Test
    fun encryptAndDecryptRoundTrip() {
        val plain = "Hello MyCarCompanion backup payload!".toByteArray(Charsets.UTF_8)
        val encrypted = BackupCrypto.encrypt(plain, "s3cr3t-passphrase")
        assertTrue(BackupCrypto.isEncrypted(encrypted, encrypted.size))
        val decrypted = BackupCrypto.decrypt(encrypted, "s3cr3t-passphrase")
        assertArrayEquals(plain, decrypted)
    }

    @Test
    fun wrongPassphraseThrowsBackupException() {
        val plain = "Sensitive vehicle data".toByteArray(Charsets.UTF_8)
        val encrypted = BackupCrypto.encrypt(plain, "correct-password")
        try {
            BackupCrypto.decrypt(encrypted, "wrong-password")
            fail("Expected BackupException for wrong passphrase")
        } catch (e: BackupException) {
            assertTrue(e.message!!.contains("Wrong passphrase", ignoreCase = true))
        }
    }

    @Test
    fun corruptedOrTruncatedCiphertextIsRejected() {
        val plain = "Backup bytes".toByteArray(Charsets.UTF_8)
        val encrypted = BackupCrypto.encrypt(plain, "pass123")

        // Flip a byte in the ciphertext/tag
        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0xFF).toByte()
        try {
            BackupCrypto.decrypt(tampered, "pass123")
            fail("Expected BackupException for tampered ciphertext")
        } catch (_: BackupException) {
        }

        // Truncated header/payload
        try {
            BackupCrypto.decrypt(encrypted.copyOfRange(0, 12), "pass123")
            fail("Expected BackupException for truncated data")
        } catch (_: BackupException) {
        }
    }

    @Test
    fun nonEncryptedHeaderReturnsFalse() {
        val zipHeader = byteArrayOf('P'.code.toByte(), 'K'.code.toByte(), 3, 4, 0, 0, 0, 0)
        assertFalse(BackupCrypto.isEncrypted(zipHeader, zipHeader.size))
        assertFalse(BackupCrypto.isEncrypted(byteArrayOf(1, 2, 3), 3))
    }

    @Test
    fun newBackupsUseTheStrongerFormatAndStreamingMatchesByteArrayApi() {
        val plain = ByteArray(300_000) { (it % 251).toByte() }
        val encrypted = BackupCrypto.encrypt(plain, "pw")
        assertEquals("MCCENC2", String(encrypted, 0, 7, Charsets.US_ASCII))

        val src = java.io.File.createTempFile("plain", ".bin").apply { writeBytes(plain) }
        val enc = java.io.File.createTempFile("enc", ".bin")
        val dec = java.io.File.createTempFile("dec", ".bin")
        try {
            enc.outputStream().use { BackupCrypto.encryptFile(src, it, "pw") }
            assertTrue(BackupCrypto.isEncrypted(enc.readBytes().copyOf(8), 8))
            BackupCrypto.decryptFile(enc, dec, "pw")
            assertArrayEquals(plain, dec.readBytes())
            // the byte-array API reads what the streaming API wrote, and the other way round
            assertArrayEquals(plain, BackupCrypto.decrypt(enc.readBytes(), "pw"))
            val enc2 = java.io.File.createTempFile("enc2", ".bin").apply { writeBytes(encrypted) }
            try {
                BackupCrypto.decryptFile(enc2, dec, "pw")
                assertArrayEquals(plain, dec.readBytes())
            } finally { enc2.delete() }
        } finally {
            src.delete(); enc.delete(); dec.delete()
        }
    }

    @Test
    fun streamingDecryptRejectsWrongPassphrase() {
        val src = java.io.File.createTempFile("plain", ".bin").apply { writeBytes(ByteArray(1000) { 7 }) }
        val enc = java.io.File.createTempFile("enc", ".bin")
        val dec = java.io.File.createTempFile("dec", ".bin")
        try {
            enc.outputStream().use { BackupCrypto.encryptFile(src, it, "right") }
            try {
                BackupCrypto.decryptFile(enc, dec, "wrong")
                fail("Expected BackupException")
            } catch (e: BackupException) {
                assertTrue(e.message!!.contains("Wrong passphrase", ignoreCase = true))
            }
        } finally {
            src.delete(); enc.delete(); dec.delete()
        }
    }

    @Test
    fun backupsWrittenByVersion192StillOpen() {
        // Rebuild a file exactly as 1.9.2 wrote it: MCCENC1, 120,000 PBKDF2 iterations.
        val plain = "legacy backup".toByteArray()
        val salt = ByteArray(16) { it.toByte() }
        val iv = ByteArray(12) { (it + 50).toByte() }
        val key = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(javax.crypto.spec.PBEKeySpec("old-pass".toCharArray(), salt, 120_000, 256)).encoded
        val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, javax.crypto.spec.SecretKeySpec(key, "AES"), javax.crypto.spec.GCMParameterSpec(128, iv))
        val legacy = "MCCENC1".toByteArray(Charsets.US_ASCII) + salt + iv + cipher.doFinal(plain)

        assertTrue(BackupCrypto.isEncrypted(legacy, legacy.size))
        assertArrayEquals(plain, BackupCrypto.decrypt(legacy, "old-pass"))
        val f = java.io.File.createTempFile("legacy", ".bin").apply { writeBytes(legacy) }
        val out = java.io.File.createTempFile("legacy_out", ".bin")
        try {
            BackupCrypto.decryptFile(f, out, "old-pass")
            assertArrayEquals(plain, out.readBytes())
        } finally { f.delete(); out.delete() }
    }
}
