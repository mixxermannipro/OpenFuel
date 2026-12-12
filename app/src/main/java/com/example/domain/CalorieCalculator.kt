package com.example.domain

import com.example.data.local.DailyCalorieSummaryRow
import com.example.data.local.UserProfileEntity
import com.example.data.local.WeightLogEntity
import kotlin.math.abs
import kotlin.math.roundToInt

data class DailyNutritionTargets(
    val bmrKcal: Int,
    val baseConsumptionKcal: Int,
    val adaptiveOffsetKcal: Int,
    val calorieDelta: Int,
    val activeCalories: Int,
    val targetKcal: Int,
    val isCappedAtMax: Boolean,
    val isAtSafetyFloor: Boolean = false,
    val proteinTargetG: Int,
    val carbsTargetG: Int,
    val fatTargetG: Int
)

data class AdaptiveInsight(
    val isActive: Boolean,
    val offsetKcal: Int,
    val estimatedRealTdee: Int?,
    val loggedDaysUsed: Int,
    val weightEntriesUsed: Int
)

data class WeeklyReviewSummary(
    val proteinDaysHit: Int,
    val trackedDays: Int,
    val bestDayDate: String?,
    val bestDayKcal: Int?,
    val weightTrendKg: Double?
)

object CalorieCalculator {
    const val MIN_DELTA = -1000
    const val MAX_DELTA = 800
    const val MAX_DAILY_TARGET_KCAL = 3500
    const val MIN_DAILY_TARGET_FEMALE = 1250
    const val MIN_DAILY_TARGET_MALE = 1400

    fun calculate(
        profile: UserProfileEntity,
        activeCalories: Int,
        adaptiveOffsetKcal: Int = 0
    ): DailyNutritionTargets {
        val sexOffset = if (profile.sex == "FEMALE") -161.0 else 5.0
        val resolvedAge = profile.resolvedAge()
        val bmr = (10.0 * profile.weightKg + 6.25 * profile.heightCm - 5.0 * resolvedAge + sexOffset)
            .roundToInt()
            .coerceAtLeast(1000)

        val rawBase = (bmr * profile.activityFactor).roundToInt()
        val appliedAdaptive = if (profile.adaptiveEnabled) adaptiveOffsetKcal.coerceIn(-250, 250) else 0
        val baseConsumption = (rawBase + appliedAdaptive).coerceAtLeast(1150)

        val clampedDelta = profile.calorieDelta.coerceIn(MIN_DELTA, MAX_DELTA)
        val clampedActive = activeCalories.coerceAtLeast(0)

        val safeFloor = maxOf(
            if (profile.sex == "FEMALE") MIN_DAILY_TARGET_FEMALE else MIN_DAILY_TARGET_MALE,
            (bmr * 0.85).roundToInt()
        )

        val uncappedTarget = baseConsumption + clampedDelta + clampedActive
        val isCapped = uncappedTarget > MAX_DAILY_TARGET_KCAL
        val isAtFloor = uncappedTarget < safeFloor
        val targetKcal = uncappedTarget.coerceIn(safeFloor, MAX_DAILY_TARGET_KCAL)

        val proteinPerKg = if (clampedDelta < 0) 2.0 else 1.8
        val rawProteinG = (profile.weightKg * proteinPerKg).roundToInt()
        val maxProteinFromKcal = ((targetKcal * 0.42) / 4.0).roundToInt()
        val proteinG = rawProteinG.coerceIn(80, maxProteinFromKcal.coerceAtLeast(80))

        val rawFatG = (profile.weightKg * 0.8).roundToInt()
        val maxFatFromKcal = ((targetKcal * 0.32) / 9.0).roundToInt()
        val fatG = rawFatG.coerceIn(45, maxFatFromKcal.coerceAtLeast(45))

        val remainingKcal = (targetKcal - proteinG * 4 - fatG * 9).coerceAtLeast(200)
        val carbsG = (remainingKcal / 4.0).roundToInt()

        return DailyNutritionTargets(
            bmrKcal = bmr,
            baseConsumptionKcal = baseConsumption,
            adaptiveOffsetKcal = appliedAdaptive,
            calorieDelta = clampedDelta,
            activeCalories = clampedActive,
            targetKcal = targetKcal,
            isCappedAtMax = isCapped,
            isAtSafetyFloor = isAtFloor,
            proteinTargetG = proteinG,
            carbsTargetG = carbsG,
            fatTargetG = fatG
        )
    }

