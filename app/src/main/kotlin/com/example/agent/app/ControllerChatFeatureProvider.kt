package com.example.agent.app

import com.example.agent.feature.chat.api.ChatFeature
import com.example.agent.feature.chat.api.ChatFeatureProvider

/**
 * Caches one [ChatFeature] per conversation for the lifetime of the host.
 *
 * The cache keeps an in-flight response alive while the user navigates back to the conversation
 * list. [release] is called when a conversation is deleted; [clear] when all data is removed.
 */
class ControllerChatFeatureProvider(
    private val create: (String) -> ChatFeature,
) : ChatFeatureProvider {
    private val features = mutableMapOf<String, ChatFeature>()

    override fun get(conversationId: String): ChatFeature =
        features.getOrPut(conversationId) {
            create(conversationId)
        }

    override fun release(conversationId: String) {
        features.remove(conversationId)?.discard()
    }

    fun clear() {
        features.values.forEach(ChatFeature::discard)
        features.clear()
    }
}
