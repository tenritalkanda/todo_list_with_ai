package com.tenri.daftarbelanja.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface ApiKeyStore {
    fun readKey(): String?

    fun saveKey(key: String)

    fun clear()
}

/**
 * Menyimpan API key terenkripsi AES-GCM. Kunci enkripsinya dibuat di dalam
 * AndroidKeyStore, jadi tidak bisa diekstrak keluar dari hardware/TEE.
 */
class SecureApiKeyStore(context: Context) : ApiKeyStore {
    // Nama legacy "openai" dari sebelum migrasi ke Coding Portal. Jangan di-rename:
    // key yang sudah tersimpan di HP user tidak akan terbaca lagi.
    private val preferences = context.applicationContext.getSharedPreferences(
        "secure_openai_api_key",
        Context.MODE_PRIVATE,
    )

    override fun readKey(): String? {
        val encodedCiphertext = preferences.getString(KEY_CIPHERTEXT, null) ?: return null
        val encodedIv = preferences.getString(KEY_IV, null) ?: return null
        return runCatching {
            val ciphertext = Base64.decode(encodedCiphertext, Base64.DEFAULT)
            val iv = Base64.decode(encodedIv, Base64.DEFAULT)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
                .takeIf { normalizeCodingPortalApiKey(it) != null }
        }.getOrElse {
            null
        } ?: run {
            clear()
            null
        }
    }

    override fun saveKey(key: String) {
        val normalizedKey = requireNotNull(normalizeCodingPortalApiKey(key)) {
            "Coding Portal API key tidak valid"
        }
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val ciphertext = cipher.doFinal(normalizedKey.toByteArray(Charsets.UTF_8))
        preferences.edit()
            .putString(KEY_CIPHERTEXT, Base64.encodeToString(ciphertext, Base64.DEFAULT))
            .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.DEFAULT))
            .apply()
    }

    override fun clear() {
        preferences.edit().clear().apply()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        keyGenerator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return keyGenerator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        // Lihat alasan nama legacy "openai" di deklarasi preferences di atas.
        const val KEY_ALIAS = "openai_api_key wrapping key"
        const val KEY_CIPHERTEXT = "ciphertext"
        const val KEY_IV = "iv"
        const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
    }
}
