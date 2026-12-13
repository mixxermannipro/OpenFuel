package com.example.domain

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class EntryUnit(val symbol: String) {
    GRAMS("g"),
    MILLILITERS("ml"),
    PIECE("Stück");

    companion object {
        fun fromBaseSymbol(raw: String?): EntryUnit =
            if (raw.equals("ml", ignoreCase = true)) MILLILITERS else GRAMS
    }
}

enum class EntryBasis {
    PER_100,
    FOR_PORTION
}

enum class PortionValidationError {
    MISSING_NAME,
    INVALID_AMOUNT,
    MISSING_PIECE_CONVERSION,
    UNIT_MISMATCH_G_ML,
    MISSING_CALORIES,
    NEGATIVE_VALUE
}

data class PortionCalculationRequest(
    val name: String,
    val basis: EntryBasis,
    val amount: Double?,
    val unit: EntryUnit,
    /**
     * Expected base unit ("g" or "ml") when tied to an existing product.
     * Null for free-form manual entry where the user picks g or ml freely.
     */
    val productBaseUnit: String? = null,
    /**
     * Required whenever [unit] == [EntryUnit.PIECE]. Never invented if missing.
     */
    val amountPerPieceInBaseUnit: Double? = null,
    val caloriesInput: Double?,
    val proteinInput: Double? = null,
    val carbsInput: Double? = null,
    val fatInput: Double? = null,
    val fiberInput: Double? = null,
    val sugarInput: Double? = null,
    val saltInput: Double? = null
)

data class ComputedPortionNutrition(
    val name: String,
    val baseUnitSymbol: String, // "g" or "ml"
    val resolvedBaseAmount: Double,
    val gramsPerPieceUsed: Double?,
    val kcalPer100: Double,
    val proteinPer100: Double?,
    val carbsPer100: Double?,
    val fatPer100: Double?,
    val portionCalories: Double,
    val portionProtein: Double?,
    val portionCarbs: Double?,
    val portionFat: Double?,
    val portionFiber: Double?,
    val portionSugar: Double?,
    val portionSalt: Double?
)

sealed class PortionCalculationResult {
    data class Valid(val computed: ComputedPortionNutrition) : PortionCalculationResult()
    data class Invalid(val errors: Set<PortionValidationError>) : PortionCalculationResult()
}

/**
 * Pure deterministic portion and unit calculator for the unified pre-save review step.
 *
 * Guarantees:
 * - Accepts decimal comma & dot via [LabelNutritionNormalizer.parseOptionalDecimal].
 * - Never equates g and ml when a product has a known base unit.
 * - Never invents a gram/ml conversion for "Stück" (pieces) if missing.
 * - Never treats unknown/blank nutrient inputs as 0.0 (stays null).
 * - Preserves full Double precision during calculation; rounding is applied ONLY for display.
 */
object PortionCalculator {

    fun parseDecimal(raw: String?): Double? =
        LabelNutritionNormalizer.parseOptionalDecimal(raw, allowNegative = true)

