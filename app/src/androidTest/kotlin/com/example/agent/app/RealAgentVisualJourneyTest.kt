package com.example.agent.app

import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.agent.adapter.storage.room.AgentDatabase
import com.example.agent.adapter.storage.room.ConversationWithMessages
import com.example.agent.adapter.storage.room.MessageEntity
import com.example.agent.feature.chat.ui.ChatScreenTestTags
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Real user walkthrough that captures full-device screenshots for visual review.
 *
 * The task requires a search, a workspace write, and a read-back, so the run exercises the
 * multi-step approval queue, tool results, streaming, and the final answer. Evidence is written
 * to the app's external files directory and pulled by the host after the run.
 */
@RunWith(AndroidJUnit4::class)
class RealAgentVisualJourneyTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private lateinit var database: AgentDatabase
    private lateinit var evidenceDir: File

    @Before
    fun setUp() {
        assumeTrue(
            "Set -Pandroid.testInstrumentationRunnerArguments.realLlm=true to run the visual journey.",
            InstrumentationRegistry.getArguments().getString("realLlm") == "true",
        )
        database = AgentDatabase.create(targetContext)
        runBlocking { database.conversationDao().clearAll() }
        evidenceDir =
            requireNotNull(targetContext.getExternalFilesDir("evidence")) {
                "External files directory is unavailable"
            }
        evidenceDir.mkdirs()
        waitForHome()
    }

    @After
    fun tearDown() {
        if (::database.isInitialized) {
            database.close()
        }
    }

    @Test
    fun researchesWritesAndReadsBackWithScreenshots() {
        capture("01-home")

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_NEW).performClick()
        waitForTag(ChatScreenTestTags.INPUT)
        capture("02-empty-chat")

        val prompt =
            "Research and save a note. " +
                "Step 1: call search_web with query 'Kotlin latest stable version'. " +
                "Step 2: call fetch_url on the official Kotlin page https://kotlinlang.org/ to " +
                "confirm the version. " +
                "Step 3: call write_file to save notes/kotlin-version.txt with the version and " +
                "the source URL. Stop after writing the file; do not call read_file yet. " +
                "Do not answer from memory."
        composeRule.onNodeWithTag(ChatScreenTestTags.INPUT).performTextInput(prompt)
        capture("03-prompt-ready")
        composeRule.onNodeWithTag(ChatScreenTestTags.SEND).performClick()
        waitForUserMessage()
        capture("04-request-sent")

        val approvedTools = mutableListOf<String>()
        approveAllPendingTools(approvedTools, expectedFirst = "search_web")
        waitUntilIdle()
        Thread.sleep(1500)
        capture("08-file-written")

        val workspaceFile = File(targetContext.filesDir, "agent-workspace/notes/kotlin-version.txt")
        assertTrue(
            "Expected ${workspaceFile.absolutePath} to exist. " +
                "${conversationDump(latestConversationOrNull())}",
            workspaceFile.isFile,
        )

        // Models occasionally treat the write as the end of the task. A real user would follow up;
        // make the read-back an explicit second turn so the test is deterministic.
        if (!approvedTools.contains("read_file")) {
            composeRule
                .onNodeWithTag(ChatScreenTestTags.INPUT)
                .performTextInput(
                    "Now use read_file to read notes/kotlin-version.txt and quote its exact output. " +
                        "You must call read_file.",
                )
            waitForSendEnabled()
            composeRule.onNodeWithTag(ChatScreenTestTags.SEND).performClick()
            waitForUserMessageCount(2)
            approveAllPendingTools(approvedTools, expectedFirst = "read_file")
            waitUntilIdle()
        }
        capture("09-final-answer")

        composeRule.onNodeWithTag(ChatScreenTestTags.ERROR).assertDoesNotExist()
        val conversation = latestConversation()
        logConversation("visual multi-step", conversation)

        val saved = workspaceFile.readText()
        assertTrue("Expected a non-empty saved note, got: $saved", saved.isNotBlank())
        assertTrue("Expected the note to mention Kotlin, got: $saved", saved.contains("Kotlin", ignoreCase = true))
        assertTrue("Expected the note to contain a source URL, got: $saved", saved.contains("http", ignoreCase = true))

        val toolContent = toolContent(conversation)
        assertTrue("Expected search output, got: $toolContent", toolContent.contains("URL:"))
        assertTrue("Expected read_file output, got: $toolContent", toolContent.contains("Kotlin", ignoreCase = true))
        assertTrue("Expected at least 2 tool approvals, got: $approvedTools", approvedTools.size >= 2)
        assertTrue("Expected a read_file approval, got: $approvedTools", approvedTools.contains("read_file"))
        assertAssistantReply(conversation)

        // Prove the long tool result is readable as a user, not just present in Room.
        composeRule.onAllNodesWithTag(ChatScreenTestTags.TOOL_EXPAND).fetchSemanticsNodes().firstOrNull()?.let {
            composeRule.onAllNodesWithTag(ChatScreenTestTags.TOOL_EXPAND)[0].performClick()
            Thread.sleep(400)
            capture("10-tool-result-expanded")
        }
    }

    private fun approveAllPendingTools(
        approvedTools: MutableList<String>,
        expectedFirst: String? = null,
    ) {
        while (true) {
            waitForNextAgentStep()
            val pending = unresolvedToolCalls(latestConversation())
            if (pending.isEmpty()) return
            if (approvedTools.size >= MAX_TOOL_STEPS) {
                fail("Agent requested more than $MAX_TOOL_STEPS tools. ${conversationDump(latestConversation())}")
            }

            val call = pending.first()
            waitForTag(ChatScreenTestTags.APPROVAL)
            if (approvedTools.isEmpty() && expectedFirst != null) {
                assertTrue(
                    "Expected the first approval to be $expectedFirst, got ${call.name}",
                    call.name == expectedFirst,
                )
                composeRule
                    .onNodeWithTag(ChatScreenTestTags.APPROVAL)
                    .assert(hasAnyDescendant(hasText(call.name, substring = true)))
            }
            approvedTools += call.name
            capture("0${4 + approvedTools.size}-approval-${call.name}".replace(Regex("[^a-zA-Z0-9.-]"), "-"))
            composeRule.onNodeWithTag(ChatScreenTestTags.APPROVE).performClick()
            waitForToolMessage(call.id)
        }
    }

    private fun waitForNextAgentStep() {
        try {
            composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
                val conversation = latestConversationOrNull() ?: return@waitUntil false
                unresolvedToolCalls(conversation).isNotEmpty() || isTerminalReply(conversation)
            }
        } catch (timeout: ComposeTimeoutException) {
            capture("timeout")
            fail(
                "Agent did not request a tool or produce a final reply within " +
                    "$WAIT_TIMEOUT_MILLIS ms.\n${conversationDump(latestConversationOrNull())}",
            )
        }
    }

    private fun waitForUserMessage() {
        waitForUserMessageCount(1)
    }

    private fun waitForUserMessageCount(expected: Int) {
        composeRule.waitUntil(timeoutMillis = FIRST_STEP_TIMEOUT_MILLIS) {
            latestConversationOrNull()?.messages?.count { it.role == ROLE_USER } == expected
        }
    }

    private fun waitForSendEnabled() {
        composeRule.waitUntil(timeoutMillis = FIRST_STEP_TIMEOUT_MILLIS) {
            runCatching {
                composeRule.onNodeWithTag(ChatScreenTestTags.SEND).assertIsEnabled()
                true
            }.getOrDefault(false)
        }
    }

    private fun waitForToolMessage(callId: String) {
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            latestConversationOrNull()
                ?.messages
                ?.any { it.role == ROLE_TOOL && it.toolCallId == callId } == true
        }
    }

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            hasTag(tag)
        }
    }

    private fun waitUntilIdle() {
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            !hasTag(ChatScreenTestTags.STREAMING) &&
                !hasTag(ChatScreenTestTags.APPROVAL) &&
                !hasTag(ChatScreenTestTags.TOOL_RUNNING)
        }
    }

    private fun waitForHome() {
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            hasTag(ChatScreenTestTags.HOME_NEW) || hasTag(ChatScreenTestTags.CONSENT_ACCEPT)
        }
        if (hasTag(ChatScreenTestTags.CONSENT_ACCEPT)) {
            composeRule.onNodeWithTag(ChatScreenTestTags.CONSENT_ACCEPT).performClick()
            composeRule.waitUntil(timeoutMillis = FIRST_STEP_TIMEOUT_MILLIS) {
                !hasTag(ChatScreenTestTags.CONSENT_ACCEPT)
            }
        }
        waitForTag(ChatScreenTestTags.HOME_NEW)
    }

    private fun hasTag(tag: String): Boolean = composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    private fun capture(name: String) {
        // Screenshots can lag one frame behind Compose state; let IME/dialog animations settle.
        Thread.sleep(CAPTURE_SETTLE_MILLIS)
        val bitmap =
            InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
                ?: throw IOException("UiAutomation returned no screenshot for $name")
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveToMediaStore(name, bitmap)
            } else {
                saveToAppFiles(name, bitmap)
            }
        } finally {
            bitmap.recycle()
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun saveToMediaStore(
        name: String,
        bitmap: Bitmap,
    ) {
        val values =
            ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/aster-evidence",
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        val resolver = targetContext.contentResolver
        val uri =
            requireNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)) {
                "Could not create MediaStore entry for $name"
            }
        try {
            resolver.openOutputStream(uri).use { output ->
                requireNotNull(output) { "Could not open MediaStore output for $name" }
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    "Could not encode screenshot $name"
                }
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            Log.i(LOG_TAG, "screenshot=$uri")
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private fun saveToAppFiles(
        name: String,
        bitmap: Bitmap,
    ) {
        val file = File(evidenceDir, "$name.png")
        FileOutputStream(file).use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                "Could not encode screenshot $name"
            }
        }
        Log.i(LOG_TAG, "screenshot=${file.absolutePath}")
    }

    private fun latestConversation(): ConversationWithMessages {
        val conversation = latestConversationOrNull()
        assertNotNull("Expected a persisted conversation", conversation)
        return requireNotNull(conversation)
    }

    private fun latestConversationOrNull(): ConversationWithMessages? =
        runBlocking { database.conversationDao().getLatestConversation() }

    private fun orderedMessages(conversation: ConversationWithMessages): List<MessageEntity> =
        conversation.messages.sortedBy { it.sequence }

    private fun unresolvedToolCalls(conversation: ConversationWithMessages): List<PendingToolCall> {
        val messages = orderedMessages(conversation)
        val resolvedIds =
            messages
                .filter { it.role == ROLE_TOOL }
                .mapNotNull { it.toolCallId }
                .toSet()
        return messages
            .filter { it.role == ROLE_ASSISTANT }
            .flatMap { parseToolCalls(it.toolCallsJson) }
            .filterNot { it.id in resolvedIds }
    }

    private fun isTerminalReply(conversation: ConversationWithMessages): Boolean {
        val last = orderedMessages(conversation).lastOrNull() ?: return false
        return last.role == ROLE_ASSISTANT && parseToolCalls(last.toolCallsJson).isEmpty()
    }

    private fun parseToolCalls(json: String?): List<PendingToolCall> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (index in 0 until array.length()) {
                    val call = array.optJSONObject(index) ?: continue
                    val id = call.optString("id")
                    if (id.isBlank()) continue
                    add(PendingToolCall(id = id, name = call.optString("name")))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun toolContent(conversation: ConversationWithMessages): String =
        orderedMessages(conversation)
            .filter { it.role == ROLE_TOOL }
            .joinToString(separator = "\n") { it.content }

    private fun assertAssistantReply(conversation: ConversationWithMessages) {
        val assistantReplies =
            orderedMessages(conversation).filter { it.role == ROLE_ASSISTANT && it.content.isNotBlank() }
        assertTrue(
            "Expected a non-empty assistant reply. ${conversationDump(conversation)}",
            assistantReplies.isNotEmpty(),
        )
    }

    private fun conversationDump(conversation: ConversationWithMessages?): String =
        conversation
            ?.let { current ->
                orderedMessages(current).joinToString(separator = "\n") { message ->
                    "#${message.sequence} ${message.role} toolCallId=${message.toolCallId} " +
                        "toolCalls=${message.toolCallsJson} content=${message.content.take(500)}"
                }
            }.orEmpty()

    private fun logConversation(
        label: String,
        conversation: ConversationWithMessages,
    ) {
        Log.i(LOG_TAG, "$label conversation:\n${conversationDump(conversation)}")
    }

    private val targetContext
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private data class PendingToolCall(
        val id: String,
        val name: String,
    )

    private companion object {
        private const val LOG_TAG = "RealAgentVisual"
        private const val WAIT_TIMEOUT_MILLIS = 120_000L
        private const val FIRST_STEP_TIMEOUT_MILLIS = 20_000L
        private const val CAPTURE_SETTLE_MILLIS = 450L

        // Two user turns: the controller limits each turn to 4, while this guard also covers
        // models that repeat a read call in the follow-up turn.
        private const val MAX_TOOL_STEPS = 6
        private const val ROLE_ASSISTANT = "ASSISTANT"
        private const val ROLE_TOOL = "TOOL"
        private const val ROLE_USER = "USER"
    }
}
