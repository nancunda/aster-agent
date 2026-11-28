package com.example.agent.application

/**
 * Keeps the prompt within a bounded window without splitting a tool-call group.
 *
 * History is only cut at a message boundary. If the window would start with a `tool` result,
 * it walks back to the assistant message that produced it so the provider never receives an
 * orphaned tool result.
 */
internal fun trimHistory(history: List<LlmMessage>): List<LlmMessage> {
    if (history.size <= MAX_HISTORY_MESSAGES) return history
    var start = history.size - MAX_HISTORY_MESSAGES
    while (start > 0 && history[start].role == "tool") {
        start -= 1
    }
    return history.subList(start, history.size)
}

private const val MAX_HISTORY_MESSAGES = 40
