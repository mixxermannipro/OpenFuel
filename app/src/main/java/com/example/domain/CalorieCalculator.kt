package com.example.domain

import com.example.data.local.UserProfileEntity
import kotlin.math.roundToInt

data class DailyNutritionTargets(
    val bmrKcal: Int,
    val baseConsumptionKcal: Int,
    val calorieDelta: Int,
    val activeCalories: Int,
    val targetKcal: Int,
    val isCappedAtMax: Boolean,
    val proteinTargetG: Int,
    val carbsTargetG: Int,
    val fatTargetG: Int
)

object CalorieCalculator {
    const val MIN_DELTA = -1000
    const val MAX_DELTA = 800
    const val MAX_DAILY_TARGET_KCAL = 3500
    const val MIN_DAILY_TARGET_KCAL = 1200

    /**
     * Mifflin-St Jeor equation for BMR (Grundumsatz) + everyday consumption without sports-watch active calories.
     * Goal: "Fett verlieren ohne Muskelverlust" -> high muscle-sparing protein target, healthy fat floor, remaining carbs.
     */
    fun calculate(profile: UserProfileEntity, activeCalories: Int): DailyNutritionTargets {
        val sexOffset = if (profile.sex == "FEMALE") -161.0 else 5.0
        val bmr = (10.0 * profile.weightKg + 6.25 * profile.heightCm - 5.0 * profile.age + sexOffset)
            .roundToInt()
            .coerceAtLeast(1000)

        // Everyday consumption without separate sports active calories
        val baseConsumption = (bmr * profile.activityFactor).roundToInt()
        val clampedDelta = profile.calorieDelta.coerceIn(MIN_DELTA, MAX_DELTA)
        val clampedActive = activeCalories.coerceAtLeast(0)

        val uncappedTarget = baseConsumption + clampedDelta + clampedActive
        val isCapped = uncappedTarget > MAX_DAILY_TARGET_KCAL
        val targetKcal = uncappedTarget.coerceIn(MIN_DAILY_TARGET_KCAL, MAX_DAILY_TARGET_KCAL)

        // Muscle-preserving macro distribution ("Fett verlieren ohne Muskelverlust")
        // In deficit: 2.0 g/kg protein; at maintenance/surplus: 1.8 g/kg protein
        val proteinPerKg = if (clampedDelta < 0) 2.0 else 1.8
        val rawProteinG = (profile.weightKg * proteinPerKg).roundToInt()
        val maxProteinFromKcal = ((targetKcal * 0.42) / 4.0).roundToInt()
        val proteinG = rawProteinG.coerceIn(80, maxProteinFromKcal.coerceAtLeast(80))

        // Healthy hormone-supporting fat floor (~0.8 g/kg, ~25-30% of kcal)
        val rawFatG = (profile.weightKg * 0.8).roundToInt()
        val maxFatFromKcal = ((targetKcal * 0.32) / 9.0).roundToInt()
        val fatG = rawFatG.coerceIn(45, maxFatFromKcal.coerceAtLeast(45))

        // Carbs fill the remaining energy budget
        val remainingKcal = (targetKcal - proteinG * 4 - fatG * 9).coerceAtLeast(200)
        val carbsG = (remainingKcal / 4.0).roundToInt()

        return DailyNutritionTargets(
            bmrKcal = bmr,
            baseConsumptionKcal = baseConsumption,
            calorieDelta = clampedDelta,
            activeCalories = clampedActive,
            targetKcal = targetKcal,
            isCappedAtMax = isCapped,
            proteinTargetG = proteinG,
            carbsTargetG = carbsG,
            fatTargetG = fatG
        )
    }
}
