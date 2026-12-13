package com.example.data.model

import androidx.annotation.StringRes
import com.example.R
import com.squareup.moshi.JsonClass
import java.io.IOException

enum class AiProtocol {
    GOOGLE_GEMINI,
    ANTHROPIC_MESSAGES,
    OPENAI_COMPATIBLE
}

enum class AiProvider(
    val displayName: String,
    val subtitle: String,
    val keyCreateUrl: String,
    val defaultFallbackModel: String,
    val protocol: AiProtocol,
    val baseUrl: String,
    val keyPlaceholder: String,
    val requiresApiKey: Boolean = true
) {
    GOOGLE(
        displayName = "Google AI Studio",
        subtitle = "Gemini Flash / Gemma",
        keyCreateUrl = "https://aistudio.google.com/apikey",
        defaultFallbackModel = "gemini-2.5-flash",
        protocol = AiProtocol.GOOGLE_GEMINI,
        baseUrl = "https://generativelanguage.googleapis.com/v1beta",
        keyPlaceholder = "AIza…"
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        subtitle = "200+ Models & :free",
        keyCreateUrl = "https://openrouter.ai/keys",
        defaultFallbackModel = "google/gemini-2.5-flash",
        protocol = AiProtocol.OPENAI_COMPATIBLE,
        baseUrl = "https://openrouter.ai/api/v1",
        keyPlaceholder = "sk-or-v1-…"
    ),
    OPENAI(
        displayName = "OpenAI",
        subtitle = "GPT-4o / GPT-4.1 mini",
        keyCreateUrl = "https://platform.openai.com/api-keys",
        defaultFallbackModel = "gpt-4o-mini",
        protocol = AiProtocol.OPENAI_COMPATIBLE,
        baseUrl = "https://api.openai.com/v1",
        keyPlaceholder = "sk-…"
    ),
    ANTHROPIC(
        displayName = "Anthropic Claude",
        subtitle = "Claude Sonnet / Haiku",
        keyCreateUrl = "https://console.anthropic.com/settings/keys",
        defaultFallbackModel = "claude-3-5-haiku-latest",
        protocol = AiProtocol.ANTHROPIC_MESSAGES,
        baseUrl = "https://api.anthropic.com/v1",
        keyPlaceholder = "sk-ant-…"
    ),
    GROQ(
        displayName = "Groq",
        subtitle = "Llama & Vision Chat",
        keyCreateUrl = "https://console.groq.com/keys",
        defaultFallbackModel = "llama-3.3-70b-versatile",
        protocol = AiProtocol.OPENAI_COMPATIBLE,
        baseUrl = "https://api.groq.com/openai/v1",
        keyPlaceholder = "gsk_…"
    ),
    MISTRAL(
        displayName = "Mistral AI",
        subtitle = "EU · Pixtral / Small",
        keyCreateUrl = "https://console.mistral.ai/api-keys",
        defaultFallbackModel = "pixtral-12b-2409",
        protocol = AiProtocol.OPENAI_COMPATIBLE,
        baseUrl = "https://api.mistral.ai/v1",
        keyPlaceholder = "mistral-…"
    ),
    TOGETHER(
        displayName = "Together AI",
        subtitle = "Llama Vision / Qwen",
        keyCreateUrl = "https://api.together.xyz/settings/api-keys",
        defaultFallbackModel = "meta-llama/Llama-4-Maverick-17B-128E-Instruct-FP8",
        protocol = AiProtocol.OPENAI_COMPATIBLE,
        baseUrl = "https://api.together.xyz/v1",
        keyPlaceholder = "tgp_…"
    ),
    FIREWORKS(
        displayName = "Fireworks AI",
        subtitle = "Fast Vision & Open Models",
        keyCreateUrl = "https://fireworks.ai/account/api-keys",
        defaultFallbackModel = "accounts/fireworks/models/llama-v3p2-11b-vision-instruct",
        protocol = AiProtocol.OPENAI_COMPATIBLE,
        baseUrl = "https://api.fireworks.ai/inference/v1",
        keyPlaceholder = "fw_…"
    ),
    DEEPSEEK(
        displayName = "DeepSeek",
        subtitle = "DeepSeek V3 / Chat",
        keyCreateUrl = "https://platform.deepseek.com/api_keys",
        defaultFallbackModel = "deepseek-chat",
        protocol = AiProtocol.OPENAI_COMPATIBLE,
        baseUrl = "https://api.deepseek.com/v1",
        keyPlaceholder = "sk-…"
    ),
    XAI(
        displayName = "xAI Grok",
        subtitle = "Grok Vision & Fast",
        keyCreateUrl = "https://console.x.ai",
        defaultFallbackModel = "grok-2-vision-latest",
        protocol = AiProtocol.OPENAI_COMPATIBLE,
        baseUrl = "https://api.x.ai/v1",
        keyPlaceholder = "xai-…"
    ),
    CEREBRAS(
        displayName = "Cerebras",
        subtitle = "Ultra-Fast Llama / Qwen",
        keyCreateUrl = "https://cloud.cerebras.ai",
        defaultFallbackModel = "llama-3.3-70b",
        protocol = AiProtocol.OPENAI_COMPATIBLE,
        baseUrl = "https://api.cerebras.ai/v1",
        keyPlaceholder = "csk-…"
    ),
    CUSTOM(
        displayName = "Custom (OpenAI-API)",
        subtitle = "Ollama / LiteLLM / Self-Hosted",
        keyCreateUrl = "https://github.com/ollama/ollama",
        defaultFallbackModel = "llama3.2-vision",
        protocol = AiProtocol.OPENAI_COMPATIBLE,
        baseUrl = "",
        keyPlaceholder = "sk-… (optional)",
        requiresApiKey = false
    );

    companion object {
        fun fromKey(key: String?): AiProvider =
            entries.firstOrNull { it.name == key } ?: GOOGLE
    }
}

