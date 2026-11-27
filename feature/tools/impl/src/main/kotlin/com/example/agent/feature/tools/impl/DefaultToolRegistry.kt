package com.example.agent.feature.tools.impl

import com.example.agent.application.ToolRegistryPort
import com.example.agent.application.ToolResult
import com.example.agent.application.ToolSpec
import com.example.agent.domain.ToolCall
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

public class DefaultToolRegistry : ToolRegistryPort {
    override fun tools(): List<ToolSpec> = listOf(CURRENT_TIME_TOOL)

    override suspend fun execute(call: ToolCall): ToolResult =
        when (call.name) {
            CURRENT_TIME_TOOL.name ->
                ToolResult(
                    callId = call.id.value,
                    content = ZonedDateTime.now().format(TIME_FORMATTER),
                )

            else ->
                ToolResult(
                    callId = call.id.value,
                    content = "Unknown tool: ${call.name}",
                    isError = true,
                )
        }

    private companion object {
        private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z")

        private val CURRENT_TIME_TOOL =
            ToolSpec(
                name = "get_current_time",
                description = "Return the current local date and time on the device.",
                parametersJson = """{"type":"object","properties":{},"required":[]}""",
            )
    }
}
