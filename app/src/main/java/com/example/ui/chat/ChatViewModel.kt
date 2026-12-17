package com.example.ui.chat

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.MatrixLogger
import com.example.data.local.AppPreferences
import com.example.data.local.PreferencesRepository
import com.example.data.remote.StreamChunkEvent
import com.example.data.repository.MatrixRepository
import com.example.domain.model.BuiltInModelCatalog
import com.example.domain.model.ChatConversationItem
import com.example.domain.model.ChatMessageItem
import com.example.domain.model.MessageRole
import com.example.domain.model.ModelSpec
import com.example.domain.model.MultiModelResponseItem
import com.example.domain.model.PromptLogic
import com.example.domain.model.ThinkingCapabilityResolver
import com.example.domain.model.ThinkingMode
import com.example.domain.model.ThinkingSupportResult
import com.example.domain.model.UserCustomProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class ComposerActionMode {
    MICROPHONE,
    SEND,
    STOP
}

enum class VoiceChatStage {
    IDLE,
    LISTENING,
    PROCESSING,
    SPEAKING
}

fun resolveComposerActionMode(
    promptInput: String,
    hasAttachment: Boolean,
    isGenerating: Boolean
): ComposerActionMode = when {
    isGenerating -> ComposerActionMode.STOP
    promptInput.isNotBlank() || hasAttachment -> ComposerActionMode.SEND
    else -> ComposerActionMode.MICROPHONE
}

data class ChatUiState(
    val activeConversationId: String = UUID.randomUUID().toString(),
    val messages: List<ChatMessageItem> = emptyList(),
    val tempMessages: List<ChatMessageItem> = emptyList(),
    val conversations: List<ChatConversationItem> = emptyList(),
    val historySearchQuery: String = "",
    val availableModels: List<ModelSpec> = BuiltInModelCatalog.geminiModels,
    val selectedModelId: String = "gemini-4-hydrogen",
    val compareModelIds: Set<String> = setOf("gemini-4-hydrogen", "gemini-3.5-flash-lite"),
    val isMultiModelMode: Boolean = false,
    val isTemporaryChat: Boolean = false,
    val thinkingMode: ThinkingMode = ThinkingMode.AUTO,
    val isHighThinking: Boolean = false,
    val isRefreshingModels: Boolean = false,
    val systemPrompt: String = AppPreferences().systemPrompt,
    val promptInput: String = "",
    val attachedImage: Bitmap? = null,
    val attachedDocName: String? = null,
    val attachedDocText: String? = null,
    val attachedPdfBytes: ByteArray? = null,
    val isWebSearchEnabled: Boolean = false,
    val isGenerating: Boolean = false,
    val streamingText: String = "",
    val multiModelResults: List<MultiModelResponseItem> = emptyList(),
    val voiceChatStage: VoiceChatStage = VoiceChatStage.IDLE,
    val isDictating: Boolean = false,
    val pendingTtsText: String? = null,
    val pendingTtsEventId: Long = 0L,
    val errorMessage: String? = null,
    val preferences: AppPreferences = AppPreferences()
) {
    val displayedMessages: List<ChatMessageItem>
        get() = if (isTemporaryChat) tempMessages else messages

    val selectedModel: ModelSpec
        get() = availableModels.firstOrNull { it.id == selectedModelId }
            ?: BuiltInModelCatalog.geminiModels.first()

    val thinkingSupport: ThinkingSupportResult
        get() = ThinkingCapabilityResolver.resolve(selectedModel, thinkingMode)

    val hasAnyAttachment: Boolean
        get() = attachedImage != null || attachedDocName != null || attachedPdfBytes != null

    val composerActionMode: ComposerActionMode
        get() = resolveComposerActionMode(
            promptInput = promptInput,
            hasAttachment = hasAnyAttachment,
            isGenerating = isGenerating
        )

    val filteredConversations: List<ChatConversationItem>
        get() = if (historySearchQuery.isBlank()) {
            conversations
        } else {
            conversations.filter {
                it.title.contains(historySearchQuery, ignoreCase = true) ||
                    it.previewText.contains(historySearchQuery, ignoreCase = true) ||
                    it.modelId.contains(historySearchQuery, ignoreCase = true)
            }
        }
}

