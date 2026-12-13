package com.example

import com.example.data.local.FoodEntryEntity
import com.example.data.local.RecipeEntity
import com.example.data.model.AiEstimatedItem
import com.example.data.model.AiEstimationResult
import com.example.data.model.AiProvider
import com.example.data.model.FoodSource
import com.example.data.model.MealType
import com.example.data.model.MicroNutrients
import com.example.data.model.SearchProduct
import com.example.domain.EnergyUnit
import com.example.domain.LabelNormalizationResult
import com.example.domain.LabelNutritionDraft
import com.example.domain.LabelNutritionNormalizer
import com.example.domain.LabelValidationError
import com.example.domain.NutritionBasis
import com.example.domain.NutritionTotals
import com.example.domain.SaltUnit
import com.example.ui.i18n.AppFormatting
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * Deterministic pure-JVM tests for:
 * - Metric/imperial display unit conversions (`AppFormatting`)
 * - Nutrition label normalization across 100 g, 100 ml, and per-serving bases
 * - Energy (`kcal` <-> `kJ`) and salt (`g` <-> `mg`) conversions
 * - Strict null preservation for unreadable/missing label fields (never coerced to 0)
 * - Meal/daily subtotals, product portion scaling, recipe serving scaling, and AI result sums
 */
class UnitsPortionsAndLabelNormalizerTest {

    @Test
    fun `metric and imperial formatting conversions match independent calculations`() {
        val metricDe = AppFormatting(AppLanguage.DE, Locale.GERMANY, UnitSystem.METRIC)
        val imperialUs = AppFormatting(AppLanguage.EN, Locale.US, UnitSystem.IMPERIAL)

        // Weight: 80.0 kg * 2.20462 = 176.3696 -> 176.4 lb
        assertEquals("80,0 kg", metricDe.formatWeight(80.0))
        assertEquals("176.4 lb", imperialUs.formatWeight(80.0))

        // Weight delta sign handling
        assertEquals("+0,5 kg", metricDe.formatWeightDelta(0.5))
        assertEquals("-1,0 kg", metricDe.formatWeightDelta(-1.0))
        assertEquals("+2.2 lb", imperialUs.formatWeightDelta(1.0))

        // Portions: 283.495 g / 28.3495 = 10.0 oz; 100 g / 28.3495 = 3.527 -> 3.5 oz
        assertEquals("150 g", metricDe.formatPortion(150.0))
        assertEquals("10.0 oz", imperialUs.formatPortion(283.495))
        assertEquals("3.5 oz", imperialUs.formatPortion(100.0))

        // Height: 178 cm / 2.54 = 70.078 -> 70 in = 5'10"; 183 cm / 2.54 = 72.047 -> 72 in = 6'0"
        assertEquals("178 cm", metricDe.formatHeight(178))
        assertEquals("5′10″", imperialUs.formatHeight(178))
        assertEquals("6′0″", imperialUs.formatHeight(183))
    }

    @Test
    fun `kJ to kcal and mg to g conversions are exact and reversible`() {
        // 1046 kJ / 4.184 = 250.0 kcal exactly
        assertEquals(250.0, LabelNutritionNormalizer.kjToKcal(1046.0), 1e-6)
        assertEquals(1046.0, LabelNutritionNormalizer.kcalToKj(250.0), 1e-6)
        assertEquals(
            250.0,
            LabelNutritionNormalizer.convertEnergy(1046.0, EnergyUnit.KJ, EnergyUnit.KCAL)!!,
            1e-6
        )
        assertNull(LabelNutritionNormalizer.convertEnergy(null, EnergyUnit.KJ, EnergyUnit.KCAL))

        // 450 mg / 1000 = 0.45 g
        assertEquals(0.45, LabelNutritionNormalizer.mgToGrams(450.0), 1e-9)
        assertEquals(450.0, LabelNutritionNormalizer.gramsToMg(0.45), 1e-9)
        assertEquals(
            0.45,
            LabelNutritionNormalizer.convertSalt(450.0, SaltUnit.MG, SaltUnit.G)!!,
            1e-9
        )
        assertNull(LabelNutritionNormalizer.convertSalt(null, SaltUnit.MG, SaltUnit.G))
    }

