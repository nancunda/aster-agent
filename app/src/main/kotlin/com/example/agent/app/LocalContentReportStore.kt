package com.example.agent.app

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Append-only local queue for AI content reports.
 *
 * Reports never leave the device today. The release pipeline must upload this queue to the
 * developer backend (or expose an export) so reports can actually be reviewed.
 */
class LocalContentReportStore(
    context: Context,
) {
    private val file = File(context.filesDir, FILE_NAME)

    @Synchronized
    fun record(
        messageId: String,
        content: String,
        reason: String,
        note: String,
    ) {
        val entry =
            JSONObject()
                .put("reportedAt", System.currentTimeMillis())
                .put("messageId", messageId)
                .put("reason", reason)
                .put("note", note.take(MAX_NOTE_CHARS))
                .put("excerpt", content.take(MAX_EXCERPT_CHARS))
        runCatching { file.appendText(entry.toString() + "\n") }
    }

    private companion object {
        private const val FILE_NAME = "ai_content_reports.jsonl"
        private const val MAX_EXCERPT_CHARS = 2000
        private const val MAX_NOTE_CHARS = 1000
    }
}
