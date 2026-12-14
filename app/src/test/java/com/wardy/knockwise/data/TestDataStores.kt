package com.wardy.knockwise.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

fun tempDataStore(): DataStore<Preferences> {
    val dir = File(System.getProperty("java.io.tmpdir"), "ds-" + System.nanoTime()).apply { mkdirs() }
    return PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) {
        File(dir, "test.preferences_pb")
    }
}

/** Reversible stand-in for the Android Keystore, which Robolectric/JVM can't provide. */
class FakeCrypto : KeyCrypto {
    override fun encrypt(plain: String) = "enc:" + plain.reversed()
    override fun decrypt(cipher: String) = if (cipher.startsWith("enc:")) cipher.removePrefix("enc:").reversed() else null
}
