package com.example.domain

import com.example.data.model.MicroNutrients
import java.util.Locale
import kotlin.math.abs

enum class NutritionBasis(val storageKey: String, val defaultUnitSymbol: String) {
    PER_100G("PER_100G", "g"),
    PER_100ML("PER_100ML", "ml"),
    PER_SERVING("PER_SERVING", "g");

    companion object {
        fun fromKey(raw: String?): NutritionBasis = when (raw?.trim()?.uppercase(Locale.ROOT)) {
            "PER_100ML", "100ML", "100 ML", "ML" -> PER_100ML
            "PER_SERVING", "SERVING", "PORTION", "PRO PORTION", "PER PORTION" -> PER_SERVING
            else -> PER_100G
        }
    }
}

enum class EnergyUnit(val storageKey: String, val symbol: String) {
    KCAL("KCAL", "kcal"),
    KJ("KJ", "kJ");

    companion object {
        fun fromKey(raw: String?): EnergyUnit = when (raw?.trim()?.uppercase(Locale.ROOT)) {
            "KJ", "KILOJOULE", "KILOJOULES" -> KJ
            else -> KCAL
        }
    }
}

enum class SaltUnit(val storageKey: String, val symbol: String) {
    G("G", "g"),
    MG("MG", "mg");

    companion object {
        fun fromKey(raw: String?): SaltUnit = when (raw?.trim()?.uppercase(Locale.ROOT)) {
            "MG", "MILLIGRAM", "MILLIGRAMS" -> MG
            else -> G
        }
    }
}

enum class LabelValidationError {
    MISSING_NAME,
    MISSING_ENERGY,
    INVALID_SERVING_SIZE,
    NEGATIVE_VALUE
}

data class LabelNutritionDraft(
    val barcode: String? = null,
    val name: String = "",
    val brand: String = "",
    val basis: NutritionBasis = NutritionBasis.PER_100G,
    val servingSizeAmount: Double? = 100.0,
    val servingUnit: String = "g",
    val energyValue: Double? = null,
    val energyUnit: EnergyUnit = EnergyUnit.KCAL,
    val protein: Double? = null,
    val carbs: Double? = null,
    val fat: Double? = null,
    val fiber: Double? = null,
    val sugar: Double? = null,
    val saltValue: Double? = null,
    val saltUnit: SaltUnit = SaltUnit.G,
    val microsPerBasis: MicroNutrients = MicroNutrients.EMPTY
) {
    val effectiveUnitSymbol: String
        get() = when (basis) {
            NutritionBasis.PER_100G -> "g"
            NutritionBasis.PER_100ML -> "ml"
            NutritionBasis.PER_SERVING -> if (servingUnit.equals("ml", ignoreCase = true)) "ml" else "g"
        }

    val missingCoreFields: Set<String>
        get() = buildSet {
            if (energyValue == null) add("energy")
            if (protein == null) add("protein")
            if (carbs == null) add("carbs")
            if (fat == null) add("fat")
        }
}

data class NormalizedPersonalProduct(
    val barcode: String?,
    val name: String,
    val brand: String,
    val basis: NutritionBasis,
    val servingSizeAmount: Double,
    val servingUnit: String,
    val preferredEnergyUnit: EnergyUnit,
    val preferredSaltUnit: SaltUnit,
    val kcalPer100: Double,
    val proteinPer100: Double?,
    val carbsPer100: Double?,
    val fatPer100: Double?,
    val fiberPer100: Double?,
    val sugarPer100: Double?,
    val saltPer100: Double?,
    val microsPer100: MicroNutrients
) {
    val defaultPortionAmount: Double
        get() = servingSizeAmount.takeIf { it > 0.0 } ?: 100.0
}

sealed class LabelNormalizationResult {
    data class Success(val product: NormalizedPersonalProduct) : LabelNormalizationResult()
    data class Invalid(val errors: Set<LabelValidationError>) : LabelNormalizationResult()
}

/**
 * Pure deterministic normalization and unit conversion engine for nutrition labels and
 * personal products. Unreadable or missing values stay strictly null instead of silently
 * becoming zero.
 */
object LabelNutritionNormalizer {
    const val KJ_PER_KCAL = 4.184
    const val MG_PER_GRAM = 1000.0

    fun normalizeBarcode(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val digits = raw.trim().filter { it.isDigit() }
        return digits.ifEmpty { null }
    }

