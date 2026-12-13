package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.example.data.local.AppPreferencesState
import com.example.data.local.DailyActivityEntity
import com.example.data.local.FoodEntryEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.WeightLogEntity
import com.example.data.model.FoodSource
import com.example.data.model.MealType
import com.example.data.model.MicroNutrients
import com.example.data.repository.NutritionRepository
import com.example.domain.CalorieCalculator
import com.example.domain.WeeklyReviewSummary
import com.example.ui.components.AppTab
import com.example.ui.components.LiquidGlassNavBar
import com.example.ui.i18n.AppAccentColor
import com.example.ui.i18n.AppDesignStyle
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.ProvideAppLocalization
import com.example.ui.i18n.ThemeMode
import com.example.ui.i18n.UnitSystem
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.OpenFuelTheme
import com.example.ui.viewmodel.DayBarPoint
import com.example.ui.viewmodel.HistoryUiState
import com.example.ui.viewmodel.TodayUiState
import org.junit.Assume
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Renders genuine pixel-accurate Jetpack Compose screenshots of the current OpenFuel UI
 * for the README (both Liquid Glass and Material 3 Expressive design styles).
 *
 * Run on demand with:
 *   ./gradlew :app:testDebugUnitTest \
 *     --tests "com.example.ReadmeScreenshotGeneratorTest" \
 *     -Dopenfuel.generateScreenshots=true
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h892dp-xhdpi")
class ReadmeScreenshotGeneratorTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun outputDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val repoRoot = if (cwd.name == "app") cwd.parentFile else cwd
        return File(repoRoot, "docs/screenshots").apply { mkdirs() }
    }

    private fun sampleTodayState(): TodayUiState {
        val today = NutritionRepository.todayIso()
        val profile = UserProfileEntity(
            age = 29,
            heightCm = 179,
            weightKg = 78.4,
            calorieDelta = -400
        )
        val targets = CalorieCalculator.calculate(profile, activeCalories = 340)
        val breakfast = listOf(
            FoodEntryEntity(
                id = 1,
                date = today,
                mealType = MealType.FRUEHSTUECK.name,
                name = "Haferflocken mit Skyr & Beeren",
                brand = "Eigene Datenbank",
                portionGrams = 320.0,
                calories = 468.0,
                protein = 34.0,
                carbs = 58.0,
                fat = 9.0,
                fiber = 9.5,
                sugar = 14.0,
                salt = 0.2,
                source = FoodSource.LOCAL_DB.name
            ),
            FoodEntryEntity(
                id = 2,
                date = today,
                mealType = MealType.FRUEHSTUECK.name,
                name = "Cappuccino Hafermilch",
                brand = "Bäcker",
                portionGrams = 240.0,
                calories = 96.0,
                protein = 3.0,
                carbs = 12.0,
                fat = 4.0,
                source = FoodSource.PERSONAL.name
            )
        )
        val lunch = listOf(
            FoodEntryEntity(
                id = 3,
                date = today,
                mealType = MealType.MITTAGESSEN.name,
                name = "Hähnchen-Bowl mit Basmatireis & Avocado",
                brand = "",
                portionGrams = 480.0,
                calories = 712.0,
                protein = 56.0,
                carbs = 68.0,
                fat = 22.0,
                fiber = 8.4,
                sugar = 5.2,
                salt = 1.6,
                source = FoodSource.AI.name
            )
        )
        val snacks = listOf(
            FoodEntryEntity(
                id = 4,
                date = today,
                mealType = MealType.SNACKS.name,
                name = "Protein-Quark Vanille",
                brand = "Lidl Milbona",
                portionGrams = 200.0,
                calories = 154.0,
                protein = 22.0,
                carbs = 13.0,
                fat = 1.2,
                source = FoodSource.LABEL.name
            )
        )
        val all = breakfast + lunch + snacks
        val eatenKcal = all.sumOf { it.calories }.toInt()
        return TodayUiState(
            date = today,
            dateLabel = today,
            isToday = true,
            profile = profile,
            targets = targets,
            activity = DailyActivityEntity(
                date = today,
                activeCalories = 340,
                healthConnectActiveCalories = 340,
                steps = 8420
            ),
            usingHealthConnectActive = true,
            entries = all,
            entriesByMeal = mapOf(
                MealType.FRUEHSTUECK to breakfast,
                MealType.MITTAGESSEN to lunch,
                MealType.ABENDESSEN to emptyList(),
                MealType.SNACKS to snacks
            ),
            eatenKcal = eatenKcal,
            remainingKcal = targets.targetKcal - eatenKcal,
            eatenProtein = all.sumOf { it.protein },
            eatenCarbs = all.sumOf { it.carbs },
            eatenFat = all.sumOf { it.fat },
            eatenFiber = 17.9,
            eatenSugar = 19.2,
            eatenSalt = 1.8,
            dailyMicros = MicroNutrients(
                vitCMg = 64.0,
                calciumMg = 540.0,
                eisenMg = 8.2,
                magnesiumMg = 240.0,
                kaliumMg = 2150.0,
                zinkMg = 6.8
            ),
            waterMl = 1750
        )
    }

    private fun sampleHistoryState(): HistoryUiState {
        val today = NutritionRepository.todayIso()
        val labels = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
        val kcals = listOf(2120, 1980, 2240, 2050, 1910, 2310, 2080)
        val days7 = kcals.mapIndexed { i, kcal ->
            val iso = NutritionRepository.offsetDate(today, i - 6)
            DayBarPoint(
                date = iso,
                shortLabel = labels[i],
                calories = kcal,
                protein = 152 + (i % 3) * 8,
                carbs = 205 + (i % 4) * 10,
                fat = 62 + (i % 2) * 5
            )
        }
        val weights = listOf(79.6, 79.3, 79.1, 78.9, 78.7, 78.5, 78.4).mapIndexed { i, kg ->
            WeightLogEntity(
                date = NutritionRepository.offsetDate(today, i - 6),
                weightKg = kg,
                bodyFatPercent = 16.4 - i * 0.05
            )
        }
        return HistoryUiState(
            days7 = days7,
            days30 = days7,
            streakDays = 14,
            avg7Kcal = kcals.average().toInt(),
            avg30Kcal = 2115,
            targetKcal = 2190,
            weights = weights,
            weeklyReview = WeeklyReviewSummary(
                proteinDaysHit = 6,
                trackedDays = 7,
                bestDayDate = days7[1].date,
                bestDayKcal = 1980,
                weightTrendKg = -0.6
            )
        )
    }

    private fun captureScreen(
        fileName: String,
        designStyle: AppDesignStyle,
        themeMode: ThemeMode,
        selectedTab: AppTab,
        content: @Composable () -> Unit
    ) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            OpenFuelTheme(
                themeMode = themeMode,
                designStyle = designStyle,
                accentColor = AppAccentColor.SAGE
            ) {
                ProvideAppLocalization(language = AppLanguage.DE, units = UnitSystem.METRIC) {
                    val glass = LocalGlassTokens.current
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(glass.canvas)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 12.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            content()
                        }
                        LiquidGlassNavBar(
                            selectedTab = selectedTab,
                            isVisible = true,
                            isAddMenuOpen = false,
                            onSelectTab = { _, _ -> },
                            onToggleAddMenu = {},
                            onDismissAddMenu = {},
                            onPickAddMode = {},
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
        // Step the Compose clock in frame increments so entrance, ring & bar springs settle cleanly
        // without blocking on any continuous ambient animations
        repeat(60) {
            composeRule.mainClock.advanceTimeByFrame()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }

        val rootView = composeRule.activity.window.decorView.rootView
        val width = rootView.width.coerceAtLeast(1)
        val height = rootView.height.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        composeRule.runOnUiThread {
            rootView.draw(canvas)
        }
        val outFile = File(outputDir(), fileName)
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
    }

    @Test
    fun renderTodayLiquidGlass() {
        Assume.assumeTrue(System.getenv("OPENFUEL_GENERATE_SCREENSHOTS") == "true")
        val state = sampleTodayState()
        val prefs = AppPreferencesState(
            themeMode = ThemeMode.DARK,
            designStyle = AppDesignStyle.LIQUID_GLASS,
            accentColor = AppAccentColor.SAGE,
            language = AppLanguage.DE,
            units = UnitSystem.METRIC,
            healthConnectEnabled = true,
            waterEnabled = true
        )
        captureScreen(
            fileName = "today-liquid-glass.png",
            designStyle = AppDesignStyle.LIQUID_GLASS,
            themeMode = ThemeMode.DARK,
            selectedTab = AppTab.HEUTE
        ) {
            TodayScreen(
                state = state,
                appPreferences = prefs,
                isOnline = true,
                listState = rememberLazyListState(),
                onPrevDay = {},
                onNextDay = {},
                onJumpToday = {},
                onOpenBreakdown = {},
                onAddToMeal = {},
                onCopyYesterday = {},
                onCopyFullDay = {},
                onToggleRestDay = {},
                onEditEntry = {},
                onDeleteEntry = {},
                onOpenMicrosDetail = {},
                onOpenMacroCoach = {},
                onToggleFasting = {},
                onAddWater = {}
            )
        }
    }

    @Test
    fun renderTodayMaterial3Expressive() {
        Assume.assumeTrue(System.getenv("OPENFUEL_GENERATE_SCREENSHOTS") == "true")
        val state = sampleTodayState()
        val prefs = AppPreferencesState(
            themeMode = ThemeMode.DARK,
            designStyle = AppDesignStyle.MATERIAL_EXPRESSIVE,
            accentColor = AppAccentColor.SAGE,
            language = AppLanguage.DE,
            units = UnitSystem.METRIC,
            healthConnectEnabled = true,
            waterEnabled = true
        )
        captureScreen(
            fileName = "today-material3-expressive.png",
            designStyle = AppDesignStyle.MATERIAL_EXPRESSIVE,
            themeMode = ThemeMode.DARK,
            selectedTab = AppTab.HEUTE
        ) {
            TodayScreen(
                state = state,
                appPreferences = prefs,
                isOnline = true,
                listState = rememberLazyListState(),
                onPrevDay = {},
                onNextDay = {},
                onJumpToday = {},
                onOpenBreakdown = {},
                onAddToMeal = {},
                onCopyYesterday = {},
                onCopyFullDay = {},
                onToggleRestDay = {},
                onEditEntry = {},
                onDeleteEntry = {},
                onOpenMicrosDetail = {},
                onOpenMacroCoach = {},
                onToggleFasting = {},
                onAddWater = {}
            )
        }
    }

    @Test
    fun renderHistoryLiquidGlass() {
        Assume.assumeTrue(System.getenv("OPENFUEL_GENERATE_SCREENSHOTS") == "true")
        val state = sampleHistoryState()
        captureScreen(
            fileName = "history-liquid-glass.png",
            designStyle = AppDesignStyle.LIQUID_GLASS,
            themeMode = ThemeMode.LIGHT,
            selectedTab = AppTab.VERLAUF
        ) {
            HistoryScreen(
                state = state,
                listState = rememberLazyListState(),
                onOpenWeightSheet = {},
                onDeleteWeight = {}
            )
        }
    }

    @Test
    fun renderHistoryMaterial3Expressive() {
        Assume.assumeTrue(System.getenv("OPENFUEL_GENERATE_SCREENSHOTS") == "true")
        val state = sampleHistoryState()
        captureScreen(
            fileName = "history-material3-expressive.png",
            designStyle = AppDesignStyle.MATERIAL_EXPRESSIVE,
            themeMode = ThemeMode.LIGHT,
            selectedTab = AppTab.VERLAUF
        ) {
            HistoryScreen(
                state = state,
                listState = rememberLazyListState(),
                onOpenWeightSheet = {},
                onDeleteWeight = {}
            )
        }
    }
}
