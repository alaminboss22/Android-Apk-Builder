package com.example.ui.studios

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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
import com.example.domain.model.BuiltInModelCatalog
import com.example.domain.model.ModelSpec
import com.example.domain.model.UserCustomProvider
import com.google.firebase.ai.type.QuotaExceededException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream

enum class StudioTab { IMAGE, VIDEO, VOICE }

data class StudiosUiState(
    val activeTab: StudioTab = StudioTab.IMAGE,
    val allModels: List<ModelSpec> = BuiltInModelCatalog.geminiModels,
    val imagePrompt: String = "",
    val imageStyle: String = "Photorealistic",
    val imageAspectRatio: String = "1:1",
    val imageState: UiState<Bitmap> = UiState.Idle,
    val videoPrompt: String = "",
    val videoDurationSec: Int = 10,
    val videoAspectRatio: String = "16:9",
    val videoModelId: String = "gemini-4-hydrogen",
    val videoScriptState: UiState<String> = UiState.Idle,
    val videoKeyframe: Bitmap? = null,
    val voiceText: String = "",
    val voiceLanguageCode: String = "bn-BD",
    val voiceSpeechRate: Float = 1.0f,
    val voiceModelId: String = "gemini-3.5-flash-lite",
    val voiceAiState: UiState<String> = UiState.Idle,
    val preferences: AppPreferences = AppPreferences()
) {
    val selectedVideoModel: ModelSpec
        get() = allModels.firstOrNull { it.id == videoModelId } ?: BuiltInModelCatalog.geminiModels.first()

    val selectedVoiceModel: ModelSpec
        get() = allModels.firstOrNull { it.id == voiceModelId }
            ?: BuiltInModelCatalog.geminiModels.firstOrNull { it.id == "gemini-3.5-flash-lite" }
            ?: BuiltInModelCatalog.geminiModels.first()
}

sealed interface StudiosEvent {
    data class SelectTab(val tab: StudioTab) : StudiosEvent
    data class UpdateImagePrompt(val text: String) : StudiosEvent
    data class SelectImageStyle(val style: String) : StudiosEvent
    data class SelectImageAspectRatio(val ratio: String) : StudiosEvent
    data object GenerateImage : StudiosEvent
    data class UpdateVideoPrompt(val text: String) : StudiosEvent
    data class SelectVideoDuration(val seconds: Int) : StudiosEvent
    data class SelectVideoAspectRatio(val ratio: String) : StudiosEvent
    data class SelectVideoModel(val modelId: String) : StudiosEvent
    data object GenerateVideoStoryboard : StudiosEvent
    data class UpdateVoiceText(val text: String) : StudiosEvent
    data class SelectVoiceLanguage(val code: String) : StudiosEvent
    data class UpdateVoiceRate(val rate: Float) : StudiosEvent
    data class SelectVoiceModel(val modelId: String) : StudiosEvent
    data class PolishVoiceScript(val translateToEnglish: Boolean) : StudiosEvent
}

