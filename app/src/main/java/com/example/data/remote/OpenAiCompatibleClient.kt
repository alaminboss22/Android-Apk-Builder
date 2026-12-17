package com.example.data.remote

import com.example.core.MatrixLogger
import com.example.domain.model.AiProviderType
import com.example.domain.model.ChatMessageItem
import com.example.domain.model.DetectedModelInfo
import com.example.domain.model.MessageRole
import com.example.domain.model.ModelDetectionParser
import com.example.domain.model.PromptLogic
import com.example.domain.model.ThinkingSupportResult
import com.example.domain.model.UserCustomProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class OpenAiCompatibleClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun fetchModels(
        providerType: AiProviderType,
        baseUrl: String,
        apiKey: String
    ): Result<List<DetectedModelInfo>> = withContext(Dispatchers.IO) {
        try {
            val normalized = PromptLogic.normalizeBaseUrl(baseUrl)
            if (normalized.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Invalid Base URL"))
            }
            if (apiKey.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("API Key is required to detect models"))
            }

            val modelsEndpoint = when {
                normalized.endsWith("/models") -> normalized
                normalized.endsWith("/chat/completions") -> normalized.removeSuffix("/chat/completions") + "/models"
                normalized.endsWith("/messages") -> normalized.removeSuffix("/messages") + "/models"
                else -> "$normalized/models"
            }

            val builder = Request.Builder()
                .url(modelsEndpoint)
                .get()
                .addHeader("Accept", "application/json")

            if (providerType == AiProviderType.CLAUDE) {
                builder.addHeader("x-api-key", apiKey.trim())
                builder.addHeader("anthropic-version", "2023-06-01")
            } else {
                builder.addHeader("Authorization", "Bearer ${apiKey.trim()}")
                if (providerType == AiProviderType.OPENROUTER) {
                    builder.addHeader("HTTP-Referer", "https://aimatrix.app")
                    builder.addHeader("X-Title", "AI MATRIX")
                }
            }

            client.newCall(builder.build()).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(extractErrorMessage(response.code, response.message, rawBody)))
                }
                val models = ModelDetectionParser.parseModelsResponse(providerType, rawBody)
                if (models.isEmpty()) {
                    Result.failure(IllegalStateException("Provider connected, but returned 0 models from $modelsEndpoint"))
                } else {
                    Result.success(models)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            MatrixLogger.e("OpenAiClient", "Model auto-detection failed", e)
            Result.failure(e)
        }
    }

    suspend fun testConnection(config: UserCustomProvider): Result<List<DetectedModelInfo>> =
        fetchModels(
            providerType = config.providerType,
            baseUrl = config.baseUrl,
            apiKey = config.apiKey
        )

    private suspend inline fun <T> withCancellableCall(
        call: Call,
        crossinline block: suspend (Call) -> T
    ): T {
        val handle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
            if (cause != null) {
                call.cancel()
            }
        }
        return try {
            currentCoroutineContext().ensureActive()
            block(call)
        } finally {
            handle?.dispose()
        }
    }

    fun streamChatCompletion(
        config: UserCustomProvider,
        modelIdOverride: String? = null,
        systemPrompt: String,
        history: List<ChatMessageItem>,
        userPrompt: String,
        thinkingSupport: ThinkingSupportResult? = null
    ): Flow<StreamChunkEvent> = flow {
        val targetModel = modelIdOverride?.takeIf { it.isNotBlank() } ?: config.modelName
        if (targetModel.isBlank()) {
            throw IllegalStateException("No model selected for ${config.providerName}. Refresh models first.")
        }

        if (config.providerType == AiProviderType.CLAUDE) {
            val text = executeAnthropicMessages(
                config = config,
                modelId = targetModel,
                systemPrompt = systemPrompt,
                history = history,
                userPrompt = userPrompt,
                thinkingSupport = thinkingSupport
            ).getOrThrow()
            emit(StreamChunkEvent.Completed(text, targetModel))
            return@flow
        }

        val baseUrl = PromptLogic.normalizeBaseUrl(config.baseUrl)
        if (baseUrl.isBlank()) throw IllegalArgumentException("Invalid Base URL")
        if (config.apiKey.isBlank()) throw IllegalArgumentException("API Key is missing for ${config.providerName}")

        val endpoint = if (baseUrl.endsWith("/chat/completions")) baseUrl else "$baseUrl/chat/completions"
        val messagesJson = buildOpenAiMessages(systemPrompt, history, userPrompt)
        val bodyJson = JSONObject().apply {
            put("model", targetModel)
            put("messages", messagesJson)
            put("temperature", 0.7)
            put("stream", true)
            if (thinkingSupport?.isNativelySupported == true &&
                thinkingSupport.apiReasoningEffort != null &&
                config.providerType != AiProviderType.DEEPSEEK
            ) {
                put("reasoning_effort", thinkingSupport.apiReasoningEffort)
            }
        }

        val builder = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer ${config.apiKey.trim()}")
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "text/event-stream")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))

        if (config.providerType == AiProviderType.OPENROUTER) {
            builder.addHeader("HTTP-Referer", "https://aimatrix.app")
            builder.addHeader("X-Title", "AI MATRIX")
        }

        val call = client.newCall(builder.build())
        withCancellableCall(call) { activeCall ->
            activeCall.execute().use { response ->
                if (!response.isSuccessful) {
                    val rawErr = response.body?.string().orEmpty()
                    throw IllegalStateException(extractErrorMessage(response.code, response.message, rawErr))
                }

                val contentType = response.header("Content-Type").orEmpty().lowercase()
                val body = response.body ?: throw IllegalStateException("Empty response body")

                if (!contentType.contains("text/event-stream")) {
                    val rawBody = body.string()
                    val text = parseUnaryOpenAiContent(rawBody)
                        ?: throw IllegalStateException("Provider returned an empty response.")
                    emit(StreamChunkEvent.Completed(text, targetModel))
                    return@withCancellableCall
                }

                val accumulated = StringBuilder()
                val source = body.source()
                while (!source.exhausted()) {
                    currentCoroutineContext().ensureActive()
                    val line = source.readUtf8Line() ?: break
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("data:")) continue
                    val payload = trimmed.removePrefix("data:").trim()
                    if (payload == "[DONE]") break
                    if (payload.isEmpty()) continue
                    try {
                        val obj = JSONObject(payload)
                        val choices = obj.optJSONArray("choices")
                        val first = choices?.optJSONObject(0)
                        val deltaObj = first?.optJSONObject("delta")
                        val deltaText = deltaObj?.optString("content").orEmpty()
                        if (deltaText.isNotEmpty()) {
                            accumulated.append(deltaText)
                            emit(StreamChunkEvent.Delta(accumulated.toString()))
                        } else {
                            val fallbackMsg = first?.optJSONObject("message")?.optString("content").orEmpty()
                            if (fallbackMsg.isNotEmpty() && accumulated.isEmpty()) {
                                accumulated.append(fallbackMsg)
                                emit(StreamChunkEvent.Delta(accumulated.toString()))
                            }
                        }
                    } catch (_: Exception) {
                        // Skip keep-alive / malformed SSE comments cleanly
                    }
                }
                val finalStr = accumulated.toString().trim()
                if (finalStr.isBlank()) {
                    throw IllegalStateException("Provider stream completed with empty output.")
                }
                emit(StreamChunkEvent.Completed(finalStr, targetModel))
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun chatCompletion(
        config: UserCustomProvider,
        modelIdOverride: String? = null,
        systemPrompt: String,
        history: List<ChatMessageItem>,
        userPrompt: String,
        thinkingSupport: ThinkingSupportResult? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val targetModel = modelIdOverride?.takeIf { it.isNotBlank() } ?: config.modelName
            if (targetModel.isBlank()) {
                return@withContext Result.failure(IllegalStateException("No model selected for ${config.providerName}"))
            }
            if (config.providerType == AiProviderType.CLAUDE) {
                return@withContext executeAnthropicMessages(
                    config = config,
                    modelId = targetModel,
                    systemPrompt = systemPrompt,
                    history = history,
                    userPrompt = userPrompt,
                    thinkingSupport = thinkingSupport
                )
            }

            val baseUrl = PromptLogic.normalizeBaseUrl(config.baseUrl)
            if (baseUrl.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Invalid Base URL"))
            }
            if (config.apiKey.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("API Key is missing for ${config.providerName}"))
            }

            val endpoint = if (baseUrl.endsWith("/chat/completions")) baseUrl else "$baseUrl/chat/completions"
            val messagesJson = buildOpenAiMessages(systemPrompt, history, userPrompt)
            val bodyJson = JSONObject().apply {
                put("model", targetModel)
                put("messages", messagesJson)
                put("temperature", 0.7)
                if (thinkingSupport?.isNativelySupported == true &&
                    thinkingSupport.apiReasoningEffort != null &&
                    config.providerType != AiProviderType.DEEPSEEK
                ) {
                    put("reasoning_effort", thinkingSupport.apiReasoningEffort)
                }
            }

            val builder = Request.Builder()
                .url(endpoint)
                .addHeader("Authorization", "Bearer ${config.apiKey.trim()}")
                .addHeader("Content-Type", "application/json")
                .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))

            if (config.providerType == AiProviderType.OPENROUTER) {
                builder.addHeader("HTTP-Referer", "https://aimatrix.app")
                builder.addHeader("X-Title", "AI MATRIX")
            }

            val call = client.newCall(builder.build())
            withCancellableCall(call) { activeCall ->
                activeCall.execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withCancellableCall Result.failure(
                            IllegalStateException(extractErrorMessage(response.code, response.message, rawBody))
                        )
                    }
                    val content = parseUnaryOpenAiContent(rawBody)
                    if (content.isNullOrBlank()) {
                        Result.failure(IllegalStateException("Provider returned an empty response."))
                    } else {
                        Result.success(content.trim())
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            MatrixLogger.e("OpenAiClient", "Custom provider call failed", e)
            Result.failure(e)
        }
    }

    private suspend fun executeAnthropicMessages(
        config: UserCustomProvider,
        modelId: String,
        systemPrompt: String,
        history: List<ChatMessageItem>,
        userPrompt: String,
        thinkingSupport: ThinkingSupportResult? = null
    ): Result<String> {
        val baseUrl = PromptLogic.normalizeBaseUrl(config.baseUrl)
        if (baseUrl.isBlank()) return Result.failure(IllegalArgumentException("Invalid Base URL"))
        if (config.apiKey.isBlank()) return Result.failure(IllegalArgumentException("API Key is missing"))

        val endpoint = if (baseUrl.endsWith("/messages")) baseUrl else "$baseUrl/messages"
        val msgs = JSONArray().apply {
            history.takeLast(12).filter { it.role != MessageRole.SYSTEM }.forEach { m ->
                put(JSONObject().apply {
                    put("role", if (m.role == MessageRole.USER) "user" else "assistant")
                    put("content", m.content)
                })
            }
            put(JSONObject().apply {
                put("role", "user")
                put("content", userPrompt)
            })
        }

        val thinkingBudget = thinkingSupport
            ?.takeIf { it.isNativelySupported }
            ?.anthropicThinkingBudget

        val bodyJson = JSONObject().apply {
            put("model", modelId)
            put("max_tokens", if (thinkingBudget != null) (thinkingBudget + 4096).coerceAtLeast(8192) else 4096)
            if (systemPrompt.isNotBlank()) put("system", systemPrompt)
            if (thinkingBudget != null) {
                put("thinking", JSONObject().apply {
                    put("type", "enabled")
                    put("budget_tokens", thinkingBudget)
                })
            }
            put("messages", msgs)
        }

        val req = Request.Builder()
            .url(endpoint)
            .addHeader("x-api-key", config.apiKey.trim())
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val call = client.newCall(req)
        return withCancellableCall(call) { activeCall ->
            activeCall.execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withCancellableCall Result.failure(
                        IllegalStateException(extractErrorMessage(response.code, response.message, rawBody))
                    )
                }
                val parsed = JSONObject(rawBody)
                val contentArr = parsed.optJSONArray("content")
                val text = (0 until (contentArr?.length() ?: 0))
                    .mapNotNull { idx ->
                        val block = contentArr?.optJSONObject(idx)
                        if (block != null && (block.optString("type") == "text" || !block.has("type"))) {
                            block.optString("text")
                        } else {
                            null
                        }
                    }
                    .joinToString("")
                    .trim()
                if (text.isBlank()) {
                    Result.failure(IllegalStateException("Anthropic returned an empty response."))
                } else {
                    Result.success(text)
                }
            }
        }
    }

    private fun buildOpenAiMessages(
        systemPrompt: String,
        history: List<ChatMessageItem>,
        userPrompt: String
    ): JSONArray = JSONArray().apply {
        if (systemPrompt.isNotBlank()) {
            put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
        }
        history.takeLast(12).filter { it.role != MessageRole.SYSTEM }.forEach { msg ->
            put(JSONObject().apply {
                put("role", if (msg.role == MessageRole.USER) "user" else "assistant")
                put("content", msg.content)
            })
        }
        put(JSONObject().apply {
            put("role", "user")
            put("content", userPrompt)
        })
    }

    private fun parseUnaryOpenAiContent(rawBody: String): String? {
        val parsed = JSONObject(rawBody)
        val choices = parsed.optJSONArray("choices")
        val firstChoice = choices?.optJSONObject(0)
        return firstChoice?.optJSONObject("message")?.optString("content")?.takeIf { it.isNotBlank() }
    }

    private fun extractErrorMessage(code: Int, statusMessage: String, rawBody: String): String {
        return try {
            val obj = JSONObject(rawBody)
            obj.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: obj.optString("message").takeIf { it.isNotBlank() }
                ?: "HTTP $code: $statusMessage"
        } catch (_: Exception) {
            "HTTP $code: $statusMessage"
        }
    }
}