enum class AiErrorKind(@StringRes val messageRes: Int) {
    MISSING_KEY(R.string.ai_err_missing_key),
    INVALID_KEY(R.string.ai_err_invalid_key),
    RATE_LIMIT(R.string.ai_err_rate_limit),
    EMPTY_RESPONSE(R.string.ai_err_empty),
    NETWORK(R.string.ai_err_network),
    OVERLOADED(R.string.ai_err_overloaded)
}

class AiServiceException(
    val kind: AiErrorKind,
    override val message: String = kind.name
) : IOException(message)

sealed class KeyTestState {
    data object Idle : KeyTestState()
    data object Testing : KeyTestState()
    data class Success(val modelCount: Int) : KeyTestState()
    data class Failure(val errorKind: AiErrorKind) : KeyTestState()
}

@JsonClass(generateAdapter = true)
data class AiModelInfo(
    val id: String,
    val displayName: String,
    val supportsVision: Boolean = true
)

data class AiEstimatedItem(
    val id: String,
    val name: String,
    val brand: String,
    val portionGrams: Double,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fiberPer100g: Double?,
    val sugarPer100g: Double?,
    val saltPer100g: Double?,
    val microsPer100g: MicroNutrients,
    val matchedLocalDb: Boolean = false,
    val fromLabelScan: Boolean = false,
    val fromUserCorrection: Boolean = false,
    val reusedSavedCorrection: Boolean = false,
    val editedInSession: Boolean = false
) {
    val factor: Double get() = portionGrams / 100.0
    val totalKcal: Double get() = kcalPer100g * factor
    val totalProtein: Double get() = proteinPer100g * factor
    val totalCarbs: Double get() = carbsPer100g * factor
    val totalFat: Double get() = fatPer100g * factor
    val totalFiber: Double? get() = fiberPer100g?.times(factor)
    val totalSugar: Double? get() = sugarPer100g?.times(factor)
    val totalSalt: Double? get() = saltPer100g?.times(factor)
    val totalMicros: MicroNutrients get() = microsPer100g.scaled(factor)

    val resolvedSource: FoodSource
        get() = when {
            reusedSavedCorrection -> FoodSource.PERSONAL
            fromLabelScan -> FoodSource.LABEL
            matchedLocalDb -> FoodSource.LOCAL_DB
            editedInSession || fromUserCorrection -> FoodSource.MANUAL
            else -> FoodSource.AI
        }
}

data class AiEstimationResult(
    val items: List<AiEstimatedItem>,
    val durationSeconds: Double,
    val providerUsed: AiProvider,
    val modelUsed: String,
    val assumptions: List<String> = emptyList(),
    val labelDraft: com.example.domain.LabelNutritionDraft? = null
) {
    val totalKcal: Double get() = items.sumOf { it.totalKcal }
    val totalProtein: Double get() = items.sumOf { it.totalProtein }
    val totalCarbs: Double get() = items.sumOf { it.totalCarbs }
    val totalFat: Double get() = items.sumOf { it.totalFat }
    val totalFiber: Double?
        get() {
            val vals = items.mapNotNull { it.totalFiber }
            return if (vals.isEmpty()) null else vals.sum()
        }
    val totalSugar: Double?
        get() {
            val vals = items.mapNotNull { it.totalSugar }
            return if (vals.isEmpty()) null else vals.sum()
        }
    val totalSalt: Double?
        get() {
            val vals = items.mapNotNull { it.totalSalt }
            return if (vals.isEmpty()) null else vals.sum()
        }
    val totalMicros: MicroNutrients
        get() = items.fold(MicroNutrients.EMPTY) { acc, item -> acc + item.totalMicros }
}

sealed class AiEstimationState {
    data object Idle : AiEstimationState()
    data class Running(
        val phaseText: String,
        val elapsedSeconds: Double,
        val progress: Float
    ) : AiEstimationState()
    data class Success(val result: AiEstimationResult) : AiEstimationState()
    data class Error(
        val message: String,
        val elapsedSeconds: Double,
        val errorKind: AiErrorKind? = null
    ) : AiEstimationState()
}

data class MealSuggestion(
    val title: String,
    val description: String,
    val portionGrams: Double,
    val kcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int
)

sealed class MacroCoachState {
    data object Idle : MacroCoachState()
    data object Loading : MacroCoachState()
    data class Success(val suggestions: List<MealSuggestion>) : MacroCoachState()
    data class Error(val message: String, val errorKind: AiErrorKind? = null) : MacroCoachState()
}
