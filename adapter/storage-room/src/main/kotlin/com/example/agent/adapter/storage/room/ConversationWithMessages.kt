package com.example.agent.adapter.storage.room

import androidx.room.Embedded
import androidx.room.Relation

public data class ConversationWithMessages(
    @Embedded
    val conversation: ConversationEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "conversationId",
    )
    val messages: List<MessageEntity>,
)
