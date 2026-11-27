package com.example.agent.observability

public data class TelemetryEvent(
    val name: String,
    val timestampMillis: Long,
    val traceId: String? = null,
    val attributes: Map<String, String> = emptyMap(),
)

public interface TelemetryPort {
    public fun record(event: TelemetryEvent)
}
