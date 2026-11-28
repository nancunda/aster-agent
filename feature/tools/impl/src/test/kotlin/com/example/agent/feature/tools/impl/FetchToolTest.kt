package com.example.agent.feature.tools.impl

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FetchToolTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `fetches and truncates readable text`() =
        runTest {
            val text = "x".repeat(1500)
            val fetcher =
                FakeUrlFetcher(
                    FetchedPage(url = "https://example.com/page", text = text),
                )
            val registry = testRegistry(temporaryFolder.root, urlFetcher = fetcher)

            val result =
                registry.execute(
                    toolCall(
                        "fetch_url",
                        """{"url":"https://example.com/page","max_chars":1000}""",
                    ),
                )

            assertFalse(result.content, result.isError)
            assertTrue(result.content.contains("Fetched https://example.com/page"))
            assertTrue(result.content.contains("Characters: 1500 (showing first 1000)"))
            assertEquals("https://example.com/page", fetcher.lastUrl)
        }

    @Test
    fun `returns error for pages without readable text`() =
        runTest {
            val fetcher =
                FakeUrlFetcher(FetchedPage(url = "https://example.com/empty", text = "   "))
            val registry = testRegistry(temporaryFolder.root, urlFetcher = fetcher)

            val result =
                registry.execute(
                    toolCall("fetch_url", """{"url":"https://example.com/empty"}"""),
                )

            assertTrue(result.isError)
            assertTrue(result.content.contains("No readable text"))
        }

    @Test
    fun `rejects unsafe urls before fetching`() =
        runTest {
            val fetcher = FakeUrlFetcher()
            val registry = testRegistry(temporaryFolder.root, urlFetcher = fetcher)

            val unsafe =
                listOf(
                    "http://example.com/",
                    "https://localhost/",
                    "https://127.0.0.1/",
                    "https://10.0.0.1/",
                    "https://172.16.1.1/",
                    "https://192.168.0.1/",
                    "https://[::1]/",
                    "https://example.com:8443/",
                    "https://user:pass@example.com/",
                )
            unsafe.forEach { url ->
                val result = registry.execute(toolCall("fetch_url", """{"url":"$url"}"""))
                assertTrue("$url should be rejected: ${result.content}", result.isError)
            }
            assertEquals(0, fetcher.calls)
        }

    @Test
    fun `rejects max chars outside limits`() =
        runTest {
            val registry = testRegistry(temporaryFolder.root)

            val result =
                registry.execute(
                    toolCall(
                        "fetch_url",
                        """{"url":"https://example.com/","max_chars":999}""",
                    ),
                )

            assertTrue(result.isError)
            assertTrue(result.content.contains("between 1000 and 20000"))
        }
}
