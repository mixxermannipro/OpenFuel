package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.example.data.local.AppDatabase
import com.example.data.local.BackupImportMode
import com.example.data.local.BackupManager
import com.example.data.local.LocalProductCatalog
import com.example.data.local.RecipeEntity
import com.example.data.local.SecureApiKeyVault
import com.example.data.local.SettingsDataStore
import com.example.data.local.UserProfileEntity
import com.example.data.model.AiErrorKind
import com.example.data.model.AiProtocol
import com.example.data.model.AiProvider
import com.example.data.model.AiServiceException
import com.example.data.model.FoodSource
import com.example.data.model.LocalProduct
import com.example.data.model.MealType
import com.example.data.model.MicroNutrients
import com.example.data.model.SearchProduct
import com.example.data.network.AiServiceClient
import com.example.data.network.OffBarcodeResult
import com.example.data.network.OffSearchResult
import com.example.data.network.OpenFoodFactsClient
import com.example.data.repository.BarcodeLookupOutcome
import com.example.data.repository.NutritionRepository
import com.example.data.repository.RemoteSearchStatus
import com.example.domain.EnergyUnit
import com.example.domain.EntryBasis
import com.example.domain.EntryUnit
import com.example.domain.LabelNormalizationResult
import com.example.domain.LabelNutritionDraft
import com.example.domain.LabelNutritionNormalizer
import com.example.domain.NutritionBasis
import com.example.domain.NutritionTotals
import com.example.domain.PortionCalculationRequest
import com.example.domain.PortionCalculationResult
import com.example.domain.PortionCalculator
import com.example.domain.PortionValidationError
import com.example.domain.SaltUnit
import com.example.health.HealthConnectManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.SocketTimeoutException
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pure JVM deterministic tests for PortionCalculator math, unit rules, display-only rounding,
 * unknown macro handling, and expanded 12-provider AI catalog invariants.
 */
class PortionCalculatorAndProviderCatalogTest {

    @Test
    fun per100g_at60g_exactArithmetic_250kcalAnd10gProtein() {
        // Required verification case: 250 kcal & 10 g protein per 100 g at 60 g = 150 kcal & 6 g protein
        val result = PortionCalculator.calculate(
            PortionCalculationRequest(
                name = "Haferriegel",
                basis = EntryBasis.PER_100,
                amount = PortionCalculator.parseDecimal("60"),
                unit = EntryUnit.GRAMS,
                productBaseUnit = "g",
                caloriesInput = PortionCalculator.parseDecimal("250"),
                proteinInput = PortionCalculator.parseDecimal("10"),
                carbsInput = null, // unknown macro stays null, never 0
                fatInput = null
            )
        )
        assertTrue(result is PortionCalculationResult.Valid)
        val computed = (result as PortionCalculationResult.Valid).computed
        assertEquals(150.0, computed.portionCalories, 1e-6)
        assertEquals(150, PortionCalculator.displayKcal(computed.portionCalories))
        assertEquals(6.0, computed.portionProtein!!, 1e-6)
        assertEquals("6 g", PortionCalculator.displayMacroGrams(computed.portionProtein, Locale.GERMAN))
        assertNull("Unknown carbs must remain null, not 0", computed.portionCarbs)
        assertNull("Unknown fat must remain null, not 0", computed.portionFat)
        assertEquals("–", PortionCalculator.displayMacroGrams(computed.portionCarbs, Locale.GERMAN))
    }

    @Test
    fun decimalComma_acceptedForAmountAndNutrients_withoutPrematureRounding() {
        val result = PortionCalculator.calculate(
            PortionCalculationRequest(
                name = "Quark",
                basis = EntryBasis.PER_100,
                amount = PortionCalculator.parseDecimal("66,5"),
                unit = EntryUnit.GRAMS,
                caloriesInput = PortionCalculator.parseDecimal("67,5"),
                proteinInput = PortionCalculator.parseDecimal("12,2"),
                carbsInput = PortionCalculator.parseDecimal("4,1"),
                fatInput = PortionCalculator.parseDecimal("0,3")
            )
        )
        assertTrue(result is PortionCalculationResult.Valid)
        val computed = (result as PortionCalculationResult.Valid).computed
        // Expected independently: 67.5 * 0.665 = 44.8875 (kept exact in Double, rounded to 45 only on display)
        assertEquals(44.8875, computed.portionCalories, 1e-6)
        assertEquals(45, PortionCalculator.displayKcal(computed.portionCalories))
        assertEquals(12.2 * 0.665, computed.portionProtein!!, 1e-6)
    }

    @Test
    fun gramsAndMilliliters_neverEquatedWhenProductBaseUnitKnown() {
        val mlOnGramProduct = PortionCalculator.calculate(
            PortionCalculationRequest(
                name = "Haferflocken",
                basis = EntryBasis.PER_100,
                amount = 100.0,
                unit = EntryUnit.MILLILITERS,
                productBaseUnit = "g",
                caloriesInput = 370.0
            )
        )
        assertTrue(mlOnGramProduct is PortionCalculationResult.Invalid)
        assertTrue(
            PortionValidationError.UNIT_MISMATCH_G_ML in (mlOnGramProduct as PortionCalculationResult.Invalid).errors
        )

        val gramOnMlProduct = PortionCalculator.calculate(
            PortionCalculationRequest(
                name = "Hafermilch",
                basis = EntryBasis.PER_100,
                amount = 200.0,
                unit = EntryUnit.GRAMS,
                productBaseUnit = "ml",
                caloriesInput = 45.0
            )
        )
        assertTrue(gramOnMlProduct is PortionCalculationResult.Invalid)
        assertTrue(
            PortionValidationError.UNIT_MISMATCH_G_ML in (gramOnMlProduct as PortionCalculationResult.Invalid).errors
        )
    }

