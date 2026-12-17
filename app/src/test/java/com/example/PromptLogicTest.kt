package com.example

import com.example.domain.model.AiProviderType
import com.example.domain.model.BuiltInModelCatalog
import com.example.domain.model.ModelDetectionParser
import com.example.domain.model.ModelPricingTier
import com.example.domain.model.ModelSpec
import com.example.domain.model.PromptLogic
import com.example.domain.model.ThinkingCapabilityResolver
import com.example.domain.model.ThinkingMode
import com.example.ui.chat.ComposerActionMode
import com.example.ui.chat.resolveComposerActionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptLogicTest {

    @Test
    fun isLikelyUrl_detectsUrlsVsPrompts() {
        assertTrue(PromptLogic.isLikelyUrl("https://api.openai.com/v1"))
        assertTrue(PromptLogic.isLikelyUrl("api.groq.com/openai/v1"))
        assertFalse(PromptLogic.isLikelyUrl("বাংলায় কোয়ান্টাম কম্পিউটিং বোঝাও"))
        assertFalse(PromptLogic.isLikelyUrl("explain kotlin coroutines"))
    }

    @Test
    fun normalizeBaseUrl_addsHttpsAndTrimsSlash() {
        assertEquals("https://api.openai.com/v1", PromptLogic.normalizeBaseUrl("api.openai.com/v1/"))
        assertEquals("http://localhost/v1", PromptLogic.normalizeBaseUrl("http://localhost/v1/"))
        assertEquals("", PromptLogic.normalizeBaseUrl("   "))
    }

    @Test
    fun maskApiKey_hidesMiddleCharacters() {
        assertEquals("sk-1...abcd", PromptLogic.maskApiKey("sk-1234567890abcd"))
        assertEquals("****", PromptLogic.maskApiKey("short"))
        assertEquals("Not set", PromptLogic.maskApiKey(""))
    }

    @Test
    fun estimateTokens_handlesEmptyAndText() {
        assertEquals(0, PromptLogic.estimateTokens("   "))
        assertTrue(PromptLogic.estimateTokens("Hello AI MATRIX") > 0)
    }

    @Test
    fun modelDetectionParser_identifiesOpenRouterFreeAndPaidModels() {
        val sampleJson = """
            {
              "data": [
                {
                  "id": "meta-llama/llama-3.3-70b-instruct:free",
                  "name": "Llama 3.3 70B Free",
                  "context_length": 131072,
                  "pricing": { "prompt": "0", "completion": "0" }
                },
                {
                  "id": "anthropic/claude-3.7-sonnet",
                  "name": "Claude 3.7 Sonnet",
                  "context_length": 200000,
                  "pricing": { "prompt": "0.000003", "completion": "0.000015" }
                },
                {
                  "id": "custom/mystery-model",
                  "name": "Mystery Model"
                }
              ]
            }
        """.trimIndent()

        val parsed = ModelDetectionParser.parseModelsResponse(AiProviderType.OPENROUTER, sampleJson)
        assertEquals(3, parsed.size)

        val freeModel = parsed.first { it.id == "meta-llama/llama-3.3-70b-instruct:free" }
        assertEquals(ModelPricingTier.FREE, freeModel.pricingTier)
        assertEquals(131072, freeModel.contextLength)

        val paidModel = parsed.first { it.id == "anthropic/claude-3.7-sonnet" }
        assertEquals(ModelPricingTier.PAID, paidModel.pricingTier)

        val unknownModel = parsed.first { it.id == "custom/mystery-model" }
        assertEquals(ModelPricingTier.UNKNOWN, unknownModel.pricingTier)
    }

    @Test
    fun modelDetectionParser_neverGuessesFreeWithoutPricingFields() {
        val groqJson = """
            {
              "data": [
                { "id": "llama-3.3-70b-versatile" }
              ]
            }
        """.trimIndent()

        val groqModels = ModelDetectionParser.parseModelsResponse(AiProviderType.GROQ, groqJson)
        assertEquals(1, groqModels.size)
        assertEquals(ModelPricingTier.UNKNOWN, groqModels.first().pricingTier)

        val openaiModels = ModelDetectionParser.parseModelsResponse(
            AiProviderType.OPENAI,
            """{"data":[{"id":"gpt-4o"}]}"""
        )
        assertEquals(ModelPricingTier.PAID, openaiModels.first().pricingTier)
    }

    @Test
    fun modelDetectionParser_roundTripsJsonSerialization() {
        val encoded = ModelDetectionParser.encodeModelsJson(
            ModelDetectionParser.parseModelsResponse(
                AiProviderType.OPENROUTER,
                """{"data":[{"id":"a/b:free","pricing":{"prompt":"0","completion":"0"}}]}"""
            )
        )
        val decoded = ModelDetectionParser.decodeModelsJson(encoded)
        assertEquals(1, decoded.size)
        assertEquals("a/b:free", decoded.first().id)
        assertEquals(ModelPricingTier.FREE, decoded.first().pricingTier)
        assertTrue(ModelDetectionParser.decodeModelsJson("invalid-json").isEmpty())
    }

    @Test
    fun resolveComposerActionMode_followsDynamicButtonRules() {
        // Empty input -> Microphone
        assertEquals(
            ComposerActionMode.MICROPHONE,
            resolveComposerActionMode(promptInput = "", hasAttachment = false, isGenerating = false)
        )
        assertEquals(
            ComposerActionMode.MICROPHONE,
            resolveComposerActionMode(promptInput = "   ", hasAttachment = false, isGenerating = false)
        )

        // Text entered -> Send Arrow
        assertEquals(
            ComposerActionMode.SEND,
            resolveComposerActionMode(promptInput = "Hello AI MATRIX", hasAttachment = false, isGenerating = false)
        )

        // Attachment without text -> Send Arrow
        assertEquals(
            ComposerActionMode.SEND,
            resolveComposerActionMode(promptInput = "", hasAttachment = true, isGenerating = false)
        )

        // AI generating -> Stop Square (even if empty or typed)
        assertEquals(
            ComposerActionMode.STOP,
            resolveComposerActionMode(promptInput = "", hasAttachment = false, isGenerating = true)
        )
        assertEquals(
            ComposerActionMode.STOP,
            resolveComposerActionMode(promptInput = "follow up", hasAttachment = true, isGenerating = true)
        )
    }

    @Test
    fun extractTextFromWordXml_stripsTagsAndPreservesParagraphs() {
        val xml = """
            <w:document><w:body>
              <w:p><w:r><w:t>AI MATRIX &amp; Voice Chat</w:t></w:r></w:p>
              <w:p><w:r><w:t>Second &lt;paragraph&gt;</w:t></w:r></w:p>
            </w:body></w:document>
        """.trimIndent()
        val extracted = PromptLogic.extractTextFromWordXml(xml)
        assertTrue(extracted.contains("AI MATRIX & Voice Chat"))
        assertTrue(extracted.contains("Second <paragraph>"))
    }

    @Test
    fun thinkingCapabilityResolver_mapsGeminiLevelsAccurately() {
        val hydrogen = BuiltInModelCatalog.geminiModels.first { it.id == "gemini-4-hydrogen" }
        assertEquals("MINIMAL", ThinkingCapabilityResolver.resolve(hydrogen, ThinkingMode.FAST).geminiThinkingLevelName)
        assertEquals("LOW", ThinkingCapabilityResolver.resolve(hydrogen, ThinkingMode.AUTO).geminiThinkingLevelName)
        assertEquals("MEDIUM", ThinkingCapabilityResolver.resolve(hydrogen, ThinkingMode.THINKING).geminiThinkingLevelName)
        assertEquals("HIGH", ThinkingCapabilityResolver.resolve(hydrogen, ThinkingMode.DEEP_THINKING).geminiThinkingLevelName)
        assertTrue(ThinkingCapabilityResolver.resolve(hydrogen, ThinkingMode.DEEP_THINKING).isNativelySupported)
    }

    @Test
    fun thinkingCapabilityResolver_handlesOpenAiAndClaudeHonestlyWithoutFaking() {
        val o3Spec = ModelSpec(
            id = "custom:1:o3-mini",
            providerType = AiProviderType.OPENAI,
            displayName = "o3-mini",
            badgeBn = "",
            badgeEn = "",
            descriptionBn = "",
            descriptionEn = "",
            rawModelId = "o3-mini"
        )
        val o3Deep = ThinkingCapabilityResolver.resolve(o3Spec, ThinkingMode.DEEP_THINKING)
        assertTrue(o3Deep.isNativelySupported)
        assertEquals("high", o3Deep.apiReasoningEffort)

        val gpt4oMini = ModelSpec(
            id = "custom:1:gpt-4o-mini",
            providerType = AiProviderType.OPENAI,
            displayName = "GPT-4o mini",
            badgeBn = "",
            badgeEn = "",
            descriptionBn = "",
            descriptionEn = "",
            rawModelId = "gpt-4o-mini"
        )
        val unsupported = ThinkingCapabilityResolver.resolve(gpt4oMini, ThinkingMode.DEEP_THINKING)
        assertFalse(unsupported.isNativelySupported)
        assertNull(unsupported.apiReasoningEffort)
        assertEquals(ThinkingMode.FAST, unsupported.effectiveMode)

        val claude37 = ModelSpec(
            id = "custom:2:claude-3-7-sonnet-20250219",
            providerType = AiProviderType.CLAUDE,
            displayName = "Claude 3.7 Sonnet",
            badgeBn = "",
            badgeEn = "",
            descriptionBn = "",
            descriptionEn = "",
            rawModelId = "claude-3-7-sonnet-20250219"
        )
        val claudeDeep = ThinkingCapabilityResolver.resolve(claude37, ThinkingMode.DEEP_THINKING)
        assertTrue(claudeDeep.isNativelySupported)
        assertEquals(8192, claudeDeep.anthropicThinkingBudget)
    }

    @Test
    fun thinkingMode_fromStoredFallsBackSafelyToAuto() {
        assertEquals(ThinkingMode.DEEP_THINKING, ThinkingMode.fromStored("DEEP_THINKING"))
        assertEquals(ThinkingMode.AUTO, ThinkingMode.fromStored("UNKNOWN_MODE"))
        assertEquals(ThinkingMode.AUTO, ThinkingMode.fromStored(null))
    }
}
