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
    public const val RETRY: String = "chat_retry"
    public const val APPROVAL: String = "chat_approval"
    public const val APPROVE: String = "chat_approve"
    public const val DENY: String = "chat_deny"
    public const val SCROLL_TO_BOTTOM: String = "chat_scroll_to_bottom"
    public const val TOOL_RUNNING: String = "chat_tool_running"
    public const val TOOL_EXPAND: String = "chat_tool_expand"
    public const val TOOL_COPY: String = "chat_tool_copy"
    public const val OVERFLOW: String = "chat_overflow"
    public const val MENU_CLEAR: String = "chat_menu_clear"
    public const val MENU_PRIVACY: String = "chat_menu_privacy"
    public const val MENU_ABOUT: String = "chat_menu_about"
    public const val CLEAR_CONFIRM: String = "chat_clear_confirm"
    public const val CONSENT: String = "chat_consent"
    public const val CONSENT_ACCEPT: String = "chat_consent_accept"
    public const val REPORT_SUBMIT: String = "chat_report_submit"

    public const val HOME_NEW: String = "home_new"
    public const val HOME_EMPTY_START: String = "home_empty_start"
    public const val HOME_SETTINGS: String = "home_settings"
    public const val HOME_SEARCH: String = "home_search"
    public const val HOME_SEARCH_INPUT: String = "home_search_input"
    public const val HOME_SEARCH_CLEAR: String = "home_search_clear"
    public const val HOME_SEARCH_EMPTY: String = "home_search_empty"
    public const val HOME_LIST: String = "home_list"
    public const val HOME_DELETE_CONFIRM: String = "home_delete_confirm"
    public const val BACK: String = "screen_back"
    public const val SETTINGS_PRIVACY: String = "settings_privacy"
    public const val SETTINGS_CLEAR_ALL: String = "settings_clear_all"
    public const val SETTINGS_CLEAR_ALL_CONFIRM: String = "settings_clear_all_confirm"
    public const val SETTINGS_ABOUT: String = "settings_about"
    public const val SETTINGS_REPORTS: String = "settings_reports"
    public const val SETTINGS_MODEL: String = "settings_model"
    public const val MODEL_BASE_URL: String = "MODEL_BASE_URL"
    public const val MODEL_NAME: String = "MODEL_NAME"
    public const val MODEL_API_KEY: String = "MODEL_API_KEY"
    public const val MODEL_SAVE: String = "MODEL_SAVE"
    public const val MODEL_CLEAR: String = "MODEL_CLEAR"
    public const val MODEL_STATUS: String = "MODEL_STATUS"
    public const val MODEL_SHOW_KEY: String = "MODEL_SHOW_KEY"
    public const val MODEL_ERROR: String = "MODEL_ERROR"
    public const val MODEL_CONFIGURE_EMPTY: String = "MODEL_CONFIGURE_EMPTY"
    public const val MODEL_CONFIGURE_PROMPT: String = "MODEL_CONFIGURE_PROMPT"
    public const val MODEL_CONFIGURE_ACTION: String = "MODEL_CONFIGURE_ACTION"
    public const val PRIVACY_OPEN_HOSTED: String = "privacy_open_hosted"
    public const val REPORTS_LIST: String = "reports_list"
    public const val REPORTS_EMPTY: String = "reports_empty"

    public fun message(id: String): String = "chat_message_$id"

    public fun messageMenu(id: String): String = "chat_message_menu_$id"

    public fun conversation(id: String): String = "home_conversation_$id"

    public fun conversationMenu(id: String): String = "home_conversation_menu_$id"
}
