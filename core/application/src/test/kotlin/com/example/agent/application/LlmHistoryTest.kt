package com.example.agent.application

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LlmHistoryTest {
    @Test
    fun `small history is returned unchanged`() {
        val assistant =
            LlmMessage(
                role = "assistant",
                content = "answer",
                toolCalls =
                    listOf(
                        LlmToolCall(id = "call-1", name = "get_current_time", argumentsJson = "{}"),
                    ),
            )
        val history =
            listOf(
                LlmMessage(role = "user", content = "question"),
                assistant,
            )

        val trimmed = trimHistory(history)

        assertSame(history, trimmed)
        assertSame(assistant, trimmed[1])
        assertSame(assistant.toolCalls, trimmed[1].toolCalls)
    }

    @Test
    fun `oversized tool result is truncated to the tool limit with a marker`() {
        val original = "a".repeat(100_000) + "TAIL"
        val history = listOf(LlmMessage(role = "tool", content = original, toolCallId = "call-1"))

        val trimmed = trimHistory(history).single()

        assertEquals(24_000, trimmed.content.length)
        assertTrue(trimmed.content.startsWith("a".repeat(1_000)))
        assertTrue(trimmed.content.endsWith(original.takeLast(1_000)))
        assertTrue(trimmed.content.contains("[truncated "))
        assertTrue(trimmed.content.contains(" chars]"))
        assertEquals("call-1", trimmed.toolCallId)
        assertEquals(original.length, history.single().content.length)
    }

    @Test
    fun `oversized non-tool text is truncated to the text limit`() {
        val history = listOf(LlmMessage(role = "assistant", content = "b".repeat(50_000)))

        val trimmed = trimHistory(history).single()

        assertEquals(16_000, trimmed.content.length)
        assertTrue(trimmed.content.contains("[truncated "))
    }

    @Test
    fun `fifty large messages are cut to the character budget`() {
        val history = (0 until 50).map { LlmMessage(role = "user", content = "x".repeat(10_000)) }

        val trimmed = trimHistory(history)

        assertTrue(trimmed.size < history.size)
        assertTrue(trimmed.sumOf { it.promptChars() } <= MAX_HISTORY_CHARS)
        assertNotEquals("tool", trimmed.first().role)
        assertSame(history.last(), trimmed.last())
    }

    @Test
    fun `message-count cut on a tool result keeps its assistant call`() {
        val history = mutableListOf<LlmMessage>()
        repeat(10) { index ->
            history += LlmMessage(role = "user", content = "before $index")
        }
        history += toolCallAssistant(callId = "call-count")
        history += LlmMessage(role = "tool", content = "result", toolCallId = "call-count")
        repeat(39) { index ->
            history += LlmMessage(role = "user", content = "after $index")
        }

        val trimmed = trimHistory(history)

        assertEquals("assistant", trimmed.first().role)
        assertEquals("tool", trimmed[1].role)
        assertNoOrphanedToolResults(trimmed)
    }

    @Test
    fun `budget cut on a tool result keeps its assistant call`() {
        val history = mutableListOf<LlmMessage>()
        history += LlmMessage(role = "user", content = "older")
        history += toolCallAssistant(callId = "call-budget", content = "a".repeat(10_000))
        history += LlmMessage(role = "tool", content = "t".repeat(10_000), toolCallId = "call-budget")
        repeat(8) { index ->
            history += LlmMessage(role = "user", content = "u$index".padEnd(10_000, 'x'))
        }

        val trimmed = trimHistory(history)

        assertEquals("assistant", trimmed.first().role)
        assertEquals("tool", trimmed[1].role)
        assertEquals("call-budget", trimmed[1].toolCallId)
        assertNoOrphanedToolResults(trimmed)
    }

    @Test
    fun `latest turn survives even when a single message exceeds the budget`() {
        val arguments = "x".repeat(120_000)
        val latest =
            LlmMessage(
                role = "assistant",
                content = "",
                toolCalls = listOf(LlmToolCall(id = "call-latest", name = "write_file", argumentsJson = arguments)),
            )
        val latestUser = LlmMessage(role = "user", content = "latest question")
        val history =
            listOf(
                LlmMessage(role = "user", content = "a".repeat(20_000)),
                LlmMessage(role = "assistant", content = "an older answer"),
                latestUser,
                latest,
            )

        val trimmed = trimHistory(history)

        assertEquals(listOf(latestUser, latest), trimmed)
        assertSame(latest, trimmed.last())
        val trimmedLatest = trimmed.last()
        assertEquals(arguments, trimmedLatest.toolCalls.single().argumentsJson)
        assertTrue(trimmed.sumOf { it.promptChars() } > MAX_HISTORY_CHARS)
    }

    @Test
    fun `budget counts tool call arguments`() {
        val arguments = "x".repeat(80_000)
        val toolCallAssistant =
            LlmMessage(
                role = "assistant",
                content = "",
                toolCalls = listOf(LlmToolCall(id = "call-1", name = "write_file", argumentsJson = arguments)),
            )
        val history =
            listOf(
                LlmMessage(role = "user", content = "a".repeat(10_000)),
                toolCallAssistant,
                LlmMessage(role = "tool", content = "b".repeat(10_000), toolCallId = "call-1"),
                LlmMessage(role = "user", content = "latest"),
            )

        val trimmed = trimHistory(history)

        assertEquals(3, trimmed.size)
        assertSame(toolCallAssistant, trimmed.first())
        assertEquals("tool", trimmed[1].role)
        assertEquals("latest", trimmed.last().content)
        assertTrue(trimmed.sumOf { it.promptChars() } <= MAX_HISTORY_CHARS)
    }
}

private fun toolCallAssistant(
    callId: String,
    content: String = "",
): LlmMessage =
    LlmMessage(
        role = "assistant",
        content = content,
        toolCalls = listOf(LlmToolCall(id = callId, name = "read_file", argumentsJson = "{}")),
    )

private fun LlmMessage.promptChars(): Int = content.length + toolCalls.sumOf { call -> call.argumentsJson.length }

private fun assertNoOrphanedToolResults(messages: List<LlmMessage>) {
    messages.forEachIndexed { index, message ->
        if (message.role != "tool") return@forEachIndexed
        val hasOwner =
            messages.take(index).any { candidate ->
                candidate.role == "assistant" &&
                    candidate.toolCalls.any { call -> call.id == message.toolCallId }
            }
        assertTrue("tool result at $index has no matching assistant call", hasOwner)
    }
}

private const val MAX_HISTORY_CHARS = 96_000
