package com.carcoststats.app.platform.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.carcoststats.app.data.backup.AesGcmBox
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Keeps the scheduled-backup passphrase encrypted at rest. The AES key lives in the Android Keystore
 * and never leaves it, so the stored text is useless if the preferences file is copied off the phone.
 * Returns null instead of throwing: callers must treat null as "could not protect / could not read"
 * and must never fall back to storing or using plain text.
 */
object PassphraseVault {
    private const val PROVIDER = "AndroidKeyStore"
    private const val ALIAS = "mcc_auto_backup_passphrase_key_v1"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    fun encrypt(plain: String): String? = runCatching {
        Base64.encodeToString(AesGcmBox.seal(key(), plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }.getOrNull()

    fun decrypt(sealed: String): String? = runCatching {
        String(AesGcmBox.open(key(), Base64.decode(sealed, Base64.NO_WRAP)), Charsets.UTF_8)
    }.getOrNull()

    fun deleteKey() {
        runCatching { KeyStore.getInstance(PROVIDER).apply { load(null) }.deleteEntry(ALIAS) }
    }
}
