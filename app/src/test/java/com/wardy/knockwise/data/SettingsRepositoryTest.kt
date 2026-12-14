package com.wardy.knockwise.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsRepositoryTest {
    @Test fun modelName_default() = runTest {
        assertEquals("gemini-flash-latest", SettingsRepository(tempDataStore()).modelName.first())
    }

    @Test fun modelName_blankFallsBackToDefault() = runTest {
        val repo = SettingsRepository(tempDataStore())
        repo.setModelName("  ")
        assertEquals(SettingsRepository.DEFAULT_MODEL, repo.modelName.first())
    }

    @Test fun maxSeconds_default20() = runTest {
        assertEquals(20, SettingsRepository(tempDataStore()).maxSeconds.first())
    }

    @Test fun maxSeconds_clampedTo30() = runTest {
        val repo = SettingsRepository(tempDataStore())
        repo.setMaxSeconds(90)
        assertEquals(30, repo.maxSeconds.first())
        repo.setMaxSeconds(1)
        assertEquals(5, repo.maxSeconds.first())
    }
}
