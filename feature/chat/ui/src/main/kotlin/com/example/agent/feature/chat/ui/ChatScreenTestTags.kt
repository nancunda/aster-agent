package com.example.agent.feature.chat.ui

/**
 * Stable test tags exposed by the chat screen.
 *
 * UI tests can use these tags without relying on user-facing strings.
 */
public object ChatScreenTestTags {
    public const val MESSAGES: String = "chat_messages"
    public const val INPUT: String = "chat_input"
    public const val SEND: String = "chat_send"
    public const val STOP: String = "chat_stop"
    public const val STREAMING: String = "chat_streaming"
    public const val ERROR: String = "chat_error"
    public const val APPROVAL: String = "chat_approval"
    public const val APPROVE: String = "chat_approve"
    public const val DENY: String = "chat_deny"
    public const val SCROLL_TO_BOTTOM: String = "chat_scroll_to_bottom"
    public const val TOOL_RUNNING: String = "chat_tool_running"
    public const val OVERFLOW: String = "chat_overflow"
    public const val MENU_CLEAR: String = "chat_menu_clear"
    public const val MENU_PRIVACY: String = "chat_menu_privacy"
    public const val MENU_ABOUT: String = "chat_menu_about"
    public const val CLEAR_CONFIRM: String = "chat_clear_confirm"
    public const val CONSENT: String = "chat_consent"
    public const val CONSENT_ACCEPT: String = "chat_consent_accept"
    public const val REPORT_SUBMIT: String = "chat_report_submit"

    public fun message(id: String): String = "chat_message_$id"

    public fun messageMenu(id: String): String = "chat_message_menu_$id"
}