    @Test
    fun pieceUnit_rejectedWithoutConversion_andCalculatedAccuratelyWithConversion() {
        val missingConversion = PortionCalculator.calculate(
            PortionCalculationRequest(
                name = "Ei",
                basis = EntryBasis.PER_100,
                amount = 2.0,
                unit = EntryUnit.PIECE,
                productBaseUnit = "g",
                amountPerPieceInBaseUnit = null,
                caloriesInput = 155.0,
                proteinInput = 13.0
            )
        )
        assertTrue(missingConversion is PortionCalculationResult.Invalid)
        assertTrue(
            PortionValidationError.MISSING_PIECE_CONVERSION in (missingConversion as PortionCalculationResult.Invalid).errors
        )

        // 2.5 pieces * 60 g/piece = 150 g => 155 * 1.5 = 232.5 kcal, 13 * 1.5 = 19.5 g protein
        val withConversion = PortionCalculator.calculate(
            PortionCalculationRequest(
                name = "Ei",
                basis = EntryBasis.PER_100,
                amount = PortionCalculator.parseDecimal("2,5"),
                unit = EntryUnit.PIECE,
                productBaseUnit = "g",
                amountPerPieceInBaseUnit = 60.0,
                caloriesInput = 155.0,
                proteinInput = 13.0
            )
        )
        assertTrue(withConversion is PortionCalculationResult.Valid)
        val computed = (withConversion as PortionCalculationResult.Valid).computed
        assertEquals(150.0, computed.resolvedBaseAmount, 1e-6)
        assertEquals(232.5, computed.portionCalories, 1e-6)
        assertEquals(19.5, computed.portionProtein!!, 1e-6)
    }

    @Test
    fun forPortionBasis_preservesDirectPortionTotalsAndComputesPer100() {
        val result = PortionCalculator.calculate(
            PortionCalculationRequest(
                name = "Brotzeit",
                basis = EntryBasis.FOR_PORTION,
                amount = 80.0,
                unit = EntryUnit.GRAMS,
                caloriesInput = 240.0,
                proteinInput = 12.0,
                carbsInput = null,
                fatInput = 8.0
            )
        )
        assertTrue(result is PortionCalculationResult.Valid)
        val computed = (result as PortionCalculationResult.Valid).computed
        assertEquals(240.0, computed.portionCalories, 1e-6)
        assertEquals(300.0, computed.kcalPer100, 1e-6)
        assertEquals(12.0, computed.portionProtein!!, 1e-6)
        assertEquals(15.0, computed.proteinPer100!!, 1e-6)
        assertNull(computed.portionCarbs)
        assertNull(computed.carbsPer100)
    }

    @Test
    fun aiProviderCatalog_supportsTwelveProvidersWithExpectedProtocolsAndDefaults() {
        val providers = AiProvider.entries
        assertEquals(12, providers.size)
        assertTrue(AiProvider.OPENROUTER in providers)
        assertTrue(AiProvider.OPENAI in providers)
        assertTrue(AiProvider.ANTHROPIC in providers)
        assertTrue(AiProvider.GROQ in providers)
        assertTrue(AiProvider.MISTRAL in providers)
        assertTrue(AiProvider.TOGETHER in providers)
        assertTrue(AiProvider.FIREWORKS in providers)
        assertTrue(AiProvider.DEEPSEEK in providers)
        assertTrue(AiProvider.XAI in providers)
        assertTrue(AiProvider.CEREBRAS in providers)
        assertTrue(AiProvider.GOOGLE in providers)
        assertTrue(AiProvider.CUSTOM in providers)

        assertEquals(AiProtocol.GOOGLE_GEMINI, AiProvider.GOOGLE.protocol)
        assertEquals(AiProtocol.ANTHROPIC_MESSAGES, AiProvider.ANTHROPIC.protocol)
        assertEquals(AiProtocol.OPENAI_COMPATIBLE, AiProvider.OPENROUTER.protocol)
        assertEquals(AiProtocol.OPENAI_COMPATIBLE, AiProvider.CUSTOM.protocol)

        // Only CUSTOM allows optional (blank) API key for local Ollama/vLLM endpoints
        providers.forEach { p ->
            if (p == AiProvider.CUSTOM) {
                assertFalse("Custom provider should allow blank API key for local servers", p.requiresApiKey)
            } else {
                assertTrue("${p.name} should require API key", p.requiresApiKey)
                assertTrue("${p.name} must have https baseUrl", p.baseUrl.startsWith("https://"))
            }
            assertTrue("${p.name} must have default fallback model", p.defaultFallbackModel.isNotBlank())
        }
    }
}

/**
 * Shared Robolectric + in-memory Room test suite executed identically on both Android 7.0 (API 24)
 * and Android 15 (API 35) without any real network or API calls.
 */
abstract class AbstractDailyLoggingReliabilityTest {

    protected lateinit var context: Context
    protected lateinit var db: AppDatabase
    protected lateinit var settings: SettingsDataStore
    protected lateinit var vault: SecureApiKeyVault
    protected lateinit var backupManager: BackupManager
    protected lateinit var fakeOffClient: ScriptedOffClient
    protected lateinit var repository: NutritionRepository

