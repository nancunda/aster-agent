package com.example.agent.adapter.storage.room

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
public data class ConversationEntity(
    @PrimaryKey
    val id: String,
)
