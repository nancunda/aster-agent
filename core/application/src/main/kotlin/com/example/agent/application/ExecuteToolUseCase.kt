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

        val result = tools.execute(call)

        conversations.append(
            conversationId,
            Message(
                id = MessageId(ids.next()),
                role = MessageRole.TOOL,
                content = result.content,
            ),
        )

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
}
