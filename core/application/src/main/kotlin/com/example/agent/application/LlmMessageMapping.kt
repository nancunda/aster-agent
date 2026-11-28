package com.example.agent.application

import com.example.agent.domain.Message
import com.example.agent.domain.MessageRole

/** Maps persisted messages to the OpenAI-compatible request shape. */
internal fun Message.toLlmMessage(): LlmMessage? =
    when (role) {
        MessageRole.USER -> LlmMessage("user", content)
        MessageRole.ASSISTANT ->
            LlmMessage(
                role = "assistant",
                content = content,
                toolCalls =
                    toolCalls.map { call ->
                        LlmToolCall(
                            id = call.id.value,
                            name = call.name,
                            argumentsJson = call.argumentsJson,
                        )
                    },
            )

        MessageRole.TOOL ->
            if (toolCallId == null) {
                LlmMessage("user", "Tool result (${id.value}): $content")
            } else {
                LlmMessage(role = "tool", content = content, toolCallId = toolCallId)
            }

        MessageRole.SYSTEM -> null
    }
