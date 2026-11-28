package com.example.agent.application

/**
 * Derives a stable, bounded conversation title from the first user message.
 *
 * Titles are intentionally plain text: they are shown in the conversation list and never sent back
 * to the model as a separate field.
 */
public object ConversationTitle {
    public fun from(text: String): String =
        text
            .trim()
            .replace(WHITESPACE, " ")
            .take(MAX_TITLE_LENGTH)

    private val WHITESPACE = Regex("\\s+")
    private const val MAX_TITLE_LENGTH = 60
}
