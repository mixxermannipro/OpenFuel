package com.example.domain

import com.example.data.local.FoodEntryEntity
import com.example.data.local.RecipeEntity
import com.example.data.model.MealType
import com.example.data.model.MicroNutrients
import com.example.data.model.SearchProduct
import kotlin.math.roundToInt

data class NutritionSubtotal(
    val calories: Double,
    val roundedCalories: Int,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double?,
    val sugar: Double?,
    val salt: Double?,
    val micros: MicroNutrients,
    val knownProtein: Double? = protein,
    val knownCarbs: Double? = carbs,
    val knownFat: Double? = fat
)

data class ScaledNutritionValues(
    val portionAmount: Double,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double?,
    val sugar: Double?,
    val salt: Double?,
    val micros: MicroNutrients,
    val unitSymbol: String = "g",
    val proteinUnknown: Boolean = false,
    val carbsUnknown: Boolean = false,
    val fatUnknown: Boolean = false
)

/**
 * Pure deterministic subtotal and portion scaling calculations shared between UI state,
 * repository logging, and unit tests.
 */
object NutritionTotals {

    fun computeSubtotal(
        entries: List<FoodEntryEntity>,
        microParser: (String?) -> MicroNutrients = { MicroNutrients.EMPTY }
    ): NutritionSubtotal {
        val calories = entries.sumOf { it.calories }
        val knownProteins = entries.mapNotNull { it.knownProtein }
        val knownCarbsList = entries.mapNotNull { it.knownCarbs }
        val knownFats = entries.mapNotNull { it.knownFat }
        val protein = knownProteins.sum()
        val carbs = knownCarbsList.sum()
        val fat = knownFats.sum()
        val fibers = entries.mapNotNull { it.fiber }
        val sugars = entries.mapNotNull { it.sugar }
        val salts = entries.mapNotNull { it.salt }
        val micros = entries.fold(MicroNutrients.EMPTY) { acc, entry ->
            acc + microParser(entry.microsJson)
        }
        return NutritionSubtotal(
            calories = calories,
            roundedCalories = calories.roundToInt(),
            protein = protein,
            carbs = carbs,
            fat = fat,
            fiber = if (fibers.isEmpty()) null else fibers.sum(),
            sugar = if (sugars.isEmpty()) null else sugars.sum(),
            salt = if (salts.isEmpty()) null else salts.sum(),
            micros = micros,
            knownProtein = if (knownProteins.isEmpty()) null else protein,
            knownCarbs = if (knownCarbsList.isEmpty()) null else carbs,
            knownFat = if (knownFats.isEmpty()) null else fat
        )
    }

    fun groupByMeal(entries: List<FoodEntryEntity>): Map<MealType, List<FoodEntryEntity>> =
        MealType.entries.associateWith { meal ->
            entries.filter { it.mealType == meal.name }
        }

    fun computeMealSubtotals(
        entries: List<FoodEntryEntity>,
        microParser: (String?) -> MicroNutrients = { MicroNutrients.EMPTY }
    ): Map<MealType, NutritionSubtotal> =
        groupByMeal(entries).mapValues { (_, mealEntries) ->
            computeSubtotal(mealEntries, microParser)
        }

    fun scaleProductPortion(product: SearchProduct, portionAmount: Double): ScaledNutritionValues {
        val factor = portionAmount / 100.0
        return ScaledNutritionValues(
            portionAmount = portionAmount,
            calories = product.kcalPer100g * factor,
            protein = if (product.proteinUnknown) 0.0 else product.proteinPer100g * factor,
            carbs = if (product.carbsUnknown) 0.0 else product.carbsPer100g * factor,
            fat = if (product.fatUnknown) 0.0 else product.fatPer100g * factor,
            fiber = product.fiberPer100g?.times(factor),
            sugar = product.sugarPer100g?.times(factor),
            salt = product.saltPer100g?.times(factor),
            micros = product.microsPer100g.scaled(factor),
            unitSymbol = product.unitSymbol,
            proteinUnknown = product.proteinUnknown,
            carbsUnknown = product.carbsUnknown,
            fatUnknown = product.fatUnknown
        )
    }

    fun scaleRecipeServings(
        recipe: RecipeEntity,
        servingsCount: Double,
        microParser: (String?) -> MicroNutrients = { MicroNutrients.EMPTY }
    ): ScaledNutritionValues {
        val factor = servingsCount / recipe.servings.coerceAtLeast(1).toDouble()
        return ScaledNutritionValues(
            portionAmount = recipe.totalGrams * factor,
            calories = recipe.totalCalories * factor,
            protein = recipe.totalProtein * factor,
            carbs = recipe.totalCarbs * factor,
            fat = recipe.totalFat * factor,
            fiber = recipe.totalFiber?.times(factor),
            sugar = recipe.totalSugar?.times(factor),
            salt = recipe.totalSalt?.times(factor),
            micros = microParser(recipe.microsJson).scaled(factor)
        )
    }
}
