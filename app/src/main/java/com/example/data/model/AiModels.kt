package com.example.data.model

import androidx.annotation.StringRes
import com.example.R
import com.squareup.moshi.JsonClass
import java.io.IOException

enum class AiProvider(
    val displayName: String,
    val subtitle: String,
    val keyCreateUrl: String,
    val defaultFallbackModel: String
) {
    GOOGLE(
        displayName = "Google AI Studio",
        subtitle = "Gemini Flash / Gemma (Free Tier)",
        keyCreateUrl = "https://aistudio.google.com/apikey",
        defaultFallbackModel = "gemini-2.5-flash"
    ),
    GROQ(
        displayName = "Groq",
        subtitle = "Llama & Vision Chat (Free Tier)",
        keyCreateUrl = "https://console.groq.com/keys",
        defaultFallbackModel = "llama-3.3-70b-versatile"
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
    val fromUserCorrection: Boolean = false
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
            fromLabelScan -> FoodSource.LABEL
            matchedLocalDb -> FoodSource.LOCAL_DB
            else -> FoodSource.AI
        }
}

data class AiEstimationResult(
    val items: List<AiEstimatedItem>,
    val durationSeconds: Double,
    val providerUsed: AiProvider,
    val modelUsed: String,
    val assumptions: List<String> = emptyList()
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
