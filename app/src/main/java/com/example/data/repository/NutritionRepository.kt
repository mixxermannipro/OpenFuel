package com.example.data.repository

import android.net.Uri
import com.example.data.local.AiSettingsState
import com.example.data.local.AppDatabase
import com.example.data.local.DailyActivityEntity
import com.example.data.local.DailyCalorieSummaryRow
import com.example.data.local.FavoriteFoodEntity
import com.example.data.local.FoodEntryEntity
import com.example.data.local.LocalProductCatalog
import com.example.data.local.SecureApiKeyVault
import com.example.data.local.SettingsDataStore
import com.example.data.local.UserProfileEntity
import com.example.data.local.VaultKeySummary
import com.example.data.local.WeightLogEntity
import com.example.data.model.AiEstimatedItem
import com.example.data.model.AiEstimationResult
import com.example.data.model.AiModelInfo
import com.example.data.model.AiProvider
import com.example.data.model.FoodSource
import com.example.data.model.MealType
import com.example.data.model.MicroNutrients
import com.example.data.model.SearchProduct
import com.example.data.network.AiServiceClient
import com.example.data.network.OpenFoodFactsClient
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class NutritionRepository(
    private val db: AppDatabase,
    private val localCatalog: LocalProductCatalog,
    private val offClient: OpenFoodFactsClient,
    private val aiClient: AiServiceClient,
    private val vault: SecureApiKeyVault,
    private val settings: SettingsDataStore,
    moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
) {
    private val microAdapter = moshi.adapter(MicroNutrients::class.java)

    val profile: Flow<UserProfileEntity> = db.userProfileDao().observeProfile()
        .map { it ?: UserProfileEntity() }

    val allWeights: Flow<List<WeightLogEntity>> = db.weightLogDao().observeAllWeights()
    val favorites: Flow<List<FavoriteFoodEntity>> = db.favoriteFoodDao().observeFavorites()
    val recents: Flow<List<FavoriteFoodEntity>> = db.favoriteFoodDao().observeRecents()
    val loggedDatesDesc: Flow<List<String>> = db.foodEntryDao().observeLoggedDatesDesc()
    val aiSettings: Flow<AiSettingsState> = settings.aiSettings
    val vaultSummary: StateFlow<VaultKeySummary> = vault.summary

    fun observeEntriesForDate(date: String): Flow<List<FoodEntryEntity>> =
        db.foodEntryDao().observeEntriesForDate(date)

    fun observeActivityForDate(date: String): Flow<Int> =
        db.dailyActivityDao().observeActivity(date).map { it?.activeCalories ?: 0 }

    fun observeDailySummariesSince(fromDate: String): Flow<List<DailyCalorieSummaryRow>> =
        db.foodEntryDao().observeDailySummariesSince(fromDate)

    fun parseMicros(json: String?): MicroNutrients {
        if (json.isNullOrBlank()) return MicroNutrients.EMPTY
        return runCatching { microAdapter.fromJson(json) ?: MicroNutrients.EMPTY }
            .getOrDefault(MicroNutrients.EMPTY)
    }

    fun serializeMicros(micros: MicroNutrients): String = microAdapter.toJson(micros)

    suspend fun localCatalogCount(): Int = localCatalog.getAll().size

    suspend fun ensureDefaultProfile() {
        if (db.userProfileDao().getProfileOnce() == null) {
            db.userProfileDao().upsert(UserProfileEntity())
        }
    }

    suspend fun saveProfile(profile: UserProfileEntity) {
        db.userProfileDao().upsert(profile)
    }

    suspend fun updateCalorieDelta(delta: Int) {
        val current = db.userProfileDao().getProfileOnce() ?: UserProfileEntity()
        db.userProfileDao().upsert(current.copy(calorieDelta = delta.coerceIn(-1000, 800)))
    }

    suspend fun saveActiveCalories(date: String, activeCalories: Int) {
        db.dailyActivityDao().upsert(
            DailyActivityEntity(date = date, activeCalories = activeCalories.coerceAtLeast(0))
        )
    }

    suspend fun logWeight(date: String, weightKg: Double) {
        db.weightLogDao().upsert(WeightLogEntity(date = date, weightKg = weightKg))
        val current = db.userProfileDao().getProfileOnce() ?: UserProfileEntity()
        db.userProfileDao().upsert(current.copy(weightKg = weightKg))
    }

    suspend fun deleteWeight(date: String) {
        db.weightLogDao().deleteByDate(date)
    }

    suspend fun addSearchProductEntry(
        date: String,
        mealType: MealType,
        product: SearchProduct,
        grams: Double,
        markFavorite: Boolean = false
    ) {
        val factor = grams / 100.0
        val scaledMicros = product.microsPer100g.scaled(factor)
        db.foodEntryDao().insert(
            FoodEntryEntity(
                date = date,
                mealType = mealType.name,
                name = product.name,
                brand = product.brand,
                barcode = product.barcode,
                portionGrams = grams,
                calories = product.kcalPer100g * factor,
                protein = product.proteinPer100g * factor,
                carbs = product.carbsPer100g * factor,
                fat = product.fatPer100g * factor,
                fiber = product.fiberPer100g?.times(factor),
                sugar = product.sugarPer100g?.times(factor),
                salt = product.saltPer100g?.times(factor),
                microsJson = serializeMicros(scaledMicros),
                source = product.source.name
            )
        )
        upsertRecentOrFavorite(
            name = product.name,
            brand = product.brand,
            barcode = product.barcode,
            defaultGrams = grams,
            kcal100 = product.kcalPer100g,
            protein100 = product.proteinPer100g,
            carbs100 = product.carbsPer100g,
            fat100 = product.fatPer100g,
            fiber100 = product.fiberPer100g,
            sugar100 = product.sugarPer100g,
            salt100 = product.saltPer100g,
            micros100 = product.microsPer100g,
            forceFavorite = markFavorite
        )
    }

    suspend fun addManualEntry(
        date: String,
        mealType: MealType,
        name: String,
        grams: Double,
        totalKcal: Double,
        totalProtein: Double,
        totalCarbs: Double,
        totalFat: Double,
        totalFiber: Double?,
        totalSugar: Double?,
        totalSalt: Double?,
        saveAsFavorite: Boolean
    ) {
        db.foodEntryDao().insert(
            FoodEntryEntity(
                date = date,
                mealType = mealType.name,
                name = name.trim(),
                brand = "Manuell",
                portionGrams = grams,
                calories = totalKcal,
                protein = totalProtein,
                carbs = totalCarbs,
                fat = totalFat,
                fiber = totalFiber,
                sugar = totalSugar,
                salt = totalSalt,
                microsJson = serializeMicros(MicroNutrients.EMPTY),
                source = FoodSource.MANUAL.name
            )
        )
        val factor = if (grams > 0.0) 100.0 / grams else 1.0
        upsertRecentOrFavorite(
            name = name.trim(),
            brand = "Manuell",
            barcode = null,
            defaultGrams = grams,
            kcal100 = totalKcal * factor,
            protein100 = totalProtein * factor,
            carbs100 = totalCarbs * factor,
            fat100 = totalFat * factor,
            fiber100 = totalFiber?.times(factor),
            sugar100 = totalSugar?.times(factor),
            salt100 = totalSalt?.times(factor),
            micros100 = MicroNutrients.EMPTY,
            forceFavorite = saveAsFavorite
        )
    }

    suspend fun addAiItems(date: String, mealType: MealType, items: List<AiEstimatedItem>) {
        val entities = items.map { item ->
            FoodEntryEntity(
                date = date,
                mealType = mealType.name,
                name = item.name,
                brand = item.brand,
                portionGrams = item.portionGrams,
                calories = item.totalKcal,
                protein = item.totalProtein,
                carbs = item.totalCarbs,
                fat = item.totalFat,
                fiber = item.totalFiber,
                sugar = item.totalSugar,
                salt = item.totalSalt,
                microsJson = serializeMicros(item.totalMicros),
                source = if (item.matchedLocalDb) FoodSource.LOCAL_DB.name else FoodSource.AI.name
            )
        }
        db.foodEntryDao().insertAll(entities)
        items.forEach { item ->
            upsertRecentOrFavorite(
                name = item.name,
                brand = item.brand,
                barcode = null,
                defaultGrams = item.portionGrams,
                kcal100 = item.kcalPer100g,
                protein100 = item.proteinPer100g,
                carbs100 = item.carbsPer100g,
                fat100 = item.fatPer100g,
                fiber100 = item.fiberPer100g,
                sugar100 = item.sugarPer100g,
                salt100 = item.saltPer100g,
                micros100 = item.microsPer100g,
                forceFavorite = false
            )
        }
    }

    suspend fun deleteEntry(id: Long) {
        db.foodEntryDao().deleteById(id)
    }

    suspend fun copyYesterdayMeal(targetDate: String, mealType: MealType): Int {
        val yesterday = offsetDate(targetDate, -1)
        val entries = db.foodEntryDao().getEntriesForDateAndMeal(yesterday, mealType.name)
        if (entries.isEmpty()) return 0
        val copied = entries.map {
            it.copy(id = 0, date = targetDate, createdAt = System.currentTimeMillis())
        }
        db.foodEntryDao().insertAll(copied)
        return copied.size
    }

    suspend fun toggleFavorite(id: Long, isFav: Boolean) {
        db.favoriteFoodDao().setFavorite(id, isFav)
    }

    fun favoriteToSearchProduct(fav: FavoriteFoodEntity): SearchProduct = SearchProduct(
        id = "fav_${fav.id}",
        barcode = fav.barcode,
        name = fav.name,
        brand = fav.brand,
        defaultGrams = fav.defaultGrams,
        portionLabel = "${fav.defaultGrams.toInt()} g",
        kcalPer100g = fav.kcalPer100g,
        proteinPer100g = fav.proteinPer100g,
        carbsPer100g = fav.carbsPer100g,
        fatPer100g = fav.fatPer100g,
        fiberPer100g = fav.fiberPer100g,
        sugarPer100g = fav.sugarPer100g,
        saltPer100g = fav.saltPer100g,
        microsPer100g = parseMicros(fav.microsJson),
        source = FoodSource.LOCAL_DB
    )

    private suspend fun upsertRecentOrFavorite(
        name: String,
        brand: String,
        barcode: String?,
        defaultGrams: Double,
        kcal100: Double,
        protein100: Double,
        carbs100: Double,
        fat100: Double,
        fiber100: Double?,
        sugar100: Double?,
        salt100: Double?,
        micros100: MicroNutrients,
        forceFavorite: Boolean
    ) {
        val existing = db.favoriteFoodDao().findByNameAndBrand(name, brand)
        val entity = FavoriteFoodEntity(
            id = existing?.id ?: 0,
            name = name,
            brand = brand,
            barcode = barcode ?: existing?.barcode,
            defaultGrams = defaultGrams,
            kcalPer100g = kcal100,
            proteinPer100g = protein100,
            carbsPer100g = carbs100,
            fatPer100g = fat100,
            fiberPer100g = fiber100,
            sugarPer100g = sugar100,
            saltPer100g = salt100,
            microsJson = serializeMicros(micros100),
            isFavorite = forceFavorite || (existing?.isFavorite == true),
            lastUsedAt = System.currentTimeMillis()
        )
        db.favoriteFoodDao().upsert(entity)
    }

    // --- Search & Barcode (Local German JSON DB FIRST, then Open Food Facts DE) ---

    suspend fun searchProducts(query: String): List<SearchProduct> {
        val localMatches = localCatalog.search(query).map { it.toSearchProduct() }
        if (query.trim().length < 2) return localMatches

        val offMatches = offClient.searchGerman(query)
        val localBarcodes = localMatches.mapNotNull { it.barcode }.toSet()
        val dedupedOff = offMatches.filter { it.barcode == null || it.barcode !in localBarcodes }
        return localMatches + dedupedOff
    }

    suspend fun lookupBarcode(barcode: String): SearchProduct? {
        localCatalog.findByBarcode(barcode)?.let { return it.toSearchProduct() }
        return offClient.lookupBarcode(barcode)
    }

    // --- AI Provider, Vault & Live Free-Tier Model Listing ---

    suspend fun setAiProvider(provider: AiProvider) {
        settings.setProvider(provider)
    }

    suspend fun setAiModel(provider: AiProvider, modelId: String) {
        settings.setSelectedModel(provider, modelId)
    }

    fun saveApiKey(provider: AiProvider, rawKey: String): Boolean = vault.saveKey(provider, rawKey)

    fun deleteApiKey(provider: AiProvider) = vault.deleteKey(provider)

    suspend fun refreshModelsIfNeeded(provider: AiProvider, force: Boolean = false): Result<List<AiModelInfo>> {
        val currentSettings = settings.aiSettings.first()
        if (!force && !currentSettings.needsRefresh(provider)) {
            return Result.success(currentSettings.modelsFor(provider))
        }
        val key = vault.getDecryptedKey(provider)
            ?: return Result.failure(IllegalStateException("Kein API-Key für ${provider.displayName} hinterlegt."))
        val result = aiClient.fetchFreeTierModels(provider, key)
        result.onSuccess { list ->
            if (list.isNotEmpty()) {
                settings.saveFetchedModels(provider, list)
            }
        }
        return result
    }

    suspend fun runAiEstimation(
        userText: String,
        photoUri: Uri?,
        onPhase: (String, Float) -> Unit
    ): AiEstimationResult {
        val currentSettings = settings.aiSettings.first()
        val provider = currentSettings.selectedProvider
        val key = vault.getDecryptedKey(provider)
            ?: throw IllegalStateException(
                "Bitte hinterlege zuerst deinen kostenlosen ${provider.displayName}-API-Key im Tab Profil."
            )

        // Ensure model list is fresh (<= 24h)
        if (currentSettings.needsRefresh(provider)) {
            runCatching {
                val live = aiClient.fetchFreeTierModels(provider, key).getOrNull()
                if (!live.isNullOrEmpty()) {
                    settings.saveFetchedModels(provider, live)
                }
            }
        }

        val updatedSettings = settings.aiSettings.first()
        val modelId = updatedSettings.currentModelId()
        return aiClient.estimateMeal(
            provider = provider,
            modelId = modelId,
            apiKey = key,
            userText = userText,
            photoUri = photoUri,
            onPhase = onPhase
        )
    }

    companion object {
        private val ISO_FORMAT = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        fun todayIso(): String = ISO_FORMAT.format(Date())

        fun offsetDate(isoDate: String, deltaDays: Int): String {
            val cal = Calendar.getInstance()
            cal.time = runCatching { ISO_FORMAT.parse(isoDate) }.getOrNull() ?: Date()
            cal.add(Calendar.DAY_OF_YEAR, deltaDays)
            return ISO_FORMAT.format(cal.time)
        }

        fun formatGermanDateShort(isoDate: String): String {
            val today = todayIso()
            if (isoDate == today) return "Heute"
            if (isoDate == offsetDate(today, -1)) return "Gestern"
            val parsed = runCatching { ISO_FORMAT.parse(isoDate) }.getOrNull() ?: return isoDate
            return SimpleDateFormat("EE, dd. MMM", Locale.GERMANY).format(parsed)
        }

        fun calculateStreak(loggedDatesDesc: List<String>): Int {
            if (loggedDatesDesc.isEmpty()) return 0
            val dateSet = loggedDatesDesc.toSet()
            val today = todayIso()
            val yesterday = offsetDate(today, -1)
            var cursor = when {
                today in dateSet -> today
                yesterday in dateSet -> yesterday
                else -> return 0
            }
            var streak = 0
            while (cursor in dateSet) {
                streak++
                cursor = offsetDate(cursor, -1)
            }
            return streak
        }
    }
}
