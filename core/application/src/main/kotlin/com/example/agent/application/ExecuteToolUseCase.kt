package com.example.agent.application

import com.example.agent.domain.ConversationId
import com.example.agent.domain.Message
import com.example.agent.domain.MessageId
import com.example.agent.domain.MessageRole
import com.example.agent.domain.ToolCall
import com.example.agent.observability.TelemetryEvent
import com.example.agent.observability.TelemetryPort

public class ExecuteToolUseCase(
    private val tools: ToolRegistryPort,
    private val conversations: ConversationRepository,
    private val telemetry: TelemetryPort,
    private val ids: IdGenerator,
    private val time: TimeProvider,
) {
    public suspend fun execute(
        conversationId: ConversationId,
        call: ToolCall,
    ): ToolResult {
        telemetry.record(
            TelemetryEvent(
                name = "tool.execute.started",
                timestampMillis = time.nowMillis(),
                traceId = conversationId.value,
                attributes = mapOf("tool.name" to call.name),
            ),
        )

        val result =
            runCatching { tools.execute(call) }
                .getOrElse { error ->
                    ToolResult(
                        callId = call.id.value,
                        content = "Tool execution failed: ${error.javaClass.simpleName}",
                        isError = true,
                    )
                }
        appendResult(conversationId, call, result)

        telemetry.record(
            TelemetryEvent(
                name = "tool.execute.finished",
                timestampMillis = time.nowMillis(),
                traceId = conversationId.value,
                attributes =
                    mapOf(
                        "tool.name" to call.name,
                        "tool.is_error" to result.isError.toString(),
                    ),
            ),
        )

        return result
    }

    public suspend fun deny(
        conversationId: ConversationId,
        call: ToolCall,
        reason: String = "Denied by user",
    ): ToolResult {
        val result =
            ToolResult(
                callId = call.id.value,
                content = "Tool call denied: $reason",
                isError = true,
            )
        appendResult(conversationId, call, result)

        telemetry.record(
            TelemetryEvent(
                name = "tool.execute.denied",
                timestampMillis = time.nowMillis(),
                traceId = conversationId.value,
                attributes =
                    mapOf(
                        "tool.name" to call.name,
                        "reason" to reason,
                    ),
            ),
        )

        return result
    }

    private suspend fun appendResult(
        conversationId: ConversationId,
        call: ToolCall,
        result: ToolResult,
    ) {
        conversations.append(
            conversationId,
            Message(
                id = MessageId(ids.next()),
                role = MessageRole.TOOL,
                content = result.content,
                toolCallId = call.id.value,
            ),
        )
    }
}