sealed interface ChatEvent {
    data class UpdateInput(val text: String) : ChatEvent
    data class SelectModel(val modelId: String) : ChatEvent
    data class ToggleCompareModel(val modelId: String) : ChatEvent
    data class ToggleMultiModelMode(val enabled: Boolean) : ChatEvent
    data class ToggleTemporaryChat(val enabled: Boolean) : ChatEvent
    data class ToggleHighThinking(val enabled: Boolean) : ChatEvent
    data class SelectThinkingMode(val mode: ThinkingMode) : ChatEvent
    data class ToggleWebSearch(val enabled: Boolean) : ChatEvent
    data class UpdateSystemPrompt(val prompt: String) : ChatEvent
    data class UpdateHistorySearch(val query: String) : ChatEvent
    data object RefreshModels : ChatEvent
    data class AttachImage(val bitmap: Bitmap?) : ChatEvent
    data class AttachDocument(val name: String?, val text: String?) : ChatEvent
    data class AttachPdf(val name: String?, val bytes: ByteArray?) : ChatEvent
    data object SendMessage : ChatEvent
    data object StopGeneration : ChatEvent
    data object RegenerateLast : ChatEvent
    data object StartNewChat : ChatEvent
    data class OpenConversation(val conversationId: String) : ChatEvent
    data class DeleteConversation(val conversationId: String) : ChatEvent
    data class SetVoiceStage(val stage: VoiceChatStage) : ChatEvent
    data class SetDictating(val active: Boolean) : ChatEvent
    data class SubmitVoiceTranscript(val transcript: String) : ChatEvent
    data class AppendDictationTranscript(val transcript: String) : ChatEvent
    data object ConsumePendingTts : ChatEvent
    data object StopVoiceMode : ChatEvent
    data object ClearError : ChatEvent
}