    /**
     * Parses a user or OCR decimal token. Blank, unreadable markers ("-", "?", "n/a"),
     * malformed strings, NaN, or infinite values return null (missing) rather than 0.0.
     * Negative values are returned as-is when [allowNegative] is true so validation can report them,
     * otherwise null.
     */
    fun parseOptionalDecimal(raw: String?, allowNegative: Boolean = false): Double? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim()
            .replace("\u00A0", " ")
            .replace(" ", "")
            .replace(",", ".")
        if (cleaned.isEmpty() || cleaned == "-" || cleaned == "–" || cleaned == "?" ||
            cleaned.equals("n/a", ignoreCase = true) || cleaned.equals("null", ignoreCase = true)
        ) {
            return null
        }
        val parsed = cleaned.toDoubleOrNull() ?: return null
        if (!parsed.isFinite()) return null
        if (!allowNegative && parsed < 0.0) return null
        return parsed
    }

    fun kjToKcal(kj: Double): Double = kj / KJ_PER_KCAL

    fun kcalToKj(kcal: Double): Double = kcal * KJ_PER_KCAL

    fun mgToGrams(mg: Double): Double = mg / MG_PER_GRAM

    fun gramsToMg(grams: Double): Double = grams * MG_PER_GRAM

    fun convertEnergy(value: Double?, from: EnergyUnit, to: EnergyUnit): Double? {
        if (value == null) return null
        if (from == to) return value
        return when (to) {
            EnergyUnit.KCAL -> kjToKcal(value)
            EnergyUnit.KJ -> kcalToKj(value)
        }
    }

    fun convertSalt(value: Double?, from: SaltUnit, to: SaltUnit): Double? {
        if (value == null) return null
        if (from == to) return value
        return when (to) {
            SaltUnit.G -> mgToGrams(value)
            SaltUnit.MG -> gramsToMg(value)
        }
    }

    fun scalePer100(per100: Double, portionAmount: Double): Double =
        per100 * (portionAmount / 100.0)

    fun scaleOptionalPer100(per100: Double?, portionAmount: Double): Double? =
        per100?.times(portionAmount / 100.0)

    fun normalize(draft: LabelNutritionDraft): LabelNormalizationResult {
        val errors = linkedSetOf<LabelValidationError>()

        val trimmedName = draft.name.trim()
        if (trimmedName.isEmpty()) {
            errors.add(LabelValidationError.MISSING_NAME)
        }

        val energy = draft.energyValue
        if (energy == null || !energy.isFinite()) {
            errors.add(LabelValidationError.MISSING_ENERGY)
        } else if (energy < 0.0) {
            errors.add(LabelValidationError.NEGATIVE_VALUE)
        }

        val optionalNumericFields = listOf(
            draft.protein,
            draft.carbs,
            draft.fat,
            draft.fiber,
            draft.sugar,
            draft.saltValue
        )
        if (optionalNumericFields.any { it != null && (!it.isFinite() || it < 0.0) }) {
            errors.add(LabelValidationError.NEGATIVE_VALUE)
        }

        val servingAmount = draft.servingSizeAmount
        if (draft.basis == NutritionBasis.PER_SERVING) {
            if (servingAmount == null || !servingAmount.isFinite() || servingAmount <= 0.0) {
                errors.add(LabelValidationError.INVALID_SERVING_SIZE)
            }
        } else if (servingAmount != null && (!servingAmount.isFinite() || servingAmount <= 0.0)) {
            errors.add(LabelValidationError.INVALID_SERVING_SIZE)
        }

        if (errors.isNotEmpty()) {
            return LabelNormalizationResult.Invalid(errors)
        }

        val resolvedServing = servingAmount ?: 100.0
        val scaleTo100 = when (draft.basis) {
            NutritionBasis.PER_100G, NutritionBasis.PER_100ML -> 1.0
            NutritionBasis.PER_SERVING -> 100.0 / resolvedServing
        }

        val kcalInBasis = convertEnergy(energy!!, draft.energyUnit, EnergyUnit.KCAL)!!
        val saltInBasisGrams = convertSalt(draft.saltValue, draft.saltUnit, SaltUnit.G)

        val unitSymbol = draft.effectiveUnitSymbol

        return LabelNormalizationResult.Success(
            NormalizedPersonalProduct(
                barcode = normalizeBarcode(draft.barcode),
                name = trimmedName,
                brand = draft.brand.trim(),
                basis = draft.basis,
                servingSizeAmount = resolvedServing,
                servingUnit = unitSymbol,
                preferredEnergyUnit = draft.energyUnit,
                preferredSaltUnit = draft.saltUnit,
                kcalPer100 = kcalInBasis * scaleTo100,
                proteinPer100 = draft.protein?.times(scaleTo100),
                carbsPer100 = draft.carbs?.times(scaleTo100),
                fatPer100 = draft.fat?.times(scaleTo100),
                fiberPer100 = draft.fiber?.times(scaleTo100),
                sugarPer100 = draft.sugar?.times(scaleTo100),
                saltPer100 = saltInBasisGrams?.times(scaleTo100),
                microsPer100 = draft.microsPerBasis.scaled(scaleTo100)
            )
        )
    }

    fun formatEditableNumber(value: Double?, maxDecimals: Int = 1): String {
        if (value == null || !value.isFinite()) return ""
        val roundedInt = kotlin.math.round(value)
        if (abs(value - roundedInt) < 1e-6) {
            return roundedInt.toLong().toString()
        }
        return String.format(Locale.US, "%.${maxDecimals}f", value)
            .trimEnd('0')
            .trimEnd('.')
    }
}
