package com.example.domain.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.util.UUID

enum class ThemeMode { DARK, LIGHT, SYSTEM }

enum class AppLanguage(val code: String, val label: String) {
    BANGLA("bn", "বাংলা"),
    ENGLISH("en", "English")
}

enum class AiProviderType(
    val displayName: String,
    val defaultBaseUrl: String,
    val isBuiltInGemini: Boolean = false
) {
    GEMINI("Google Gemini", "https://firebase.ai", isBuiltInGemini = true),
    OPENAI("OpenAI", "https://api.openai.com/v1"),
    CLAUDE("Anthropic Claude", "https://api.anthropic.com/v1"),
    GROQ("Groq", "https://api.groq.com/openai/v1"),
    DEEPSEEK("DeepSeek", "https://api.deepseek.com/v1"),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1"),
    MISTRAL("Mistral", "https://api.mistral.ai/v1"),
    HUGGINGFACE("Hugging Face", "https://router.huggingface.co/v1"),
    CUSTOM("Custom OpenAI-Compatible", "https://api.example.com/v1")
}

enum class AiToolCategory(val titleBn: String, val titleEn: String) {
    CHAT("এআই চ্যাট", "AI Chat"),
    IMAGE("ইমেজ স্টুডিও", "Image Studio"),
    VIDEO("ভিডিও স্টুডিও", "Video Studio"),
    VOICE("ভয়েস স্টুডিও", "Voice Studio"),
    WRITING("রাইটিং সহকারী", "Writing Assistant"),
    CODING("কোডিং সহকারী", "Coding Assistant"),
    RESEARCH("রিসার্চ সহকারী", "Research Assistant"),
    DOCUMENT("ডকুমেন্ট বিশ্লেষক", "Document Analyzer"),
    EXPLORER("মডেল ও API", "Model Explorer")
}

enum class ModelPricingTier {
    FREE,
    PAID,
    UNKNOWN
}

