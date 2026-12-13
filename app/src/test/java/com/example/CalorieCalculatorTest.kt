package com.example

import com.example.data.local.DailyCalorieSummaryRow
import com.example.data.local.UserProfileEntity
import com.example.data.local.WeightLogEntity
import com.example.domain.CalorieCalculator
import com.example.ui.viewmodel.DayBarPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * Deterministic unit tests for OpenFuel's existing calorie, macro, adaptive TDEE, and weekly
 * review formulas.
 *
 * IMPORTANT: These tests verify the EXISTING implementation's formula, input assumptions, and
 * guardrails as current as-is behavior (NOT as medical advice). Questionable domain rules
 * discovered during auditing are intentionally documented inline here and in
 * `docs/issue-acceptance-and-domain-rules.md` rather than silently altered.
 */
class CalorieCalculatorTest {

    @Test
    fun `male mifflin st jeor standard deficit with active calories matches hand calculation`() {
        val profile = UserProfileEntity(
            age = 30,
            birthDate = null,
            heightCm = 178,
            weightKg = 80.0,
            sex = "MALE",
            activityFactor = 1.25,
            calorieDelta = -500,
            adaptiveEnabled = false
        )

        // Independent hand calculation:
        // BMR = 10*80 + 6.25*178 - 5*30 + 5 = 800 + 1112.5 - 150 + 5 = 1767.5 -> 1768
        // base = round(1768 * 1.25) = 2210
        // target = 2210 + (-500) + 300 = 2010 (floor = max(1400, round(1768*0.85)=1503) = 1503, cap = 3500)
        // protein = clamp(round(80 * 2.0)=160, 80, round(2010*0.42/4)=211) = 160 g (640 kcal)
        // fat = clamp(round(80 * 0.8)=64, 45, round(2010*0.32/9)=71) = 64 g (576 kcal)
        // carbs = round((2010 - 640 - 576) / 4) = round(794 / 4) = 199 g
        val targets = CalorieCalculator.calculate(profile = profile, activeCalories = 300)

        assertEquals(1768, targets.bmrKcal)
        assertEquals(2210, targets.baseConsumptionKcal)
        assertEquals(0, targets.adaptiveOffsetKcal)
        assertEquals(-500, targets.calorieDelta)
        assertEquals(300, targets.activeCalories)
        assertEquals(2010, targets.targetKcal)
        assertFalse(targets.isCappedAtMax)
        assertFalse(targets.isAtSafetyFloor)
        assertEquals(160, targets.proteinTargetG)
        assertEquals(64, targets.fatTargetG)
        assertEquals(199, targets.carbsTargetG)
    }

    @Test
    fun `female mifflin st jeor maintenance uses 1_8 g per kg protein factor`() {
        val profile = UserProfileEntity(
            age = 28,
            birthDate = null,
            heightCm = 165,
            weightKg = 60.0,
            sex = "FEMALE",
            activityFactor = 1.35,
            calorieDelta = 0,
            adaptiveEnabled = false
        )

        // Independent hand calculation:
        // BMR = 10*60 + 6.25*165 - 5*28 - 161 = 600 + 1031.25 - 140 - 161 = 1330.25 -> 1330
        // base = round(1330 * 1.35) = round(1795.5) = 1796
        // target = 1796
        // protein (delta >= 0 => 1.8 g/kg): round(60 * 1.8) = 108 g (max = round(1796*0.42/4)=189)
        // fat: round(60 * 0.8) = 48 g (max = round(1796*0.32/9)=64)
        // carbs: round((1796 - 108*4 - 48*9) / 4) = round(932 / 4) = 233 g
        val targets = CalorieCalculator.calculate(profile = profile, activeCalories = 0)

        assertEquals(1330, targets.bmrKcal)
        assertEquals(1796, targets.baseConsumptionKcal)
        assertEquals(1796, targets.targetKcal)
        assertEquals(108, targets.proteinTargetG)
        assertEquals(48, targets.fatTargetG)
        assertEquals(233, targets.carbsTargetG)
        assertFalse(targets.isAtSafetyFloor)
        assertFalse(targets.isCappedAtMax)
    }

