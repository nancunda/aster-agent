package com.example.agent.observability.noop

import com.example.agent.observability.TelemetryEvent
import com.example.agent.observability.TelemetryPort

public class NoopTelemetry : TelemetryPort {
    override fun record(event: TelemetryEvent): Unit = Unit
}
