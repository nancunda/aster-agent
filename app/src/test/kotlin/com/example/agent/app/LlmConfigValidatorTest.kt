package com.example.agent.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LlmConfigValidatorTest {
    @Test
    fun normalizesWhitespaceAndTrailingSlash() {
        val config =
            LlmConfigValidator.normalize(
                baseUrl = "  https://api.example.com/v1///  ",
                model = "  gpt-test  ",
                apiKey = "  test-key-placeholder  ",
            )

        assertEquals(
            LlmConfig(
                baseUrl = "https://api.example.com/v1",
                model = "gpt-test",
                apiKey = "test-key-placeholder",
            ),
            config,
        )
    }

    @Test
    fun rejectsCleartextAndLoopbackEndpoints() {
        for (baseUrl in LOOPBACK_OR_CLEARTEXT_URLS) {
            assertNull(baseUrl, LlmConfigValidator.normalize(baseUrl, "model", "key"))
        }
    }

    @Test
    fun rejectsBlankModelOrApiKey() {
        assertNull(LlmConfigValidator.normalize("https://api.example.com/v1", "", "key"))
        assertNull(LlmConfigValidator.normalize("https://api.example.com/v1", "model", ""))
    }

    private companion object {
        private val LOOPBACK_OR_CLEARTEXT_URLS =
            listOf(
                "http://api.example.com/v1",
                "https://localhost/v1",
                "https://localhost:8443/v1",
                "https://127.0.0.1/v1",
                "https://[::1]/v1",
                "https://",
            )
    }
}
