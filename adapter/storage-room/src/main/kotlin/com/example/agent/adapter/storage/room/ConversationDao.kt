package com.example.agent.adapter.storage.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
public abstract class ConversationDao {
    @Transaction
    @Query("SELECT * FROM conversations WHERE id = :conversationId")
    public abstract suspend fun getConversation(conversationId: String): ConversationWithMessages?

    @Transaction
    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC LIMIT 1")
    public abstract suspend fun getLatestConversation(): ConversationWithMessages?

    @Transaction
    @Query("SELECT * FROM conversations WHERE id = :conversationId")
    public abstract fun observeConversation(conversationId: String): Flow<ConversationWithMessages?>

    /** Conversation list projection ordered by last activity. */
    @Query(
        "SELECT * FROM conversations " +
            "WHERE title IS NOT NULL OR preview IS NOT NULL " +
            "ORDER BY updatedAt DESC, id ASC",
    )
    public abstract fun observeConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT MAX(sequence) FROM messages WHERE conversationId = :conversationId")
    public abstract suspend fun maxSequence(conversationId: String): Long?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public abstract suspend fun insertConversation(conversation: ConversationEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    public abstract suspend fun insertMessage(message: MessageEntity)

    @Query(
        "UPDATE conversations SET title = :title " +
            "WHERE id = :conversationId AND (title IS NULL OR title = '')",
    )
    public abstract suspend fun setTitleIfBlank(
        conversationId: String,
        title: String,
    )

    @Query(
        "UPDATE conversations SET updatedAt = :updatedAtMillis, " +
            "preview = COALESCE(:preview, preview) WHERE id = :conversationId",
    )
    public abstract suspend fun updateConversationActivity(
        conversationId: String,
        updatedAtMillis: Long,
        preview: String?,
    )

    /**
     * Inserts the conversation if needed and appends [message] with the next sequence.
     * The caller-provided [MessageEntity.sequence] is ignored.
     */
    @Transaction
    open suspend fun appendMessage(
        message: MessageEntity,
        updatedAtMillis: Long,
        preview: String?,
    ) {
        insertConversation(
            ConversationEntity(
                id = message.conversationId,
                updatedAt = updatedAtMillis,
            ),
        )
        val nextSequence = (maxSequence(message.conversationId) ?: -1L) + 1L
        insertMessage(message.copy(sequence = nextSequence))
        updateConversationActivity(
            conversationId = message.conversationId,
            updatedAtMillis = updatedAtMillis,
            preview = preview,
        )
    }

    @Query("SELECT COUNT(*) FROM conversations")
    public abstract suspend fun conversationCount(): Int

    @Query("SELECT COUNT(*) FROM messages")
    public abstract suspend fun messageCount(): Int

    @Query("DELETE FROM messages WHERE conversationId = :conversationId")
    public abstract suspend fun deleteMessages(conversationId: String)

    @Query("DELETE FROM conversations WHERE id = :conversationId")
    public abstract suspend fun deleteConversationRow(conversationId: String)

    @Transaction
    open suspend fun deleteConversation(conversationId: String) {
        deleteMessages(conversationId)
        deleteConversationRow(conversationId)
    }

    @Query("DELETE FROM messages")
    public abstract suspend fun clearMessages()

    @Query("DELETE FROM conversations")
    public abstract suspend fun clearConversations()

    @Transaction
    open suspend fun clearAll() {
        clearMessages()
        clearConversations()
    }
}
