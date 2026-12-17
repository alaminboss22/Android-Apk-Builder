package com.example.ui.tools

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.MatrixLogger
import com.example.core.UiState
import com.example.data.local.AppPreferences
import com.example.data.local.PreferencesRepository
import com.example.data.remote.StreamChunkEvent
import com.example.data.repository.MatrixRepository
import com.example.domain.model.AiProviderType
import com.example.domain.model.BuiltInModelCatalog
import com.example.domain.model.ModelSpec
import com.example.domain.model.UserCustomProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ToolTab { WRITING, CODING, RESEARCH, DOCUMENT, EXPLORER }

data class ToolsUiState(
    val activeTab: ToolTab = ToolTab.WRITING,
    val writingPrompt: String = "",
    val writingFormat: String = "Article / Blog",
    val writingTone: String = "Professional",
    val writingModelId: String = "gemini-4-hydrogen",
    val writingResult: UiState<String> = UiState.Idle,
    val codingPrompt: String = "",
    val codingLanguage: String = "Kotlin",
    val codingTask: String = "Generate",
    val codingHighThinking: Boolean = true,
    val codingModelId: String = "gemini-4-carbon",
    val codingResult: UiState<String> = UiState.Idle,
    val researchTopic: String = "",
    val researchMode: String = "Topic Analysis",
    val researchHighThinking: Boolean = true,
    val researchModelId: String = "gemini-4-carbon",
    val researchResult: UiState<String> = UiState.Idle,
    val docName: String? = null,
    val docText: String = "",
    val docPdfBytes: ByteArray? = null,
    val docImage: Bitmap? = null,
    val docQuestion: String = "",
    val docModelId: String = "gemini-4-hydrogen",
    val docResult: UiState<String> = UiState.Idle,
    val explorerQuery: String = "",
    val selectedProviderFilter: AiProviderType? = null,
    val allModels: List<ModelSpec> = BuiltInModelCatalog.geminiModels,
    val customProviders: List<UserCustomProvider> = emptyList(),
    val providerSyncStatusMessage: String? = null,
    val busyProviderIds: Set<String> = emptySet(),
    val isRefreshingAll: Boolean = false,
    val preferences: AppPreferences = AppPreferences()
) {
    fun modelById(id: String): ModelSpec =
        allModels.firstOrNull { it.id == id } ?: BuiltInModelCatalog.geminiModels.first()
}

sealed interface ToolsEvent {
    data class SelectTab(val tab: ToolTab) : ToolsEvent
    data class UpdateWritingPrompt(val text: String) : ToolsEvent
    data class SelectWritingFormat(val format: String) : ToolsEvent
    data class SelectWritingTone(val tone: String) : ToolsEvent
    data class SelectWritingModel(val modelId: String) : ToolsEvent
    data object RunWritingAssistant : ToolsEvent

    data class UpdateCodingPrompt(val text: String) : ToolsEvent
    data class SelectCodingLanguage(val lang: String) : ToolsEvent
    data class SelectCodingTask(val task: String) : ToolsEvent
    data class ToggleCodingHighThinking(val enabled: Boolean) : ToolsEvent
    data class SelectCodingModel(val modelId: String) : ToolsEvent
    data object RunCodingAssistant : ToolsEvent

    data class UpdateResearchTopic(val text: String) : ToolsEvent
    data class SelectResearchMode(val mode: String) : ToolsEvent
    data class ToggleResearchHighThinking(val enabled: Boolean) : ToolsEvent
    data class SelectResearchModel(val modelId: String) : ToolsEvent
    data object RunResearchAssistant : ToolsEvent

    data class SetDocumentText(val name: String, val text: String) : ToolsEvent
    data class SetDocumentPdf(val name: String, val bytes: ByteArray) : ToolsEvent
    data class SetDocumentImage(val name: String, val bitmap: Bitmap) : ToolsEvent
    data class UpdateDocQuestion(val text: String) : ToolsEvent
    data class SelectDocModel(val modelId: String) : ToolsEvent
    data class RunDocumentAnalysis(val quickAction: String?) : ToolsEvent