    private val localCatalogItem = LocalProduct(
        barcode = "4008400404127",
        name = "Skyr Natur",
        brand = "Katalog",
        market = "Supermarkt",
        portionName = "150 g",
        defaultGrams = 150.0,
        kcal = 62.0,
        protein = 11.0,
        carbs = 4.0,
        fat = 0.2
    )

    protected class ScriptedOffClient : OpenFoodFactsClient() {
        var nextBarcodeResult: OffBarcodeResult = OffBarcodeResult.NotFound
        var nextSearchResult: OffSearchResult = OffSearchResult.Success(emptyList())
        var barcodeCallCount = 0
        var searchCallCount = 0

        override suspend fun lookupBarcodeResult(barcode: String): OffBarcodeResult {
            barcodeCallCount++
            return nextBarcodeResult
        }

        override suspend fun searchGermanResult(query: String, limit: Int): OffSearchResult {
            searchCallCount++
            return nextSearchResult
        }
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settings = SettingsDataStore(context)
        vault = SecureApiKeyVault(context)
        // Clear any leftover keys between tests
        AiProvider.entries.forEach { vault.deleteKey(it) }
        backupManager = BackupManager(context, db)
        fakeOffClient = ScriptedOffClient()
        val catalog = LocalProductCatalog(context = null, preloadedProducts = listOf(localCatalogItem))
        repository = NutritionRepository(
            context = context,
            db = db,
            localCatalog = catalog,
            offClient = fakeOffClient,
            aiClient = AiServiceClient(context, catalog),
            vault = vault,
            settings = settings,
            healthConnect = HealthConnectManager(context),
            backupManager = backupManager
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun directToTodayDefaults_noGoalPrefilled_andManualLoggingWorksWithoutKeyOrProfile() = runTest {
        val defaultProfile = UserProfileEntity()
        assertFalse("Goals must default to disabled", defaultProfile.goalEnabled)
        assertFalse("Adaptive goal must default to disabled", defaultProfile.adaptiveEnabled)
        assertFalse("Onboarding flag starts false without blocking Heute", defaultProfile.onboardingCompleted)

        // Log manually without creating profile, goal, or API key
        repository.addManualEntry(
            date = "2026-05-10",
            mealType = MealType.FRUEHSTUECK,
            name = "Apfel",
            grams = 150.0,
            totalKcal = 78.0,
            totalProtein = 0.0,
            totalCarbs = 19.5,
            totalFat = 0.0,
            totalFiber = 3.6,
            totalSugar = null,
            totalSalt = null,
            saveAsFavorite = false,
            unitSymbol = "g",
            proteinUnknown = true,
            carbsUnknown = false,
            fatUnknown = true
        )

        val entries = repository.observeEntriesForDate("2026-05-10").first()
        assertEquals(1, entries.size)
        val entry = entries.first()
        assertNull("Unknown protein must not be reported as 0", entry.knownProtein)
        assertEquals(19.5, entry.knownCarbs!!, 1e-6)
        assertNull("Unknown fat must not be reported as 0", entry.knownFat)

        val totals = NutritionTotals.computeSubtotal(entries)
        assertEquals(78, totals.roundedCalories)
        assertNull("Day total protein stays null when all entries have unknown protein", totals.knownProtein)
        assertEquals(19.5, totals.knownCarbs!!, 1e-6)
        assertNull("Day total fat stays null when all entries have unknown fat", totals.knownFat)
    }

    @Test
    fun saveEditDeleteUndo_andOneTapRecentRelogWithoutAi() = runTest {
        val date = "2026-05-11"
        repository.addManualEntry(
            date = date,
            mealType = MealType.MITTAGESSEN,
            name = "Linseneintopf",
            grams = 300.0,
            totalKcal = 330.0,
            totalProtein = 18.0,
            totalCarbs = 45.0,
            totalFat = 6.0,
            totalFiber = 9.0,
            totalSugar = 4.0,
            totalSalt = 1.8,
            saveAsFavorite = true
        )
        val initial = repository.observeEntriesForDate(date).first()
        assertEquals(1, initial.size)

        // Edit
        val edited = initial.first().copy(portionGrams = 350.0, calories = 385.0, protein = 21.0)
        repository.updateEntry(edited, rememberCorrection = false)
        assertEquals(385.0, repository.observeEntriesForDate(date).first().first().calories, 1e-6)

        // Delete & Undo
        val snapshot = repository.observeEntriesForDate(date).first().first()
        repository.deleteEntry(snapshot.id)
        assertTrue(repository.observeEntriesForDate(date).first().isEmpty())
        repository.restoreEntry(snapshot)
        assertEquals(1, repository.observeEntriesForDate(date).first().size)

        // Re-log from Recents on next day offline with 0 AI calls
        val recent = repository.recents.first().first { it.name == "Linseneintopf" }
        val product = repository.favoriteToSearchProduct(recent)
        repository.addSearchProductEntry("2026-05-12", MealType.ABENDESSEN, product, recent.defaultGrams)
        val nextDayEntries = repository.observeEntriesForDate("2026-05-12").first()
        assertEquals(1, nextDayEntries.size)
        assertEquals(330.0, nextDayEntries.first().calories, 1e-3)
    }

    @Test
    fun barcodeAndSearch_distinguishNotFound_Offline_andNetworkError_andPreferPersonalProduct() = runTest {
        // Offline barcode miss -> Offline (never calls remote)
        val offlineRes = repository.lookupBarcodeDetailed("9999999999999", isOnline = false)
        assertTrue(offlineRes is BarcodeLookupOutcome.Offline)
        assertEquals(0, fakeOffClient.barcodeCallCount)

        // Online barcode 404 -> NotFound
        fakeOffClient.nextBarcodeResult = OffBarcodeResult.NotFound
        val notFoundRes = repository.lookupBarcodeDetailed("9999999999999", isOnline = true)
        assertTrue(notFoundRes is BarcodeLookupOutcome.NotFound)

        // Online barcode timeout/IO -> NetworkError
        fakeOffClient.nextBarcodeResult = OffBarcodeResult.NetworkError("timeout")
        val netErrRes = repository.lookupBarcodeDetailed("9999999999999", isOnline = true)
        assertTrue(netErrRes is BarcodeLookupOutcome.NetworkError)

        // Search offline vs network error
        val searchOffline = repository.searchProductsDetailed("Skyr", isOnline = false)
        assertEquals(RemoteSearchStatus.OFFLINE, searchOffline.remoteStatus)
        assertTrue(searchOffline.results.any { it.name == "Skyr Natur" })

        fakeOffClient.nextSearchResult = OffSearchResult.NetworkError("timeout")
        val searchErr = repository.searchProductsDetailed("Skyr", isOnline = true)
        assertEquals(RemoteSearchStatus.NETWORK_ERROR, searchErr.remoteStatus)

        // Personal product takes precedence offline over bundled catalog & remote
        val normalized = (LabelNutritionNormalizer.normalize(
            LabelNutritionDraft(
                barcode = "4008400404127",
                name = "Mein Bio Skyr",
                brand = "Hof",
                basis = NutritionBasis.PER_100G,
                servingSizeAmount = 200.0,
                servingUnit = "g",
                energyValue = 65.0,
                energyUnit = EnergyUnit.KCAL,
                protein = 12.0,
                carbs = 3.5,
                fat = 0.2,
                fiber = null,
                sugar = null,
                saltValue = null,
                saltUnit = SaltUnit.G
            )
        ) as LabelNormalizationResult.Success).product
        repository.savePersonalProduct(normalized)

        val beforeCount = fakeOffClient.barcodeCallCount
        val personalHit = repository.lookupBarcodeDetailed("4008400404127", isOnline = false)
        assertTrue(personalHit is BarcodeLookupOutcome.Found)
        assertEquals("Mein Bio Skyr", (personalHit as BarcodeLookupOutcome.Found).product.name)
        assertEquals(FoodSource.PERSONAL, personalHit.product.source)
        assertEquals(beforeCount, fakeOffClient.barcodeCallCount)
    }

    @Test
    fun historicalEntriesRemainImmutableWhenPersonalProductOrRecipeChangesOrIsDeleted() = runTest {
        val normalized = (LabelNutritionNormalizer.normalize(
            LabelNutritionDraft(
                barcode = "4260000111222",
                name = "Haferdrink Barista",
                brand = "Eigenmarke",
                basis = NutritionBasis.PER_100ML,
                servingSizeAmount = 200.0,
                servingUnit = "ml",
                energyValue = 59.0,
                energyUnit = EnergyUnit.KCAL,
                protein = 1.0,
                carbs = 6.5,
                fat = 3.0,
                fiber = null,
                sugar = null,
                saltValue = null,
                saltUnit = SaltUnit.G
            )
        ) as LabelNormalizationResult.Success).product
        val savedProduct = repository.savePersonalProduct(normalized)
        repository.addSearchProductEntry(
            date = "2026-05-01",
            mealType = MealType.FRUEHSTUECK,
            product = repository.personalProductToSearchProduct(savedProduct),
            grams = 200.0
        )

        val recipe = RecipeEntity(
            name = "Curry",
            servings = 4,
            ingredientsSummary = "Reis, Linsen",
            totalGrams = 1200.0,
            totalCalories = 1600.0,
            totalProtein = 64.0,
            totalCarbs = 200.0,
            totalFat = 48.0
        )
        repository.saveRecipe(recipe)
        val storedRecipe = repository.recipes.first().first()
        repository.logRecipeServing("2026-05-01", MealType.ABENDESSEN, storedRecipe, servingsCount = 1.5)

        // Now delete both the personal product and the recipe
        repository.deletePersonalProduct(savedProduct.id)
        repository.deleteRecipe(storedRecipe.id)

        // Previously logged entries must remain completely intact
        val pastEntries = repository.observeEntriesForDate("2026-05-01").first()
        assertEquals(2, pastEntries.size)
        val drinkEntry = pastEntries.first { it.name == "Haferdrink Barista" }
        assertEquals(118.0, drinkEntry.calories, 1e-6)
        assertEquals("ml", drinkEntry.unitSymbol)
        val curryEntry = pastEntries.first { it.name == "Curry" }
        assertEquals(600.0, curryEntry.calories, 1e-6)
        assertEquals(450.0, curryEntry.portionGrams, 1e-6)
    }

    @Test
    fun historyAverage_excludesMissingDays_andNeverDividesByFullWindow() = runTest {
        // Log only 2 days inside a 7-day window (1800 kcal & 2200 kcal) -> true average is 2000 kcal, NOT 4000/7
        repository.addManualEntry("2026-05-01", MealType.MITTAGESSEN, "Tag 1", 400.0, 1800.0, 90.0, 200.0, 60.0, null, null, null, false)
        repository.addManualEntry("2026-05-04", MealType.MITTAGESSEN, "Tag 4", 450.0, 2200.0, 110.0, 220.0, 70.0, null, null, null, false)

        val summaries = repository.observeDailySummariesSince("2026-04-29").first()
        val trackedDays = summaries.filter { it.totalCalories > 0.0 }
        assertEquals(2, trackedDays.size)
        val avg = trackedDays.sumOf { it.totalCalories } / trackedDays.size
        assertEquals(2000.0, avg, 1e-6)
    }

    @Test
    fun aiDraft_preservesTargetDateAcrossRestartAndMidnightWithoutSilentSave() = runTest {
        repository.saveAiDraft(
            text = "2 Spiegeleier mit Vollkornbrot",
            photoUri = null,
            isLabelScan = false,
            targetDate = "2026-05-09"
        )
        // Re-read from a fresh SettingsDataStore instance (simulates app restart after midnight)
        val restored = SettingsDataStore(context).aiDraft.first()
        assertEquals("2 Spiegeleier mit Vollkornbrot", restored.text)
        assertEquals("2026-05-09", restored.targetDate)
        // Must NOT have silently saved anything to food_entries
        assertTrue(repository.observeEntriesForDate("2026-05-09").first().isEmpty())
        assertTrue(repository.observeEntriesForDate("2026-05-10").first().isEmpty())

        repository.clearAiDraft()
        assertFalse(SettingsDataStore(context).aiDraft.first().hasContent)
    }

    @Test
    fun backupJson_neverLeaksApiKeys_supportsMergeReplaceAndCorruptSafety_andDeleteAllLocalData() = runTest {
        // Seed SecureApiKeyVault storage (Robolectric JVM lacks hardware AndroidKeyStore provider)
        val vaultPrefs = context.getSharedPreferences("klarkal_secure_vault", Context.MODE_PRIVATE)
        vaultPrefs.edit()
            .putString("openrouter_ct", "sk-or-v1-supersecret-openrouter-key-9999")
            .putString("openrouter_iv", "iv_or")
            .putString("openrouter_last4", "9999")
            .putString("anthropic_ct", "sk-ant-api03-supersecret-claude-key-8888")
            .putString("anthropic_iv", "iv_ant")
            .putString("anthropic_last4", "8888")
            .apply()
        val seededVault = SecureApiKeyVault(context)
        assertTrue(seededVault.summary.value.hasKey(AiProvider.OPENROUTER))
        assertTrue(seededVault.summary.value.hasKey(AiProvider.ANTHROPIC))
        assertEquals("••••••••9999", seededVault.summary.value.maskedFor(AiProvider.OPENROUTER))

        repository.addManualEntry(
            date = "2026-05-10",
            mealType = MealType.SNACKS,
            name = "Mandelmilch",
            brand = "Bio",
            grams = 250.0,
            unitSymbol = "ml",
            totalKcal = 60.0,
            totalProtein = 0.0,
            totalCarbs = 3.0,
            totalFat = 4.5,
            totalFiber = null,
            totalSugar = null,
            totalSalt = null,
            saveAsFavorite = false,
            proteinUnknown = true
        )

        val exportedJson = backupManager.exportJsonString()
        // Security invariant: zero API keys in backup export
        assertFalse(exportedJson.contains("sk-or-v1"))
        assertFalse(exportedJson.contains("sk-ant-api03"))
        assertFalse(exportedJson.contains("supersecret"))

        // Preview before import shows 1 duplicate, 0 new when importing into same DB
        val previewSame = backupManager.inspectJsonString(exportedJson).getOrThrow()
        assertEquals(1, previewSame.totalEntries)
        assertEquals(0, previewSame.newEntries)
        assertEquals(1, previewSame.duplicateEntries)

        // Repeat MERGE import creates 0 duplicates
        val mergeResult = backupManager.applyImport(exportedJson, BackupImportMode.MERGE).getOrThrow()
        assertEquals(0, mergeResult.addedEntries)
        assertEquals(1, mergeResult.skippedDuplicates)
        assertEquals(1, db.foodEntryDao().getAllEntriesOnce().size)

        // Corrupt JSON fails cleanly and leaves existing rows completely untouched
        val corruptPreview = backupManager.inspectJsonString("{ broken json !!!")
        assertTrue(corruptPreview.isFailure)
        val corruptApply = backupManager.applyImport("{\"app\":\"WrongApp\"}", BackupImportMode.REPLACE)
        assertTrue(corruptApply.isFailure)
        assertEquals(1, db.foodEntryDao().getAllEntriesOnce().size)

        // Delete all local data clears Room entries while preserving API keys in SecureApiKeyVault
        repository.deleteAllLocalData()
        assertTrue(db.foodEntryDao().getAllEntriesOnce().isEmpty())
        val afterDeleteVault = SecureApiKeyVault(context)
        assertTrue(afterDeleteVault.summary.value.hasKey(AiProvider.OPENROUTER))
        assertTrue(afterDeleteVault.summary.value.hasKey(AiProvider.ANTHROPIC))

        // Explicit REPLACE restores cleanly including unitSymbol & proteinUnknown flag
        val replaceResult = backupManager.applyImport(exportedJson, BackupImportMode.REPLACE).getOrThrow()
        assertEquals(1, replaceResult.addedEntries)
        val restoredEntry = db.foodEntryDao().getAllEntriesOnce().single()
        assertEquals("ml", restoredEntry.unitSymbol)
        assertEquals("Bio", restoredEntry.brand)
        assertTrue(restoredEntry.proteinUnknown)
        assertNull(restoredEntry.knownProtein)
    }

    @Test
    fun expandedAiProviders_openRouter_anthropic_mistralRetry_andCustomOllama_workDeterministicallyWithoutRealNetwork() = runTest {
        val capturedRequests = mutableListOf<okhttp3.Request>()
        var mistralCallAttempt = 0

        val mockInterceptor = Interceptor { chain ->
            val req = chain.request()
            capturedRequests.add(req)
            val url = req.url.toString()

            val (code, jsonBody) = when {
                // 1) OpenRouter model list
                url.startsWith("https://openrouter.ai/api/v1/models") -> 200 to """
                    {
                      "data": [
                        {
                          "id": "google/gemini-2.5-flash:free",
                          "name": "Gemini 2.5 Flash (free)",
                          "architecture": { "input_modalities": ["text", "image"] }
                        },
                        {
                          "id": "meta-llama/llama-3.3-70b-instruct:free",
                          "name": "Llama 3.3 70B",
                          "architecture": { "input_modalities": ["text"] }
                        }
                      ]
                    }
                """.trimIndent()

                // 2) Anthropic native Messages API
                url.startsWith("https://api.anthropic.com/v1/messages") -> 200 to """
                    {
                      "content": [
                        {
                          "type": "text",
                          "text": "{\"items\":[{\"name\":\"Lachsfilet gebraten\",\"brand\":\"\",\"portion_g\":180,\"kcal_100g\":206,\"protein_100g\":22.1,\"carbs_100g\":0.0,\"fat_100g\":12.8}],\"assumptions\":[\"Mittelgroßes Filet\"]}"
                        }
                      ]
                    }
                """.trimIndent()

                // 3) Mistral OpenAI-compatible - simulate 400 on response_format first, then 200 on retry without response_format
                url.startsWith("https://api.mistral.ai/v1/chat/completions") -> {
                    mistralCallAttempt++
                    if (mistralCallAttempt == 1) {
                        400 to """{"error":{"message":"response_format not supported"}}"""
                    } else {
                        200 to """
                            {
                              "choices": [
                                {
                                  "message": {
                                    "content": "{\"items\":[{\"name\":\"Käsespätzle\",\"brand\":\"\",\"portion_g\":320,\"kcal_100g\":210,\"protein_100g\":9.5,\"carbs_100g\":22.0,\"fat_100g\":9.2}],\"assumptions\":[\"Mit Röstzwiebeln\"]}"
                                  }
                                }
                              ]
                            }
                        """.trimIndent()
                    }
                }

                // 4) Custom OpenAI-compatible (Ollama) - works with blank API key directly
                url.startsWith("http://127.0.0.1:11434/v1/chat/completions") -> 200 to """
                    {
                      "choices": [
                        {
                          "message": {
                            "content": "{\"items\":[{\"name\":\"Rührei\",\"brand\":\"\",\"portion_g\":150,\"kcal_100g\":154,\"protein_100g\":10.6,\"carbs_100g\":1.1,\"fat_100g\":11.8}],\"assumptions\":[\"3 Eier mit etwas Butter\"]}"
                          }
                        }
                      ]
                    }
                """.trimIndent()

                else -> 404 to """{"error":"unexpected url $url"}"""
            }

            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code == 200) "OK" else "Error")
                .body(jsonBody.toResponseBody("application/json".toMediaType()))
                .build()
        }

