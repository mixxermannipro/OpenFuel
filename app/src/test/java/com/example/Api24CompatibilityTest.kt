package com.example

import android.content.Context
import android.os.Build
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.BackupManager
import com.example.data.local.FoodEntryEntity
import com.example.data.local.LocalProductCatalog
import com.example.data.local.SecureApiKeyVault
import com.example.data.local.SettingsDataStore
import com.example.data.model.FoodSource
import com.example.data.model.MealType
import com.example.data.model.SearchProduct
import com.example.data.network.AiServiceClient
import com.example.data.network.OpenFoodFactsClient
import com.example.data.repository.NutritionRepository
import com.example.domain.NutritionTotals
import com.example.health.HealthConnectManager
import com.example.health.HealthConnectStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies Android 7.0 (API 24) runtime safety for OpenFuel's declared minSdk 24:
 * - Health Connect (which targets API 26+ and java.time) must degrade cleanly to NOT_SUPPORTED
 *   without throwing NoClassDefFoundError, VerifyError, or UnsupportedOperationException.
 * - Core local persistence (Room) and manual food entry work end-to-end on API 24 without
 *   any API key or network calls.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24])
class Api24CompatibilityTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var healthConnect: HealthConnectManager
    private lateinit var repository: NutritionRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        healthConnect = HealthConnectManager(context)
        val offlineCatalog = LocalProductCatalog(context = null, preloadedProducts = emptyList())
        val noNetworkOffClient = object : OpenFoodFactsClient() {
            override suspend fun lookupBarcode(barcode: String): SearchProduct? {
                throw AssertionError("Unexpected OpenFoodFacts call on API 24 smoke test")
            }

            override suspend fun searchGerman(query: String, limit: Int): List<SearchProduct> {
                throw AssertionError("Unexpected OpenFoodFacts search call on API 24 smoke test")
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
            healthConnect = healthConnect,
            backupManager = BackupManager(context, db)
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `HealthConnectManager safely degrades on Android 7 API 24 without loading API 26 classes`() = runTest {
        assertEquals(Build.VERSION_CODES.N, Build.VERSION.SDK_INT)
        assertEquals(HealthConnectStatus.NOT_SUPPORTED, healthConnect.getStatus())
        assertTrue(healthConnect.requiredPermissions.isEmpty())
        assertFalse(healthConnect.hasAllPermissions())
        assertNull(healthConnect.readTodaySnapshot())

        val sampleEntry = FoodEntryEntity(
            date = "2026-04-14",
            mealType = MealType.FRUEHSTUECK.name,
            name = "Haferflocken",
            portionGrams = 80.0,
            calories = 300.0,
            protein = 10.0,
            carbs = 48.0,
            fat = 6.0
        )
        assertFalse(healthConnect.writeNutrition(sampleEntry))
        assertFalse(healthConnect.writeWeight("2026-04-14", 75.0))
    }

    @Test
    fun `manual food logging and daily totals work offline on Android 7 API 24 without API key`() = runTest {
        assertEquals(Build.VERSION_CODES.N, Build.VERSION.SDK_INT)

        repository.addManualEntry(
            date = "2026-04-14",
            mealType = MealType.FRUEHSTUECK,
            name = "Vollkornbrot mit Käse",
            grams = 120.0,
            totalKcal = 340.0,
            totalProtein = 18.0,
            totalCarbs = 38.0,
            totalFat = 12.0,
            totalFiber = 6.0,
            totalSugar = 2.0,
            totalSalt = 1.4,
            saveAsFavorite = true
        )

        val entries = repository.observeEntriesForDate("2026-04-14").first()
        assertEquals(1, entries.size)
        assertEquals("Vollkornbrot mit Käse", entries[0].name)
        assertEquals(FoodSource.MANUAL.name, entries[0].source)

        val totals = NutritionTotals.computeSubtotal(entries, repository::parseMicros)
        assertEquals(340.0, totals.calories, 1e-6)
        assertEquals(18.0, totals.protein, 1e-6)
        assertEquals(38.0, totals.carbs, 1e-6)
        assertEquals(12.0, totals.fat, 1e-6)

        val favorites = repository.favorites.first()
        assertEquals(1, favorites.size)
        assertEquals(FoodSource.MANUAL.name, favorites[0].source)
    }
}
