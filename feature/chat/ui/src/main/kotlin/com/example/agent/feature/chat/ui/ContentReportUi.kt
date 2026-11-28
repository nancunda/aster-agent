package com.example.agent.feature.chat.ui

/** Read-only projection of one locally stored AI content report. */
public data class ContentReportUi(
    val reason: ContentReportReason,
    val reportedAtMillis: Long,
    val excerpt: String,
)
