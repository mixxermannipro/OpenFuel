package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.BackupManager
import com.example.data.local.LocalProductCatalog
import com.example.data.local.RecipeEntity
import com.example.data.local.SecureApiKeyVault
import com.example.data.local.SettingsDataStore
import com.example.data.model.FoodSource
import com.example.data.model.MealType
import com.example.data.model.MicroNutrients
import com.example.data.model.SearchProduct
import com.example.data.network.AiServiceClient
import com.example.data.network.OpenFoodFactsClient
import com.example.data.repository.NutritionRepository
import com.example.domain.NutritionTotals
import com.example.health.HealthConnectManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Deterministic Robolectric + in-memory Room tests for subtotals, re-logging workflows
 * (copy yesterday meal, copy full day, delete/undo restore, recipe serving scaling, user
 * correction memory), and rest-day streak logic — with zero network or API calls.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NutritionTotalsAndReloggingTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: NutritionRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val offlineCatalog = LocalProductCatalog(context = null, preloadedProducts = emptyList())
        val noNetworkOffClient = object : OpenFoodFactsClient() {
            override suspend fun lookupBarcode(barcode: String): SearchProduct? {
                throw AssertionError("Unexpected OpenFoodFacts network call in relogging test")
            }

            override suspend fun searchGerman(query: String, limit: Int): List<SearchProduct> {
                throw AssertionError("Unexpected OpenFoodFacts search call in relogging test")
            }
        }
        repository = NutritionRepository(
            context = context,
            db = db,
            localCatalog = offlineCatalog,
            offClient = noNetworkOffClient,
            aiClient = AiServiceClient(context, offlineCatalog),
            vault = SecureApiKeyVault(context),
            settings = SettingsDataStore(context),
            healthConnect = HealthConnectManager(context),
            backupManager = BackupManager(context, db)
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `copyYesterdayMeal and copyFullDay re-log exact entries into target date without touching source`() = runTest {
        val oats = SearchProduct(
            id = "oats",
            barcode = null,
            name = "Haferflocken",
            brand = "Bio",
            defaultGrams = 80.0,
            portionLabel = "80 g",
            kcalPer100g = 370.0,
            proteinPer100g = 13.5,
            carbsPer100g = 58.7,
            fatPer100g = 7.0,
            fiberPer100g = 10.0,
            sugarPer100g = 1.2,
            saltPer100g = 0.02,
            microsPer100g = MicroNutrients(magnesiumMg = 130.0),
            source = FoodSource.LOCAL_DB
        )
        repository.addSearchProductEntry("2026-04-10", MealType.FRUEHSTUECK, oats, grams = 80.0)
        repository.addManualEntry(
            date = "2026-04-10",
            mealType = MealType.ABENDESSEN,
            name = "Lachsfilet",
            grams = 150.0,
            totalKcal = 310.0,
            totalProtein = 30.0,
            totalCarbs = 0.0,
            totalFat = 20.0,
            totalFiber = null,
            totalSugar = null,
            totalSalt = 0.2,
            saveAsFavorite = false
        )

        // Copy only yesterday's breakfast to 2026-04-11
        val copiedBreakfast = repository.copyYesterdayMeal("2026-04-11", MealType.FRUEHSTUECK)
        assertEquals(1, copiedBreakfast)
        assertEquals(0, repository.copyYesterdayMeal("2026-04-11", MealType.MITTAGESSEN))

        val day11Entries = repository.observeEntriesForDate("2026-04-11").first()
        assertEquals(1, day11Entries.size)
        assertEquals("Haferflocken", day11Entries.first().name)
        assertEquals(296.0, day11Entries.first().calories, 1e-6)
        assertEquals(104.0, repository.parseMicros(day11Entries.first().microsJson).magnesiumMg!!, 1e-6)

        // Copy full day 2026-04-10 -> 2026-04-12
        val copiedFull = repository.copyFullDay("2026-04-10", "2026-04-12")
        assertEquals(2, copiedFull)

        val day12Entries = repository.observeEntriesForDate("2026-04-12").first()
        val subtotal = NutritionTotals.computeSubtotal(day12Entries, repository::parseMicros)
        // Independent total: 296.0 + 310.0 = 606.0 kcal
        assertEquals(606.0, subtotal.calories, 1e-6)
        assertEquals(40.8, subtotal.protein, 1e-6)
        assertEquals(8.0, subtotal.fiber!!, 1e-6)
        assertEquals(104.0, subtotal.micros.magnesiumMg!!, 1e-6)
    }

    @Test
    fun `deleteEntry and restoreEntry round-trip preserves nutrition values and micros`() = runTest {
        repository.addManualEntry(
            date = "2026-04-12",
            mealType = MealType.SNACKS,
            name = "Apfel",
            grams = 180.0,
            totalKcal = 94.0,
            totalProtein = 0.5,
            totalCarbs = 25.0,
            totalFat = 0.3,
            totalFiber = 4.3,
            totalSugar = 18.7,
            totalSalt = null,
            saveAsFavorite = false
        )

        val inserted = repository.observeEntriesForDate("2026-04-12").first().single()
        repository.deleteEntry(inserted.id)
        assertEquals(0, repository.observeEntriesForDate("2026-04-12").first().size)

        repository.restoreEntry(inserted)
        val restored = repository.observeEntriesForDate("2026-04-12").first().single()
        assertEquals("Apfel", restored.name)
        assertEquals(94.0, restored.calories, 1e-6)
        assertEquals(4.3, restored.fiber!!, 1e-6)
        assertNull(restored.salt)
    }

    @Test
    fun `logRecipeServing scales macros and micronutrients for fractional and multiple servings`() = runTest {
        val micros = MicroNutrients(vitCMg = 80.0, eisenMg = 12.0)
        val recipe = RecipeEntity(
            name = "Linsencurry",
            servings = 4,
            totalGrams = 1200.0,
            totalCalories = 1800.0,
            totalProtein = 96.0,
            totalCarbs = 220.0,
            totalFat = 48.0,
            totalFiber = 40.0,
            totalSugar = 16.0,
            totalSalt = 4.0,
            microsJson = repository.serializeMicros(micros)
        )
        repository.saveRecipe(recipe)

        // Log 1.5 servings out of 4 -> factor = 1.5 / 4 = 0.375
        repository.logRecipeServing("2026-04-12", MealType.MITTAGESSEN, recipe, servingsCount = 1.5)
        val logged = repository.observeEntriesForDate("2026-04-12").first().single()

        assertEquals(450.0, logged.portionGrams, 1e-6)
        assertEquals(675.0, logged.calories, 1e-6)
        assertEquals(36.0, logged.protein, 1e-6)
        assertEquals(82.5, logged.carbs, 1e-6)
        assertEquals(18.0, logged.fat, 1e-6)
        assertEquals(15.0, logged.fiber!!, 1e-6)
        assertEquals(6.0, logged.sugar!!, 1e-6)
        assertEquals(1.5, logged.salt!!, 1e-6)

        val loggedMicros = repository.parseMicros(logged.microsJson)
        assertEquals(30.0, loggedMicros.vitCMg!!, 1e-6)
        assertEquals(4.5, loggedMicros.eisenMg!!, 1e-6)
    }

    @Test
    fun `updateEntry saves normalized per-100g user correction for future AI estimates`() = runTest {
        repository.addManualEntry(
            date = "2026-04-12",
            mealType = MealType.FRUEHSTUECK,
            name = "Laugenbreze",
            grams = 85.0,
            totalKcal = 221.0,
            totalProtein = 7.225,
            totalCarbs = 43.35,
            totalFat = 1.7,
            totalFiber = null,
            totalSugar = null,
            totalSalt = null,
            saveAsFavorite = false
        )
        val entry = repository.observeEntriesForDate("2026-04-12").first().single()

        // User corrects to 100 g with 280 kcal, 9 g protein, 54 g carbs, 3 g fat
        repository.updateEntry(
            entry.copy(portionGrams = 100.0, calories = 280.0, protein = 9.0, carbs = 54.0, fat = 3.0),
            rememberCorrection = true
        )

        val correction = db.aiCorrectionDao().findByNormalizedName("laugenbreze")
        assertNotNull(correction)
        assertEquals(100.0, correction!!.preferredGrams, 1e-6)
        assertEquals(280.0, correction.kcalPer100g, 1e-6)
        assertEquals(9.0, correction.proteinPer100g, 1e-6)
    }

    @Test
    fun `streak calculation bridges rest days and stops on uncovered gap`() {
        val today = NutritionRepository.todayIso()
        val d1 = NutritionRepository.offsetDate(today, -1)
        val d2 = NutritionRepository.offsetDate(today, -2)
        val d3 = NutritionRepository.offsetDate(today, -3)
        val d5 = NutritionRepository.offsetDate(today, -5) // d4 missing -> breaks streak

        val streak = NutritionRepository.calculateStreakWithRestDays(
            loggedDatesDesc = listOf(today, d2, d3, d5),
            restDates = listOf(d1)
        )
        assertEquals(4, streak)
    }
}
