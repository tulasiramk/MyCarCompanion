package com.carcoststats.app.data.backup

import com.carcoststats.app.data.backup.BackupCrypto
import com.carcoststats.app.data.backup.BackupException
import org.junit.Assert.assertArrayEquals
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
}
