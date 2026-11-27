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
    @Query("SELECT * FROM conversations WHERE id = :conversationId")
    public abstract fun observeConversation(conversationId: String): Flow<ConversationWithMessages?>

    @Query("SELECT MAX(sequence) FROM messages WHERE conversationId = :conversationId")
    public abstract suspend fun maxSequence(conversationId: String): Long?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public abstract suspend fun insertConversation(conversation: ConversationEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    public abstract suspend fun insertMessage(message: MessageEntity)

    /**
     * Inserts the conversation if needed and appends [message] with the next sequence.
     * The caller-provided [MessageEntity.sequence] is ignored.
     */
    @Transaction
    open suspend fun appendMessage(message: MessageEntity) {
        insertConversation(ConversationEntity(id = message.conversationId))
        val nextSequence = (maxSequence(message.conversationId) ?: -1L) + 1L
        insertMessage(message.copy(sequence = nextSequence))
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