enum class ProviderConnectionStatus {
    UNTESTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

data class DetectedModelInfo(
    val id: String,
    val displayName: String = id,
    val pricingTier: ModelPricingTier = ModelPricingTier.UNKNOWN,
    val contextLength: Int? = null
)

data class ModelSpec(
    val id: String,
    val providerType: AiProviderType,
    val displayName: String,
    val badgeBn: String,
    val badgeEn: String,
    val descriptionBn: String,
    val descriptionEn: String,
    val pricingTier: ModelPricingTier = ModelPricingTier.UNKNOWN,
    val supportsThinking: Boolean = false,
    val supportsVision: Boolean = false,
    val supportsImageGen: Boolean = false,
    val isHighThinkingCarbon: Boolean = false,
    val customConfigId: String? = null,
    val rawModelId: String = id,
    val customProviderLabel: String? = null
)

data class UserCustomProvider(
    val id: String = UUID.randomUUID().toString(),
    val providerName: String,
    val providerType: AiProviderType,
    val baseUrl: String,
    val modelName: String = "",
    val apiKey: String,
    val enabled: Boolean = true,
    val detectedModels: List<DetectedModelInfo> = emptyList(),
    val connectionStatus: ProviderConnectionStatus = ProviderConnectionStatus.UNTESTED,
    val lastError: String? = null,
    val lastSyncedAtMillis: Long? = null,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val maskedKey: String
        get() = PromptLogic.maskApiKey(apiKey)
}

data class LocalUsageLogItem(
    val id: String,
    val module: String,
    val provider: String,
    val model: String,
    val estimatedTokens: Int,
    val status: String,
    val latencyMs: Long,
    val createdAtMillis: Long
)

data class LocalUsageStats(
    val totalRequests: Int = 0,
    val successCount: Int = 0,
    val errorCount: Int = 0,
    val totalTokens: Int = 0,
    val avgLatencyMs: Long = 0L,
    val recentLogs: List<LocalUsageLogItem> = emptyList()
)

data class ChatMessageItem(
    val id: String = UUID.randomUUID().toString(),
    val conversationId: String,
    val role: MessageRole,
    val content: String,
    val modelId: String,
    val providerName: String,
    val isHighThinking: Boolean = false,
    val attachmentSummary: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

enum class MessageRole { USER, MODEL, SYSTEM }

enum class ThinkingMode(
    val labelEn: String,
    val labelBn: String,
    val descEn: String,
    val descBn: String,
    val isRecommended: Boolean = false
) {
    AUTO(
        labelEn = "Auto",
        labelBn = "অটো",
        descEn = "Balanced speed & reasoning (Recommended)",
        descBn = "গতি ও যুক্তির ভারসাম্য (প্রস্তাবিত)",
        isRecommended = true
    ),
    FAST(
        labelEn = "Fast",
        labelBn = "ফাস্ট",
        descEn = "Low-latency instant replies",
        descBn = "সর্বোচ্চ গতিতে দ্রুত উত্তর"
    ),
    THINKING(
        labelEn = "Thinking",
        labelBn = "থিংকিং",
        descEn = "Structured reasoning steps",
        descBn = "ধাপে ধাপে বিশ্লেষণী যুক্তি"
    ),
    DEEP_THINKING(
        labelEn = "Deep Thinking",
        labelBn = "ডিপ থিংকিং",
        descEn = "Maximum reasoning budget for complex tasks",
        descBn = "জটিল সমস্যার জন্য সর্বোচ্চ যুক্তি"
    );

    companion object {
        fun fromStored(value: String?): ThinkingMode =
            entries.firstOrNull { it.name == value } ?: AUTO
    }
}

data class ThinkingSupportResult(
    val requestedMode: ThinkingMode,
    val effectiveMode: ThinkingMode,
    val isNativelySupported: Boolean,
    val apiReasoningEffort: String? = null,
    val anthropicThinkingBudget: Int? = null,
    val geminiThinkingLevelName: String? = null,
    val noteEn: String? = null,
    val noteBn: String? = null
)

object ThinkingCapabilityResolver {
    private val OPENAI_REASONING_REGEX = Regex(
        "(?:^|[/:_-])(o1|o3|o4|gpt-5|gpt-oss|qwq|r1|reasoner|thinking)(?:$|[-/:_.])",
        RegexOption.IGNORE_CASE
    )
    private val CLAUDE_THINKING_REGEX = Regex(
        "(3[.-]7|claude-4|-4-|sonnet-4|opus-4|haiku-4)",
        RegexOption.IGNORE_CASE
    )
    private val GENERAL_REASONING_REGEX = Regex(
        "(r1|qwq|reasoner|thinking|magistral|gpt-oss|o1|o3|o4)",
        RegexOption.IGNORE_CASE
    )

    fun resolve(spec: ModelSpec, requested: ThinkingMode): ThinkingSupportResult {
        if (spec.supportsImageGen) {
            return ThinkingSupportResult(
                requestedMode = requested,
                effectiveMode = ThinkingMode.FAST,
                isNativelySupported = false,
                noteEn = "${spec.displayName} is an image generation model and ignores reasoning settings.",
                noteBn = "${spec.displayName} একটি ইমেজ মডেল — রিজনিং সেটিং প্রযোজ্য নয়।"
            )
        }

        return when (spec.providerType) {
            AiProviderType.GEMINI -> {
                val levelName = when (requested) {
                    ThinkingMode.FAST -> "MINIMAL"
                    ThinkingMode.AUTO -> if (spec.isHighThinkingCarbon) "HIGH" else "LOW"
                    ThinkingMode.THINKING -> "MEDIUM"
                    ThinkingMode.DEEP_THINKING -> "HIGH"
                }
                ThinkingSupportResult(
                    requestedMode = requested,
                    effectiveMode = requested,
                    isNativelySupported = true,
                    geminiThinkingLevelName = levelName
                )
            }

            AiProviderType.OPENAI, AiProviderType.OPENROUTER -> {
                val id = spec.rawModelId
                val supportsReasoning = OPENAI_REASONING_REGEX.containsMatchIn(id) ||
                    id.endsWith(":thinking", ignoreCase = true)
                if (supportsReasoning) {
                    val effort = when (requested) {
                        ThinkingMode.AUTO -> null
                        ThinkingMode.FAST -> "low"
                        ThinkingMode.THINKING -> "medium"
                        ThinkingMode.DEEP_THINKING -> "high"
                    }
                    ThinkingSupportResult(
                        requestedMode = requested,
                        effectiveMode = requested,
                        isNativelySupported = true,
                        apiReasoningEffort = effort
                    )
                } else {
                    fallbackResult(spec, requested)
                }
            }

            AiProviderType.CLAUDE -> {
                val supportsExtended = CLAUDE_THINKING_REGEX.containsMatchIn(spec.rawModelId)
                if (supportsExtended) {
                    val budget = when (requested) {
                        ThinkingMode.AUTO, ThinkingMode.FAST -> null
                        ThinkingMode.THINKING -> 2048
                        ThinkingMode.DEEP_THINKING -> 8192
                    }
                    ThinkingSupportResult(
                        requestedMode = requested,
                        effectiveMode = requested,
                        isNativelySupported = true,
                        anthropicThinkingBudget = budget
                    )
                } else {
                    fallbackResult(spec, requested)
                }
            }

            AiProviderType.DEEPSEEK -> {
                val isReasoner = spec.rawModelId.contains("reasoner", ignoreCase = true) ||
                    spec.rawModelId.contains("r1", ignoreCase = true)
                if (isReasoner) {
                    ThinkingSupportResult(
                        requestedMode = requested,
                        effectiveMode = requested,
                        isNativelySupported = true
                    )
                } else {
                    fallbackResult(spec, requested)
                }
            }

            AiProviderType.GROQ,
            AiProviderType.MISTRAL,
            AiProviderType.HUGGINGFACE,
            AiProviderType.CUSTOM -> {
                val supportsReasoning = GENERAL_REASONING_REGEX.containsMatchIn(spec.rawModelId)
                if (supportsReasoning) {
                    val effort = when (requested) {
                        ThinkingMode.AUTO -> null
                        ThinkingMode.FAST -> "low"
                        ThinkingMode.THINKING -> "medium"
                        ThinkingMode.DEEP_THINKING -> "high"
                    }
                    ThinkingSupportResult(
                        requestedMode = requested,
                        effectiveMode = requested,
                        isNativelySupported = true,
                        apiReasoningEffort = effort
                    )
                } else {
                    fallbackResult(spec, requested)
                }
            }
        }
    }

    private fun fallbackResult(
        spec: ModelSpec,
        requested: ThinkingMode
    ): ThinkingSupportResult {
        val effective = when (requested) {
            ThinkingMode.THINKING, ThinkingMode.DEEP_THINKING -> ThinkingMode.FAST
            else -> requested
        }
        return ThinkingSupportResult(
            requestedMode = requested,
            effectiveMode = effective,
            isNativelySupported = false,
            noteEn = "${spec.displayName} does not expose native thinking control — using standard generation.",
            noteBn = "${spec.displayName} নেটিভ থিংকিং কন্ট্রোল সাপোর্ট করে না — সাধারণ মোডে উত্তর দেবে।"
        )
    }
}

data class ChatConversationItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val modelId: String,
    val providerName: String,
    val previewText: String,
    val messageCount: Int,
    val thinkingMode: ThinkingMode = ThinkingMode.AUTO,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class MultiModelResponseItem(
    val modelSpec: ModelSpec,
    val isLoading: Boolean = true,
    val text: String = "",
    val error: String? = null,
    val latencyMs: Long = 0L
)

object BuiltInModelCatalog {
    val geminiModels = listOf(
        ModelSpec(
            id = "gemini-4-hydrogen",
            providerType = AiProviderType.GEMINI,
            displayName = "Gemini 4 Hydrogen",
            badgeBn = "ডিফল্ট • দ্রুত ও স্মার্ট",
            badgeEn = "Default • Fast & Smart",
            descriptionBn = "দৈনন্দিন চ্যাট, ভিশন, কোডিং ও বাংলা কথোপকথনের জন্য আদর্শ।",
            descriptionEn = "Balanced flagship model for chat, vision, coding, and multilingual tasks.",
            pricingTier = ModelPricingTier.FREE,
            supportsThinking = true,
            supportsVision = true
        ),
        ModelSpec(
            id = "gemini-4-carbon",
            providerType = AiProviderType.GEMINI,
            displayName = "Gemini 4 Carbon",
            badgeBn = "গভীর চিন্তা • High Thinking",
            badgeEn = "Deep Reasoning • High Thinking",
            descriptionBn = "জটিল অ্যালগরিদম, গবেষণা, ডিবাগিং ও গভীর বিশ্লেষণের জন্য HIGH Thinking।",
            descriptionEn = "Deep reasoning engine with ThinkingLevel.HIGH for complex logic and research.",
            pricingTier = ModelPricingTier.UNKNOWN,
            supportsThinking = true,
            supportsVision = true,
            isHighThinkingCarbon = true
        ),
        ModelSpec(
            id = "gemini-3.8-flash",
            providerType = AiProviderType.GEMINI,
            displayName = "Gemini 3.8 Flash",
            badgeBn = "দ্রুত ও ক্রিয়েটিভ",
            badgeEn = "Fast & Creative",
            descriptionBn = "জটিল ইন্টারেক্টিভ ওয়ার্কফ্লো, স্টোরিবোর্ড এবং ক্রিয়েটিভ লেখার জন্য।",
            descriptionEn = "Versatile general-use model for interactive workflows, storyboards, and creative tasks.",
            pricingTier = ModelPricingTier.FREE,
            supportsThinking = true,
            supportsVision = true
        ),
        ModelSpec(
            id = "gemini-3.5-flash-lite",
            providerType = AiProviderType.GEMINI,
            displayName = "Gemini 3.5 Flash-Lite",
            badgeBn = "আল্ট্রা ফাস্ট",
            badgeEn = "Ultra Fast",
            descriptionBn = "তাৎক্ষণিক সারাংশ, কুইক উত্তর ও স্বয়ংক্রিয় ব্যাকআপের জন্য।",
            descriptionEn = "Ultra-low latency model for instant summaries and rapid responses.",
            pricingTier = ModelPricingTier.FREE,
            supportsThinking = true,
            supportsVision = true
        ),
        ModelSpec(
            id = "gemini-nano-banana-2.1",
            providerType = AiProviderType.GEMINI,
            displayName = "Nano Banana 2.1 (Image)",
            badgeBn = "ইমেজ জেনারেশন",
            badgeEn = "Image Generation",
            descriptionBn = "টেক্সট থেকে উচ্চমানের ছবি ও ভিজ্যুয়াল আর্ট তৈরি করে।",
            descriptionEn = "Generates high-resolution visual art and edits images from prompts.",
            pricingTier = ModelPricingTier.PAID,
            supportsVision = true,
            supportsImageGen = true
        )
    )
}

@JsonClass(generateAdapter = true)
data class RawModelsEnvelope(
    val data: List<RawDetectedModelDto>? = null
)

@JsonClass(generateAdapter = true)
data class RawDetectedModelDto(
    val id: String? = null,
    val name: String? = null,
    @Json(name = "display_name") val displayName: String? = null,
    @Json(name = "context_length") val contextLength: Int? = null,
    @Json(name = "max_context_length") val maxContextLength: Int? = null,
    val pricing: RawPricingDto? = null,
    @Json(name = "is_free") val isFree: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class RawPricingDto(
    val prompt: String? = null,
    val completion: String? = null
)

@JsonClass(generateAdapter = true)
data class StoredDetectedModelDto(
    val id: String,
    val displayName: String = id,
    val pricingTier: String = ModelPricingTier.UNKNOWN.name,
    val contextLength: Int? = null
)

object ModelDetectionParser {
    private val moshi: Moshi = Moshi.Builder().build()
    private val envelopeAdapter = moshi.adapter(RawModelsEnvelope::class.java)
    private val storedListAdapter = moshi.adapter<List<StoredDetectedModelDto>>(
        Types.newParameterizedType(List::class.java, StoredDetectedModelDto::class.java)
    )

    fun parseModelsResponse(
        providerType: AiProviderType,
        rawJson: String
    ): List<DetectedModelInfo> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        val envelope = try {
            envelopeAdapter.fromJson(trimmed)
        } catch (_: Exception) {
            return emptyList()
        }
        val dataList = envelope?.data ?: return emptyList()

        return dataList.mapNotNull { item ->
            val id = item.id?.trim().orEmpty()
            if (id.isEmpty()) return@mapNotNull null

            val displayName = item.name?.takeIf { it.isNotBlank() }
                ?: item.displayName?.takeIf { it.isNotBlank() }
                ?: id

            val contextLen = item.contextLength?.takeIf { it > 0 }
                ?: item.maxContextLength?.takeIf { it > 0 }

            val pricingTier = detectVerifiedPricing(providerType, item)
            DetectedModelInfo(
                id = id,
                displayName = displayName,
                pricingTier = pricingTier,
                contextLength = contextLen
            )
        }.distinctBy { it.id }.sortedBy { it.id.lowercase() }
    }

    private fun detectVerifiedPricing(
        providerType: AiProviderType,
        item: RawDetectedModelDto
    ): ModelPricingTier {
        val pricingObj = item.pricing
        if (pricingObj != null) {
            val promptCost = pricingObj.prompt?.toDoubleOrNull()
            val completionCost = pricingObj.completion?.toDoubleOrNull()
            if (promptCost != null && completionCost != null) {
                return if (promptCost == 0.0 && completionCost == 0.0) {
                    ModelPricingTier.FREE
                } else {
                    ModelPricingTier.PAID
                }
            }
        }

        val explicitFree = item.isFree
        if (explicitFree != null) {
            return if (explicitFree) ModelPricingTier.FREE else ModelPricingTier.PAID
        }

        // Only mark known non-free providers if pricing object isn't returned and provider is commercial-only;
        // otherwise strictly UNKNOWN per policy (never guess Free without verified pricing).
        return when (providerType) {
            AiProviderType.OPENAI, AiProviderType.CLAUDE -> ModelPricingTier.PAID
            else -> ModelPricingTier.UNKNOWN
        }
    }

    fun encodeModelsJson(models: List<DetectedModelInfo>): String {
        val dtos = models.map { m ->
            StoredDetectedModelDto(
                id = m.id,
                displayName = m.displayName,
                pricingTier = m.pricingTier.name,
                contextLength = m.contextLength
            )
        }
        return storedListAdapter.toJson(dtos)
    }

    fun decodeModelsJson(raw: String): List<DetectedModelInfo> {
        if (raw.isBlank()) return emptyList()
        return try {
            val dtos = storedListAdapter.fromJson(raw).orEmpty()
            dtos.mapNotNull { o ->
                val id = o.id.trim()
                if (id.isEmpty()) return@mapNotNull null
                DetectedModelInfo(
                    id = id,
                    displayName = o.displayName.ifBlank { id },
                    pricingTier = ModelPricingTier.entries.firstOrNull {
                        it.name == o.pricingTier
                    } ?: ModelPricingTier.UNKNOWN,
                    contextLength = o.contextLength?.takeIf { it > 0 }
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

object PromptLogic {
    private val URL_REGEX = Regex(
        "^(https?://)?([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}(/.*)?$"
    )

    fun isLikelyUrl(input: String): Boolean {
        val trimmed = input.trim()
        if (trimmed.isEmpty() || trimmed.contains(" ")) return false
        return URL_REGEX.matches(trimmed)
    }

    fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun maskApiKey(key: String): String {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) return "Not set"
        if (trimmed.length <= 8) return "****"
        return "${trimmed.take(4)}...${trimmed.takeLast(4)}"
    }

    fun estimateTokens(text: String): Int {
        if (text.isBlank()) return 0
        return (text.length / 4).coerceAtLeast(1)
    }

    fun buildChatTitle(firstPrompt: String): String {
        val clean = firstPrompt.trim().replace("\n", " ")
        return if (clean.length <= 42) clean else "${clean.take(39)}..."
    }

    fun extractTextFromWordXml(xml: String): String {
        if (xml.isBlank()) return ""
        return xml
            .replace(Regex("</w:p>"), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace(Regex("[ \\t]+"), " ")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
            .take(20_000)
    }
}
