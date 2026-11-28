package com.example.agent.adapter.storage.room

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
public data class ConversationEntity(
    @PrimaryKey
    val id: String,
    val title: String? = null,
    @ColumnInfo(defaultValue = "0")
    val updatedAt: Long = 0L,
    val preview: String? = null,
)
