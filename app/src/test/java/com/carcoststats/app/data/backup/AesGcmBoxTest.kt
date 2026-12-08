package com.carcoststats.app.data.backup

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test
import java.security.GeneralSecurityException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class AesGcmBoxTest {
    private fun newKey(): SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test
    fun sealThenOpenReturnsTheOriginalText() {
        val key = newKey()
        val sealed = AesGcmBox.seal(key, "correct horse battery staple".toByteArray())
        assertEquals("correct horse battery staple", String(AesGcmBox.open(key, sealed)))
    }

    @Test
    fun sealedOutputDoesNotContainThePlainText() {
        val sealed = AesGcmBox.seal(newKey(), "hunter2-passphrase".toByteArray())
        assertFalse(String(sealed, Charsets.ISO_8859_1).contains("hunter2"))
    }

    @Test
    fun samePlainTextSealsDifferentlyEachTime() {
        val key = newKey()
        val a = AesGcmBox.seal(key, "same".toByteArray())
        val b = AesGcmBox.seal(key, "same".toByteArray())
        assertFalse(a.contentEquals(b))
        assertArrayEquals("same".toByteArray(), AesGcmBox.open(key, a))
    }

    @Test
    fun tamperedDataIsRejected() {
        val key = newKey()
        val sealed = AesGcmBox.seal(key, "secret".toByteArray())
        sealed[sealed.size - 1] = (sealed[sealed.size - 1].toInt() xor 1).toByte()
        try { AesGcmBox.open(key, sealed); fail("expected failure") } catch (_: GeneralSecurityException) { }
    }

    @Test
    fun anotherKeyCannotOpenIt() {
        val sealed = AesGcmBox.seal(newKey(), "secret".toByteArray())
        try { AesGcmBox.open(newKey(), sealed); fail("expected failure") } catch (_: GeneralSecurityException) { }
    }

    @Test
    fun truncatedDataIsRejected() {
        try { AesGcmBox.open(newKey(), ByteArray(5)); fail("expected failure") } catch (_: GeneralSecurityException) { }
    }
}
