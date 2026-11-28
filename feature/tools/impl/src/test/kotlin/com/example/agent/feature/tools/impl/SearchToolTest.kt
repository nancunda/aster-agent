package com.example.agent.feature.tools.impl

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SearchToolTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `formats numbered search results`() =
        runTest {
            val search =
                FakeWebSearch(
                    results =
                        listOf(
                            WebSearchResult(
                                title = "Kotlin",
                                url = "https://kotlinlang.org/",
                                snippet = "Modern programming language",
                            ),
                            WebSearchResult(
                                title = "Coroutines",
                                url = "https://example.com/coroutines",
                                snippet = "",
                            ),
                        ),
                )
            val registry = testRegistry(temporaryFolder.root, webSearch = search)

            val result =
                registry.execute(
                    toolCall(
                        "search_web",
                        """{"query":"kotlin coroutines","max_results":2}""",
                    ),
                )

            assertFalse(result.content, result.isError)
            assertTrue(result.content.contains("Search results for \"kotlin coroutines\":"))
            assertTrue(result.content.contains("1. Kotlin"))
            assertTrue(result.content.contains("URL: https://kotlinlang.org/"))
            assertTrue(result.content.contains("Snippet: Modern programming language"))
            assertTrue(result.content.contains("2. Coroutines"))
            assertTrue(result.content.contains("Snippet: (no snippet)"))
            assertEquals("kotlin coroutines", search.lastQuery)
            assertEquals(2, search.lastMaxResults)
        }

    @Test
    fun `returns error when there are no results`() =
        runTest {
            val search = FakeWebSearch(results = emptyList())
            val registry = testRegistry(temporaryFolder.root, webSearch = search)

            val result = registry.execute(toolCall("search_web", """{"query":"nothing here"}"""))

            assertTrue(result.isError)
            assertTrue(result.content.contains("No web results found"))
            assertTrue(result.content.contains("nothing here"))
        }

    @Test
    fun `uses default max results`() =
        runTest {
            val search =
                FakeWebSearch(
                    results =
                        (1..8).map {
                            WebSearchResult("title-$it", "https://example.com/$it", "snippet-$it")
                        },
                )
            val registry = testRegistry(temporaryFolder.root, webSearch = search)

            val result = registry.execute(toolCall("search_web", """{"query":"kotlin"}"""))

            assertFalse(result.isError)
            assertEquals(5, search.lastMaxResults)
            assertTrue(result.content.contains("5. title-5"))
            assertFalse(result.content.contains("6. title-6"))
        }

    @Test
    fun `rejects blank query`() =
        runTest {
            val search = FakeWebSearch()
            val registry = testRegistry(temporaryFolder.root, webSearch = search)

            val result = registry.execute(toolCall("search_web", """{"query":"   "}"""))

            assertTrue(result.isError)
            assertTrue(result.content.contains("query must not be blank"))
            assertEquals(0, search.calls)
        }

    @Test
    fun `rejects query and max results outside limits`() =
        runTest {
            val registry = testRegistry(temporaryFolder.root)

            val longQuery = "a".repeat(301)
            val longResult =
                registry.execute(toolCall("search_web", """{"query":"$longQuery"}"""))
            assertTrue(longResult.isError)
            assertTrue(longResult.content.contains("at most 300"))

            val tooMany =
                registry.execute(
                    toolCall("search_web", """{"query":"kotlin","max_results":9}"""),
                )
            assertTrue(tooMany.isError)
            assertTrue(tooMany.content.contains("between 1 and 8"))
        }
}
