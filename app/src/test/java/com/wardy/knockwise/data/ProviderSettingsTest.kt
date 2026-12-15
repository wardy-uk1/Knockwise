package com.wardy.knockwise.data

import androidx.datastore.preferences.core.stringPreferencesKey
import com.wardy.knockwise.ai.AiProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ProviderSettingsTest {
    @Test fun gemini_keepsLegacyPrefName() = runTest {
        val ds = tempDataStore()
        ApiKeyStore(ds, FakeCrypto()).set("old-gemini")
        assertNotNull(ds.data.first()[stringPreferencesKey("gemini_api_key_enc")])
        assertEquals("old-gemini", ApiKeyStore(ds, FakeCrypto()).get(AiProvider.GEMINI))
    }

    @Test fun perProviderKeys_independent() = runTest {
        val keys = ApiKeyStore(tempDataStore(), FakeCrypto())
        keys.set(AiProvider.OPENAI, "sk-1")
        keys.set(AiProvider.CLAUDE, "ant-1")
        assertEquals("sk-1", keys.get(AiProvider.OPENAI))
        assertEquals("ant-1", keys.get(AiProvider.CLAUDE))
        assertNull(keys.get(AiProvider.MISTRAL))
        assertNull(keys.get(AiProvider.GEMINI))
        keys.clear(AiProvider.OPENAI)
        assertNull(keys.get(AiProvider.OPENAI))
    }

    @Test fun defaultProvider_isGemini() = runTest {
        assertEquals(AiProvider.GEMINI, SettingsRepository(tempDataStore()).defaultProvider.first())
    }

    @Test fun defaultProvider_saved() = runTest {
        val s = SettingsRepository(tempDataStore())
        s.setDefaultProvider(AiProvider.MISTRAL)
        assertEquals(AiProvider.MISTRAL, s.defaultProvider.first())
    }

    @Test fun askAll_defaultsOff() = runTest { assertFalse(SettingsRepository(tempDataStore()).askAll.first()) }

    @Test fun modelFor_defaultsPerProvider() = runTest {
        val s = SettingsRepository(tempDataStore())
        AiProvider.entries.forEach { assertEquals(it.defaultModel, s.modelFor(it).first()) }
    }

    @Test fun modelFor_override_andLegacyGemini() = runTest {
        val s = SettingsRepository(tempDataStore())
        s.setModel(AiProvider.OPENAI, "gpt-audio")
        s.setModelName("gemini-3.6-flash") // legacy setter still drives Gemini
        assertEquals("gpt-audio", s.modelFor(AiProvider.OPENAI).first())
        assertEquals("gemini-3.6-flash", s.modelFor(AiProvider.GEMINI).first())
        assertEquals("claude-sonnet-5-5", s.modelFor(AiProvider.CLAUDE).first())
    }
}
