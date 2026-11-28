package com.example.agent.feature.chat.fake

import com.example.agent.feature.chat.api.ChatFeature
import com.example.agent.feature.chat.api.ChatFeatureProvider

/**
 * Caching [ChatFeatureProvider] backed by an injectable factory.
 *
 * The cache mirrors the production provider so navigation tests observe the same instance when a
 * conversation is reopened. [createdIds] and [releasedIds] expose lifecycle calls for assertions.
 */
public class FakeChatFeatureProvider(
    private val factory: (String) -> ChatFeature = { FakeChatFeature() },
) : ChatFeatureProvider {
    private val features = mutableMapOf<String, ChatFeature>()
    private val recordedCreatedIds = mutableListOf<String>()
    private val recordedReleasedIds = mutableListOf<String>()

    /** Conversation ids that passed through [get] for the first time, in call order. */
    public val createdIds: List<String>
        get() = recordedCreatedIds.toList()

    /** Conversation ids passed to [release], in call order. */
    public val releasedIds: List<String>
        get() = recordedReleasedIds.toList()

    override fun get(conversationId: String): ChatFeature =
        features.getOrPut(conversationId) {
            recordedCreatedIds += conversationId
            factory(conversationId)
        }

    override fun release(conversationId: String) {
        recordedReleasedIds += conversationId
        features.remove(conversationId)
    }

    /** Returns the cached feature, or `null` when the conversation was never created or released. */
    public fun feature(conversationId: String): ChatFeature? = features[conversationId]
}
