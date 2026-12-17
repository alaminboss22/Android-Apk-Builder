package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FirestoreProviderConfig(
    @DocumentId val id: String = "",
    val name: String = "",
    val providerType: String = "CUSTOM",
    val baseUrl: String = "",
    val enabled: Boolean = true,
    val defaultProvider: Boolean = false,
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreAiModel(
    @DocumentId val id: String = "",
    val providerId: String = "",
    val modelId: String = "",
    val displayName: String = "",
    val category: String = "CHAT",
    val enabled: Boolean = true,
    val supportsVision: Boolean = false,
    val supportsThinking: Boolean = false,
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreAppSettings(
    @DocumentId val id: String = "",
    val appName: String = "AI MATRIX",
    val tagline: String = "One Matrix. Many Possibilities.",
    val defaultProviderId: String = "prov_gemini",
    val defaultModelId: String = "gemini-4-hydrogen",
    val maintenanceMode: Boolean = false,
    val allowGuestMode: Boolean = true,
    val rateLimitPerMinute: Long = 60L,
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreUserApiConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val providerName: String = "",
    val providerType: String = "CUSTOM",
    val baseUrl: String = "",
    val modelName: String = "",
    val maskedKey: String = "",
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreCloudConversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val modelId: String = "",
    val providerName: String = "",
    val previewText: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreUsageLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val module: String = "CHAT",
    val provider: String = "",
    val model: String = "",
    val estimatedTokens: Long = 0L,
    val status: String = "SUCCESS",
    val latencyMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)