    @Test
    fun `unreadable or blank numeric tokens stay strictly null while explicit zero stays zero`() {
        assertNull(LabelNutritionNormalizer.parseOptionalDecimal(null))
        assertNull(LabelNutritionNormalizer.parseOptionalDecimal(""))
        assertNull(LabelNutritionNormalizer.parseOptionalDecimal("   "))
        assertNull(LabelNutritionNormalizer.parseOptionalDecimal("-"))
        assertNull(LabelNutritionNormalizer.parseOptionalDecimal("–"))
        assertNull(LabelNutritionNormalizer.parseOptionalDecimal("?"))
        assertNull(LabelNutritionNormalizer.parseOptionalDecimal("n/a"))
        assertNull(LabelNutritionNormalizer.parseOptionalDecimal("null"))
        assertNull(LabelNutritionNormalizer.parseOptionalDecimal("unlesbar"))
        assertNull(LabelNutritionNormalizer.parseOptionalDecimal("-5"))

        // Explicit zero and German decimal comma parse accurately
        assertEquals(0.0, LabelNutritionNormalizer.parseOptionalDecimal("0")!!, 1e-9)
        assertEquals(0.0, LabelNutritionNormalizer.parseOptionalDecimal("0,0")!!, 1e-9)
        assertEquals(12.5, LabelNutritionNormalizer.parseOptionalDecimal("12,5")!!, 1e-9)
        assertEquals(1046.0, LabelNutritionNormalizer.parseOptionalDecimal("1 046")!!, 1e-9)
        assertEquals(-5.0, LabelNutritionNormalizer.parseOptionalDecimal("-5", allowNegative = true)!!, 1e-9)
    }

    @Test
    fun `normalizing per serving in kJ and mg scales accurately to per 100 ml and preserves nulls`() {
        // Scenario: 250 ml oat barista drink printed per serving (250 ml):
        // Energy = 523 kJ (= 125.0 kcal per 250 ml -> 50.0 kcal per 100 ml)
        // Protein = 2.5 g per 250 ml -> 1.0 g per 100 ml
        // Carbs = 17.5 g per 250 ml -> 7.0 g per 100 ml
        // Fat = null (unreadable on label -> MUST stay null, NOT 0.0!)
        // Salt = 250 mg (= 0.25 g per 250 ml -> 0.1 g per 100 ml)
        // Calcium = 300 mg per 250 ml -> 120.0 mg per 100 ml
        val draft = LabelNutritionDraft(
            barcode = " 4001-234 567890 ",
            name = "Hafer Barista",
            brand = "Bio Hof",
            basis = NutritionBasis.PER_SERVING,
            servingSizeAmount = 250.0,
            servingUnit = "ml",
            energyValue = 523.0,
            energyUnit = EnergyUnit.KJ,
            protein = 2.5,
            carbs = 17.5,
            fat = null,
            fiber = null,
            sugar = 10.0,
            saltValue = 250.0,
            saltUnit = SaltUnit.MG,
            microsPerBasis = MicroNutrients(calciumMg = 300.0)
        )

        val result = LabelNutritionNormalizer.normalize(draft)
        assertTrue(result is LabelNormalizationResult.Success)
        val normalized = (result as LabelNormalizationResult.Success).product

        assertEquals("4001234567890", normalized.barcode)
        assertEquals(NutritionBasis.PER_SERVING, normalized.basis)
        assertEquals(250.0, normalized.servingSizeAmount, 1e-6)
        assertEquals("ml", normalized.servingUnit)
        assertEquals(EnergyUnit.KJ, normalized.preferredEnergyUnit)
        assertEquals(SaltUnit.MG, normalized.preferredSaltUnit)

        assertEquals(50.0, normalized.kcalPer100, 1e-6)
        assertEquals(1.0, normalized.proteinPer100!!, 1e-6)
        assertEquals(7.0, normalized.carbsPer100!!, 1e-6)
        assertNull("Unreadable fat must remain null, never 0.0", normalized.fatPer100)
        assertNull("Unreadable fiber must remain null", normalized.fiberPer100)
        assertEquals(4.0, normalized.sugarPer100!!, 1e-6)
        assertEquals(0.1, normalized.saltPer100!!, 1e-6)
        assertEquals(120.0, normalized.microsPer100.calciumMg!!, 1e-6)
        assertNull(normalized.microsPer100.eisenMg)
    }