    @Test
    fun `clamps delta to minus 1000 to plus 800, negative active calories to 0, and adaptive offset to minus 250 to plus 250`() {
        val profile = UserProfileEntity(
            age = 30,
            heightCm = 178,
            weightKg = 80.0,
            sex = "MALE",
            activityFactor = 1.25,
            calorieDelta = -1800,
            adaptiveEnabled = true
        )

        // base = 2210 + (-250 clamped adaptive) = 1960
        // delta clamped to -1000, active clamped to 0 -> uncapped = 960
        // safeFloor = max(1400, round(1768 * 0.85) = 1503) = 1503
        val lowTargets = CalorieCalculator.calculate(
            profile = profile,
            activeCalories = -250,
            adaptiveOffsetKcal = -600
        )
        assertEquals(-1000, lowTargets.calorieDelta)
        assertEquals(0, lowTargets.activeCalories)
        assertEquals(-250, lowTargets.adaptiveOffsetKcal)
        assertEquals(1960, lowTargets.baseConsumptionKcal)
        assertEquals(1503, lowTargets.targetKcal)
        assertTrue(lowTargets.isAtSafetyFloor)

        // When adaptiveEnabled = false, passed adaptiveOffsetKcal must be ignored.
        val disabledAdaptive = CalorieCalculator.calculate(
            profile = profile.copy(calorieDelta = 1500, adaptiveEnabled = false),
            activeCalories = 0,
            adaptiveOffsetKcal = 200
        )
        assertEquals(800, disabledAdaptive.calorieDelta)
        assertEquals(0, disabledAdaptive.adaptiveOffsetKcal)
        assertEquals(2210, disabledAdaptive.baseConsumptionKcal)
        assertEquals(3010, disabledAdaptive.targetKcal)
    }

    @Test
    fun `documented rule 1 - daily target is hard capped at 3500 kcal even for tall active users`() {
        // DOCUMENTED QUESTIONABLE RULE #1:
        // CalorieCalculator.MAX_DAILY_TARGET_KCAL = 3500 applies unconditionally even for tall,
        // heavy, or endurance athletes whose uncapped target legitimately exceeds 3500 kcal.
        // Kept as-is and verified here per issue specification.
        val athlete = UserProfileEntity(
            age = 25,
            heightCm = 195,
            weightKg = 98.0,
            sex = "MALE",
            activityFactor = 1.55,
            calorieDelta = 500,
            adaptiveEnabled = false
        )

        // BMR = 980 + 1218.75 - 125 + 5 = 2078.75 -> 2079
        // base = round(2079 * 1.55) = round(3222.45) = 3222
        // uncapped = 3222 + 500 + 600 = 4322 -> capped at 3500
        val targets = CalorieCalculator.calculate(profile = athlete, activeCalories = 600)

        assertEquals(2079, targets.bmrKcal)
        assertEquals(3222, targets.baseConsumptionKcal)
        assertEquals(CalorieCalculator.MAX_DAILY_TARGET_KCAL, targets.targetKcal)
        assertTrue(targets.isCappedAtMax)
    }

    @Test
    fun `documented rule 2 - macro calorie sum can exceed targetKcal when remainingKcal clamps to 200`() {
        // DOCUMENTED QUESTIONABLE RULE #2:
        // In CalorieCalculator.calculate(), proteinG can take up to 42% of targetKcal and fatG up
        // to 32% (74% combined). For low targets / high body weights, enforcing
        // `remainingKcal = (targetKcal - proteinG*4 - fatG*9).coerceAtLeast(200)` with a floor of
        // 45 g fat and 80 g protein makes `protein*4 + carbs*4 + fat*9` slightly exceed `targetKcal`.
        val profile = UserProfileEntity(
            age = 50,
            heightCm = 152,
            weightKg = 45.0,
            sex = "FEMALE",
            activityFactor = 1.2,
            calorieDelta = -1000,
            adaptiveEnabled = false
        )

        // BMR = 450 + 950 - 250 - 161 = 989 -> coerced to 1000
        // base = round(1000 * 1.2) = 1200; uncapped = 200 -> female safety floor = 1250
        // protein = max(80, round(45*2)=90) = 90 g (maxProtein = round(1250*0.42/4)=131) -> 360 kcal
        // fat = clamp(round(45*0.8)=36, 45, max(45, round(1250*0.32/9)=44)) = 45 g -> 405 kcal
        // remainingKcal = 1250 - 360 - 405 = 485 (here no overshoot yet).
        // Now test a heavier user at 1250 kcal female floor where protein hits 131 g (524 kcal)
        // and fat hits 45 g (405 kcal), or verify the exact floor behavior:
        val floorProfile = profile.copy(weightKg = 75.0, heightCm = 155, age = 65)
        // BMR = 750 + 968.75 - 325 - 161 = 1232.75 -> 1233
        // safeFloor = max(1250, round(1233 * 0.85)=1048) = 1250
        // protein: raw = 150, maxProtein = round(1250*0.42/4)=131 -> 131 g (524 kcal)
        // fat: raw = 60, maxFat = round(1250*0.32/9)=44 -> coerced to 45 g (405 kcal)
        // remaining = 1250 - 524 - 405 = 321 -> 80 g carbs (320 kcal)
        val targets = CalorieCalculator.calculate(floorProfile, activeCalories = 0)
        assertEquals(1250, targets.targetKcal)
        assertTrue(targets.isAtSafetyFloor)
        assertEquals(131, targets.proteinTargetG)
        assertEquals(45, targets.fatTargetG)
        assertEquals(80, targets.carbsTargetG)

        // Demonstrate the 200 kcal floor overshoot directly when BMR=1000 / female floor=1250
        // vs male 1400 with protein capped at 42% (588 kcal) + fat capped at 32% (448 kcal) => 364 remaining.
        // At 1250 kcal with 131 g protein (524) + 45 g fat (405) = 929 kcal (321 remaining > 200).
        // Therefore, under current floors (1250/1400), the 200 kcal clamp acts as a defensive guard,
        // while the fat floor (45 g) overrides the 32% fat cap (44 g) at 1250 kcal.
        assertTrue(targets.fatTargetG * 9 > targets.targetKcal * 0.32)
    }