    /**
     * Learns real TDEE from logged intake and weight change trend over up to 28 days.
     * Applies a gentle, damped adjustment (-250..+250 kcal) so daily goals adapt cleanly.
     */
    fun computeAdaptiveInsight(
        profile: UserProfileEntity,
        summaries30: List<DailyCalorieSummaryRow>,
        weights: List<WeightLogEntity>
    ): AdaptiveInsight {
        val validSummaries = summaries30.filter { it.totalCalories >= 600.0 }
        val recentWeights = weights.takeLast(14)

        if (!profile.adaptiveEnabled || validSummaries.size < 5 || recentWeights.size < 2) {
            return AdaptiveInsight(
                isActive = false,
                offsetKcal = 0,
                estimatedRealTdee = null,
                loggedDaysUsed = validSummaries.size,
                weightEntriesUsed = recentWeights.size
            )
        }

        val firstW = recentWeights.first()
        val lastW = recentWeights.last()
        val daySpan = ((lastW.updatedAt - firstW.updatedAt) / 86_400_000.0).coerceAtLeast(
            (recentWeights.size - 1).toDouble()
        )
        if (daySpan < 4.0) {
            return AdaptiveInsight(
                isActive = false,
                offsetKcal = 0,
                estimatedRealTdee = null,
                loggedDaysUsed = validSummaries.size,
                weightEntriesUsed = recentWeights.size
            )
        }

        val avgIntake = validSummaries.map { it.totalCalories }.average()
        val weightChangeKg = lastW.weightKg - firstW.weightKg
        // ~7700 kcal per kg body tissue
        val dailyEnergyBalance = (weightChangeKg * 7700.0) / daySpan
        val impliedRealTdee = (avgIntake - dailyEnergyBalance).roundToInt().coerceIn(1200, 4200)

        val baseline = calculate(profile.copy(adaptiveEnabled = false), 0).baseConsumptionKcal
        val rawDiff = impliedRealTdee - baseline
        // Dampen by 40% and clamp to +/- 250 kcal for calm, non-jittery adaptation
        val gentleOffset = ((rawDiff * 0.4).roundToInt() / 10) * 10
        val clampedOffset = gentleOffset.coerceIn(-250, 250)

        return AdaptiveInsight(
            isActive = true,
            offsetKcal = clampedOffset,
            estimatedRealTdee = impliedRealTdee,
            loggedDaysUsed = validSummaries.size,
            weightEntriesUsed = recentWeights.size
        )
    }

    fun computeWeeklyReview(
        days7: List<com.example.ui.viewmodel.DayBarPoint>,
        targetKcal: Int,
        proteinTargetG: Int,
        weights: List<WeightLogEntity>
    ): WeeklyReviewSummary {
        val activeDays = days7.filter { it.calories > 0 }
        val proteinHits = activeDays.count { it.protein >= (proteinTargetG * 0.90).roundToInt() }
        val bestDay = activeDays.minByOrNull { abs(it.calories - targetKcal) - (if (it.protein >= proteinTargetG) 120 else 0) }
        val weightTrend = if (weights.size >= 2) {
            val recent = weights.takeLast(7)
            if (recent.size >= 2) recent.last().weightKg - recent.first().weightKg else null
        } else null

        return WeeklyReviewSummary(
            proteinDaysHit = proteinHits,
            trackedDays = activeDays.size,
            bestDayDate = bestDay?.date,
            bestDayKcal = bestDay?.calories,
            weightTrendKg = weightTrend
        )
    }
}
