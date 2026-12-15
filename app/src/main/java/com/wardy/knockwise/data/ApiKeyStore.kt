package com.wardy.knockwise.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.wardy.knockwise.ai.AiProvider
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
    private fun pref(p: AiProvider) = stringPreferencesKey(p.prefKey)

    suspend fun get(provider: AiProvider): String? =
        dataStore.data.first()[pref(provider)]?.let { crypto.decrypt(it) }?.takeIf { it.isNotBlank() }

    suspend fun set(provider: AiProvider, key: String) {
        if (key.isBlank()) clear(provider) else dataStore.edit { it[pref(provider)] = crypto.encrypt(key.trim()) }
    }

    suspend fun clear(provider: AiProvider) {
        dataStore.edit { it.remove(pref(provider)) }
    }

    /** Providers that currently have a key saved. */
    suspend fun configured(): List<AiProvider> = AiProvider.entries.filter { get(it) != null }

    // Gemini-only shorthands kept from v1.0–1.2.
    suspend fun get(): String? = get(AiProvider.GEMINI)
    suspend fun set(key: String) = set(AiProvider.GEMINI, key)
    suspend fun clear() = clear(AiProvider.GEMINI)

    companion object { const val PREF_KEY = "gemini_api_key_enc" }
}