    fun calculate(request: PortionCalculationRequest): PortionCalculationResult {
        val errors = linkedSetOf<PortionValidationError>()

        val cleanName = request.name.trim()
        if (cleanName.isEmpty()) {
            errors.add(PortionValidationError.MISSING_NAME)
        }

        val amount = request.amount
        if (amount == null || !amount.isFinite() || amount <= 0.0) {
            errors.add(PortionValidationError.INVALID_AMOUNT)
        }

        val normalizedProductBase = request.productBaseUnit?.trim()?.lowercase(Locale.ROOT)?.takeIf {
            it == "g" || it == "ml"
        }

        // Strict g vs ml separation when logging an item whose base unit is known
        if (normalizedProductBase != null) {
            if (normalizedProductBase == "g" && request.unit == EntryUnit.MILLILITERS) {
                errors.add(PortionValidationError.UNIT_MISMATCH_G_ML)
            } else if (normalizedProductBase == "ml" && request.unit == EntryUnit.GRAMS) {
                errors.add(PortionValidationError.UNIT_MISMATCH_G_ML)
            }
        }

        val resolvedBaseUnit = when (request.unit) {
            EntryUnit.GRAMS -> "g"
            EntryUnit.MILLILITERS -> "ml"
            EntryUnit.PIECE -> normalizedProductBase ?: "g"
        }

        val pieceConversion = request.amountPerPieceInBaseUnit
        if (request.unit == EntryUnit.PIECE) {
            if (pieceConversion == null || !pieceConversion.isFinite() || pieceConversion <= 0.0) {
                errors.add(PortionValidationError.MISSING_PIECE_CONVERSION)
            }
        }

        val calories = request.caloriesInput
        if (calories == null || !calories.isFinite()) {
            errors.add(PortionValidationError.MISSING_CALORIES)
        } else if (calories < 0.0) {
            errors.add(PortionValidationError.NEGATIVE_VALUE)
        }

        val optionalFields = listOf(
            request.proteinInput,
            request.carbsInput,
            request.fatInput,
            request.fiberInput,
            request.sugarInput,
            request.saltInput
        )
        if (optionalFields.any { it != null && (!it.isFinite() || it < 0.0) }) {
            errors.add(PortionValidationError.NEGATIVE_VALUE)
        }

        if (errors.isNotEmpty()) {
            return PortionCalculationResult.Invalid(errors)
        }

        val resolvedBaseAmount = when (request.unit) {
            EntryUnit.GRAMS, EntryUnit.MILLILITERS -> amount!!
            EntryUnit.PIECE -> amount!! * pieceConversion!!
        }

        val factorFrom100 = resolvedBaseAmount / 100.0
        val factorTo100 = 100.0 / resolvedBaseAmount

        val kcalPer100: Double
        val proteinPer100: Double?
        val carbsPer100: Double?
        val fatPer100: Double?

        val portionCalories: Double
        val portionProtein: Double?
        val portionCarbs: Double?
        val portionFat: Double?
        val portionFiber: Double?
        val portionSugar: Double?
        val portionSalt: Double?

        when (request.basis) {
            EntryBasis.PER_100 -> {
                kcalPer100 = calories!!
                proteinPer100 = request.proteinInput
                carbsPer100 = request.carbsInput
                fatPer100 = request.fatInput

                portionCalories = calories * factorFrom100
                portionProtein = request.proteinInput?.times(factorFrom100)
                portionCarbs = request.carbsInput?.times(factorFrom100)
                portionFat = request.fatInput?.times(factorFrom100)
                portionFiber = request.fiberInput?.times(factorFrom100)
                portionSugar = request.sugarInput?.times(factorFrom100)
                portionSalt = request.saltInput?.times(factorFrom100)
            }

            EntryBasis.FOR_PORTION -> {
                portionCalories = calories!!
                portionProtein = request.proteinInput
                portionCarbs = request.carbsInput
                portionFat = request.fatInput
                portionFiber = request.fiberInput
                portionSugar = request.sugarInput
                portionSalt = request.saltInput

                kcalPer100 = calories * factorTo100
                proteinPer100 = request.proteinInput?.times(factorTo100)
                carbsPer100 = request.carbsInput?.times(factorTo100)
                fatPer100 = request.fatInput?.times(factorTo100)
            }
        }

        return PortionCalculationResult.Valid(
            ComputedPortionNutrition(
                name = cleanName,
                baseUnitSymbol = resolvedBaseUnit,
                resolvedBaseAmount = resolvedBaseAmount,
                gramsPerPieceUsed = if (request.unit == EntryUnit.PIECE) pieceConversion else null,
                kcalPer100 = kcalPer100,
                proteinPer100 = proteinPer100,
                carbsPer100 = carbsPer100,
                fatPer100 = fatPer100,
                portionCalories = portionCalories,
                portionProtein = portionProtein,
                portionCarbs = portionCarbs,
                portionFat = portionFat,
                portionFiber = portionFiber,
                portionSugar = portionSugar,
                portionSalt = portionSalt
            )
        )
    }

    /** Display-only rounding: keeps calculation exact and rounds only when rendering UI. */
    fun displayKcal(value: Double): Int = value.roundToInt()

    fun displayMacroGrams(value: Double?, locale: Locale = Locale.getDefault()): String {
        if (value == null || !value.isFinite()) return "–"
        val roundedInt = kotlin.math.round(value)
        return if (abs(value - roundedInt) < 0.05) {
            "${roundedInt.toInt()} g"
        } else {
            String.format(locale, "%.1f g", value)
        }
    }
}
