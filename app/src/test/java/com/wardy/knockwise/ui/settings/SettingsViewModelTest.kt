package com.wardy.knockwise.ui.settings

import com.wardy.knockwise.data.ApiKeyStore
import com.wardy.knockwise.data.FakeCrypto
import com.wardy.knockwise.data.SettingsRepository
import com.wardy.knockwise.data.tempDataStore
import com.wardy.knockwise.ui.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private fun vm(keys: ApiKeyStore = ApiKeyStore(tempDataStore(), FakeCrypto()), settings: SettingsRepository = SettingsRepository(tempDataStore())) =
        SettingsViewModel(keys, settings).also { vm ->
            kotlinx.coroutines.runBlocking { kotlinx.coroutines.withTimeout(10_000) { vm.loaded.first { it } } }
        }

    @Test fun settings_saveKey_marksHasKey() = runTest {
        val keys = ApiKeyStore(tempDataStore(), FakeCrypto())
        val vm = vm(keys)
        vm.saveKey("AIza-1")
        assertEquals("AIza-1", keys.get())
        assertTrue(vm.state.first { it.hasKey }.hasKey)
    }

    @Test fun settings_saveBlankKey_clears() = runTest {
        val keys = ApiKeyStore(tempDataStore(), FakeCrypto()).apply { set("old") }
        val vm = vm(keys)
        vm.saveKey("  ")
        assertNull(keys.get())
        assertFalse(vm.state.first { !it.hasKey }.hasKey)
    }

    @Test fun settings_modelAndSeconds_saved() = runTest {
        val settings = SettingsRepository(tempDataStore())
        val vm = vm(settings = settings)
        vm.saveModel("gemini-3.6-flash")
        vm.setMaxSeconds(15)
        assertEquals("gemini-3.6-flash", settings.modelName.first())
        assertEquals(15, settings.maxSeconds.first())
    }

    @Test fun settings_keystoreFailure_reportsInsteadOfCrashing() = runTest {
        val broken = ApiKeyStore(tempDataStore(), object : com.wardy.knockwise.data.KeyCrypto {
            override fun encrypt(plain: String): String = throw java.security.GeneralSecurityException("keystore")
            override fun decrypt(cipher: String): String? = null
        })
        val vm = vm(broken)
        vm.onSaveKey("AIza")
        assertEquals("Couldn't save the key on this phone", vm.message.first { it != null })
    }

    @Test fun settings_onSaveKey_confirms() = runTest {
        val vm = vm()
        vm.onSaveKey("AIza")
        assertEquals("Gemini key saved", vm.message.first { it != null })
    }

    @Test fun selectProvider_andAskAll() = runTest {
        val settings = SettingsRepository(tempDataStore())
        val vm = vm(settings = settings)
        vm.selectProviderNow(com.wardy.knockwise.ai.AiProvider.CLAUDE)
        vm.setAskAllNow(true)
        assertEquals(com.wardy.knockwise.ai.AiProvider.CLAUDE, settings.defaultProvider.first())
        assertTrue(settings.askAll.first())
        assertEquals(com.wardy.knockwise.ai.AiProvider.CLAUDE, vm.state.first { it.defaultProvider == com.wardy.knockwise.ai.AiProvider.CLAUDE }.defaultProvider)
    }

    @Test fun perProviderKey_andModel() = runTest {
        val keys = ApiKeyStore(tempDataStore(), FakeCrypto())
        val settings = SettingsRepository(tempDataStore())
        val vm = vm(keys, settings)
        vm.saveKey(com.wardy.knockwise.ai.AiProvider.MISTRAL, "m-1")
        vm.saveModel(com.wardy.knockwise.ai.AiProvider.MISTRAL, "voxtral-mini-latest")
        assertEquals("m-1", keys.get(com.wardy.knockwise.ai.AiProvider.MISTRAL))
        assertEquals("voxtral-mini-latest", settings.modelFor(com.wardy.knockwise.ai.AiProvider.MISTRAL).first())
        assertTrue(com.wardy.knockwise.ai.AiProvider.MISTRAL in vm.state.first { com.wardy.knockwise.ai.AiProvider.MISTRAL in it.keyed }.keyed)
    }

    @Test fun testConnection_reportsResult() = runTest {
        val vm = SettingsViewModel(ApiKeyStore(tempDataStore(), FakeCrypto()), SettingsRepository(tempDataStore())) { p ->
            if (p == com.wardy.knockwise.ai.AiProvider.OPENAI) Result.failure(com.wardy.knockwise.ai.DiagnosisError.ModelNotFound) else Result.success(Unit)
        }
        vm.testNow(com.wardy.knockwise.ai.AiProvider.GEMINI)
        assertEquals("Gemini: connected ✓", vm.message.value)
        vm.testNow(com.wardy.knockwise.ai.AiProvider.OPENAI)
        assertEquals("ChatGPT doesn't recognise that model — check it in Settings", vm.message.value)
    }
}