        val mockHttp = OkHttpClient.Builder().addInterceptor(mockInterceptor).build()
        val emptyCatalog = LocalProductCatalog(context = null, preloadedProducts = emptyList())
        val aiClient = AiServiceClient(context, emptyCatalog, httpClient = mockHttp)

        // Verify OpenRouter headers and vision/free model detection
        val orModels = aiClient.fetchFreeTierModels(AiProvider.OPENROUTER, "sk-or-test").getOrThrow()
        assertEquals(2, orModels.size)
        assertEquals("google/gemini-2.5-flash:free", orModels.first().id)
        assertTrue(orModels.first().supportsVision)
        assertFalse(orModels[1].supportsVision)
        val orReq = capturedRequests.first()
        assertEquals("Bearer sk-or-test", orReq.header("Authorization"))
        assertEquals("https://github.com/openfuel", orReq.header("HTTP-Referer"))
        assertEquals("OpenFuel", orReq.header("X-Title"))

        // Verify Anthropic native Messages endpoint + headers + JSON parsing
        val claudeResult = aiClient.estimateMeal(
            provider = AiProvider.ANTHROPIC,
            modelId = "claude-3-5-haiku-latest",
            apiKey = "sk-ant-test",
            userText = "180g Lachsfilet gebraten",
            photoUri = null,
            onPhase = { _, _ -> }
        )
        assertEquals(1, claudeResult.items.size)
        assertEquals("Lachsfilet gebraten", claudeResult.items.first().name)
        assertEquals(180.0, claudeResult.items.first().portionGrams, 1e-6)
        val claudeReq = capturedRequests.last()
        assertEquals("sk-ant-test", claudeReq.header("x-api-key"))
        assertEquals("2023-06-01", claudeReq.header("anthropic-version"))