class StudiosViewModel(
    private val repository: MatrixRepository,
    preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val customProvidersFlow = MutableStateFlow<List<UserCustomProvider>>(emptyList())
    private val mutableUi = MutableStateFlow(StudiosUiState())

    val uiState: StateFlow<StudiosUiState> = combine(
        mutableUi,
        repository.observeCustomProviders(),
        preferencesRepository.preferencesFlow
    ) { state, providers, prefs ->
        customProvidersFlow.value = providers
        state.copy(
            allModels = repository.buildAvailableModels(providers),
            preferences = prefs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = StudiosUiState()
    )

    fun onEvent(event: StudiosEvent) {
        when (event) {
            is StudiosEvent.SelectTab -> mutableUi.update { it.copy(activeTab = event.tab) }
            is StudiosEvent.UpdateImagePrompt -> mutableUi.update { it.copy(imagePrompt = event.text) }
            is StudiosEvent.SelectImageStyle -> mutableUi.update { it.copy(imageStyle = event.style) }
            is StudiosEvent.SelectImageAspectRatio -> mutableUi.update { it.copy(imageAspectRatio = event.ratio) }
            StudiosEvent.GenerateImage -> generateImage()
            is StudiosEvent.UpdateVideoPrompt -> mutableUi.update { it.copy(videoPrompt = event.text) }
            is StudiosEvent.SelectVideoDuration -> mutableUi.update { it.copy(videoDurationSec = event.seconds) }
            is StudiosEvent.SelectVideoAspectRatio -> mutableUi.update { it.copy(videoAspectRatio = event.ratio) }
            is StudiosEvent.SelectVideoModel -> mutableUi.update { it.copy(videoModelId = event.modelId) }
            StudiosEvent.GenerateVideoStoryboard -> generateVideoStoryboard()
            is StudiosEvent.UpdateVoiceText -> mutableUi.update { it.copy(voiceText = event.text) }
            is StudiosEvent.SelectVoiceLanguage -> mutableUi.update { it.copy(voiceLanguageCode = event.code) }
            is StudiosEvent.UpdateVoiceRate -> mutableUi.update { it.copy(voiceSpeechRate = event.rate) }
            is StudiosEvent.SelectVoiceModel -> mutableUi.update { it.copy(voiceModelId = event.modelId) }
            is StudiosEvent.PolishVoiceScript -> polishVoiceScript(event.translateToEnglish)
        }
    }

    private fun generateImage() {
        val current = uiState.value
        val prompt = current.imagePrompt.trim()
        if (prompt.isEmpty() || current.imageState is UiState.Loading) return

        val styledPrompt = "$prompt, style: ${current.imageStyle}, high quality, crisp lighting"
        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            mutableUi.update { it.copy(imageState = UiState.Loading) }
            try {
                val bmp = repository.generateImage(styledPrompt, current.imageAspectRatio)
                mutableUi.update { it.copy(imageState = UiState.Success(bmp)) }
                repository.logAiUsage(
                    module = "IMAGE",
                    provider = "Google Gemini",
                    model = "gemini-nano-banana-2.1",
                    promptText = styledPrompt,
                    outputText = "bitmap:${bmp.width}x${bmp.height}",
                    success = true,
                    latencyMs = System.currentTimeMillis() - t0
                )
            } catch (e: TimeoutCancellationException) {
                mutableUi.update {
                    it.copy(imageState = UiState.Error("Image generation timed out after 60s. Please retry."))
                }
            } catch (e: QuotaExceededException) {
                mutableUi.update {
                    it.copy(imageState = UiState.Error("Image generation quota exceeded (Blaze plan required)."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                MatrixLogger.e("StudiosVM", "Image generation failed", e)
                mutableUi.update {
                    it.copy(imageState = UiState.Error(e.localizedMessage ?: "Image generation failed."))
                }
            }
        }
    }

    private fun generateVideoStoryboard() {
        val current = uiState.value
        val prompt = current.videoPrompt.trim()
        if (prompt.isEmpty() || current.videoScriptState is UiState.Loading) return

        val spec = current.selectedVideoModel
        val customCfg = customProvidersFlow.value.firstOrNull { it.id == spec.customConfigId }
        val isBn = current.preferences.language.name == "BANGLA"
        val storyboardPrompt = if (isBn) {
            "একটি ${current.videoDurationSec} সেকেন্ডের (${current.videoAspectRatio}) ভিডিওর জন্য বিস্তারিত শট-বাই-শট স্টোরিবোর্ড, ক্যামেরা অ্যাঙ্গেল, ভয়েসওভার ও ভিজ্যুয়াল বর্ণনা তৈরি করো। বিষয়: $prompt"
        } else {
            "Create a detailed ${current.videoDurationSec}s (${current.videoAspectRatio}) shot-by-shot video storyboard with camera directions, pacing, and narration for: $prompt"
        }

        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            mutableUi.update { it.copy(videoScriptState = UiState.Loading, videoKeyframe = null) }
            try {
                var finalScript = ""
                var modelUsed = spec.rawModelId
                repository.streamToolWithModel(
                    modelSpec = spec,
                    customProvider = customCfg,
                    prompt = storyboardPrompt
                ).collect { event ->
                    when (event) {
                        is StreamChunkEvent.Delta -> {
                            mutableUi.update { it.copy(videoScriptState = UiState.Success(event.accumulatedText)) }
                        }
                        is StreamChunkEvent.Completed -> {
                            finalScript = event.fullText
                            modelUsed = event.modelUsed
                            mutableUi.update { it.copy(videoScriptState = UiState.Success(event.fullText)) }
                        }
                    }
                }
                // Best-effort visual keyframe via Nano Banana 2.1
                try {
                    val keyframe = repository.generateImage(
                        prompt = "Cinematic movie storyboard keyframe for: $prompt",
                        aspectRatio = current.videoAspectRatio
                    )
                    mutableUi.update { it.copy(videoKeyframe = keyframe) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    MatrixLogger.w("StudiosVM", "Keyframe generation skipped/failed: ${e.message}")
                }
                repository.logAiUsage(
                    module = "VIDEO",
                    provider = spec.customProviderLabel ?: spec.providerType.displayName,
                    model = modelUsed,
                    promptText = storyboardPrompt,
                    outputText = finalScript,
                    success = true,
                    latencyMs = System.currentTimeMillis() - t0
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                MatrixLogger.e("StudiosVM", "Video storyboard failed (cause=${e.cause})", e)
                val detail = e.cause?.localizedMessage?.takeIf { it.isNotBlank() }
                val message = when {
                    detail != null && e.localizedMessage == "Something unexpected happened." ->
                        "${e.localizedMessage} ($detail)"
                    else -> e.localizedMessage ?: "Storyboard generation failed."
                }
                mutableUi.update {
                    it.copy(videoScriptState = UiState.Error(message))
                }
            }
        }
    }

    private fun polishVoiceScript(translateToEnglish: Boolean) {
        val current = uiState.value
        val text = current.voiceText.trim()
        if (text.isEmpty() || current.voiceAiState is UiState.Loading) return

        val spec = current.selectedVoiceModel
        val customCfg = customProvidersFlow.value.firstOrNull { it.id == spec.customConfigId }
        val prompt = if (translateToEnglish) {
            "Translate and refine this into natural spoken English narration:\n$text"
        } else {
            "এই লেখাটিকে স্বাভাবিক, স্পষ্ট ও শ্রুতিমধুর বাংলা ভয়েসওভার স্ক্রিপ্টে পরিমার্জন করো:\n$text"
        }

        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            mutableUi.update { it.copy(voiceAiState = UiState.Loading) }
            try {
                var result = ""
                var modelUsed = spec.rawModelId
                repository.streamToolWithModel(
                    modelSpec = spec,
                    customProvider = customCfg,
                    prompt = prompt
                ).collect { event ->
                    when (event) {
                        is StreamChunkEvent.Delta -> {
                            mutableUi.update { it.copy(voiceAiState = UiState.Success(event.accumulatedText)) }
                        }
                        is StreamChunkEvent.Completed -> {
                            result = event.fullText
                            modelUsed = event.modelUsed
                            mutableUi.update {
                                it.copy(
                                    voiceText = event.fullText,
                                    voiceAiState = UiState.Success(event.fullText)
                                )
                            }
                        }
                    }
                }
                repository.logAiUsage(
                    module = "VOICE",
                    provider = spec.customProviderLabel ?: spec.providerType.displayName,
                    model = modelUsed,
                    promptText = prompt,
                    outputText = result,
                    success = true,
                    latencyMs = System.currentTimeMillis() - t0
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableUi.update {
                    it.copy(voiceAiState = UiState.Error(e.localizedMessage ?: "Voice AI refinement failed."))
                }
            }
        }
    }

    suspend fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Result<String> = withContext(Dispatchers.IO) {
        try {
            val filename = "AIMatrix_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AIMatrix")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("Unable to create MediaStore entry"))
            val stream: OutputStream? = resolver.openOutputStream(uri)
            stream?.use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            } ?: return@withContext Result.failure(IllegalStateException("Unable to open output stream"))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            Result.success(filename)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        fun provideFactory(
            repository: MatrixRepository,
            preferencesRepository: PreferencesRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { StudiosViewModel(repository, preferencesRepository) }
        }
    }
}