    @Test
    fun `normalizer rejects invalid drafts with specific validation errors`() {
        val missingNameAndEnergy = LabelNutritionNormalizer.normalize(
            LabelNutritionDraft(name = "  ", energyValue = null)
        )
        assertTrue(missingNameAndEnergy is LabelNormalizationResult.Invalid)
        val errs1 = (missingNameAndEnergy as LabelNormalizationResult.Invalid).errors
        assertTrue(LabelValidationError.MISSING_NAME in errs1)
        assertTrue(LabelValidationError.MISSING_ENERGY in errs1)

        val badServingAndNegative = LabelNutritionNormalizer.normalize(
            LabelNutritionDraft(
                name = "Riegel",
                basis = NutritionBasis.PER_SERVING,
                servingSizeAmount = 0.0,
                energyValue = 180.0,
                protein = -3.0
            )
        )
        assertTrue(badServingAndNegative is LabelNormalizationResult.Invalid)
        val errs2 = (badServingAndNegative as LabelNormalizationResult.Invalid).errors
        assertTrue(LabelValidationError.INVALID_SERVING_SIZE in errs2)
        assertTrue(LabelValidationError.NEGATIVE_VALUE in errs2)
    }

    @Test
    fun `meal and daily subtotals aggregate accurately and preserve all-null optional nutrients`() {
        val entries = listOf(
            FoodEntryEntity(
                id = 1,
                date = "2026-04-12",
                mealType = MealType.FRUEHSTUECK.name,
                name = "Haferflocken",
                portionGrams = 80.0,
                calories = 296.0,
                protein = 10.8,
                carbs = 46.96,
                fat = 5.6,
                fiber = 8.0,
                sugar = null,
                salt = 0.02
            ),
            FoodEntryEntity(
                id = 2,
                date = "2026-04-12",
                mealType = MealType.FRUEHSTUECK.name,
                name = "Magerquark",
                portionGrams = 250.0,
                calories = 167.5,
                protein = 30.0,
                carbs = 10.0,
                fat = 0.5,
                fiber = null,
                sugar = null,
                salt = 0.25
            ),
            FoodEntryEntity(
                id = 3,
                date = "2026-04-12",
                mealType = MealType.ABENDESSEN.name,
                name = "Hähnchenbrust",
                portionGrams = 200.0,
                calories = 220.0,
                protein = 46.0,
                carbs = 0.0,
                fat = 2.4,
                fiber = null,
                sugar = null,
                salt = 0.3
            )
        )

        // Independent sums:
        // Breakfast: 296.0 + 167.5 = 463.5 kcal (rounded 464), P = 40.8, C = 56.96, F = 6.1, fiber = 8.0, sugar = null, salt = 0.27
        // Dinner: 220.0 kcal, P = 46.0, C = 0.0, F = 2.4, fiber = null, sugar = null, salt = 0.3
        // Total: 683.5 kcal (rounded 684), P = 86.8, C = 56.96, F = 8.5, fiber = 8.0, sugar = null, salt = 0.57
        val byMeal = NutritionTotals.computeMealSubtotals(entries)
        val breakfast = byMeal.getValue(MealType.FRUEHSTUECK)
        val lunch = byMeal.getValue(MealType.MITTAGESSEN)
        val dinner = byMeal.getValue(MealType.ABENDESSEN)
        val daily = NutritionTotals.computeSubtotal(entries)

        assertEquals(463.5, breakfast.calories, 1e-6)
        assertEquals(464, breakfast.roundedCalories)
        assertEquals(40.8, breakfast.protein, 1e-6)
        assertEquals(56.96, breakfast.carbs, 1e-6)
        assertEquals(6.1, breakfast.fat, 1e-6)
        assertEquals(8.0, breakfast.fiber!!, 1e-6)
        assertNull(breakfast.sugar)
        assertEquals(0.27, breakfast.salt!!, 1e-6)

        assertEquals(0.0, lunch.calories, 1e-6)
        assertNull(lunch.fiber)
        assertNull(lunch.salt)

        assertEquals(220.0, dinner.calories, 1e-6)
        assertNull(dinner.fiber)

        assertEquals(683.5, daily.calories, 1e-6)
        assertEquals(684, daily.roundedCalories)
        assertEquals(86.8, daily.protein, 1e-6)
        assertEquals(56.96, daily.carbs, 1e-6)
        assertEquals(8.5, daily.fat, 1e-6)
        assertEquals(8.0, daily.fiber!!, 1e-6)
        assertNull(daily.sugar)
        assertEquals(0.57, daily.salt!!, 1e-6)
    }

