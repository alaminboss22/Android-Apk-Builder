package com.example.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.model.ChatMessageItem
import com.example.domain.model.MessageRole
import com.example.domain.model.ThinkingMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.util.concurrent.TimeoutException

private const val AI_TAG = "GeminiAiRouter"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val CARBON_HIGH_TIMEOUT_MS = 55_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

sealed interface StreamChunkEvent {
    data class Delta(val accumulatedText: String) : StreamChunkEvent
    data class Completed(val fullText: String, val modelUsed: String) : StreamChunkEvent
}

class GeminiAiRouter {

    private fun buildTextModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        systemInstruction: String? = null,
        omitMaxOutputTokens: Boolean = true
    ): GenerativeModel {
        val sysContent = systemInstruction?.takeIf { it.isNotBlank() }?.let {
            content("system") { text(it) }
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                if (!omitMaxOutputTokens) {
                    maxOutputTokens = 4096
                }
                thinkingConfig = thinkingConfig {
                    this.thinkingLevel = thinkingLevel
                }
            },
            systemInstruction = sysContent
        )
    }

    private val defaultFallbackModel by lazy {
        buildTextModel(
            modelName = "gemini-3.5-flash-lite",
            thinkingLevel = ThinkingLevel.MINIMAL,
            systemInstruction = null
        )
    }

    private fun isNonTransientException(e: Throwable): Boolean {
        val combined = generateSequence(e) { it.cause }
            .take(6)
            .joinToString(" | ") { it.message.orEmpty().lowercase() }
        return "app check" in combined ||
            "appcheck" in combined ||
            "invalid_argument" in combined ||
            "permission_denied" in combined ||
            NON_TRANSIENT_HTTP_REGEX.containsMatchIn(combined)
    }

    private fun isTransientAiFailure(e: Exception, primaryModelName: String): Boolean {
        if (isNonTransientException(e)) return false
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        if (e is UnknownException) {
            val causeChain = generateSequence<Throwable>(e) { it.cause }.take(6).toList()
            val hasTransportCause = causeChain.any { it is IOException || it is TimeoutException }
            val hasTransientText = causeChain.any { t ->
                val msg = t.message.orEmpty().lowercase()
                TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
            }
            val isExperimentalModel =
                primaryModelName != "gemini-4-hydrogen" && primaryModelName != "gemini-3.5-flash-lite"
            Log.w(
                AI_TAG,
                "UnknownException on $primaryModelName (transport=$hasTransportCause, transient=$hasTransientText, cause=${e.cause})",
                e
            )
            return hasTransportCause || hasTransientText || isExperimentalModel
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        primaryModelName: String,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        block: suspend (GenerativeModel, Boolean) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary, false) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model ($primaryModelName) timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e, primaryModelName)) throw e
            Log.w(AI_TAG, "Primary model ($primaryModelName) hit recoverable error; falling back to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, true) }
    }

    private fun resolveGeminiModelAndLevel(
        modelId: String,
        highThinking: Boolean,
        thinkingMode: ThinkingMode?
    ): Pair<String, ThinkingLevel> {
        return when (thinkingMode) {
            ThinkingMode.FAST -> modelId to ThinkingLevel.MINIMAL
            ThinkingMode.THINKING -> modelId to ThinkingLevel.MEDIUM
            ThinkingMode.DEEP_THINKING -> "gemini-4-carbon" to ThinkingLevel.HIGH
            ThinkingMode.AUTO -> {
                val level = when (modelId) {
                    "gemini-4-carbon" -> ThinkingLevel.HIGH
                    "gemini-3.5-flash-lite" -> ThinkingLevel.MINIMAL
                    else -> ThinkingLevel.LOW
                }
                modelId to level
            }
            null -> {
                val effective = if (highThinking) "gemini-4-carbon" else modelId
                val level = when (effective) {
                    "gemini-4-carbon" -> ThinkingLevel.HIGH
                    "gemini-3.5-flash-lite" -> ThinkingLevel.MINIMAL
                    else -> ThinkingLevel.LOW
                }
                effective to level
            }
        }
    }

    fun streamChat(
        modelId: String,
        highThinking: Boolean,
        systemPrompt: String,
        history: List<ChatMessageItem>,
        userPrompt: String,
        attachedImage: Bitmap? = null,
        attachedDocText: String? = null,
        attachedPdfBytes: ByteArray? = null,
        thinkingMode: ThinkingMode? = null
    ): Flow<StreamChunkEvent> = flow {
        val (effectiveModel, primaryLevel) = resolveGeminiModelAndLevel(modelId, highThinking, thinkingMode)
        // High thinking on gemini-4-carbon MUST NOT set maxOutputTokens
        val primaryModel = buildTextModel(
            modelName = effectiveModel,
            thinkingLevel = primaryLevel,
            systemInstruction = systemPrompt,
            omitMaxOutputTokens = true
        )
        val fallbackModel = buildTextModel(
            modelName = "gemini-3.5-flash-lite",
            thinkingLevel = ThinkingLevel.MINIMAL,
            systemInstruction = systemPrompt,
            omitMaxOutputTokens = true
        )

        val chatHistory: List<Content> = history
            .filter { it.role != MessageRole.SYSTEM && it.content.isNotBlank() }
            .takeLast(14)
            .map { item ->
                content(if (item.role == MessageRole.USER) "user" else "model") {
                    text(item.content)
                }
            }

        val combinedPrompt = buildString {
            if (!attachedDocText.isNullOrBlank()) {
                append("Attached document content:\n")
                append(attachedDocText.take(18_000))
                append("\n\nUser request:\n")
            }
            append(userPrompt)
        }

        val userContent = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            if (attachedPdfBytes != null) {
                inlineData(attachedPdfBytes, "application/pdf")
            }
            text(combinedPrompt)
        }

        var usedFallback = false
        val timeoutBudget = if (effectiveModel == "gemini-4-carbon" && primaryLevel == ThinkingLevel.HIGH) {
            CARBON_HIGH_TIMEOUT_MS
        } else {
            PRIMARY_TIMEOUT_MS
        }

        val finalText = runWithFallback(
            primary = primaryModel,
            primaryModelName = effectiveModel,
            fallback = fallbackModel,
            primaryTimeoutMs = timeoutBudget
        ) { model, isFallback ->
            usedFallback = isFallback
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(StreamChunkEvent.Delta(buffer.toString()))
                }
            }
            buffer.toString()
        }

        if (finalText.isBlank()) {
            throw IllegalStateException("Model returned an empty response.")
        }
        val finalModelName = if (usedFallback) "gemini-3.5-flash-lite" else effectiveModel
        emit(StreamChunkEvent.Completed(finalText, finalModelName))
    }

    fun streamSinglePrompt(
        prompt: String,
        modelId: String = "gemini-4-hydrogen",
        highThinking: Boolean = false,
        systemInstruction: String? = null,
        image: Bitmap? = null,
        pdfBytes: ByteArray? = null,
        thinkingMode: ThinkingMode? = null
    ): Flow<StreamChunkEvent> = flow {
        val (effectiveModel, level) = resolveGeminiModelAndLevel(modelId, highThinking, thinkingMode)
        val primary = buildTextModel(effectiveModel, level, systemInstruction, omitMaxOutputTokens = true)
        val fallback = buildTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstruction, omitMaxOutputTokens = true)

        val requestContent = content("user") {
            if (image != null) image(image)
            if (pdfBytes != null) inlineData(pdfBytes, "application/pdf")
            text(prompt)
        }

        var usedFallback = false
        val timeout = if (effectiveModel == "gemini-4-carbon") CARBON_HIGH_TIMEOUT_MS else PRIMARY_TIMEOUT_MS

        val fullText = runWithFallback(primary, effectiveModel, fallback, timeout) { model, isFb ->
            usedFallback = isFb
            val buffer = StringBuilder()
            val stream = if (image == null && pdfBytes == null) {
                model.generateContentStream(prompt)
            } else {
                model.generateContentStream(requestContent)
            }
            stream.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(StreamChunkEvent.Delta(buffer.toString()))
                }
            }
            buffer.toString()
        }

        if (fullText.isBlank()) {
            throw IllegalStateException("Model returned an empty response.")
        }
        emit(StreamChunkEvent.Completed(fullText, if (usedFallback) "gemini-3.5-flash-lite" else effectiveModel))
    }

    suspend fun generateSingleTurn(
        prompt: String,
        modelId: String = "gemini-4-hydrogen",
        highThinking: Boolean = false,
        systemInstruction: String? = null,
        thinkingMode: ThinkingMode? = null
    ): Pair<String, String> {
        val (effectiveModel, level) = resolveGeminiModelAndLevel(modelId, highThinking, thinkingMode)
        val primary = buildTextModel(effectiveModel, level, systemInstruction, omitMaxOutputTokens = true)
        val fallback = if (systemInstruction != null) {
            buildTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstruction, omitMaxOutputTokens = true)
        } else {
            defaultFallbackModel
        }

        var usedFallback = false
        val timeout = if (effectiveModel == "gemini-4-carbon" || level == ThinkingLevel.HIGH) {
            CARBON_HIGH_TIMEOUT_MS
        } else {
            PRIMARY_TIMEOUT_MS
        }
        val response = runWithFallback(primary, effectiveModel, fallback, timeout) { model, isFb ->
            usedFallback = isFb
            model.generateContent(prompt)
        }
        val text = response.text?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Model returned an empty response.")
        return text to (if (usedFallback) "gemini-3.5-flash-lite" else effectiveModel)
    }

    suspend fun generateImage(
        prompt: String,
        aspectRatioOption: String = "1:1"
    ): Bitmap {
        val aspectRatio = when (aspectRatioOption) {
            "16:9" -> AspectRatio.LANDSCAPE_16x9
            "9:16" -> AspectRatio.PORTRAIT_9x16
            "4:3" -> AspectRatio.LANDSCAPE_4x3
            "3:4" -> AspectRatio.PORTRAIT_3x4
            else -> AspectRatio.SQUARE_1x1
        }

        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(aspectRatio)
                .build()
        }

        val imageModel = Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config
        )

        return withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            val response = imageModel.generateContent(prompt)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException("No image was returned by Nano Banana 2.1.")
        }
    }
}
