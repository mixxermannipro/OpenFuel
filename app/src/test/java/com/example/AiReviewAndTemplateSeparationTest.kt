package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AiCorrectionEntity
import com.example.data.local.AppDatabase
import com.example.data.local.BackupManager
import com.example.data.local.LocalProductCatalog
import com.example.data.local.SecureApiKeyVault
import com.example.data.local.SettingsDataStore
import com.example.data.model.AiEstimatedItem
import com.example.data.model.AiEstimationResult
import com.example.data.model.AiProvider
import com.example.data.model.FoodSource
import com.example.data.model.MealType
import com.example.data.model.MicroNutrients
import com.example.data.model.SearchProduct
import com.example.data.network.AiServiceClient
import com.example.data.network.OpenFoodFactsClient
import com.example.data.repository.NutritionRepository
import com.example.health.HealthConnectManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Deterministic tests (zero real AI/network calls) for transparent AI review:
 * 1. Clearly distinguishes reused saved user values from fresh AI estimates & preserves assumptions.
 * 2. Editing ingredients/portions before saving updates meal totals live and deterministically.
 * 3. One-time edits (default) never overwrite saved templates; explicit opt-in updates them.
 * 4. Confirming a multi-item AI meal stores a combined meal in Recents for 1-tap zero-AI re-logging.
 * 5. Manual logging remains completely usable with zero saved API keys.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AiReviewAndTemplateSeparationTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var vault: SecureApiKeyVault
    private lateinit var aiClient: AiServiceClient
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
                throw AssertionError("Unexpected OpenFoodFacts call in AI review test")
            }

            override suspend fun searchGerman(query: String, limit: Int): List<SearchProduct> {
                throw AssertionError("Unexpected OpenFoodFacts search call in AI review test")
            }
        }
        vault = SecureApiKeyVault(context)
        AiProvider.entries.forEach { vault.deleteKey(it) }
        aiClient = AiServiceClient(context, offlineCatalog)
        repository = NutritionRepository(
            context = context,
            db = db,
            localCatalog = offlineCatalog,
            offClient = noNetworkOffClient,
            aiClient = aiClient,
            vault = vault,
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
    fun `parseAndEnrichItems distinguishes reused own correction from fresh AI estimate and keeps assumptions`() = runTest {
        val savedSkyrTemplate = AiCorrectionEntity(
            normalizedName = "skyr natur",
            displayName = "Skyr Natur",
            preferredGrams = 250.0,
            kcalPer100g = 62.0,
            proteinPer100g = 11.0,
            carbsPer100g = 4.0,
            fatPer100g = 0.2,
            updatedAt = 1000L
        )

        val mockProviderJson = """
            {
              "assumptions": ["1 TL Honig geschätzt (10 g)", "Skyr ungezuckert"],
              "items": [
                {
                  "name": "Skyr Natur",
                  "portion_g": 200,
                  "kcal_100g": 70,
                  "protein_100g": 9,
                  "carbs_100g": 5,
                  "fat_100g": 0.5
                },
                {
                  "name": "Blütenhonig",
                  "portion_g": 15,
                  "kcal_100g": 304,
                  "protein_100g": 0.3,
                  "carbs_100g": 82.0,
                  "fat_100g": 0.0
                }
              ]
            }
        """.trimIndent()

        val (items, assumptions) = aiClient.parseAndEnrichItems(
            rawResponse = mockProviderJson,
            isLabelScan = false,
            correctionLookup = { name ->
                if (name.trim().lowercase() == "skyr natur") savedSkyrTemplate else null
            }
        )

        assertEquals(2, items.size)
        assertEquals(listOf("1 TL Honig geschätzt (10 g)", "Skyr ungezuckert"), assumptions)

        val skyr = items[0]
        assertTrue(skyr.reusedSavedCorrection)
        assertFalse(skyr.editedInSession)
        assertEquals(FoodSource.PERSONAL, skyr.resolvedSource)
        // Reused saved template values win over AI raw numbers
        assertEquals(62.0, skyr.kcalPer100g, 1e-6)
        assertEquals(11.0, skyr.proteinPer100g, 1e-6)

        val honey = items[1]
        assertFalse(honey.reusedSavedCorrection)
        assertFalse(honey.editedInSession)
        assertEquals(FoodSource.AI, honey.resolvedSource)
        assertEquals(304.0, honey.kcalPer100g, 1e-6)
    }

    @Test
    fun `editing portion and adding ingredient before saving updates totals live`() {
        val rice = AiEstimatedItem(
            id = "rice",
            name = "Basmatireis gekocht",
            brand = "",
            portionGrams = 200.0,
            kcalPer100g = 130.0,
            proteinPer100g = 2.7,
            carbsPer100g = 28.0,
            fatPer100g = 0.3,
            fiberPer100g = null,
            sugarPer100g = null,
            saltPer100g = null,
            microsPer100g = MicroNutrients.EMPTY
        )
        val chicken = AiEstimatedItem(
            id = "chicken",
            name = "Hähnchenbrust",
            brand = "",
            portionGrams = 150.0,
            kcalPer100g = 165.0,
            proteinPer100g = 31.0,
            carbsPer100g = 0.0,
            fatPer100g = 3.6,
            fiberPer100g = null,
            sugarPer100g = null,
            saltPer100g = null,
            microsPer100g = MicroNutrients.EMPTY
        )
        val initial = AiEstimationResult(
            items = listOf(rice, chicken),
            providerUsed = AiProvider.GOOGLE,
            modelUsed = "gemini-2.5-flash",
            durationSeconds = 1.4
        )
        // Expected initial: 200*1.3 + 150*1.65 = 260 + 247.5 = 507.5 kcal
        assertEquals(507.5, initial.totalKcal, 1e-6)

        // User edits rice portion to 250 g and adds 10 g olive oil (90 kcal, 10 g fat)
        val editedRice = rice.copy(portionGrams = 250.0, editedInSession = true)
        val oil = AiEstimatedItem(
            id = "oil",
            name = "Olivenöl",
            brand = "",
            portionGrams = 10.0,
            kcalPer100g = 900.0,
            proteinPer100g = 0.0,
            carbsPer100g = 0.0,
            fatPer100g = 100.0,
            fiberPer100g = null,
            sugarPer100g = null,
            saltPer100g = null,
            microsPer100g = MicroNutrients.EMPTY,
            editedInSession = true
        )
        val updated = initial.copy(items = listOf(editedRice, chicken, oil))
        // Expected updated: 250*1.3 (325) + 247.5 + 90 = 662.5 kcal
        assertEquals(662.5, updated.totalKcal, 1e-6)
        // Protein: 250*0.027 (6.75) + 150*0.31 (46.5) + 0 = 53.25 g
        assertEquals(53.25, updated.totalProtein, 1e-6)
        // Fat: 250*0.003 (0.75) + 150*0.036 (5.4) + 10 = 16.15 g
        assertEquals(16.15, updated.totalFat, 1e-6)
    }

    @Test
    fun `one-time meal edits do not overwrite saved template unless user explicitly opts in`() = runTest {
        val originalTemplate = AiCorrectionEntity(
            normalizedName = "haferflocken",
            displayName = "Haferflocken",
            preferredGrams = 80.0,
            kcalPer100g = 370.0,
            proteinPer100g = 13.5,
            carbsPer100g = 58.7,
            fatPer100g = 7.0,
            updatedAt = 1000L
        )
        db.aiCorrectionDao().upsert(originalTemplate)

        // 1. Pre-save one-time edit in AI review (updateSavedTemplates = false by default)
        val oneTimeEditedOats = AiEstimatedItem(
            id = "oats-1",
            name = "Haferflocken",
            brand = "",
            portionGrams = 100.0,
            kcalPer100g = 420.0,
            proteinPer100g = 15.0,
            carbsPer100g = 62.0,
            fatPer100g = 9.0,
            fiberPer100g = null,
            sugarPer100g = null,
            saltPer100g = null,
            microsPer100g = MicroNutrients.EMPTY,
            fromUserCorrection = true,
            reusedSavedCorrection = false,
            editedInSession = true
        )
        repository.addAiItems(
            date = "2026-04-14",
            mealType = MealType.FRUEHSTUECK,
            items = listOf(oneTimeEditedOats),
            updateSavedTemplates = false
        )

        val afterOneTimeAi = db.aiCorrectionDao().findByNormalizedName("haferflocken")
        assertNotNull(afterOneTimeAi)
        assertEquals(370.0, afterOneTimeAi!!.kcalPer100g, 1e-6)
        assertEquals(80.0, afterOneTimeAi.preferredGrams, 1e-6)

        // 2. Post-save one-time edit via EditFoodEntrySheet (rememberCorrection = false by default)
        val logged = repository.observeEntriesForDate("2026-04-14").first().single()
        repository.updateEntry(
            entry = logged.copy(calories = 450.0, portionGrams = 100.0),
            rememberCorrection = false
        )
        val afterOneTimePostEdit = db.aiCorrectionDao().findByNormalizedName("haferflocken")
        assertEquals(370.0, afterOneTimePostEdit!!.kcalPer100g, 1e-6)

        // 3. Explicit opt-in template update (rememberCorrection = true) updates the template
        repository.updateEntry(
            entry = logged.copy(calories = 390.0, protein = 14.0, carbs = 60.0, fat = 8.0, portionGrams = 100.0),
            rememberCorrection = true
        )
        val afterOptIn = db.aiCorrectionDao().findByNormalizedName("haferflocken")
        assertEquals(390.0, afterOptIn!!.kcalPer100g, 1e-6)
        assertEquals(14.0, afterOptIn.proteinPer100g, 1e-6)
        assertEquals(100.0, afterOptIn.preferredGrams, 1e-6)
    }

    @Test
    fun `confirming multi-item AI meal saves combined meal in Recents for zero-AI relogging`() = runTest {
        val items = listOf(
            AiEstimatedItem(
                id = "i1",
                name = "Reis",
                brand = "",
                portionGrams = 200.0,
                kcalPer100g = 130.0, // 260 kcal
                proteinPer100g = 2.7, // 5.4 g
                carbsPer100g = 28.0, // 56 g
                fatPer100g = 0.3, // 0.6 g
                fiberPer100g = null,
                sugarPer100g = null,
                saltPer100g = null,
                microsPer100g = MicroNutrients.EMPTY
            ),
            AiEstimatedItem(
                id = "i2",
                name = "Hähnchen",
                brand = "",
                portionGrams = 150.0,
                kcalPer100g = 165.0, // 247.5 kcal
                proteinPer100g = 31.0, // 46.5 g
                carbsPer100g = 0.0,
                fatPer100g = 3.6, // 5.4 g
                fiberPer100g = null,
                sugarPer100g = null,
                saltPer100g = null,
                microsPer100g = MicroNutrients.EMPTY
            )
        )

        repository.addAiItems(
            date = "2026-04-14",
            mealType = MealType.MITTAGESSEN,
            items = items,
            updateSavedTemplates = false
        )

        // Recents should have the combined confirmed meal right at the top (plus individual items)
        val recents = repository.recents.first()
        assertTrue(recents.size >= 3)
        val combinedMeal = recents.first()
        assertEquals("Reis + Hähnchen", combinedMeal.name)
        assertEquals(350.0, combinedMeal.defaultGrams, 1e-6)
        assertEquals(FoodSource.PERSONAL.name, combinedMeal.source)

        // Re-log the combined meal on a new day with ZERO AI or network calls
        val product = repository.favoriteToSearchProduct(combinedMeal)
        assertEquals(FoodSource.PERSONAL, product.source)
        repository.addSearchProductEntry("2026-04-15", MealType.MITTAGESSEN, product, grams = combinedMeal.defaultGrams)

        val relogged = repository.observeEntriesForDate("2026-04-15").first().single()
        // Expected exact totals: 260 + 247.5 = 507.5 kcal, 5.4 + 46.5 = 51.9 g protein, 56 g carbs, 6.0 g fat
        assertEquals(507.5, relogged.calories, 1e-4)
        assertEquals(51.9, relogged.protein, 1e-4)
        assertEquals(56.0, relogged.carbs, 1e-4)
        assertEquals(6.0, relogged.fat, 1e-4)
        assertEquals(FoodSource.PERSONAL.name, relogged.source)
    }

    @Test
    fun `manual logging works completely without any saved API key`() = runTest {
        assertFalse(vault.summary.value.hasKey(AiProvider.GOOGLE))
        assertFalse(vault.summary.value.hasKey(AiProvider.GROQ))

        repository.addManualEntry(
            date = "2026-04-16",
            mealType = MealType.ABENDESSEN,
            name = "Rührei mit Spinat",
            grams = 220.0,
            totalKcal = 310.0,
            totalProtein = 22.0,
            totalCarbs = 4.0,
            totalFat = 22.0,
            totalFiber = 2.5,
            totalSugar = 1.0,
            totalSalt = 1.1,
            saveAsFavorite = false
        )

        val entries = repository.observeEntriesForDate("2026-04-16").first()
        assertEquals(1, entries.size)
        assertEquals("Rührei mit Spinat", entries[0].name)
        assertEquals(310.0, entries[0].calories, 1e-6)
        assertEquals(FoodSource.MANUAL.name, entries[0].source)
    }
}
