package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "local_conversations")
data class LocalConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val modelId: String,
    val providerName: String,
    val previewText: String,
    val messageCount: Int,
    val thinkingMode: String = "AUTO",
    val updatedAtMillis: Long
)

@Entity(
    tableName = "local_messages",
    foreignKeys = [
        ForeignKey(
            entity = LocalConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId")]
)
data class LocalMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String,
    val content: String,
    val modelId: String,
    val providerName: String,
    val isHighThinking: Boolean,
    val attachmentSummary: String?,
    val timestampMillis: Long
)

@Entity(tableName = "local_provider_configs")
data class LocalProviderConfigEntity(
    @PrimaryKey val id: String,
    val providerName: String,
    val providerType: String,
    val baseUrl: String,
    val modelName: String,
    val apiKey: String,
    val enabled: Boolean,
    val detectedModelsJson: String = "[]",
    val connectionStatus: String = "UNTESTED",
    val lastError: String? = null,
    val lastSyncedAtMillis: Long? = null,
    val updatedAtMillis: Long
)

@Entity(tableName = "local_usage_logs")
data class LocalUsageLogEntity(
    @PrimaryKey val id: String,
    val module: String,
    val provider: String,
    val model: String,
    val estimatedTokens: Int,
    val status: String,
    val latencyMs: Long,
    val createdAtMillis: Long
)
