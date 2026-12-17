package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM local_conversations ORDER BY updatedAtMillis DESC")
    fun observeConversations(): Flow<List<LocalConversationEntity>>

    @Query("SELECT * FROM local_messages WHERE conversationId = :conversationId ORDER BY timestampMillis ASC")
    fun observeMessages(conversationId: String): Flow<List<LocalMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(conversation: LocalConversationEntity)

    @Query("UPDATE local_conversations SET thinkingMode = :thinkingMode WHERE id = :conversationId")
    suspend fun updateConversationThinkingMode(conversationId: String, thinkingMode: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: LocalMessageEntity)

    @Query("DELETE FROM local_conversations WHERE id = :conversationId")
    suspend fun deleteConversation(conversationId: String)

    @Query("DELETE FROM local_conversations")
    suspend fun clearAllConversations()
}

@Dao
interface ProviderConfigDao {
    @Query("SELECT * FROM local_provider_configs ORDER BY updatedAtMillis DESC")
    fun observeProviders(): Flow<List<LocalProviderConfigEntity>>

    @Query("SELECT * FROM local_provider_configs WHERE id = :id LIMIT 1")
    suspend fun getProviderById(id: String): LocalProviderConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProvider(provider: LocalProviderConfigEntity)

    @Query("DELETE FROM local_provider_configs WHERE id = :id")
    suspend fun deleteProvider(id: String)

    @Query("DELETE FROM local_provider_configs")
    suspend fun clearAllProviders()
}

@Dao
interface UsageLogDao {
    @Query("SELECT * FROM local_usage_logs ORDER BY createdAtMillis DESC LIMIT 200")
    fun observeRecentLogs(): Flow<List<LocalUsageLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: LocalUsageLogEntity)

    @Query("DELETE FROM local_usage_logs")
    suspend fun clearAllLogs()
}
