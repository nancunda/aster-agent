package com.example.agent.feature.tools.impl

import com.example.agent.domain.ToolCall
import com.example.agent.domain.ToolCallId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultToolRegistryTest {
    @Test
    fun `exposes current time tool`() {
        val registry = DefaultToolRegistry()

        val tool = registry.tools().single()

        assertEquals("get_current_time", tool.name)
        assertTrue(tool.parametersJson.contains("\"type\":\"object\""))
    }

    @Test
    fun `executes current time tool`() =
        runTest {
            val registry = DefaultToolRegistry()

            val result =
                registry.execute(
                    ToolCall(
                        id = ToolCallId("call-1"),
                        name = "get_current_time",
                        argumentsJson = "{}",
                    ),
                )

            assertEquals("call-1", result.callId)
            assertFalse(result.isError)
            assertTrue(result.content.isNotBlank())
        }

    @Test
    fun `returns error for unknown tool`() =
        runTest {
            val registry = DefaultToolRegistry()

            val result =
                registry.execute(
                    ToolCall(
                        id = ToolCallId("call-2"),
                        name = "missing_tool",
                        argumentsJson = "{}",
                    ),
                )

            assertTrue(result.isError)
        }

    @Test
    fun `rejects non empty arguments for current time`() =
        runTest {
            val registry = DefaultToolRegistry()

            val result =
                registry.execute(
                    ToolCall(
                        id = ToolCallId("call-3"),
                        name = "get_current_time",
                        argumentsJson = """{"unexpected":true}""",
                    ),
                )

            assertTrue(result.isError)
            assertTrue(result.content.contains("Invalid arguments"))
        }

    @Test
    fun `rejects malformed arguments json`() =
        runTest {
            val registry = DefaultToolRegistry()

            val result =
                registry.execute(
                    ToolCall(
                        id = ToolCallId("call-4"),
                        name = "get_current_time",
                        argumentsJson = "not-json",
                    ),
                )

            assertTrue(result.isError)
        }
}