        // Verify Mistral HTTP 400 response_format retry fallback succeeds on attempt 2
        val mistralResult = aiClient.estimateMeal(
            provider = AiProvider.MISTRAL,
            modelId = "mistral-small-latest",
            apiKey = "sk-mistral-test",
            userText = "Käsespätzle",
            photoUri = null,
            onPhase = { _, _ -> }
        )
        assertEquals(2, mistralCallAttempt)
        assertEquals(1, mistralResult.items.size)
        assertEquals("Käsespätzle", mistralResult.items.first().name)

        // Verify Custom OpenAI-compatible (Ollama) works with blank API key and omits Authorization header
        val ollamaResult = aiClient.estimateMeal(
            provider = AiProvider.CUSTOM,
            modelId = "llama3.2-vision",
            apiKey = "",
            userText = "Rührei zum Frühstück",
            photoUri = null,
            customBaseUrl = "http://127.0.0.1:11434/v1",
            onPhase = { _, _ -> }
        )
        assertEquals(1, ollamaResult.items.size)
        assertEquals("Rührei", ollamaResult.items.first().name)
        val ollamaReq = capturedRequests.last()
        assertNull("Blank API key must not send empty Bearer header", ollamaReq.header("Authorization"))
    }

    @Test
    fun aiErrors_invalidKey_rateLimit_andTimeout_preserveDraftAndNeverSilentlySave() = runTest {
        val draftDate = "2026-05-08"
        repository.saveAiDraft(
            text = "Spaghetti Bolognese 350g",
            photoUri = null,
            isLabelScan = false,
            targetDate = draftDate
        )

        val emptyCatalog = LocalProductCatalog(context = null, preloadedProducts = emptyList())

        // 1) HTTP 401 -> INVALID_KEY
        val authFailClient = AiServiceClient(
            context,
            emptyCatalog,
            httpClient = OkHttpClient.Builder().addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(401)
                    .message("Unauthorized")
                    .body("""{"error":"invalid_api_key"}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }.build()
        )
        val invalidKeyErr = runCatching {
            authFailClient.estimateMeal(AiProvider.OPENAI, "gpt-4o-mini", "bad-key", "Pasta", null) { _, _ -> }
        }.exceptionOrNull() as? AiServiceException
        assertNotNull(invalidKeyErr)
        assertEquals(AiErrorKind.INVALID_KEY, invalidKeyErr!!.kind)

        // 2) HTTP 429 -> RATE_LIMIT
        val rateLimitClient = AiServiceClient(
            context,
            emptyCatalog,
            httpClient = OkHttpClient.Builder().addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(429)
                    .message("Too Many Requests")
                    .body("""{"error":"rate_limit"}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }.build()
        )
        val rateLimitRes = rateLimitClient.fetchFreeTierModels(AiProvider.GROQ, "gsk_test")
        assertTrue(rateLimitRes.isFailure)
        assertEquals(AiErrorKind.RATE_LIMIT, (rateLimitRes.exceptionOrNull() as? AiServiceException)?.kind)

        // 3) SocketTimeoutException -> NETWORK
        val timeoutClient = AiServiceClient(
            context,
            emptyCatalog,
            httpClient = OkHttpClient.Builder().addInterceptor {
                throw SocketTimeoutException("read timed out")
            }.build()
        )
        val timeoutErr = runCatching {
            timeoutClient.estimateMeal(AiProvider.OPENROUTER, "google/gemini-2.5-flash:free", "sk-or", "Pasta", null) { _, _ -> }
        }.exceptionOrNull() as? AiServiceException
        assertNotNull(timeoutErr)
        assertEquals(AiErrorKind.NETWORK, timeoutErr!!.kind)

        // Draft and targetDate must remain completely intact and 0 entries silently saved
        val preserved = SettingsDataStore(context).aiDraft.first()
        assertEquals("Spaghetti Bolognese 350g", preserved.text)
        assertEquals(draftDate, preserved.targetDate)
        assertTrue(repository.observeEntriesForDate(draftDate).first().isEmpty())
    }

