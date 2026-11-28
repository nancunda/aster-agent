package com.example.agent.feature.tools.impl

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DefaultToolRegistryTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private fun registry(): DefaultToolRegistry = testRegistry(temporaryFolder.root)

    @Test
    fun `exposes current time and agent tools`() {
        val tools = registry().tools()

        assertEquals(8, tools.size)
        assertEquals(
            listOf(
                "get_current_time",
                "search_web",
                "fetch_url",
                "list_files",
                "read_file",
                "write_file",
                "edit_file",
                "run_command",
            ),
            tools.map { it.name },
        )
        tools.forEach { tool ->
            val schema = Json.parseToJsonElement(tool.parametersJson)
            assertTrue(schema.toString().contains("\"type\":\"object\""))
        }
    }

    @Test
    fun `executes current time tool`() =
        runTest {
            val result = registry().execute(toolCall("get_current_time", "{}"))

            assertEquals("call-get_current_time", result.callId)
            assertFalse(result.isError)
            assertTrue(result.content.isNotBlank())
        }

    @Test
    fun `returns error for unknown tool`() =
        runTest {
            val result = registry().execute(toolCall("missing_tool", "{}"))

            assertTrue(result.isError)
            assertTrue(result.content.contains("Unknown tool"))
        }

    @Test
    fun `rejects non empty arguments for current time`() =
        runTest {
            val result = registry().execute(toolCall("get_current_time", """{"unexpected":true}"""))

            assertTrue(result.isError)
            assertTrue(result.content.contains("Invalid arguments"))
        }

    @Test
    fun `rejects malformed arguments json`() =
        runTest {
            val result = registry().execute(toolCall("get_current_time", "not-json"))

            assertTrue(result.isError)
            assertTrue(result.content.contains("Invalid arguments"))
        }

    @Test
    fun `rejects unknown fields for tools`() =
        runTest {
            val result =
                registry().execute(
                    toolCall("search_web", """{"query":"kotlin","extra":true}"""),
                )

            assertTrue(result.isError)
            assertTrue(result.content.contains("unexpected field"))
        }
}