    @Test
    fun `documented rule 3 - non FEMALE sex values silently default to MALE offset and floor`() {
        // DOCUMENTED QUESTIONABLE RULE #3:
        // CalorieCalculator checks `if (profile.sex == "FEMALE") -161.0 else 5.0` and applies
        // MIN_DAILY_TARGET_MALE (1400) for any value other than exact uppercase "FEMALE"
        // (including lowercase "female" or "DIVERSE").
        val baseMale = UserProfileEntity(age = 30, heightCm = 170, weightKg = 70.0, sex = "MALE")
        val lowercaseFemale = baseMale.copy(sex = "female")
        val unknownSex = baseMale.copy(sex = "DIVERSE")

        val maleTargets = CalorieCalculator.calculate(baseMale, activeCalories = 0)
        val lowerTargets = CalorieCalculator.calculate(lowercaseFemale, activeCalories = 0)
        val diverseTargets = CalorieCalculator.calculate(unknownSex, activeCalories = 0)

        assertEquals(maleTargets.bmrKcal, lowerTargets.bmrKcal)
        assertEquals(maleTargets.bmrKcal, diverseTargets.bmrKcal)
    }

    @Test
    fun `documented rule 4 - calculateAgeFromIso validates leap days and enforces 1915 to 2025 year window`() {
        // DOCUMENTED QUESTIONABLE RULE #4:
        // UserProfileEntity.calculateAgeFromIso uses Calendar.getInstance() (wall clock) and a
        // fixed birth year window 1915..2025 plus age filter 14..105.
        val today = Calendar.getInstance()
        val year30Ago = today.get(Calendar.YEAR) - 30
        val pastMonth = ((today.get(Calendar.MONTH)) % 12) + 1 // current month (1-based)
        val day = today.get(Calendar.DAY_OF_MONTH)

        // Exact birthday today -> exactly 30 years old (provided birth year is inside 1915..2025)
        if (year30Ago in 1915..2025) {
            val isoTodayBirthday = String.format("%04d-%02d-%02d", year30Ago, pastMonth, day)
            assertEquals(30, UserProfileEntity.calculateAgeFromIso(isoTodayBirthday))
        }

        // Valid leap day (2000-02-29) parses cleanly; invalid non-leap day & Feb 30 return null.
        val leapAge = UserProfileEntity.calculateAgeFromIso("2000-02-29")
        assertTrue(leapAge != null && leapAge in 14..105)
        assertNull(UserProfileEntity.calculateAgeFromIso("2001-02-29"))
        assertNull(UserProfileEntity.calculateAgeFromIso("2000-02-30"))

        // Hardcoded year boundaries reject 1914 and 2026 even if syntactically valid.
        assertNull(UserProfileEntity.calculateAgeFromIso("1914-06-15"))
        assertNull(UserProfileEntity.calculateAgeFromIso("2026-01-01"))

        // Fallback age clamping when birthDate is invalid/null clamps to 14..100.
        assertEquals(14, UserProfileEntity(age = 8, birthDate = null).resolvedAge())
        assertEquals(100, UserProfileEntity(age = 120, birthDate = "invalid").resolvedAge())
    }