    data class UpdateExplorerQuery(val query: String) : ToolsEvent
    data class FilterProvider(val type: AiProviderType?) : ToolsEvent
    data class ToggleFavoriteModel(val modelId: String) : ToolsEvent

    data class SaveAndDetectProvider(
        val id: String?,
        val name: String,
        val type: AiProviderType,
        val baseUrl: String,
        val apiKey: String,
        val enabled: Boolean
    ) : ToolsEvent

    data class RefreshProviderModels(val providerId: String) : ToolsEvent
    data object RefreshAllProviders : ToolsEvent
    data class SelectProviderModel(val providerId: String, val modelId: String) : ToolsEvent
    data class ToggleCustomProvider(val provider: UserCustomProvider) : ToolsEvent
    data class DeleteCustomProvider(val id: String) : ToolsEvent
    data object ClearProviderStatusMessage : ToolsEvent
}

class ToolsViewModel(
    private val repository: MatrixRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val customProvidersFlow = MutableStateFlow<List<UserCustomProvider>>(emptyList())
    private val mutableUi = MutableStateFlow(ToolsUiState())

    val uiState: StateFlow<ToolsUiState> = combine(
        mutableUi,
        repository.observeCustomProviders(),
        preferencesRepository.preferencesFlow
    ) { state, customProviders, prefs ->
        customProvidersFlow.value = customProviders
        state.copy(
            customProviders = customProviders,
            allModels = repository.buildAvailableModels(customProviders),
            preferences = prefs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ToolsUiState()
    )

    fun onEvent(event: ToolsEvent) {
        when (event) {
            is ToolsEvent.SelectTab -> mutableUi.update { it.copy(activeTab = event.tab) }
            is ToolsEvent.UpdateWritingPrompt -> mutableUi.update { it.copy(writingPrompt = event.text) }
            is ToolsEvent.SelectWritingFormat -> mutableUi.update { it.copy(writingFormat = event.format) }
            is ToolsEvent.SelectWritingTone -> mutableUi.update { it.copy(writingTone = event.tone) }
            is ToolsEvent.SelectWritingModel -> mutableUi.update { it.copy(writingModelId = event.modelId) }
            ToolsEvent.RunWritingAssistant -> runWriting()

            is ToolsEvent.UpdateCodingPrompt -> mutableUi.update { it.copy(codingPrompt = event.text) }
            is ToolsEvent.SelectCodingLanguage -> mutableUi.update { it.copy(codingLanguage = event.lang) }
            is ToolsEvent.SelectCodingTask -> mutableUi.update { it.copy(codingTask = event.task) }
            is ToolsEvent.ToggleCodingHighThinking -> mutableUi.update {
                it.copy(
                    codingHighThinking = event.enabled,
                    codingModelId = if (event.enabled) "gemini-4-carbon" else "gemini-4-hydrogen"
                )
            }
            is ToolsEvent.SelectCodingModel -> mutableUi.update { it.copy(codingModelId = event.modelId) }
            ToolsEvent.RunCodingAssistant -> runCoding()

            is ToolsEvent.UpdateResearchTopic -> mutableUi.update { it.copy(researchTopic = event.text) }
            is ToolsEvent.SelectResearchMode -> mutableUi.update { it.copy(researchMode = event.mode) }
            is ToolsEvent.ToggleResearchHighThinking -> mutableUi.update {
                it.copy(
                    researchHighThinking = event.enabled,
                    researchModelId = if (event.enabled) "gemini-4-carbon" else "gemini-4-hydrogen"
                )
            }
            is ToolsEvent.SelectResearchModel -> mutableUi.update { it.copy(researchModelId = event.modelId) }
            ToolsEvent.RunResearchAssistant -> runResearch()

            is ToolsEvent.SetDocumentText -> mutableUi.update {
                it.copy(docName = event.name, docText = event.text, docPdfBytes = null, docImage = null)
            }
            is ToolsEvent.SetDocumentPdf -> mutableUi.update {
                it.copy(docName = event.name, docText = "", docPdfBytes = event.bytes, docImage = null)
            }
            is ToolsEvent.SetDocumentImage -> mutableUi.update {
                it.copy(docName = event.name, docText = "", docPdfBytes = null, docImage = event.bitmap)
            }
            is ToolsEvent.UpdateDocQuestion -> mutableUi.update { it.copy(docQuestion = event.text) }
            is ToolsEvent.SelectDocModel -> mutableUi.update { it.copy(docModelId = event.modelId) }
            is ToolsEvent.RunDocumentAnalysis -> runDocumentAnalysis(event.quickAction)

            is ToolsEvent.UpdateExplorerQuery -> mutableUi.update { it.copy(explorerQuery = event.query) }
            is ToolsEvent.FilterProvider -> mutableUi.update { it.copy(selectedProviderFilter = event.type) }
            is ToolsEvent.ToggleFavoriteModel -> viewModelScope.launch {
                preferencesRepository.toggleFavoriteModel(event.modelId)
            }
            is ToolsEvent.SaveAndDetectProvider -> saveAndDetectProvider(event)
            is ToolsEvent.RefreshProviderModels -> refreshProviderModels(event.providerId)
            ToolsEvent.RefreshAllProviders -> refreshAllProviders()
            is ToolsEvent.SelectProviderModel -> viewModelScope.launch {
                repository.selectProviderModel(event.providerId, event.modelId)
                mutableUi.update {
                    it.copy(providerSyncStatusMessage = "Selected model: ${event.modelId}")
                }
            }
            is ToolsEvent.ToggleCustomProvider -> viewModelScope.launch {
                repository.upsertCustomProvider(event.provider.copy(enabled = !event.provider.enabled))
            }
            is ToolsEvent.DeleteCustomProvider -> viewModelScope.launch {
                repository.deleteCustomProvider(event.id)
            }
            ToolsEvent.ClearProviderStatusMessage -> mutableUi.update {
                it.copy(providerSyncStatusMessage = null)
            }
        }
    }

    private fun saveAndDetectProvider(event: ToolsEvent.SaveAndDetectProvider) {
        viewModelScope.launch {
            mutableUi.update { it.copy(isRefreshingAll = true) }
            val res = repository.saveAndAutoDetectProvider(
                id = event.id,
                providerName = event.name,
                providerType = event.type,
                baseUrl = event.baseUrl,
                apiKey = event.apiKey,
                enabled = event.enabled
            )
            mutableUi.update { state ->
                val msg = res.fold(
                    onSuccess = { p ->
                        "${p.providerName}: ${p.detectedModels.size} models detected"
                    },
                    onFailure = { err ->
                        "Model detection error: ${err.localizedMessage ?: "Failed"}"
                    }
                )
                state.copy(isRefreshingAll = false, providerSyncStatusMessage = msg)
            }
        }
    }

    private fun refreshProviderModels(providerId: String) {
        viewModelScope.launch {
            mutableUi.update { it.copy(busyProviderIds = it.busyProviderIds + providerId) }
            val res = repository.refreshProviderModels(providerId)
            mutableUi.update { state ->
                val msg = res.fold(
                    onSuccess = { p ->
                        "${p.providerName}: ${p.detectedModels.size} models updated"
                    },
                    onFailure = { err ->
                        "Refresh failed: ${err.localizedMessage ?: "Connection error"}"
                    }
                )
                state.copy(
                    busyProviderIds = state.busyProviderIds - providerId,
                    providerSyncStatusMessage = msg
                )
            }
        }
    }

    private fun refreshAllProviders() {
        viewModelScope.launch {
            mutableUi.update { it.copy(isRefreshingAll = true) }
            val count = repository.refreshAllEnabledProviders()
            mutableUi.update {
                it.copy(
                    isRefreshingAll = false,
                    providerSyncStatusMessage = "Refreshed $count active provider(s)"
                )
            }
        }
    }

    private fun runWriting() {
        val current = uiState.value
        val input = current.writingPrompt.trim()
        if (input.isEmpty() || current.writingResult is UiState.Loading) return

        val spec = current.modelById(current.writingModelId)
        val customCfg = customProvidersFlow.value.firstOrNull { it.id == spec.customConfigId }
        val isBn = current.preferences.language.name == "BANGLA"
        val prompt = if (isBn) {
            "ফরম্যাট: ${current.writingFormat}\nটোন: ${current.writingTone}\nনিচের বিষয়ের ওপর উচ্চমানের, স্পষ্ট ও পেশাদার লেখা তৈরি করো:\n$input"
        } else {
            "Format: ${current.writingFormat}\nTone: ${current.writingTone}\nWrite polished, engaging, well-structured content for:\n$input"
        }

        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            mutableUi.update { it.copy(writingResult = UiState.Loading) }
            try {
                var out = ""
                var usedModel = spec.rawModelId
                repository.streamToolWithModel(
                    modelSpec = spec,
                    customProvider = customCfg,
                    prompt = prompt
                ).collect { ev ->
                    when (ev) {
                        is StreamChunkEvent.Delta -> mutableUi.update { it.copy(writingResult = UiState.Success(ev.accumulatedText)) }
                        is StreamChunkEvent.Completed -> {
                            out = ev.fullText
                            usedModel = ev.modelUsed
                            mutableUi.update { it.copy(writingResult = UiState.Success(ev.fullText)) }
                        }
                    }
                }
                repository.logAiUsage(
                    module = "WRITING",
                    provider = spec.customProviderLabel ?: spec.providerType.displayName,
                    model = usedModel,
                    promptText = prompt,
                    outputText = out,
                    success = true,
                    latencyMs = System.currentTimeMillis() - t0
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                MatrixLogger.e("ToolsVM", "Writing assistant failed", e)
                mutableUi.update { it.copy(writingResult = UiState.Error(e.localizedMessage ?: "Writing failed")) }
            }
        }
    }

    private fun runCoding() {
        val current = uiState.value
        val input = current.codingPrompt.trim()
        if (input.isEmpty() || current.codingResult is UiState.Loading) return

        val spec = current.modelById(current.codingModelId)
        val customCfg = customProvidersFlow.value.firstOrNull { it.id == spec.customConfigId }
        val prompt = """
            Language: ${current.codingLanguage}
            Task: ${current.codingTask}
            Respond clearly with clean, production-grade code inside fenced markdown blocks and concise explanation.
            Input:
            $input
        """.trimIndent()

        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            mutableUi.update { it.copy(codingResult = UiState.Loading) }
            try {
                var out = ""
                var usedModel = spec.rawModelId
                repository.streamToolWithModel(
                    modelSpec = spec,
                    customProvider = customCfg,
                    prompt = prompt,
                    highThinking = current.codingHighThinking && spec.providerType.isBuiltInGemini
                ).collect { ev ->
                    when (ev) {
                        is StreamChunkEvent.Delta -> mutableUi.update { it.copy(codingResult = UiState.Success(ev.accumulatedText)) }
                        is StreamChunkEvent.Completed -> {
                            out = ev.fullText
                            usedModel = ev.modelUsed
                            mutableUi.update { it.copy(codingResult = UiState.Success(ev.fullText)) }
                        }
                    }
                }
                repository.logAiUsage(
                    module = "CODING",
                    provider = spec.customProviderLabel ?: spec.providerType.displayName,
                    model = usedModel,
                    promptText = prompt,
                    outputText = out,
                    success = true,
                    latencyMs = System.currentTimeMillis() - t0
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                MatrixLogger.e("ToolsVM", "Coding assistant failed", e)
                mutableUi.update { it.copy(codingResult = UiState.Error(e.localizedMessage ?: "Coding task failed")) }
            }
        }
    }

    private fun runResearch() {
        val current = uiState.value
        val topic = current.researchTopic.trim()
        if (topic.isEmpty() || current.researchResult is UiState.Loading) return

        val spec = current.modelById(current.researchModelId)
        val customCfg = customProvidersFlow.value.firstOrNull { it.id == spec.customConfigId }
        val prompt = """
            Research Mode: ${current.researchMode}
            Topic: $topic
            Provide structured academic/technical research findings, key themes, methodology ideas, and actionable summary.
        """.trimIndent()

        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            mutableUi.update { it.copy(researchResult = UiState.Loading) }
            try {
                var out = ""
                var usedModel = spec.rawModelId
                repository.streamToolWithModel(
                    modelSpec = spec,
                    customProvider = customCfg,
                    prompt = prompt,
                    highThinking = current.researchHighThinking && spec.providerType.isBuiltInGemini
                ).collect { ev ->
                    when (ev) {
                        is StreamChunkEvent.Delta -> mutableUi.update { it.copy(researchResult = UiState.Success(ev.accumulatedText)) }
                        is StreamChunkEvent.Completed -> {
                            out = ev.fullText
                            usedModel = ev.modelUsed
                            mutableUi.update { it.copy(researchResult = UiState.Success(ev.fullText)) }
                        }
                    }
                }
                repository.logAiUsage(
                    module = "RESEARCH",
                    provider = spec.customProviderLabel ?: spec.providerType.displayName,
                    model = usedModel,
                    promptText = prompt,
                    outputText = out,
                    success = true,
                    latencyMs = System.currentTimeMillis() - t0
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                MatrixLogger.e("ToolsVM", "Research assistant failed", e)
                mutableUi.update { it.copy(researchResult = UiState.Error(e.localizedMessage ?: "Research failed")) }
            }
        }
    }

    private fun runDocumentAnalysis(quickAction: String?) {
        val current = uiState.value
        val question = (quickAction ?: current.docQuestion).trim()
        val hasContent = current.docText.isNotBlank() || current.docPdfBytes != null || current.docImage != null
        if (!hasContent && question.isBlank()) return
        if (current.docResult is UiState.Loading) return

        val spec = current.modelById(current.docModelId)
        val customCfg = customProvidersFlow.value.firstOrNull { it.id == spec.customConfigId }
        val prompt = buildString {
            append(if (question.isNotBlank()) question else "Summarize this document and extract key points.")
            if (current.docText.isNotBlank()) {
                append("\n\nDocument Content:\n")
                append(current.docText.take(18_000))
            }
        }

        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            mutableUi.update { it.copy(docResult = UiState.Loading) }
            try {
                var out = ""
                var usedModel = spec.rawModelId
                repository.streamToolWithModel(
                    modelSpec = spec,
                    customProvider = customCfg,
                    prompt = prompt,
                    image = current.docImage,
                    pdfBytes = current.docPdfBytes
                ).collect { ev ->
                    when (ev) {
                        is StreamChunkEvent.Delta -> mutableUi.update { it.copy(docResult = UiState.Success(ev.accumulatedText)) }
                        is StreamChunkEvent.Completed -> {
                            out = ev.fullText
                            usedModel = ev.modelUsed
                            mutableUi.update { it.copy(docResult = UiState.Success(ev.fullText)) }
                        }
                    }
                }
                repository.logAiUsage(
                    module = "DOCUMENT",
                    provider = spec.customProviderLabel ?: spec.providerType.displayName,
                    model = usedModel,
                    promptText = prompt,
                    outputText = out,
                    success = true,
                    latencyMs = System.currentTimeMillis() - t0
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                MatrixLogger.e("ToolsVM", "Document analysis failed", e)
                mutableUi.update { it.copy(docResult = UiState.Error(e.localizedMessage ?: "Document analysis failed")) }
            }
        }
    }

    companion object {
        fun provideFactory(
            repository: MatrixRepository,
            preferencesRepository: PreferencesRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { ToolsViewModel(repository, preferencesRepository) }
        }
    }
}
