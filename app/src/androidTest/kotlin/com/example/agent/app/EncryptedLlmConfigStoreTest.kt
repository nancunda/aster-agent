package com.example.agent.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EncryptedLlmConfigStoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var store: EncryptedLlmConfigStore

    @Before
    fun setUp() {
        store = EncryptedLlmConfigStore(context)
        store.clear()
    }

    @After
    fun tearDown() {
        store.clear()
    }

    @Test
    fun saveAndLoadRoundTripsAllFields() {
        store.save(CONFIG)

        val loaded = EncryptedLlmConfigStore(context).load()

        assertEquals(CONFIG, loaded)
    }

    @Test
    fun clearRemovesTheStoredConfiguration() {
        store.save(CONFIG)

        store.clear()

        assertNull(store.load())
    }

    @Test
    fun sharedPreferencesNeverContainPlaintextValues() {
        store.save(CONFIG)

        val rawValues =
            context
                .getSharedPreferences(EncryptedLlmConfigStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
                .all
                .values
                .filterIsInstance<String>()
                .joinToString(separator = "\n")

        assertFalse(rawValues.contains(CONFIG.apiKey))
        assertFalse(rawValues.contains(CONFIG.baseUrl))
        assertFalse(rawValues.contains(CONFIG.model))
    }

    @Test
    fun corruptCiphertextReturnsNullInsteadOfCrashing() {
        store.save(CONFIG)
        context
            .getSharedPreferences(EncryptedLlmConfigStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(EncryptedLlmConfigStore.ENTRY_KEY, "not-a-valid-payload")
            .commit()

        assertNull(store.load())
    }

    private companion object {
        private val CONFIG =
            LlmConfig(
                baseUrl = "https://api.example.com/v1",
                model = "byok-test-model",
                apiKey = "byok-test-key-placeholder",
            )
    }
}