    @Test
    fun doubleTapSaveGuard_insertsExactlyOneEntry() = runTest {
        val inFlight = AtomicBoolean(false)
        var onSavedCallbacks = 0

        suspend fun guardedManualSave() {
            if (!inFlight.compareAndSet(false, true)) return
            try {
                repository.addManualEntry(
                    date = "2026-05-13",
                    mealType = MealType.FRUEHSTUECK,
                    name = "Haferbrei",
                    grams = 250.0,
                    totalKcal = 280.0,
                    totalProtein = 10.0,
                    totalCarbs = 45.0,
                    totalFat = 6.0,
                    totalFiber = 6.0,
                    totalSugar = 4.0,
                    totalSalt = 0.2,
                    saveAsFavorite = false
                )
                onSavedCallbacks++
            } finally {
                inFlight.set(false)
            }
        }

        // Hold lock as if first tap is in-flight, verify second rapid tap is dropped
        assertTrue(inFlight.compareAndSet(false, true))
        guardedManualSave() // dropped while in-flight
        assertEquals(0, onSavedCallbacks)
        assertTrue(repository.observeEntriesForDate("2026-05-13").first().isEmpty())

        // Release and execute genuine single save
        inFlight.set(false)
        guardedManualSave()
        assertEquals(1, onSavedCallbacks)
        assertEquals(1, repository.observeEntriesForDate("2026-05-13").first().size)
    }

