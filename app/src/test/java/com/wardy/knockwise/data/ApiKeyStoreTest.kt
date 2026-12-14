package com.wardy.knockwise.data

import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ApiKeyStoreTest {
    @Test fun set_then_get_roundTrips() = runTest {
        val store = ApiKeyStore(tempDataStore(), FakeCrypto())
        store.set("AIza-secret")
        assertEquals("AIza-secret", store.get())
    }

    @Test fun storedValue_isNotPlaintext() = runTest {
        val ds = tempDataStore()
        ApiKeyStore(ds, FakeCrypto()).set("AIza-secret")
        val raw = ds.data.first()[stringPreferencesKey(ApiKeyStore.PREF_KEY)]!!
        assertFalse(raw.contains("AIza-secret"))
    }

    @Test fun blank_isNull() = runTest {
        val store = ApiKeyStore(tempDataStore(), FakeCrypto())
        store.set("   ")
        assertNull(store.get())
    }

    @Test fun clear_removesKey() = runTest {
        val store = ApiKeyStore(tempDataStore(), FakeCrypto())
        store.set("k"); store.clear()
        assertNull(store.get())
    }

    @Test fun undecryptable_isNull() = runTest {
        val ds = tempDataStore()
        ApiKeyStore(ds, FakeCrypto()).set("k")
        assertNull(ApiKeyStore(ds, object : KeyCrypto {
            override fun encrypt(plain: String) = plain
            override fun decrypt(cipher: String): String? = null
        }).get())
    }
}
