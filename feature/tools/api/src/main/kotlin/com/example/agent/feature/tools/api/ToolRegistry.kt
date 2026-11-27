package com.example.agent.feature.tools.api

public data class ToolDescriptor(
    val id: String,
    val name: String,
    val description: String,
)

public interface ToolRegistry {
    public fun availableTools(): List<ToolDescriptor>
}
