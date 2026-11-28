@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.app

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.agent.feature.chat.api.ChatFeatureProvider
import com.example.agent.feature.chat.api.ChatMessage
import com.example.agent.feature.chat.api.ConversationListFeature
import com.example.agent.feature.chat.ui.AboutScreen
import com.example.agent.feature.chat.ui.ChatScreen
import com.example.agent.feature.chat.ui.ContentReportReason
import com.example.agent.feature.chat.ui.ContentReportUi
import com.example.agent.feature.chat.ui.ConversationListScreen
import com.example.agent.feature.chat.ui.ModelConfigUi
import com.example.agent.feature.chat.ui.ModelSettingsScreen
import com.example.agent.feature.chat.ui.PrivacyConsentDialog
import com.example.agent.feature.chat.ui.PrivacyScreen
import com.example.agent.feature.chat.ui.R
import com.example.agent.feature.chat.ui.ReportsScreen
import com.example.agent.feature.chat.ui.SettingsScreen

private const val ROUTE_HOME = "home"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_SETTINGS_MODEL = "settings/model"
private const val ROUTE_PRIVACY = "privacy"
private const val ROUTE_ABOUT = "about"
private const val ROUTE_REPORTS = "reports"
private const val ROUTE_CHAT_PREFIX = "chat:"

/**
 * Top-level navigation and composition root for the UI.
 *
 * Level 0: conversation list. Level 1: chat or settings. Level 2: privacy / about.
 *
 * All collaborators are interfaces from `feature:chat:api`; concrete controllers are wired by the
 * Android composition root. This keeps navigation independently testable and parallel-friendly.
 */
