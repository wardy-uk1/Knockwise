package com.wardy.knockwise.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface KeyCrypto {
    fun encrypt(plain: String): String
    fun decrypt(cipher: String): String?
}

/** AES/GCM with a key that never leaves the Android Keystore. Output is base64(iv + ciphertext). */
class KeystoreCrypto(private val alias: String = "knockwise_api_key") : KeyCrypto {
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
        }.generateKey()
    }

    override fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        return Base64.getEncoder().encodeToString(cipher.iv + cipher.doFinal(plain.toByteArray()))
    }

    override fun decrypt(cipher: String): String? = runCatching {
        val bytes = Base64.getDecoder().decode(cipher)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        String(c.doFinal(bytes.copyOfRange(12, bytes.size)))
    }.getOrNull()
}

class ApiKeyStore(private val dataStore: DataStore<Preferences>, private val crypto: KeyCrypto = KeystoreCrypto()) {
    private val pref = stringPreferencesKey(PREF_KEY)

    suspend fun get(): String? = dataStore.data.first()[pref]?.let { crypto.decrypt(it) }?.takeIf { it.isNotBlank() }

    suspend fun set(key: String) {
        if (key.isBlank()) clear() else dataStore.edit { it[pref] = crypto.encrypt(key.trim()) }
    }

    suspend fun clear() {
        dataStore.edit { it.remove(pref) }
    }

    companion object { const val PREF_KEY = "gemini_api_key_enc" }
}