    @Test
    fun `product portion scaling and recipe serving scaling scale macros and micronutrients proportionally`() {
        // DOCUMENTED NOTE: Liquid products (unitSymbol = "ml") are stored numerically in
        // FoodEntryEntity.portionGrams and scaled via amount / 100.0 (1 ml treated numerically
        // like 1 g against per-100-ml values).
        val drink = SearchProduct(
            id = "personal_1",
            barcode = "4001234567890",
            name = "Isodrink",
            brand = "Sport",
            defaultGrams = 330.0,
            portionLabel = "330 ml",
            kcalPer100g = 24.0,
            proteinPer100g = 0.0,
            carbsPer100g = 6.0,
            fatPer100g = 0.0,
            fiberPer100g = null,
            sugarPer100g = 4.2,
            saltPer100g = 0.12,
            microsPer100g = MicroNutrients(magnesiumMg = 15.0, vitCMg = 12.0),
            source = FoodSource.PERSONAL,
            unitSymbol = "ml"
        )
        val scaledDrink = NutritionTotals.scaleProductPortion(drink, 250.0)
        // Factor = 2.5
        assertEquals(60.0, scaledDrink.calories, 1e-6)
        assertEquals(15.0, scaledDrink.carbs, 1e-6)
        assertNull(scaledDrink.fiber)
        assertEquals(10.5, scaledDrink.sugar!!, 1e-6)
        assertEquals(0.30, scaledDrink.salt!!, 1e-6)
        assertEquals(37.5, scaledDrink.micros.magnesiumMg!!, 1e-6)
        assertEquals(30.0, scaledDrink.micros.vitCMg!!, 1e-6)

        val recipe = RecipeEntity(
            id = 5,
            name = "Protein-Bowl",
            servings = 4,
            totalGrams = 1000.0,
            totalCalories = 1600.0,
            totalProtein = 120.0,
            totalCarbs = 160.0,
            totalFat = 40.0,
            totalFiber = 24.0,
            totalSugar = null,
            totalSalt = 3.2
        )
        val halfServing = NutritionTotals.scaleRecipeServings(
            recipe = recipe,
            servingsCount = 0.5,
            microParser = { MicroNutrients(eisenMg = 16.0, calciumMg = 400.0) }
        )
        // Factor = 0.5 / 4 = 0.125
        assertEquals(125.0, halfServing.portionAmount, 1e-6)
        assertEquals(200.0, halfServing.calories, 1e-6)
        assertEquals(15.0, halfServing.protein, 1e-6)
        assertEquals(20.0, halfServing.carbs, 1e-6)
        assertEquals(5.0, halfServing.fat, 1e-6)
        assertEquals(3.0, halfServing.fiber!!, 1e-6)
        assertNull(halfServing.sugar)
        assertEquals(0.4, halfServing.salt!!, 1e-6)
        assertEquals(2.0, halfServing.micros.eisenMg!!, 1e-6)
        assertEquals(50.0, halfServing.micros.calciumMg!!, 1e-6)

        val aiResult = AiEstimationResult(
            items = listOf(
                AiEstimatedItem(
                    id = "1",
                    name = "Breze",
                    brand = "",
                    portionGrams = 85.0,
                    kcalPer100g = 260.0,
                    proteinPer100g = 8.5,
                    carbsPer100g = 51.0,
                    fatPer100g = 2.0,
                    fiberPer100g = null,
                    sugarPer100g = null,
                    saltPer100g = null,
                    microsPer100g = MicroNutrients.EMPTY
                ),
                AiEstimatedItem(
                    id = "2",
                    name = "Butter",
                    brand = "",
                    portionGrams = 10.0,
                    kcalPer100g = 740.0,
                    proteinPer100g = 0.7,
                    carbsPer100g = 0.6,
                    fatPer100g = 82.0,
                    fiberPer100g = null,
                    sugarPer100g = null,
                    saltPer100g = null,
                    microsPer100g = MicroNutrients.EMPTY
                )
            ),
            durationSeconds = 1.2,
            providerUsed = AiProvider.GOOGLE,
            modelUsed = "test"
        )
        // Breze: 221.0 kcal, Butter: 74.0 kcal -> total = 295.0 kcal
        assertEquals(295.0, aiResult.totalKcal, 1e-6)
        assertEquals(7.295, aiResult.totalProtein, 1e-6)
        assertEquals(43.41, aiResult.totalCarbs, 1e-6)
        assertEquals(9.9, aiResult.totalFat, 1e-6)
    }
}
