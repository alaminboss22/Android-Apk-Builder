package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.data.local.ConversationDao
import com.example.data.local.LocalConversationEntity
import com.example.data.local.LocalMessageEntity
import com.example.data.local.LocalProviderConfigEntity
import com.example.data.local.LocalUsageLogEntity
import com.example.data.local.ProviderConfigDao
import com.example.data.local.UsageLogDao
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.GeminiAiRouter
import com.example.data.remote.OpenAiCompatibleClient
import com.example.data.remote.StreamChunkEvent
import com.example.domain.model.AiProviderType
import com.example.domain.model.BuiltInModelCatalog
import com.example.domain.model.ChatConversationItem
import com.example.domain.model.ChatMessageItem
import com.example.domain.model.DetectedModelInfo
import com.example.domain.model.LocalUsageLogItem
import com.example.domain.model.LocalUsageStats
import com.example.domain.model.MessageRole
import com.example.domain.model.ModelDetectionParser
import com.example.domain.model.ModelSpec
import com.example.domain.model.PromptLogic
import com.example.domain.model.ProviderConnectionStatus
import com.example.domain.model.ThinkingCapabilityResolver
import com.example.domain.model.ThinkingMode
import com.example.domain.model.UserCustomProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class MatrixRepository(
    private val context: Context,
    private val conversationDao: ConversationDao,
    private val providerConfigDao: ProviderConfigDao,
    private val usageLogDao: UsageLogDao,
    private val geminiRouter: GeminiAiRouter,
    private val openAiClient: OpenAiCompatibleClient,
    val firestoreRepository: FirestoreRepository
) {
    fun observeOnlineState(): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(true)
            close()
            return@callbackFlow
        }
        val activeNetwork = cm.activeNetwork
        val caps = cm.getNetworkCapabilities(activeNetwork)
        trySend(caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true)

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                val nowCaps = cm.getNetworkCapabilities(cm.activeNetwork)
                trySend(nowCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true)
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            cm.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
            trySend(true)
        }
        awaitClose {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
        }
    }

    fun observeLocalConversations(): Flow<List<ChatConversationItem>> =
        conversationDao.observeConversations().map { list ->
            list.map {
                ChatConversationItem(
                    id = it.id,
                    title = it.title,
                    modelId = it.modelId,
                    providerName = it.providerName,
                    previewText = it.previewText,
                    messageCount = it.messageCount,
                    thinkingMode = ThinkingMode.fromStored(it.thinkingMode),
                    updatedAtMillis = it.updatedAtMillis
                )
            }
        }

    fun observeLocalMessages(conversationId: String): Flow<List<ChatMessageItem>> =
        conversationDao.observeMessages(conversationId).map { list ->
            list.map {
                ChatMessageItem(
                    id = it.id,
                    conversationId = it.conversationId,
                    role = MessageRole.entries.firstOrNull { r -> r.name == it.role } ?: MessageRole.MODEL,
                    content = it.content,
                    modelId = it.modelId,
                    providerName = it.providerName,
                    isHighThinking = it.isHighThinking,
                    attachmentSummary = it.attachmentSummary,
                    timestampMillis = it.timestampMillis
                )
            }
        }

    fun observeCustomProviders(): Flow<List<UserCustomProvider>> =
        providerConfigDao.observeProviders().map { list ->
            list.map { it.toDomain() }
        }

    fun observeLocalUsageStats(): Flow<LocalUsageStats> =
        usageLogDao.observeRecentLogs().map { entities ->
            val items = entities.map {
                LocalUsageLogItem(
                    id = it.id,
                    module = it.module,
                    provider = it.provider,
                    model = it.model,
                    estimatedTokens = it.estimatedTokens,
                    status = it.status,
                    latencyMs = it.latencyMs,
                    createdAtMillis = it.createdAtMillis
                )
            }
            val avg = if (items.isNotEmpty()) items.map { it.latencyMs }.average().toLong() else 0L
            LocalUsageStats(
                totalRequests = items.size,
                successCount = items.count { it.status == "SUCCESS" },
                errorCount = items.count { it.status == "ERROR" },
                totalTokens = items.sumOf { it.estimatedTokens },
                avgLatencyMs = avg,
                recentLogs = items
            )
        }

    private fun LocalProviderConfigEntity.toDomain(): UserCustomProvider =
        UserCustomProvider(
            id = id,
            providerName = providerName,
            providerType = AiProviderType.entries.firstOrNull { p -> p.name == providerType }
                ?: AiProviderType.CUSTOM,
            baseUrl = baseUrl,
            modelName = modelName,
            apiKey = apiKey,
            enabled = enabled,
            detectedModels = ModelDetectionParser.decodeModelsJson(detectedModelsJson),
            connectionStatus = ProviderConnectionStatus.entries.firstOrNull {
                it.name == connectionStatus
            } ?: ProviderConnectionStatus.UNTESTED,
            lastError = lastError,
            lastSyncedAtMillis = lastSyncedAtMillis,
            updatedAtMillis = updatedAtMillis
        )

    private fun UserCustomProvider.toEntity(): LocalProviderConfigEntity =
        LocalProviderConfigEntity(
            id = id,
            providerName = providerName,
            providerType = providerType.name,
            baseUrl = baseUrl,
            modelName = modelName,
            apiKey = apiKey,
            enabled = enabled,
            detectedModelsJson = ModelDetectionParser.encodeModelsJson(detectedModels),
            connectionStatus = connectionStatus.name,
            lastError = lastError,
            lastSyncedAtMillis = lastSyncedAtMillis,
            updatedAtMillis = updatedAtMillis
        )

    fun buildAvailableModels(customProviders: List<UserCustomProvider>): List<ModelSpec> {
        val customSpecs = customProviders.filter { it.enabled }.flatMap { cfg ->
            val detected = cfg.detectedModels
            if (detected.isEmpty()) {
                if (cfg.modelName.isBlank()) {
                    emptyList()
                } else {
                    listOf(
                        ModelSpec(
                            id = "custom:${cfg.id}:${cfg.modelName}",
                            providerType = cfg.providerType,
                            displayName = cfg.modelName,
                            badgeBn = "${cfg.providerName} • ${cfg.providerType.displayName}",
                            badgeEn = "${cfg.providerName} • ${cfg.providerType.displayName}",
                            descriptionBn = "সক্রিয় কাস্টম প্রোভাইডার (${cfg.maskedKey})",
                            descriptionEn = "Configured custom provider (${cfg.maskedKey})",
                            customConfigId = cfg.id,
                            rawModelId = cfg.modelName,
                            customProviderLabel = cfg.providerName
                        )
                    )
                }
            } else {
                // Put remembered selected model first, expose all detected models in dropdown
                val ordered = detected.sortedByDescending { it.id == cfg.modelName }
                ordered.map { dm ->
                    ModelSpec(
                        id = "custom:${cfg.id}:${dm.id}",
                        providerType = cfg.providerType,
                        displayName = dm.displayName,
                        badgeBn = "${cfg.providerName} • ${dm.id}",
                        badgeEn = "${cfg.providerName} • ${dm.id}",
                        descriptionBn = "${cfg.providerName} • ${dm.id}",
                        descriptionEn = "${cfg.providerName} • ${dm.id}",
                        pricingTier = dm.pricingTier,
                        customConfigId = cfg.id,
                        rawModelId = dm.id,
                        customProviderLabel = cfg.providerName
                    )
                }
            }
        }
        return BuiltInModelCatalog.geminiModels + customSpecs
    }

    suspend fun saveChatTurn(
        conversationId: String,
        title: String,
        modelId: String,
        providerName: String,
        userMessage: ChatMessageItem,
        modelMessage: ChatMessageItem,
        totalMessageCount: Int,
        thinkingMode: ThinkingMode = ThinkingMode.AUTO
    ) {
        saveLocalChatTurn(
            conversationId = conversationId,
            title = title,
            modelId = modelId,
            providerName = providerName,
            userMessage = userMessage,
            modelMessage = modelMessage,
            totalMessageCount = totalMessageCount,
            thinkingMode = thinkingMode
        )
    }

    suspend fun saveLocalChatTurn(
        conversationId: String,
        title: String,
        modelId: String,
        providerName: String,
        userMessage: ChatMessageItem,
        modelMessage: ChatMessageItem,
        totalMessageCount: Int,
        thinkingMode: ThinkingMode = ThinkingMode.AUTO
    ) {
        val now = System.currentTimeMillis()
        conversationDao.upsertConversation(
            LocalConversationEntity(
                id = conversationId,
                title = title,
                modelId = modelId,
                providerName = providerName,
                previewText = modelMessage.content.take(140),
                messageCount = totalMessageCount,
                thinkingMode = thinkingMode.name,
                updatedAtMillis = now
            )
        )
        conversationDao.insertMessage(
            LocalMessageEntity(
                id = userMessage.id,
                conversationId = conversationId,
                role = userMessage.role.name,
                content = userMessage.content,
                modelId = userMessage.modelId,
                providerName = userMessage.providerName,
                isHighThinking = userMessage.isHighThinking,
                attachmentSummary = userMessage.attachmentSummary,
                timestampMillis = userMessage.timestampMillis
            )
        )
        conversationDao.insertMessage(
            LocalMessageEntity(
                id = modelMessage.id,
                conversationId = conversationId,
                role = modelMessage.role.name,
                content = modelMessage.content,
                modelId = modelMessage.modelId,
                providerName = modelMessage.providerName,
                isHighThinking = modelMessage.isHighThinking,
                attachmentSummary = modelMessage.attachmentSummary,
                timestampMillis = modelMessage.timestampMillis
            )
        )
        firestoreRepository.syncConversation(
            conversationId = conversationId,
            title = title,
            modelId = modelId,
            providerName = providerName,
            previewText = modelMessage.content.take(240),
            messageCount = totalMessageCount
        )
    }

    suspend fun updateConversationThinkingMode(conversationId: String, thinkingMode: ThinkingMode) {
        conversationDao.updateConversationThinkingMode(conversationId, thinkingMode.name)
    }

    suspend fun deleteLocalConversation(conversationId: String) {
        conversationDao.deleteConversation(conversationId)
    }

    suspend fun clearAllLocalData() {
        conversationDao.clearAllConversations()
        providerConfigDao.clearAllProviders()
        usageLogDao.clearAllLogs()
    }

    suspend fun saveAndAutoDetectProvider(
        id: String?,
        providerName: String,
        providerType: AiProviderType,
        baseUrl: String,
        apiKey: String,
        enabled: Boolean
    ): Result<UserCustomProvider> {
        val existing = if (id != null) providerConfigDao.getProviderById(id)?.toDomain() else null
        val normalizedUrl = PromptLogic.normalizeBaseUrl(baseUrl)
        val initial = UserCustomProvider(
            id = id ?: UUID.randomUUID().toString(),
            providerName = providerName.trim(),
            providerType = providerType,
            baseUrl = normalizedUrl,
            modelName = existing?.modelName.orEmpty(),
            apiKey = apiKey.trim(),
            enabled = enabled,
            detectedModels = existing?.detectedModels.orEmpty(),
            connectionStatus = ProviderConnectionStatus.CONNECTING,
            lastError = null,
            lastSyncedAtMillis = existing?.lastSyncedAtMillis,
            updatedAtMillis = System.currentTimeMillis()
        )
        providerConfigDao.upsertProvider(initial.toEntity())
        return detectAndUpdateProvider(initial)
    }

    suspend fun refreshProviderModels(providerId: String): Result<UserCustomProvider> {
        val current = providerConfigDao.getProviderById(providerId)?.toDomain()
            ?: return Result.failure(IllegalArgumentException("Provider not found"))
        val connecting = current.copy(
            connectionStatus = ProviderConnectionStatus.CONNECTING,
            lastError = null,
            updatedAtMillis = System.currentTimeMillis()
        )
        providerConfigDao.upsertProvider(connecting.toEntity())
        return detectAndUpdateProvider(connecting)
    }

    suspend fun refreshAllEnabledProviders(): Int {
        val all = providerConfigDao.observeProviders().first().map { it.toDomain() }
        var refreshedCount = 0
        all.filter { it.enabled }.forEach { cfg ->
            if (refreshProviderModels(cfg.id).isSuccess) {
                refreshedCount++
            }
        }
        return refreshedCount
    }

    private suspend fun detectAndUpdateProvider(provider: UserCustomProvider): Result<UserCustomProvider> {
        val res = openAiClient.fetchModels(
            providerType = provider.providerType,
            baseUrl = provider.baseUrl,
            apiKey = provider.apiKey
        )
        return res.fold(
            onSuccess = { models ->
                val remembered = models.firstOrNull { it.id == provider.modelName }?.id
                    ?: models.firstOrNull()?.id.orEmpty()
                val updated = provider.copy(
                    modelName = remembered,
                    detectedModels = models,
                    connectionStatus = ProviderConnectionStatus.CONNECTED,
                    lastError = null,
                    lastSyncedAtMillis = System.currentTimeMillis(),
                    updatedAtMillis = System.currentTimeMillis()
                )
                providerConfigDao.upsertProvider(updated.toEntity())
                firestoreRepository.syncUserApiConfig(
                    configId = updated.id,
                    providerName = updated.providerName,
                    providerType = updated.providerType.name,
                    baseUrl = updated.baseUrl,
                    modelName = remembered.ifBlank { "auto-detect" },
                    maskedKey = updated.maskedKey,
                    enabled = updated.enabled
                )
                Result.success(updated)
            },
            onFailure = { err ->
                if (err is CancellationException) throw err
                val failed = provider.copy(
                    connectionStatus = ProviderConnectionStatus.ERROR,
                    lastError = err.localizedMessage ?: "Connection failed",
                    updatedAtMillis = System.currentTimeMillis()
                )
                providerConfigDao.upsertProvider(failed.toEntity())
                Result.failure(err)
            }
        )
    }

    suspend fun selectProviderModel(providerId: String, modelId: String) {
        val current = providerConfigDao.getProviderById(providerId)?.toDomain() ?: return
        val updated = current.copy(
            modelName = modelId,
            updatedAtMillis = System.currentTimeMillis()
        )
        providerConfigDao.upsertProvider(updated.toEntity())
        firestoreRepository.syncUserApiConfig(
            configId = updated.id,
            providerName = updated.providerName,
            providerType = updated.providerType.name,
            baseUrl = updated.baseUrl,
            modelName = modelId.ifBlank { "auto-detect" },
            maskedKey = updated.maskedKey,
            enabled = updated.enabled
        )
    }

    suspend fun upsertCustomProvider(provider: UserCustomProvider) {
        val updated = provider.copy(updatedAtMillis = System.currentTimeMillis())
        providerConfigDao.upsertProvider(updated.toEntity())
        firestoreRepository.syncUserApiConfig(
            configId = updated.id,
            providerName = updated.providerName,
            providerType = updated.providerType.name,
            baseUrl = updated.baseUrl,
            modelName = updated.modelName.ifBlank { "auto-detect" },
            maskedKey = updated.maskedKey,
            enabled = updated.enabled
        )
    }

    suspend fun deleteCustomProvider(id: String) {
        providerConfigDao.deleteProvider(id)
        firestoreRepository.deleteUserApiConfig(id)
    }

    fun streamRoutedChat(
        modelSpec: ModelSpec,
        customProvider: UserCustomProvider?,
        highThinking: Boolean,
        systemPrompt: String,
        history: List<ChatMessageItem>,
        userPrompt: String,
        attachedImage: Bitmap? = null,
        attachedDocText: String? = null,
        attachedPdfBytes: ByteArray? = null,
        thinkingMode: ThinkingMode = if (highThinking) ThinkingMode.DEEP_THINKING else ThinkingMode.AUTO
    ): Flow<StreamChunkEvent> {
        val thinkingSupport = ThinkingCapabilityResolver.resolve(modelSpec, thinkingMode)
        return if (modelSpec.providerType.isBuiltInGemini || customProvider == null || attachedPdfBytes != null || attachedImage != null) {
            val resolvedId = if (modelSpec.providerType.isBuiltInGemini && !modelSpec.supportsImageGen) {
                modelSpec.rawModelId
            } else {
                "gemini-4-hydrogen"
            }
            geminiRouter.streamChat(
                modelId = resolvedId,
                highThinking = thinkingMode == ThinkingMode.DEEP_THINKING || highThinking,
                systemPrompt = systemPrompt,
                history = history,
                userPrompt = userPrompt,
                attachedImage = attachedImage,
                attachedDocText = attachedDocText,
                attachedPdfBytes = attachedPdfBytes,
                thinkingMode = thinkingMode
            )
        } else {
            val combinedPrompt = buildString {
                if (!attachedDocText.isNullOrBlank()) {
                    append("Document:\n").append(attachedDocText.take(12_000)).append("\n\n")
                }
                append(userPrompt)
            }
            openAiClient.streamChatCompletion(
                config = customProvider,
                modelIdOverride = modelSpec.rawModelId,
                systemPrompt = systemPrompt,
                history = history,
                userPrompt = combinedPrompt,
                thinkingSupport = thinkingSupport
            )
        }
    }

    fun streamToolWithModel(
        modelSpec: ModelSpec,
        customProvider: UserCustomProvider?,
        prompt: String,
        highThinking: Boolean = false,
        systemInstruction: String? = null,
        image: Bitmap? = null,
        pdfBytes: ByteArray? = null
    ): Flow<StreamChunkEvent> {
        return if (modelSpec.providerType.isBuiltInGemini || customProvider == null || image != null || pdfBytes != null) {
            val resolvedId = when {
                modelSpec.providerType.isBuiltInGemini && !modelSpec.supportsImageGen -> modelSpec.rawModelId
                else -> "gemini-4-hydrogen"
            }
            geminiRouter.streamSinglePrompt(
                prompt = prompt,
                modelId = resolvedId,
                highThinking = highThinking || modelSpec.isHighThinkingCarbon,
                systemInstruction = systemInstruction,
                image = image,
                pdfBytes = pdfBytes
            )
        } else {
            openAiClient.streamChatCompletion(
                config = customProvider,
                modelIdOverride = modelSpec.rawModelId,
                systemPrompt = systemInstruction.orEmpty(),
                history = emptyList(),
                userPrompt = prompt
            )
        }
    }

    suspend fun executeSingleTurnForModel(
        modelSpec: ModelSpec,
        customProvider: UserCustomProvider?,
        highThinking: Boolean,
        systemPrompt: String,
        prompt: String,
        thinkingMode: ThinkingMode = if (highThinking) ThinkingMode.DEEP_THINKING else ThinkingMode.AUTO
    ): Result<Pair<String, String>> {
        val thinkingSupport = ThinkingCapabilityResolver.resolve(modelSpec, thinkingMode)
        return try {
            if (modelSpec.providerType.isBuiltInGemini || customProvider == null) {
                val res = geminiRouter.generateSingleTurn(
                    prompt = prompt,
                    modelId = if (modelSpec.supportsImageGen) "gemini-4-hydrogen" else modelSpec.rawModelId,
                    highThinking = thinkingMode == ThinkingMode.DEEP_THINKING || modelSpec.isHighThinkingCarbon,
                    systemInstruction = systemPrompt,
                    thinkingMode = thinkingMode
                )
                Result.success(res)
            } else {
                val text = openAiClient.chatCompletion(
                    config = customProvider,
                    modelIdOverride = modelSpec.rawModelId,
                    systemPrompt = systemPrompt,
                    history = emptyList(),
                    userPrompt = prompt,
                    thinkingSupport = thinkingSupport
                ).getOrThrow()
                Result.success(text to modelSpec.rawModelId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun streamToolPrompt(
        prompt: String,
        modelId: String = "gemini-4-hydrogen",
        highThinking: Boolean = false,
        systemInstruction: String? = null,
        image: Bitmap? = null,
        pdfBytes: ByteArray? = null
    ): Flow<StreamChunkEvent> = geminiRouter.streamSinglePrompt(
        prompt = prompt,
        modelId = modelId,
        highThinking = highThinking,
        systemInstruction = systemInstruction,
        image = image,
        pdfBytes = pdfBytes
    )

    suspend fun generateImage(prompt: String, aspectRatio: String): Bitmap =
        geminiRouter.generateImage(prompt, aspectRatio)

    suspend fun logAiUsage(
        module: String,
        provider: String,
        model: String,
        promptText: String,
        outputText: String,
        success: Boolean,
        latencyMs: Long
    ) {
        val tokens = PromptLogic.estimateTokens(promptText) + PromptLogic.estimateTokens(outputText)
        usageLogDao.insertLog(
            LocalUsageLogEntity(
                id = UUID.randomUUID().toString(),
                module = module,
                provider = provider,
                model = model,
                estimatedTokens = tokens,
                status = if (success) "SUCCESS" else "ERROR",
                latencyMs = latencyMs,
                createdAtMillis = System.currentTimeMillis()
            )
        )
        firestoreRepository.recordUsageLog(
            module = module,
            provider = provider,
            model = model,
            estimatedTokens = tokens,
            status = if (success) "SUCCESS" else "ERROR",
            latencyMs = latencyMs
        )
    }
}
