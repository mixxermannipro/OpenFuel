package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.BackupManager
import com.example.data.local.LocalProductCatalog
import com.example.data.local.SecureApiKeyVault
import com.example.data.local.SettingsDataStore
import com.example.data.model.FoodSource
import com.example.data.model.LocalProduct
import com.example.data.model.MicroNutrients
import com.example.data.model.SearchProduct
import com.example.data.network.AiServiceClient
import com.example.data.network.OpenFoodFactsClient
import com.example.data.repository.NutritionRepository
import com.example.domain.EnergyUnit
import com.example.domain.LabelNormalizationResult
import com.example.domain.LabelNutritionDraft
import com.example.domain.LabelNutritionNormalizer
import com.example.domain.NutritionBasis
import com.example.domain.SaltUnit
import com.example.health.HealthConnectManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Deterministic Robolectric + in-memory Room tests covering Issue 1 (barcode hit/miss) and
 * Issue 2 (personal barcode products from label scan or manual entry, explicit confirmation,
 * lookup priority, barcode overwrite, offline search/deduplication, and JSON v4 backup round-trip).
 *
 * All network dependencies are replaced by deterministic in-memory test doubles — zero real
 * API or network calls are ever made.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BarcodeAndPersonalProductTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var fakeOffClient: RecordingFakeOffClient
    private lateinit var repository: NutritionRepository

    private val bundledProduct = LocalProduct(
        barcode = "4008400404127",
        name = "Skyr Natur (Katalog)",
        brand = "Standard",
        market = "Supermarkt",
        portionName = "150 g",
        defaultGrams = 150.0,
        kcal = 62.0,
        protein = 11.0,
        carbs = 4.0,
        fat = 0.2
    )

    private val remoteProduct = SearchProduct(
        id = "off_4260000000012",
        barcode = "4260000000012",
        name = "Protein-Riegel Online",
        brand = "OFF Brand",
        defaultGrams = 50.0,
        portionLabel = "50 g",
        kcalPer100g = 380.0,
        proteinPer100g = 32.0,
        carbsPer100g = 35.0,
        fatPer100g = 12.0,
        fiberPer100g = 6.0,
        sugarPer100g = 4.0,
        saltPer100g = 0.4,
        microsPer100g = MicroNutrients.EMPTY,
        source = FoodSource.OPEN_FOOD_FACTS
    )

    private class RecordingFakeOffClient(
        private val productsByBarcode: Map<String, SearchProduct> = emptyMap(),
        private val searchResults: List<SearchProduct> = emptyList()
    ) : OpenFoodFactsClient() {
        var lookupCalls = 0
        var searchCalls = 0
        var failOnAnyCall = false

        override suspend fun lookupBarcode(barcode: String): SearchProduct? {
            lookupCalls++
            if (failOnAnyCall) throw AssertionError("Unexpected remote barcode lookup for $barcode")
            return productsByBarcode[barcode]
        }

        override suspend fun searchGerman(query: String, limit: Int): List<SearchProduct> {
            searchCalls++
            if (failOnAnyCall) throw AssertionError("Unexpected remote search for $query")
            return searchResults
        }
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val catalog = LocalProductCatalog(context = null, preloadedProducts = listOf(bundledProduct))
        fakeOffClient = RecordingFakeOffClient(
            productsByBarcode = mapOf(
                remoteProduct.barcode!! to remoteProduct,
                bundledProduct.barcode!! to bundledProduct.toSearchProduct().copy(
                    name = "Skyr Remote",
                    source = FoodSource.OPEN_FOOD_FACTS
                )
            ),
            searchResults = listOf(remoteProduct)
        )
        repository = NutritionRepository(
            context = context,
            db = db,
            localCatalog = catalog,
            offClient = fakeOffClient,
            aiClient = AiServiceClient(context, catalog),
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
    fun `label OCR JSON parser preserves basis, kJ, mg salt, and keeps unreadable values strictly null`() {
        val rawAiJson = """
            ```json
            {
              "assumptions": [],
              "items": [
                {
                  "name": "Elektrolyt-Drink Zitrone",
                  "brand": "AlpenSport",
                  "basis": "PER_SERVING",
                  "serving_size": 250,
                  "serving_unit": "ml",
                  "energy_kcal": null,
                  "energy_kj": 418.4,
                  "protein": "?",
                  "carbs": "22,5",
                  "fat": null,
                  "fiber": "-",
                  "sugar": 18.0,
                  "salt_g": null,
                  "salt_mg": 500,
                  "micros_100g": {
                    "magnesium_mg": 75.0,
                    "vit_c_mg": null
                  }
                }
              ]
            }
            ```
        """.trimIndent()

        val draft = AiServiceClient.parseLabelDraftFromJson(rawAiJson, barcode = "4001234567890")
        assertNotNull(draft)
        draft!!

        assertEquals("4001234567890", draft.barcode)
        assertEquals("Elektrolyt-Drink Zitrone", draft.name)
        assertEquals("AlpenSport", draft.brand)
        assertEquals(NutritionBasis.PER_SERVING, draft.basis)
        assertEquals(250.0, draft.servingSizeAmount!!, 1e-6)
        assertEquals("ml", draft.servingUnit)
        assertEquals(418.4, draft.energyValue!!, 1e-6)
        assertEquals(EnergyUnit.KJ, draft.energyUnit)
        assertNull("Unreadable '?' protein must remain null, not 0", draft.protein)
        assertEquals(22.5, draft.carbs!!, 1e-6)
        assertNull("Unreadable null fat must remain null, not 0", draft.fat)
        assertNull("Unreadable '-' fiber must remain null, not 0", draft.fiber)
        assertEquals(18.0, draft.sugar!!, 1e-6)
        assertEquals(500.0, draft.saltValue!!, 1e-6)
        assertEquals(SaltUnit.MG, draft.saltUnit)
        assertEquals(75.0, draft.microsPerBasis.magnesiumMg!!, 1e-6)
        assertNull(draft.microsPerBasis.vitCMg)

        // Normalize per 250 ml -> per 100 ml (factor = 0.4)
        // Energy: 418.4 kJ / 4.184 = 100.0 kcal per 250 ml -> 40.0 kcal per 100 ml
        // Carbs: 22.5 * 0.4 = 9.0 g per 100 ml
        // Salt: 500 mg = 0.5 g per 250 ml -> 0.2 g per 100 ml
        // Magnesium: 75 mg * 0.4 = 30.0 mg per 100 ml
        val norm = LabelNutritionNormalizer.normalize(draft) as LabelNormalizationResult.Success
        assertEquals(40.0, norm.product.kcalPer100, 1e-6)
        assertNull(norm.product.proteinPer100)
        assertEquals(9.0, norm.product.carbsPer100!!, 1e-6)
        assertNull(norm.product.fatPer100)
        assertEquals(0.2, norm.product.saltPer100!!, 1e-6)
        assertEquals(30.0, norm.product.microsPer100.magnesiumMg!!, 1e-6)
    }

    @Test
    fun `barcode lookup respects offline boundary and online Open Food Facts fallback`() = runTest {
        // 1. Offline miss -> returns null and makes ZERO remote calls
        fakeOffClient.failOnAnyCall = true
        assertNull(repository.lookupBarcode("9999999999999", isOnline = false))
        assertEquals(0, fakeOffClient.lookupCalls)

        // 2. Offline bundled catalog hit -> returns LOCAL_DB and makes ZERO remote calls
        val localHit = repository.lookupBarcode(bundledProduct.barcode!!, isOnline = false)
        assertNotNull(localHit)
        assertEquals(FoodSource.LOCAL_DB, localHit!!.source)
        assertEquals("Skyr Natur (Katalog)", localHit.name)
        assertEquals(0, fakeOffClient.lookupCalls)

        // 3. Online remote hit -> queries Open Food Facts once
        fakeOffClient.failOnAnyCall = false
        val onlineHit = repository.lookupBarcode(remoteProduct.barcode!!, isOnline = true)
        assertNotNull(onlineHit)
        assertEquals(FoodSource.OPEN_FOOD_FACTS, onlineHit!!.source)
        assertEquals(1, fakeOffClient.lookupCalls)

        // 4. Online miss -> returns null
        assertNull(repository.lookupBarcode("9999999999999", isOnline = true))
        assertEquals(2, fakeOffClient.lookupCalls)
    }

    @Test
    fun `unconfirmed draft saves nothing while confirmed personal product wins offline and overwrites on match`() = runTest {
        val barcode = bundledProduct.barcode!! // Also exists in bundled catalog & remote fake!

        // Cancelling / never calling savePersonalProduct must NOT persist anything.
        val draft = LabelNutritionDraft(
            barcode = barcode,
            name = "Mein Skyr 0,1%",
            brand = "Hof",
            basis = NutritionBasis.PER_100G,
            servingSizeAmount = 200.0,
            servingUnit = "g",
            energyValue = 68.0,
            energyUnit = EnergyUnit.KCAL,
            protein = 12.2,
            carbs = 3.8,
            fat = 0.1,
            fiber = null,
            saltValue = 110.0,
            saltUnit = SaltUnit.MG
        )
        val normalized = (LabelNutritionNormalizer.normalize(draft) as LabelNormalizationResult.Success).product
        // Before explicit confirmation: DB is empty, lookup still returns bundled catalog product
        assertEquals(0, repository.personalProducts.first().size)
        assertEquals(FoodSource.LOCAL_DB, repository.lookupBarcode(barcode, isOnline = false)!!.source)

        // Explicit confirmation: save personal product
        repository.savePersonalProduct(normalized)

        // Priority 1: Personal product now beats bundled catalog AND remote product, offline & online, with 0 remote calls
        fakeOffClient.failOnAnyCall = true
        val personalHitOffline = repository.lookupBarcode(barcode, isOnline = false)
        val personalHitOnline = repository.lookupBarcode(barcode, isOnline = true)
        assertEquals(0, fakeOffClient.lookupCalls)
        assertNotNull(personalHitOffline)
        assertEquals(FoodSource.PERSONAL, personalHitOffline!!.source)
        assertEquals("Mein Skyr 0,1%", personalHitOffline.name)
        assertEquals(68.0, personalHitOffline.kcalPer100g, 1e-6)
        assertEquals(12.2, personalHitOffline.proteinPer100g, 1e-6)
        assertNull(personalHitOffline.fiberPer100g)
        assertEquals(0.11, personalHitOffline.saltPer100g!!, 1e-6)
        assertEquals(personalHitOffline.name, personalHitOnline!!.name)

        // Overwrite on same barcode: re-saving updated values replaces row cleanly without duplicates
        val updatedDraft = draft.copy(name = "Mein Skyr Korrigiert", energyValue = 71.0, protein = 12.5)
        val updatedNormalized = (LabelNutritionNormalizer.normalize(updatedDraft) as LabelNormalizationResult.Success).product
        repository.savePersonalProduct(updatedNormalized)

        val allPersonal = repository.personalProducts.first()
        assertEquals(1, allPersonal.size)
        val refreshedHit = repository.lookupBarcode(barcode, isOnline = false)!!
        assertEquals("Mein Skyr Korrigiert", refreshedHit.name)
        assertEquals(71.0, refreshedHit.kcalPer100g, 1e-6)
        assertEquals(12.5, refreshedHit.proteinPer100g, 1e-6)

        // Round-trip back to editable draft preserves basis & preferred units (MG salt)
        val editableDraft = repository.personalProductToDraft(allPersonal.single())
        assertEquals(SaltUnit.MG, editableDraft.saltUnit)
        assertEquals(110.0, editableDraft.saltValue!!, 1e-6)
    }

    @Test
    fun `search prioritizes personal products offline and deduplicates matching barcodes`() = runTest {
        val draft = LabelNutritionDraft(
            barcode = bundledProduct.barcode,
            name = "Skyr Eigene Marke",
            brand = "Lokal",
            basis = NutritionBasis.PER_100G,
            servingSizeAmount = 150.0,
            energyValue = 65.0,
            protein = 11.5,
            carbs = 3.9,
            fat = 0.2
        )
        val norm = (LabelNutritionNormalizer.normalize(draft) as LabelNormalizationResult.Success).product
        repository.savePersonalProduct(norm)

        // Offline search works without AI key or network and deduplicates the bundled Skyr with same barcode
        fakeOffClient.failOnAnyCall = true
        val offlineResults = repository.searchProducts("Skyr", isOnline = false)
        assertEquals(1, offlineResults.size)
        assertEquals(FoodSource.PERSONAL, offlineResults.first().source)
        assertEquals("Skyr Eigene Marke", offlineResults.first().name)
        assertEquals(0, fakeOffClient.searchCalls)
    }

    @Test
    fun `local JSON backup v4 exports and restores personal products for offline barcode scan`() = runTest {
        val draft = LabelNutritionDraft(
            barcode = "4009999888877",
            name = "Hafermilch Ungesüßt",
            brand = "Mühle",
            basis = NutritionBasis.PER_100ML,
            servingSizeAmount = 200.0,
            servingUnit = "ml",
            energyValue = 167.36, // 40.0 kcal/100ml
            energyUnit = EnergyUnit.KJ,
            protein = 0.8,
            carbs = 6.5,
            fat = null, // missing must stay null through backup round-trip!
            fiber = 0.7,
            sugar = 0.0,
            saltValue = 90.0,
            saltUnit = SaltUnit.MG,
            microsPerBasis = MicroNutrients(calciumMg = 120.0)
        )
        val norm = (LabelNutritionNormalizer.normalize(draft) as LabelNormalizationResult.Success).product
        repository.savePersonalProduct(norm)

        val exportedJson = repository.backupManager.exportJsonString()
        assertTrue(exportedJson.contains("\"schemaVersion\": 4"))
        assertTrue(exportedJson.contains("4009999888877"))

        // Import into a completely fresh in-memory database (simulating reinstall / new device)
        val restoredDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val restoredBackup = BackupManager(context, restoredDb)
            val importedCount = restoredBackup.importJsonString(exportedJson)
            assertTrue(importedCount >= 1)

            val restoredRepo = NutritionRepository(
                context = context,
                db = restoredDb,
                localCatalog = LocalProductCatalog(context = null, preloadedProducts = emptyList()),
                offClient = fakeOffClient.apply { failOnAnyCall = true },
                aiClient = AiServiceClient(context, LocalProductCatalog(context = null, preloadedProducts = emptyList())),
                vault = SecureApiKeyVault(context),
                settings = SettingsDataStore(context),
                healthConnect = HealthConnectManager(context),
                backupManager = restoredBackup
            )

            // Offline barcode scan finds the restored product immediately with zero network calls
            val hit = restoredRepo.lookupBarcode("4009999888877", isOnline = false)
            assertNotNull(hit)
            assertEquals(FoodSource.PERSONAL, hit!!.source)
            assertEquals("Hafermilch Ungesüßt", hit.name)
            assertEquals("ml", hit.unitSymbol)
            assertEquals(40.0, hit.kcalPer100g, 1e-6)
            assertEquals(0.09, hit.saltPer100g!!, 1e-6)
            assertEquals(120.0, hit.microsPer100g.calciumMg!!, 1e-6)

            // Verify raw entity still keeps missing fatPer100 as null and preferred units intact
            val rawEntity = restoredDb.personalProductDao().findByBarcode("4009999888877")!!
            assertNull(rawEntity.fatPer100)
            assertEquals(NutritionBasis.PER_100ML.storageKey, rawEntity.nutritionBasis)
            assertEquals(EnergyUnit.KJ.storageKey, rawEntity.preferredEnergyUnit)
            assertEquals(SaltUnit.MG.storageKey, rawEntity.preferredSaltUnit)

            // Backwards compatibility: v3 JSON without personalProducts imports cleanly
            val legacyV3 = """{"app":"OpenFuel","schemaVersion":3,"foodEntries":[],"weights":[],"recipes":[]}"""
            assertEquals(0, restoredBackup.importJsonString(legacyV3))
        } finally {
            restoredDb.close()
        }
    }
}
