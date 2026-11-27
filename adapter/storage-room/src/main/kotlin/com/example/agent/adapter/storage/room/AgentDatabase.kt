package com.example.agent.adapter.storage.room

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
public abstract class AgentDatabase : RoomDatabase() {
    public abstract fun conversationDao(): ConversationDao

    public companion object {
        public const val DATABASE_NAME: String = "agent.db"

        public fun create(
            context: Context,
            name: String = DATABASE_NAME,
        ): AgentDatabase =
            Room
                .databaseBuilder(context.applicationContext, AgentDatabase::class.java, name)
                .build()
    }
}
