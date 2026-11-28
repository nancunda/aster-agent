package com.example.agent.application

/**
 * Keeps the prompt within bounded message-count and character budgets without splitting a
 * tool-call group.
 *
 * History is cut at message boundaries. If the window would start with a `tool` result, it walks
 * back to the assistant message that produced it so the provider never receives an orphaned tool
 * result. The newest user turn is always kept, even when it alone exceeds the character budget.
 *
 * Individual payloads are truncated only on the transport copy; persisted messages are untouched.
 * Tool-call ids, names and arguments are never truncated because they are part of the protocol,
 * but their arguments do count toward the prompt budget.
 */
internal fun trimHistory(history: List<LlmMessage>): List<LlmMessage> {
    if (history.isEmpty()) return history

    val prepared = history.map { it.truncatedForPrompt() }
    val countStart = toolSafeStart(prepared, (prepared.size - MAX_HISTORY_MESSAGES).coerceAtLeast(0))
    val latestTurnStart = latestTurnStart(prepared, countStart)

    var start = prepared.lastIndex
    var chars = 0
    for (index in prepared.lastIndex downTo countStart) {
        val cost = prepared[index].promptChars()
        val inLatestTurn = index >= latestTurnStart
        if (!inLatestTurn && chars + cost > MAX_HISTORY_CHARS) break
        chars += cost
        start = index
    }

    start = toolSafeStart(prepared, start)
    val unchanged = start == 0 && prepared.indices.all { prepared[it] === history[it] }
    return if (unchanged) history else prepared.subList(start, prepared.size)
}

/** Walks a candidate window start back to a non-tool message, keeping tool results paired. */
private fun toolSafeStart(
    history: List<LlmMessage>,
    initialStart: Int,
): Int {
    var start = initialStart
    while (start > 0 && history[start].role == ROLE_TOOL) {
        start -= 1
    }
    return start
}

/** Index of the last user message, or the newest message when the history has no user turn. */
private fun latestTurnStart(
    history: List<LlmMessage>,
    lowerBound: Int,
): Int {
    for (index in history.lastIndex downTo lowerBound) {
        if (history[index].role == ROLE_USER) return index
    }
    return history.lastIndex
}

private fun LlmMessage.promptChars(): Int = content.length + toolCalls.sumOf { call -> call.argumentsJson.length }

private fun LlmMessage.truncatedForPrompt(): LlmMessage {
    val limit = if (role == ROLE_TOOL) MAX_TOOL_RESULT_CHARS else MAX_MESSAGE_CHARS
    if (content.length <= limit) return this
    return copy(content = content.truncateWithMarker(limit))
}

/**
 * Keeps about 80% of the head and 20% of the tail, separated by a marker that reports exactly how
 * many characters were dropped. The result never exceeds [limit] characters.
 */
private fun String.truncateWithMarker(limit: Int): String {
    var omitted = length - limit
    var marker = truncationMarker(omitted)
    var head = 0
    var tail = 0
    var stable = false
    while (!stable) {
        val keep = (limit - marker.length).coerceAtLeast(0)
        head = keep * HEAD_SHARE / SHARE_TOTAL
        tail = keep - head
        val actualOmitted = length - head - tail
        stable = actualOmitted == omitted
        omitted = actualOmitted
        marker = truncationMarker(omitted)
    }
    return take(head) + marker + takeLast(tail)
}

private fun truncationMarker(omitted: Int): String = "\n…[truncated $omitted chars]…\n"

private const val ROLE_USER = "user"
private const val ROLE_TOOL = "tool"

private const val MAX_HISTORY_MESSAGES = 40
private const val MAX_HISTORY_CHARS = 96_000
private const val MAX_TOOL_RESULT_CHARS = 24_000
private const val MAX_MESSAGE_CHARS = 16_000

private const val HEAD_SHARE = 4
private const val SHARE_TOTAL = 5
