package com.example.agent.adapter.storage.room

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
public abstract class AgentDatabase : RoomDatabase() {
    public abstract fun conversationDao(): ConversationDao

    public companion object {
        public const val DATABASE_NAME: String = "agent.db"

        public val MIGRATION_1_2: Migration =
            object : Migration(1, 2) {
                override fun migrate(database: SupportSQLiteDatabase) {
                    database.execSQL("ALTER TABLE messages ADD COLUMN toolCallId TEXT")
                    database.execSQL("ALTER TABLE messages ADD COLUMN toolCallsJson TEXT")
                }
            }

        public fun create(
            context: Context,
            name: String = DATABASE_NAME,
        ): AgentDatabase =
            Room
                .databaseBuilder(context.applicationContext, AgentDatabase::class.java, name)
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