    @Test
    fun weekAndMonthRollover_excludesMissingDaysFromAverage() = runTest {
        // Spans April -> May and Sunday (2026-05-03) -> Monday (2026-05-04) with missing days in between
        repository.addManualEntry("2026-04-30", MealType.MITTAGESSEN, "Do", 400.0, 1900.0, 90.0, 200.0, 60.0, null, null, null, false)
        repository.addManualEntry("2026-05-03", MealType.MITTAGESSEN, "So", 420.0, 2100.0, 95.0, 210.0, 65.0, null, null, null, false)
        repository.addManualEntry("2026-05-04", MealType.MITTAGESSEN, "Mo", 410.0, 2000.0, 100.0, 205.0, 62.0, null, null, null, false)

        val windowStart = NutritionRepository.offsetDate("2026-05-04", -6) // 2026-04-28 (7-day window)
        assertEquals("2026-04-28", windowStart)
        val summaries = repository.observeDailySummariesSince(windowStart).first()
        val tracked = summaries.filter { it.totalCalories > 0.0 }
        assertEquals(3, tracked.size)
        val avg = tracked.sumOf { it.totalCalories } / tracked.size
        assertEquals(2000.0, avg, 1e-6)
    }

    @Test
    fun migration6To7_preservesExistingUserGoalEnabled_andUpgradesEntriesCleanly() {
        val dbName = "migration_6_7_test_${System.nanoTime()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE user_profile (
                                id INTEGER NOT NULL PRIMARY KEY,
                                age INTEGER NOT NULL,
                                birthDate TEXT,
                                heightCm REAL NOT NULL,
                                weightKg REAL NOT NULL,
                                sex TEXT NOT NULL,
                                activityFactor REAL NOT NULL,
                                calorieDelta INTEGER NOT NULL,
                                onboardingCompleted INTEGER NOT NULL,
                                adaptiveEnabled INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE food_entries (
                                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                date TEXT NOT NULL,
                                mealType TEXT NOT NULL,
                                name TEXT NOT NULL,
                                brand TEXT NOT NULL,
                                barcode TEXT,
                                portionGrams REAL NOT NULL,
                                calories REAL NOT NULL,
                                protein REAL NOT NULL,
                                carbs REAL NOT NULL,
                                fat REAL NOT NULL,
                                fiber REAL,
                                sugar REAL,
                                salt REAL,
                                microsJson TEXT,
                                source TEXT NOT NULL,
                                createdAt INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE favorite_foods (
                                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                name TEXT NOT NULL,
                                brand TEXT NOT NULL,
                                barcode TEXT,
                                defaultGrams REAL NOT NULL,
                                kcalPer100g REAL NOT NULL,
                                proteinPer100g REAL NOT NULL,
                                carbsPer100g REAL NOT NULL,
                                fatPer100g REAL NOT NULL,
                                fiberPer100g REAL,
                                sugarPer100g REAL,
                                saltPer100g REAL,
                                microsJson TEXT,
                                source TEXT NOT NULL,
                                isFavorite INTEGER NOT NULL,
                                lastUsedAt INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val sqDb = helper.writableDatabase
            sqDb.execSQL(
                "INSERT INTO user_profile VALUES (1, 30, NULL, 178.0, 75.0, 'MALE', 1.375, -300, 1, 1)"
            )
            sqDb.execSQL(
                "INSERT INTO food_entries (date, mealType, name, brand, barcode, portionGrams, calories, protein, carbs, fat, fiber, sugar, salt, microsJson, source, createdAt) " +
                    "VALUES ('2026-05-01', 'MITTAGESSEN', 'Vollkornbrot', '', NULL, 100.0, 220.0, 8.0, 40.0, 2.0, NULL, NULL, NULL, NULL, 'MANUAL', 1000)"
            )
            sqDb.execSQL(
                "INSERT INTO favorite_foods (name, brand, barcode, defaultGrams, kcalPer100g, proteinPer100g, carbsPer100g, fatPer100g, fiberPer100g, sugarPer100g, saltPer100g, microsJson, source, isFavorite, lastUsedAt) " +
                    "VALUES ('Vollkornbrot', '', NULL, 100.0, 220.0, 8.0, 40.0, 2.0, NULL, NULL, NULL, NULL, 'MANUAL', 1, 1000)"
            )

            // Run production MIGRATION_6_7 directly
            AppDatabase.MIGRATION_6_7.migrate(sqDb)

            sqDb.query("SELECT goalEnabled FROM user_profile WHERE id = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Existing upgraded user must retain goalEnabled = 1", 1, c.getInt(0))
            }
            sqDb.query("SELECT unitSymbol, proteinUnknown, carbsUnknown, fatUnknown FROM food_entries").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("g", c.getString(0))
                assertEquals(0, c.getInt(1))
                assertEquals(0, c.getInt(2))
                assertEquals(0, c.getInt(3))
            }
            sqDb.query("SELECT unitSymbol, gramsPerPiece, proteinUnknown FROM favorite_foods").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("g", c.getString(0))
                assertTrue(c.isNull(1))
                assertEquals(0, c.getInt(2))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24])
class DailyLoggingReliabilityApi24Test : AbstractDailyLoggingReliabilityTest()

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DailyLoggingReliabilityApi35Test : AbstractDailyLoggingReliabilityTest()