@Composable
public fun AgentApp(
    conversationList: ConversationListFeature,
    chatFeatures: ChatFeatureProvider,
    newConversationId: () -> String,
    onDeleteConversation: (String) -> Unit,
    onClearAllConversations: () -> Unit,
    onReportMessage: (ChatMessage, ContentReportReason, String) -> Unit,
    onLoadReports: () -> List<ContentReportUi>,
    appVersion: String,
    modelName: String,
    toolCount: Int,
    consentGranted: Boolean,
    onAcceptConsent: () -> Unit,
    modelConfig: ModelConfigUi = ModelConfigUi(),
    onSaveModelConfig: (String, String, String) -> Boolean = { _, _, _ -> false },
    onClearModelConfig: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var backStack by rememberSaveable { mutableStateOf(arrayListOf(ROUTE_HOME)) }
    val context = LocalContext.current
    val privacyPolicyUrl = stringResource(R.string.chat_ui_privacy_policy_url)
    val openPrivacyPolicy = {
        val opened =
            runCatching {
                context.startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse(privacyPolicyUrl),
                    ),
                )
            }.isSuccess
        if (!opened) {
            Toast.makeText(context, R.string.chat_ui_privacy_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    fun push(route: String) {
        backStack = ArrayList(backStack).apply { add(route) }
    }

    fun pop() {
        if (backStack.size > 1) {
            backStack = ArrayList(backStack.dropLast(1))
        }
    }

    val currentRoute = backStack.last()
    BackHandler(enabled = backStack.size > 1) {
        pop()
    }

    AnimatedContent(
        targetState = currentRoute,
        modifier = modifier.fillMaxSize(),
        label = "app-route",
        transitionSpec = {
            val forward = routeDepth(targetState) > routeDepth(initialState)
            val direction = if (forward) 1 else -1
            (
                slideInHorizontally(animationSpec = tween(durationMillis = 260)) { width ->
                    direction * width / 6
                } + fadeIn(tween(durationMillis = 220))
            ).togetherWith(
                slideOutHorizontally(animationSpec = tween(durationMillis = 200)) { width ->
                    -direction * width / 8
                } + fadeOut(tween(durationMillis = 160)),
            )
        },
    ) { route ->
        when {
            route == ROUTE_HOME ->
                HomeRoute(
                    conversationList = conversationList,
                    onNewConversation = { push(ROUTE_CHAT_PREFIX + newConversationId()) },
                    onOpenConversation = { id -> push(ROUTE_CHAT_PREFIX + id) },
                    onDeleteConversation = onDeleteConversation,
                    onOpenSettings = { push(ROUTE_SETTINGS) },
                )

            route == ROUTE_SETTINGS ->
                SettingsScreen(
                    appVersion = appVersion,
                    modelName = modelName,
                    onBack = ::pop,
                    onOpenPrivacy = { push(ROUTE_PRIVACY) },
                    onOpenAbout = { push(ROUTE_ABOUT) },
                    onOpenReports = { push(ROUTE_REPORTS) },
                    onClearAllConversations = onClearAllConversations,
                    modelConfig = modelConfig,
                    onOpenModelSettings = { push(ROUTE_SETTINGS_MODEL) },
                )

            route == ROUTE_SETTINGS_MODEL ->
                ModelSettingsScreen(
                    modelConfig = modelConfig,
                    onSave = onSaveModelConfig,
                    onClear = onClearModelConfig,
                    onBack = ::pop,
                    onSaved = ::pop,
                )

            route == ROUTE_PRIVACY ->
                PrivacyScreen(
                    onBack = ::pop,
                    onOpenHostedPolicy = openPrivacyPolicy,
                )

            route == ROUTE_ABOUT ->
                AboutScreen(
                    appVersion = appVersion,
                    modelName = modelName,
                    onBack = ::pop,
                    onOpenPrivacy = { push(ROUTE_PRIVACY) },
                )

            route == ROUTE_REPORTS -> {
                val reports = remember(route) { onLoadReports() }
                ReportsScreen(
                    reports = reports,
                    onBack = ::pop,
                )
            }

            route.startsWith(ROUTE_CHAT_PREFIX) ->
                ChatRoute(
                    conversationId = route.removePrefix(ROUTE_CHAT_PREFIX),
                    chatFeatures = chatFeatures,
                    appVersion = appVersion,
                    toolCount = toolCount,
                    isModelConfigured = modelConfig.isConfigured,
                    onOpenModelSettings = { push(ROUTE_SETTINGS_MODEL) },
                    onBack = ::pop,
                    onConversationCleared = onDeleteConversation,
                    onReportMessage = onReportMessage,
                )
        }
    }

    if (!consentGranted) {
        PrivacyConsentDialog(
            onOpenPrivacy = openPrivacyPolicy,
            onAccept = onAcceptConsent,
        )
    }
}

@Composable
private fun HomeRoute(
    conversationList: ConversationListFeature,
    onNewConversation: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by conversationList.state.collectAsStateWithLifecycle()

    ConversationListScreen(
        state = state,
        onNewConversation = onNewConversation,
        onOpenConversation = onOpenConversation,
        onDeleteConversation = onDeleteConversation,
        onOpenSettings = onOpenSettings,
    )
}

@Composable
private fun ChatRoute(
    conversationId: String,
    chatFeatures: ChatFeatureProvider,
    appVersion: String,
    toolCount: Int,
    isModelConfigured: Boolean,
    onOpenModelSettings: () -> Unit,
    onBack: () -> Unit,
    onConversationCleared: (String) -> Unit,
    onReportMessage: (ChatMessage, ContentReportReason, String) -> Unit,
) {
    val feature = remember(conversationId, chatFeatures) { chatFeatures.get(conversationId) }
    val state by feature.state.collectAsStateWithLifecycle()

    ChatScreen(
        state = state,
        onSend = feature::send,
        onCancel = feature::cancel,
        onApproveToolCall = feature::approveToolCall,
        onDenyToolCall = feature::denyToolCall,
        onRetry = feature::retryLastMessage,
        onClearConversation = {
            feature.clearConversation()
            onConversationCleared(conversationId)
            onBack()
        },
        onReportMessage = onReportMessage,
        onBack = onBack,
        conversationTitle = state.conversationTitle,
        toolCount = toolCount,
        appVersion = appVersion,
        isModelConfigured = isModelConfigured,
        onOpenModelSettings = onOpenModelSettings,
    )
}

private fun routeDepth(route: String): Int =
    when {
        route == ROUTE_HOME -> 0
        route == ROUTE_SETTINGS || route.startsWith(ROUTE_CHAT_PREFIX) -> 1
        route == ROUTE_PRIVACY ||
            route == ROUTE_ABOUT ||
            route == ROUTE_REPORTS ||
            route == ROUTE_SETTINGS_MODEL -> 2
        else -> 1
    }