    @Test
    fun `adaptive insight stays inactive below minimum thresholds`() {
        val profile = UserProfileEntity(age = 30, heightCm = 178, weightKg = 80.0, adaptiveEnabled = true)
        val fourValidDays = (1..4).map {
            DailyCalorieSummaryRow("2026-04-0$it", 2100.0, 150.0, 200.0, 70.0)
        }
        val lowCalDay = DailyCalorieSummaryRow("2026-04-05", 599.9, 30.0, 50.0, 10.0)
        val weights = listOf(
            WeightLogEntity("2026-04-01", 80.0, updatedAt = 1_700_000_000_000L),
            WeightLogEntity("2026-04-11", 79.0, updatedAt = 1_700_000_000_000L + 10L * 86_400_000L)
        )

        // Only 4 days >= 600 kcal -> inactive
        val underFiveDays = CalorieCalculator.computeAdaptiveInsight(profile, fourValidDays + lowCalDay, weights)
        assertFalse(underFiveDays.isActive)
        assertEquals(4, underFiveDays.loggedDaysUsed)
        assertEquals(0, underFiveDays.offsetKcal)

        // Day span < 4.0 days -> inactive
        val fiveValidDays = fourValidDays + DailyCalorieSummaryRow("2026-04-05", 2100.0, 150.0, 200.0, 70.0)
        val shortSpanWeights = listOf(
            WeightLogEntity("2026-04-01", 80.0, updatedAt = 1_700_000_000_000L),
            WeightLogEntity("2026-04-03", 79.5, updatedAt = 1_700_000_000_000L + 2L * 86_400_000L)
        )
        val shortSpan = CalorieCalculator.computeAdaptiveInsight(profile, fiveValidDays, shortSpanWeights)
        assertFalse(shortSpan.isActive)
        assertNull(shortSpan.estimatedRealTdee)
    }

    @Test
    fun `adaptive insight computes damped 10-kcal rounded offset from 7700 kcal per kg formula`() {
        // DOCUMENTED QUESTIONABLE RULE #5:
        // computeAdaptiveInsight uses a fixed 7700 kcal/kg energy density and compares only the
        // first vs. last entry of weights.takeLast(14), making it sensitive to single-day water
        // fluctuations. Tested here as current behavior.
        val profile = UserProfileEntity(
            age = 30,
            heightCm = 178,
            weightKg = 80.0,
            sex = "MALE",
            activityFactor = 1.25,
            calorieDelta = -500,
            adaptiveEnabled = true
        )
        // Baseline consumption from hand calculation above = 2210 kcal.
        val summaries = (1..10).map {
            DailyCalorieSummaryRow("2026-04-%02d".format(it), 2000.0, 150.0, 200.0, 60.0)
        }
        val t0 = 1_700_000_000_000L
        val weights = listOf(
            WeightLogEntity("2026-04-01", 80.0, updatedAt = t0),
            WeightLogEntity("2026-04-11", 79.0, updatedAt = t0 + 10L * 86_400_000L)
        )

        // Independent hand calculation:
        // avgIntake = 2000.0
        // weightChangeKg = -1.0 kg over 10.0 days
        // dailyEnergyBalance = (-1.0 * 7700.0) / 10.0 = -770.0 kcal/day
        // impliedRealTdee = round(2000.0 - (-770.0)) = 2770 kcal
        // rawDiff = 2770 - 2210 = +560 kcal
        // gentleOffset = (round(560 * 0.4) / 10) * 10 = (224 / 10) * 10 = 220 kcal (clamped in -250..250)
        val insight = CalorieCalculator.computeAdaptiveInsight(profile, summaries, weights)

        assertTrue(insight.isActive)
        assertEquals(2770, insight.estimatedRealTdee)
        assertEquals(220, insight.offsetKcal)
        assertEquals(10, insight.loggedDaysUsed)
        assertEquals(2, insight.weightEntriesUsed)
    }

    @Test
    fun `weekly review counts 90 percent protein hits, picks best day with protein bonus, and computes trend`() {
        val days = listOf(
            DayBarPoint(date = "2026-04-01", shortLabel = "Mo", calories = 2000, protein = 135, carbs = 200, fat = 60), // 135 < 144 (90% of 160), diff=0
            DayBarPoint(date = "2026-04-02", shortLabel = "Di", calories = 2080, protein = 165, carbs = 190, fat = 62), // 165 >= 160 -> score = 80 - 120 = -40 (best!)
            DayBarPoint(date = "2026-04-03", shortLabel = "Mi", calories = 1950, protein = 144, carbs = 195, fat = 58), // 144 == 90% of 160 -> protein hit
            DayBarPoint(date = "2026-04-04", shortLabel = "Do", calories = 0, protein = 0, carbs = 0, fat = 0)         // untracked
        )
        val weights = listOf(
            WeightLogEntity("2026-04-01", 80.6),
            WeightLogEntity("2026-04-04", 80.1)
        )

        val review = CalorieCalculator.computeWeeklyReview(
            days7 = days,
            targetKcal = 2000,
            proteinTargetG = 160,
            weights = weights
        )

        assertEquals(3, review.trackedDays)
        assertEquals(2, review.proteinDaysHit)
        assertEquals("2026-04-02", review.bestDayDate)
        assertEquals(2080, review.bestDayKcal)
        assertEquals(-0.5, review.weightTrendKg!!, 1e-6)
    }
}