class ChatViewModel(
    private val repository: MatrixRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val activeConvId = MutableStateFlow(UUID.randomUUID().toString())
    private val localMessagesFlow = MutableStateFlow<List<ChatMessageItem>>(emptyList())
    private val customProvidersFlow = MutableStateFlow<List<UserCustomProvider>>(emptyList())
    private val mutableUi = MutableStateFlow(ChatUiState())

    private var messageObserveJob: Job? = null
    private var generationJob: Job? = null
    private var pendingUserMsgForCancel: ChatMessageItem? = null

    val uiState: StateFlow<ChatUiState> = combine(
        mutableUi,
        localMessagesFlow,
        repository.observeLocalConversations(),
        repository.observeCustomProviders(),
        preferencesRepository.preferencesFlow
    ) { state, dbMsgs, convs, providers, prefs ->
        customProvidersFlow.value = providers
        val allModels = repository.buildAvailableModels(providers)
        state.copy(
            messages = dbMsgs,
            conversations = convs,
            availableModels = allModels,
            preferences = prefs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ChatUiState()
    )

    init {
        observeMessagesFor(activeConvId.value)
        viewModelScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            val initialThinking = if (prefs.highThinkingDefault) ThinkingMode.DEEP_THINKING else ThinkingMode.AUTO
            mutableUi.update {
                it.copy(
                    selectedModelId = prefs.defaultModelId,
                    thinkingMode = initialThinking,
                    isHighThinking = initialThinking == ThinkingMode.DEEP_THINKING,
                    systemPrompt = prefs.systemPrompt
                )
            }
        }
    }

    private fun observeMessagesFor(conversationId: String) {
        messageObserveJob?.cancel()
        messageObserveJob = viewModelScope.launch {
            repository.observeLocalMessages(conversationId).collect { list ->
                localMessagesFlow.value = list
            }
        }
    }

    fun onEvent(event: ChatEvent) {
        when (event) {
            is ChatEvent.UpdateInput -> mutableUi.update { it.copy(promptInput = event.text) }
            is ChatEvent.SelectModel -> {
                mutableUi.update {
                    it.copy(selectedModelId = event.modelId)
                }
                viewModelScope.launch {
                    preferencesRepository.setDefaultModelId(event.modelId)
                    val spec = uiState.value.availableModels.firstOrNull { it.id == event.modelId }
                    if (spec?.customConfigId != null) {
                        repository.selectProviderModel(spec.customConfigId, spec.rawModelId)
                    }
                }
            }
            is ChatEvent.ToggleCompareModel -> mutableUi.update { state ->
                val current = state.compareModelIds
                val next = if (event.modelId in current && current.size > 1) {
                    current - event.modelId
                } else if (event.modelId !in current && current.size < 3) {
                    current + event.modelId
                } else {
                    current
                }
                state.copy(compareModelIds = next)
            }
            is ChatEvent.ToggleMultiModelMode -> mutableUi.update {
                it.copy(isMultiModelMode = event.enabled, multiModelResults = emptyList())
            }
            is ChatEvent.ToggleTemporaryChat -> mutableUi.update {
                it.copy(
                    isTemporaryChat = event.enabled,
                    tempMessages = emptyList(),
                    errorMessage = null
                )
            }
            is ChatEvent.ToggleHighThinking -> {
                val targetMode = if (event.enabled) ThinkingMode.DEEP_THINKING else ThinkingMode.AUTO
                onEvent(ChatEvent.SelectThinkingMode(targetMode))
            }
            is ChatEvent.SelectThinkingMode -> {
                val currentConvId = activeConvId.value
                mutableUi.update {
                    it.copy(
                        thinkingMode = event.mode,
                        isHighThinking = event.mode == ThinkingMode.DEEP_THINKING
                    )
                }
                if (!uiState.value.isTemporaryChat) {
                    viewModelScope.launch {
                        repository.updateConversationThinkingMode(currentConvId, event.mode)
                    }
                }
            }
            is ChatEvent.ToggleWebSearch -> mutableUi.update {
                it.copy(isWebSearchEnabled = event.enabled)
            }
            is ChatEvent.UpdateSystemPrompt -> {
                mutableUi.update { it.copy(systemPrompt = event.prompt) }
                viewModelScope.launch { preferencesRepository.setSystemPrompt(event.prompt) }
            }
            is ChatEvent.UpdateHistorySearch -> mutableUi.update {
                it.copy(historySearchQuery = event.query)
            }
            ChatEvent.RefreshModels -> {
                if (mutableUi.value.isRefreshingModels) return
                viewModelScope.launch {
                    mutableUi.update { it.copy(isRefreshingModels = true) }
                    try {
                        repository.refreshAllEnabledProviders()
                    } finally {
                        mutableUi.update { it.copy(isRefreshingModels = false) }
                    }
                }
            }
            is ChatEvent.AttachImage -> mutableUi.update { it.copy(attachedImage = event.bitmap) }
            is ChatEvent.AttachDocument -> mutableUi.update {
                it.copy(
                    attachedDocName = event.name,
                    attachedDocText = event.text,
                    attachedPdfBytes = if (event.name == null) null else it.attachedPdfBytes
                )
            }
            is ChatEvent.AttachPdf -> mutableUi.update {
                it.copy(
                    attachedDocName = event.name,
                    attachedPdfBytes = event.bytes,
                    attachedDocText = if (event.bytes != null) null else it.attachedDocText
                )
            }
            ChatEvent.SendMessage -> submitPrompt(overridePrompt = null, speakResponse = false)
            ChatEvent.StopGeneration -> cancelOngoingGeneration()
            ChatEvent.RegenerateLast -> {
                val lastUser = uiState.value.displayedMessages.lastOrNull { it.role == MessageRole.USER }
                if (lastUser != null && !uiState.value.isGenerating) {
                    submitPrompt(overridePrompt = lastUser.content, speakResponse = false)
                }
            }
            ChatEvent.StartNewChat -> {
                generationJob?.cancel()
                pendingUserMsgForCancel = null
                val newId = UUID.randomUUID().toString()
                activeConvId.value = newId
                observeMessagesFor(newId)
                val defaultMode = if (uiState.value.preferences.highThinkingDefault) {
                    ThinkingMode.DEEP_THINKING
                } else {
                    ThinkingMode.AUTO
                }
                mutableUi.update {
                    it.copy(
                        activeConversationId = newId,
                        tempMessages = emptyList(),
                        thinkingMode = defaultMode,
                        isHighThinking = defaultMode == ThinkingMode.DEEP_THINKING,
                        streamingText = "",
                        isGenerating = false,
                        multiModelResults = emptyList(),
                        voiceChatStage = VoiceChatStage.IDLE,
                        pendingTtsText = null,
                        errorMessage = null,
                        attachedImage = null,
                        attachedDocName = null,
                        attachedDocText = null,
                        attachedPdfBytes = null,
                        isWebSearchEnabled = false
                    )
                }
            }
            is ChatEvent.OpenConversation -> {
                generationJob?.cancel()
                pendingUserMsgForCancel = null
                activeConvId.value = event.conversationId
                observeMessagesFor(event.conversationId)
                val savedMode = uiState.value.conversations
                    .firstOrNull { it.id == event.conversationId }
                    ?.thinkingMode ?: ThinkingMode.AUTO
                mutableUi.update {
                    it.copy(
                        activeConversationId = event.conversationId,
                        isTemporaryChat = false,
                        thinkingMode = savedMode,
                        isHighThinking = savedMode == ThinkingMode.DEEP_THINKING,
                        streamingText = "",
                        isGenerating = false,
                        voiceChatStage = VoiceChatStage.IDLE,
                        errorMessage = null
                    )
                }
            }
            is ChatEvent.DeleteConversation -> viewModelScope.launch {
                repository.deleteLocalConversation(event.conversationId)
                if (activeConvId.value == event.conversationId) {
                    onEvent(ChatEvent.StartNewChat)
                }
            }
            is ChatEvent.SetVoiceStage -> mutableUi.update {
                it.copy(voiceChatStage = event.stage)
            }
            is ChatEvent.SetDictating -> mutableUi.update {
                it.copy(isDictating = event.active)
            }
            is ChatEvent.SubmitVoiceTranscript -> {
                val clean = event.transcript.trim()
                if (clean.isEmpty()) {
                    mutableUi.update { it.copy(voiceChatStage = VoiceChatStage.IDLE) }
                } else {
                    submitPrompt(overridePrompt = clean, speakResponse = true)
                }
            }
            is ChatEvent.AppendDictationTranscript -> {
                val clean = event.transcript.trim()
                if (clean.isNotEmpty()) {
                    mutableUi.update { state ->
                        val merged = if (state.promptInput.isBlank()) clean else "${state.promptInput.trimEnd()} $clean"
                        state.copy(promptInput = merged, isDictating = false)
                    }
                } else {
                    mutableUi.update { it.copy(isDictating = false) }
                }
            }
            ChatEvent.ConsumePendingTts -> mutableUi.update {
                it.copy(pendingTtsText = null)
            }
            ChatEvent.StopVoiceMode -> mutableUi.update {
                it.copy(
                    voiceChatStage = VoiceChatStage.IDLE,
                    isDictating = false,
                    pendingTtsText = null
                )
            }
            ChatEvent.ClearError -> mutableUi.update { it.copy(errorMessage = null) }
        }
    }

    private fun cancelOngoingGeneration() {
        val job = generationJob
        generationJob = null
        job?.cancel()

        val stateSnapshot = uiState.value
        val partial = stateSnapshot.streamingText.trim()
        val pendingUser = pendingUserMsgForCancel
        pendingUserMsgForCancel = null

        mutableUi.update {
            it.copy(
                isGenerating = false,
                streamingText = "",
                voiceChatStage = if (it.voiceChatStage == VoiceChatStage.PROCESSING) {
                    VoiceChatStage.IDLE
                } else {
                    it.voiceChatStage
                },
                multiModelResults = it.multiModelResults.map { item ->
                    if (item.isLoading) item.copy(isLoading = false, error = "Stopped by user") else item
                }
            )
        }

        if (partial.isNotBlank() && pendingUser != null && !stateSnapshot.isMultiModelMode) {
            val stoppedMsg = ChatMessageItem(
                conversationId = stateSnapshot.activeConversationId,
                role = MessageRole.MODEL,
                content = "$partial\n\n_(Generation stopped)_",
                modelId = stateSnapshot.selectedModel.rawModelId,
                providerName = stateSnapshot.selectedModel.customProviderLabel
                    ?: stateSnapshot.selectedModel.providerType.displayName,
                isHighThinking = stateSnapshot.isHighThinking
            )
            if (stateSnapshot.isTemporaryChat) {
                mutableUi.update { it.copy(tempMessages = it.tempMessages + stoppedMsg) }
            } else {
                viewModelScope.launch {
                    val history = stateSnapshot.displayedMessages
                    val convTitle = history.firstOrNull { it.role == MessageRole.USER }?.content
                        ?.let { PromptLogic.buildChatTitle(it) }
                        ?: PromptLogic.buildChatTitle(pendingUser.content)
                    repository.saveLocalChatTurn(
                        conversationId = stateSnapshot.activeConversationId,
                        title = convTitle,
                        modelId = stoppedMsg.modelId,
                        providerName = stoppedMsg.providerName,
                        userMessage = pendingUser,
                        modelMessage = stoppedMsg,
                        totalMessageCount = history.size + 2,
                        thinkingMode = stateSnapshot.thinkingMode
                    )
                }
            }
        }
    }

    private fun submitPrompt(overridePrompt: String?, speakResponse: Boolean) {
        val currentState = uiState.value
        val typed = (overridePrompt ?: currentState.promptInput).trim()
        val prompt = when {
            typed.isNotEmpty() -> typed
            currentState.hasAnyAttachment -> "Analyze the attached content in detail."
            else -> return
        }
        if (currentState.isGenerating) return

        val snapshotImage = currentState.attachedImage
        val snapshotDocName = currentState.attachedDocName
        val snapshotDocText = currentState.attachedDocText
        val snapshotPdfBytes = currentState.attachedPdfBytes
        val useWebSearch = currentState.isWebSearchEnabled

        val attachmentLabel = listOfNotNull(
            if (snapshotImage != null) "Image" else null,
            snapshotDocName,
            if (useWebSearch) "Web Search" else null
        ).joinToString(" + ").ifBlank { null }

        val effectivePrompt = if (useWebSearch) {
            "[Web Research Context Requested — provide factual, structured, source-conscious answers with clear sections]\n$prompt"
        } else {
            prompt
        }

        val providerLabel = currentState.selectedModel.customProviderLabel
            ?: currentState.selectedModel.providerType.displayName

        val userMsg = ChatMessageItem(
            conversationId = currentState.activeConversationId,
            role = MessageRole.USER,
            content = prompt,
            modelId = currentState.selectedModel.rawModelId,
            providerName = providerLabel,
            isHighThinking = currentState.isHighThinking,
            attachmentSummary = attachmentLabel
        )
        pendingUserMsgForCancel = userMsg

        mutableUi.update {
            it.copy(
                promptInput = if (overridePrompt == null) "" else it.promptInput,
                isGenerating = true,
                streamingText = "",
                errorMessage = null,
                attachedImage = null,
                attachedDocName = null,
                attachedDocText = null,
                attachedPdfBytes = null,
                voiceChatStage = if (speakResponse) VoiceChatStage.PROCESSING else it.voiceChatStage,
                tempMessages = if (it.isTemporaryChat) it.tempMessages + userMsg else it.tempMessages
            )
        }

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            if (currentState.isMultiModelMode) {
                runMultiModelComparison(currentState, userMsg, effectivePrompt)
            } else {
                runSingleModelStream(
                    state = currentState,
                    userMsg = userMsg,
                    prompt = effectivePrompt,
                    image = snapshotImage,
                    docText = snapshotDocText,
                    pdfBytes = snapshotPdfBytes,
                    speakResponse = speakResponse
                )
            }
        }
    }

    private suspend fun runSingleModelStream(
        state: ChatUiState,
        userMsg: ChatMessageItem,
        prompt: String,
        image: Bitmap?,
        docText: String?,
        pdfBytes: ByteArray?,
        speakResponse: Boolean
    ) {
        val startedAt = System.currentTimeMillis()
        val modelSpec = state.selectedModel
        val providerLabel = modelSpec.customProviderLabel ?: modelSpec.providerType.displayName
        val customCfg = customProvidersFlow.value.firstOrNull { it.id == modelSpec.customConfigId }
        val history = state.displayedMessages

        try {
            var finalText = ""
            var finalModelUsed = modelSpec.rawModelId
            repository.streamRoutedChat(
                modelSpec = modelSpec,
                customProvider = customCfg,
                highThinking = state.isHighThinking,
                systemPrompt = state.systemPrompt,
                history = history,
                userPrompt = prompt,
                attachedImage = image,
                attachedDocText = docText,
                attachedPdfBytes = pdfBytes,
                thinkingMode = state.thinkingMode
            ).collect { event ->
                when (event) {
                    is StreamChunkEvent.Delta -> {
                        mutableUi.update { it.copy(streamingText = event.accumulatedText) }
                    }
                    is StreamChunkEvent.Completed -> {
                        finalText = event.fullText
                        finalModelUsed = event.modelUsed
                    }
                }
            }

            val usedHighReasoning = state.thinkingMode == ThinkingMode.DEEP_THINKING ||
                (state.thinkingMode == ThinkingMode.THINKING && state.thinkingSupport.isNativelySupported)

            val modelMsg = ChatMessageItem(
                conversationId = state.activeConversationId,
                role = MessageRole.MODEL,
                content = finalText,
                modelId = finalModelUsed,
                providerName = providerLabel,
                isHighThinking = usedHighReasoning
            )

            pendingUserMsgForCancel = null

            if (state.isTemporaryChat) {
                mutableUi.update {
                    it.copy(
                        tempMessages = it.tempMessages + modelMsg,
                        isGenerating = false,
                        streamingText = "",
                        voiceChatStage = if (speakResponse) VoiceChatStage.SPEAKING else it.voiceChatStage,
                        pendingTtsText = if (speakResponse) finalText else it.pendingTtsText,
                        pendingTtsEventId = if (speakResponse) System.currentTimeMillis() else it.pendingTtsEventId
                    )
                }
            } else {
                val allAfter = history + userMsg + modelMsg
                val convTitle = history.firstOrNull { it.role == MessageRole.USER }?.content
                    ?.let { PromptLogic.buildChatTitle(it) }
                    ?: PromptLogic.buildChatTitle(userMsg.content)
                repository.saveLocalChatTurn(
                    conversationId = state.activeConversationId,
                    title = convTitle,
                    modelId = finalModelUsed,
                    providerName = providerLabel,
                    userMessage = userMsg,
                    modelMessage = modelMsg,
                    totalMessageCount = allAfter.size,
                    thinkingMode = state.thinkingMode
                )
                mutableUi.update {
                    it.copy(
                        isGenerating = false,
                        streamingText = "",
                        voiceChatStage = if (speakResponse) VoiceChatStage.SPEAKING else it.voiceChatStage,
                        pendingTtsText = if (speakResponse) finalText else it.pendingTtsText,
                        pendingTtsEventId = if (speakResponse) System.currentTimeMillis() else it.pendingTtsEventId
                    )
                }
            }

            repository.logAiUsage(
                module = if (speakResponse) "VOICE_CHAT" else "CHAT",
                provider = providerLabel,
                model = finalModelUsed,
                promptText = prompt,
                outputText = finalText,
                success = true,
                latencyMs = System.currentTimeMillis() - startedAt
            )
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                mutableUi.update { it.copy(isGenerating = false, streamingText = "") }
            }
            throw e
        } catch (e: Exception) {
            pendingUserMsgForCancel = null
            MatrixLogger.e("ChatVM", "Chat stream failed", e)
            repository.logAiUsage(
                module = if (speakResponse) "VOICE_CHAT" else "CHAT",
                provider = providerLabel,
                model = modelSpec.rawModelId,
                promptText = prompt,
                outputText = "",
                success = false,
                latencyMs = System.currentTimeMillis() - startedAt
            )
            mutableUi.update {
                it.copy(
                    isGenerating = false,
                    streamingText = "",
                    voiceChatStage = if (speakResponse) VoiceChatStage.IDLE else it.voiceChatStage,
                    errorMessage = e.localizedMessage ?: "AI request failed. Please retry."
                )
            }
        }
    }

    private suspend fun runMultiModelComparison(
        state: ChatUiState,
        userMsg: ChatMessageItem,
        prompt: String
    ) {
        val targets = state.availableModels.filter {
            it.id in state.compareModelIds && !it.supportsImageGen
        }.ifEmpty { BuiltInModelCatalog.geminiModels.take(2) }

        mutableUi.update {
            it.copy(
                multiModelResults = targets.map { spec ->
                    MultiModelResponseItem(modelSpec = spec, isLoading = true)
                }
            )
        }

        val results = viewModelScope.let { scope ->
            targets.map { spec ->
                scope.async {
                    val t0 = System.currentTimeMillis()
                    val customCfg = customProvidersFlow.value.firstOrNull { it.id == spec.customConfigId }
                    val res = repository.executeSingleTurnForModel(
                        modelSpec = spec,
                        customProvider = customCfg,
                        highThinking = state.isHighThinking,
                        systemPrompt = state.systemPrompt,
                        prompt = prompt,
                        thinkingMode = state.thinkingMode
                    )
                    val latency = System.currentTimeMillis() - t0
                    res.fold(
                        onSuccess = { (txt, modelUsed) ->
                            repository.logAiUsage(
                                module = "COMPARE",
                                provider = spec.customProviderLabel ?: spec.providerType.displayName,
                                model = modelUsed,
                                promptText = prompt,
                                outputText = txt,
                                success = true,
                                latencyMs = latency
                            )
                            MultiModelResponseItem(
                                modelSpec = spec,
                                isLoading = false,
                                text = txt,
                                latencyMs = latency
                            )
                        },
                        onFailure = { err ->
                            MultiModelResponseItem(
                                modelSpec = spec,
                                isLoading = false,
                                error = err.localizedMessage ?: "Failed",
                                latencyMs = latency
                            )
                        }
                    )
                }
            }.awaitAll()
        }

        val combinedSummary = results.joinToString("\n\n---\n\n") { item ->
            val header = "### ${item.modelSpec.displayName} (${item.latencyMs}ms)"
            val body = item.error?.let { "Error: $it" } ?: item.text
            "$header\n$body"
        }

        val modelMsg = ChatMessageItem(
            conversationId = state.activeConversationId,
            role = MessageRole.MODEL,
            content = combinedSummary,
            modelId = "multi-model",
            providerName = "Multi-Provider Router",
            isHighThinking = state.isHighThinking
        )

        pendingUserMsgForCancel = null

        if (!state.isTemporaryChat) {
            val allAfter = state.displayedMessages + userMsg + modelMsg
            repository.saveLocalChatTurn(
                conversationId = state.activeConversationId,
                title = PromptLogic.buildChatTitle(userMsg.content),
                modelId = "multi-model",
                providerName = "Multi-Model",
                userMessage = userMsg,
                modelMessage = modelMsg,
                totalMessageCount = allAfter.size,
                thinkingMode = state.thinkingMode
            )
        }

        mutableUi.update {
            it.copy(
                isGenerating = false,
                multiModelResults = results,
                tempMessages = if (it.isTemporaryChat) it.tempMessages + modelMsg else it.tempMessages
            )
        }
    }

    fun buildExportText(): String {
        val msgs = uiState.value.displayedMessages
        return msgs.joinToString("\n\n") {
            val who = if (it.role == MessageRole.USER) "User" else "${it.providerName} (${it.modelId})"
            "[$who]\n${it.content}"
        }
    }

    companion object {
        fun provideFactory(
            repository: MatrixRepository,
            preferencesRepository: PreferencesRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { ChatViewModel(repository, preferencesRepository) }
        }
    }
}
