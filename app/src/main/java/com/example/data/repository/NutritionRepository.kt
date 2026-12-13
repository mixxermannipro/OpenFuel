package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.AiCorrectionEntity
import com.example.data.local.AiDraftState
import com.example.data.local.AiSettingsState
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferencesState
import com.example.data.local.BackupManager
import com.example.data.local.DailyActivityEntity
import com.example.data.local.DailyCalorieSummaryRow
import com.example.data.local.DailyWaterEntity
import com.example.data.local.FavoriteFoodEntity
import com.example.data.local.FoodEntryEntity
import com.example.data.local.LocalProductCatalog
import com.example.data.local.PersonalProductEntity
import com.example.data.local.RecipeEntity
import com.example.data.local.RestDayEntity
import com.example.data.local.SecureApiKeyVault
import com.example.data.local.SettingsDataStore
import com.example.data.local.UserProfileEntity
import com.example.data.local.VaultKeySummary
import com.example.data.local.WeightLogEntity
import com.example.domain.EnergyUnit
import com.example.domain.LabelNutritionDraft
import com.example.domain.LabelNutritionNormalizer
import com.example.domain.NormalizedPersonalProduct
import com.example.domain.NutritionBasis
import com.example.domain.NutritionTotals
import com.example.domain.SaltUnit
import com.example.data.model.AiErrorKind
import com.example.data.model.AiEstimatedItem
import com.example.data.model.AiEstimationResult
import com.example.data.model.AiModelInfo
import com.example.data.model.AiProvider
import com.example.data.model.AiServiceException
import com.example.data.model.FoodSource
import com.example.data.model.MealSuggestion
import com.example.data.model.MealType
import com.example.data.model.MicroNutrients
import com.example.data.model.SearchProduct
import com.example.data.network.AiServiceClient
import com.example.data.network.OffBarcodeResult
import com.example.data.network.OffSearchResult
import com.example.data.network.OpenFoodFactsClient
import com.example.health.HealthConnectManager
import com.example.health.HealthConnectSnapshot
import com.example.ui.i18n.AppAccentColor
import com.example.ui.i18n.AppDesignStyle
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.ThemeMode
import com.example.ui.i18n.UnitSystem
import com.example.widget.OpenFuelWidgetProvider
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

sealed interface BarcodeLookupOutcome {
    data class Found(val product: SearchProduct) : BarcodeLookupOutcome
    data class NotFound(val barcode: String) : BarcodeLookupOutcome
    data class Offline(val barcode: String) : BarcodeLookupOutcome
    data class NetworkError(val barcode: String, val detail: String? = null) : BarcodeLookupOutcome
}

enum class RemoteSearchStatus {
    IDLE,
    OK,
    OFFLINE,
    NETWORK_ERROR
}

data class ProductSearchOutcome(
    val results: List<SearchProduct>,
    val remoteStatus: RemoteSearchStatus
)

class NutritionRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val localCatalog: LocalProductCatalog,
    private val offClient: OpenFoodFactsClient,
    private val aiClient: AiServiceClient,
    private val vault: SecureApiKeyVault,
    private val settings: SettingsDataStore,
    val healthConnect: HealthConnectManager,
    val backupManager: BackupManager,
    moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
) {
    private val microAdapter = moshi.adapter(MicroNutrients::class.java)

    val profile: Flow<UserProfileEntity?> = db.userProfileDao().observeProfile()
    val allWeights: Flow<List<WeightLogEntity>> = db.weightLogDao().observeAllWeights()
    val favorites: Flow<List<FavoriteFoodEntity>> = db.favoriteFoodDao().observeFavorites()
    val recents: Flow<List<FavoriteFoodEntity>> = db.favoriteFoodDao().observeRecents()
    val personalProducts: Flow<List<PersonalProductEntity>> = db.personalProductDao().observeAll()
    val recipes: Flow<List<RecipeEntity>> = db.recipeDao().observeRecipes()
    val restDates: Flow<List<String>> = db.restDayDao().observeRestDates()
    val loggedDatesDesc: Flow<List<String>> = db.foodEntryDao().observeLoggedDatesDesc()
    val aiSettings: Flow<AiSettingsState> = settings.aiSettings
    val aiDraft: Flow<AiDraftState> = settings.aiDraft
    val appPreferences: Flow<AppPreferencesState> = settings.appPreferences
    val vaultSummary: StateFlow<VaultKeySummary> = vault.summary

    private fun safeRefreshWidget() {
        runCatching { OpenFuelWidgetProvider.requestRefresh(context) }
    }

    fun observeEntriesForDate(date: String): Flow<List<FoodEntryEntity>> =
        db.foodEntryDao().observeEntriesForDate(date)

    fun observeActivityForDate(date: String): Flow<DailyActivityEntity> =
        db.dailyActivityDao().observeActivity(date).map { it ?: DailyActivityEntity(date = date) }

    fun observeWaterForDate(date: String): Flow<Int> =
        db.dailyWaterDao().observeWater(date).map { it?.amountMl ?: 0 }

    fun observeDailySummariesSince(fromDate: String): Flow<List<DailyCalorieSummaryRow>> =
        db.foodEntryDao().observeDailySummariesSince(fromDate)

    fun parseMicros(json: String?): MicroNutrients {
        if (json.isNullOrBlank()) return MicroNutrients.EMPTY
        return runCatching { microAdapter.fromJson(json) ?: MicroNutrients.EMPTY }
            .getOrDefault(MicroNutrients.EMPTY)
    }

    fun serializeMicros(micros: MicroNutrients): String = microAdapter.toJson(micros)

    suspend fun localCatalogCount(): Int =
        localCatalog.getAll().size + db.personalProductDao().getAllOnce().size

    suspend fun saveProfile(profile: UserProfileEntity) {
        db.userProfileDao().upsert(profile)
        safeRefreshWidget()
    }

    suspend fun completeOnboarding(profile: UserProfileEntity) {
        val completed = profile.copy(onboardingCompleted = true)
        db.userProfileDao().upsert(completed)
        db.weightLogDao().upsert(WeightLogEntity(date = todayIso(), weightKg = completed.weightKg))
        safeRefreshWidget()
    }

    suspend fun updateCalorieDelta(delta: Int) {
        val current = db.userProfileDao().getProfileOnce() ?: UserProfileEntity(onboardingCompleted = true)
        db.userProfileDao().upsert(current.copy(calorieDelta = delta.coerceIn(-1000, 800)))
        safeRefreshWidget()
    }

    suspend fun setAdaptiveEnabled(enabled: Boolean) {
        val current = db.userProfileDao().getProfileOnce() ?: UserProfileEntity(onboardingCompleted = true)
        db.userProfileDao().upsert(current.copy(adaptiveEnabled = enabled))
        safeRefreshWidget()
    }

    suspend fun setGoalEnabled(enabled: Boolean) {
        val current = db.userProfileDao().getProfileOnce() ?: UserProfileEntity(onboardingCompleted = true)
        db.userProfileDao().upsert(current.copy(onboardingCompleted = true, goalEnabled = enabled))
        safeRefreshWidget()
    }

    suspend fun deleteAllLocalData() {
        backupManager.deleteAllLocalData()
        settings.clearAiDraft()
        safeRefreshWidget()
    }

    suspend fun saveManualActiveCalories(date: String, activeCalories: Int) {
        val existing = db.dailyActivityDao().getActivityOnce(date) ?: DailyActivityEntity(date = date)
        db.dailyActivityDao().upsert(
            existing.copy(
                activeCalories = activeCalories.coerceAtLeast(0),
                manualOverride = true
            )
        )
        safeRefreshWidget()
    }

    suspend fun clearManualActiveOverride(date: String) {
        val existing = db.dailyActivityDao().getActivityOnce(date) ?: DailyActivityEntity(date = date)
        db.dailyActivityDao().upsert(existing.copy(manualOverride = false))
        safeRefreshWidget()
    }

    suspend fun syncFromHealthConnect(): HealthConnectSnapshot? {
        val prefs = settings.appPreferences.first()
        if (!prefs.healthConnectEnabled || !healthConnect.hasAllPermissions()) return null
        val snap = healthConnect.readTodaySnapshot() ?: return null
        val today = todayIso()
        val existing = db.dailyActivityDao().getActivityOnce(today) ?: DailyActivityEntity(date = today)
        db.dailyActivityDao().upsert(
            existing.copy(
                healthConnectActiveCalories = snap.activeCalories,
                steps = snap.steps
            )
        )
        if (snap.latestWeightKg != null) {
            val weights = db.weightLogDao().getAllWeightsOnce()
            val todayLog = weights.firstOrNull { it.date == today }
            if (todayLog == null) {
                db.weightLogDao().upsert(
                    WeightLogEntity(
                        date = today,
                        weightKg = snap.latestWeightKg,
                        bodyFatPercent = snap.latestBodyFatPct
                    )
                )
            } else if (todayLog.bodyFatPercent == null && snap.latestBodyFatPct != null) {
                db.weightLogDao().upsert(todayLog.copy(bodyFatPercent = snap.latestBodyFatPct))
            }
        }
        settings.setLastHealthConnectSyncAt(System.currentTimeMillis())
        safeRefreshWidget()
        return snap
    }

    suspend fun logWeight(date: String, weightKg: Double, bodyFatPercent: Double? = null) {
        db.weightLogDao().upsert(
            WeightLogEntity(date = date, weightKg = weightKg, bodyFatPercent = bodyFatPercent)
        )
        val current = db.userProfileDao().getProfileOnce() ?: UserProfileEntity(onboardingCompleted = true)
        db.userProfileDao().upsert(current.copy(weightKg = weightKg))

        val prefs = settings.appPreferences.first()
        if (prefs.healthConnectEnabled && healthConnect.hasAllPermissions()) {
            healthConnect.writeWeight(date, weightKg)
        }
        safeRefreshWidget()
    }

    suspend fun deleteWeight(date: String) {
        db.weightLogDao().deleteByDate(date)
    }

    suspend fun addWater(date: String, deltaMl: Int) {
        val current = db.dailyWaterDao().getWaterOnce(date)?.amountMl ?: 0
        db.dailyWaterDao().upsert(DailyWaterEntity(date = date, amountMl = (current + deltaMl).coerceIn(0, 10000)))
    }

    suspend fun toggleRestDay(date: String) {
        val existing = db.restDayDao().getAllOnce()
        if (date in existing) {
            db.restDayDao().deleteByDate(date)
        } else {
            db.restDayDao().upsert(RestDayEntity(date = date))
        }
    }

    private suspend fun maybeWriteNutritionToHealthConnect(entry: FoodEntryEntity) {
        val prefs = settings.appPreferences.first()
        if (prefs.healthConnectEnabled && healthConnect.hasAllPermissions()) {
            healthConnect.writeNutrition(entry)
        }
    }

    suspend fun addSearchProductEntry(
        date: String,
        mealType: MealType,
        product: SearchProduct,
        grams: Double,
        markFavorite: Boolean = false
    ) {
        val scaled = NutritionTotals.scaleProductPortion(product, grams)
        val entry = FoodEntryEntity(
            date = date,
            mealType = mealType.name,
            name = product.name,
            brand = product.brand,
            barcode = product.barcode,
            portionGrams = scaled.portionAmount,
            unitSymbol = scaled.unitSymbol,
            calories = scaled.calories,
            protein = scaled.protein,
            carbs = scaled.carbs,
            fat = scaled.fat,
            proteinUnknown = scaled.proteinUnknown,
            carbsUnknown = scaled.carbsUnknown,
            fatUnknown = scaled.fatUnknown,
            fiber = scaled.fiber,
            sugar = scaled.sugar,
            salt = scaled.salt,
            microsJson = serializeMicros(scaled.micros),
            source = product.source.name
        )
        val rowId = db.foodEntryDao().insert(entry)
        maybeWriteNutritionToHealthConnect(entry.copy(id = rowId))
        upsertRecentOrFavorite(
            name = product.name,
            brand = product.brand,
            barcode = product.barcode,
            defaultGrams = grams,
            unitSymbol = product.unitSymbol,
            gramsPerPiece = product.gramsPerPiece,
            kcal100 = product.kcalPer100g,
            protein100 = product.proteinPer100g,
            carbs100 = product.carbsPer100g,
            fat100 = product.fatPer100g,
            proteinUnknown = product.proteinUnknown,
            carbsUnknown = product.carbsUnknown,
            fatUnknown = product.fatUnknown,
            fiber100 = product.fiberPer100g,
            sugar100 = product.sugarPer100g,
            salt100 = product.saltPer100g,
            micros100 = product.microsPer100g,
            source = product.source,
            forceFavorite = markFavorite
        )
        safeRefreshWidget()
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
        saveAsFavorite: Boolean,
        brand: String = "",
        unitSymbol: String = "g",
        gramsPerPiece: Double? = null,
        proteinUnknown: Boolean = false,
        carbsUnknown: Boolean = false,
        fatUnknown: Boolean = false
    ) {
        val cleanName = name.trim()
        val cleanBrand = brand.trim()
        val entry = FoodEntryEntity(
            date = date,
            mealType = mealType.name,
            name = cleanName,
            brand = cleanBrand,
            portionGrams = grams,
            unitSymbol = unitSymbol,
            calories = totalKcal,
            protein = if (proteinUnknown) 0.0 else totalProtein,
            carbs = if (carbsUnknown) 0.0 else totalCarbs,
            fat = if (fatUnknown) 0.0 else totalFat,
            proteinUnknown = proteinUnknown,
            carbsUnknown = carbsUnknown,
            fatUnknown = fatUnknown,
            fiber = totalFiber,
            sugar = totalSugar,
            salt = totalSalt,
            microsJson = serializeMicros(MicroNutrients.EMPTY),
            source = FoodSource.MANUAL.name
        )
        val rowId = db.foodEntryDao().insert(entry)
        maybeWriteNutritionToHealthConnect(entry.copy(id = rowId))
        val factor = if (grams > 0.0) 100.0 / grams else 1.0
        upsertRecentOrFavorite(
            name = cleanName,
            brand = cleanBrand,
            barcode = null,
            defaultGrams = grams,
            unitSymbol = unitSymbol,
            gramsPerPiece = gramsPerPiece,
            kcal100 = totalKcal * factor,
            protein100 = if (proteinUnknown) 0.0 else totalProtein * factor,
            carbs100 = if (carbsUnknown) 0.0 else totalCarbs * factor,
            fat100 = if (fatUnknown) 0.0 else totalFat * factor,
            proteinUnknown = proteinUnknown,
            carbsUnknown = carbsUnknown,
            fatUnknown = fatUnknown,
            fiber100 = totalFiber?.times(factor),
            sugar100 = totalSugar?.times(factor),
            salt100 = totalSalt?.times(factor),
            micros100 = MicroNutrients.EMPTY,
            source = FoodSource.MANUAL,
            forceFavorite = saveAsFavorite
        )
        safeRefreshWidget()
    }

    suspend fun addAiItems(
        date: String,
        mealType: MealType,
        items: List<AiEstimatedItem>,
        updateSavedTemplates: Boolean = false
    ) {
        if (items.isEmpty()) return
        val now = System.currentTimeMillis()
        items.forEach { item ->
            val entity = FoodEntryEntity(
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
                source = item.resolvedSource.name
            )
            val rowId = db.foodEntryDao().insert(entry = entity)
            maybeWriteNutritionToHealthConnect(entity.copy(id = rowId))

            // Update saved correction template ONLY on explicit user opt-in for edited items
            if (updateSavedTemplates && item.editedInSession && item.portionGrams > 0.0) {
                saveUserCorrection(
                    name = item.name,
                    preferredGrams = item.portionGrams,
                    kcalPer100g = item.kcalPer100g,
                    proteinPer100g = item.proteinPer100g,
                    carbsPer100g = item.carbsPer100g,
                    fatPer100g = item.fatPer100g
                )
            }

            val recentSource = if (item.reusedSavedCorrection || item.editedInSession) {
                FoodSource.PERSONAL
            } else {
                item.resolvedSource
            }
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
                source = recentSource,
                forceFavorite = false,
                lastUsedAt = now
            )
        }

        // For confirmed multi-ingredient meals, also store a combined meal entry at the top of
        // Recents so the entire confirmed meal can be re-logged in one tap with zero AI calls.
        if (items.size > 1) {
            val totalGrams = items.sumOf { it.portionGrams }.coerceAtLeast(1.0)
            val scaleTo100 = 100.0 / totalGrams
            val totalKcal = items.sumOf { it.totalKcal }
            val totalProtein = items.sumOf { it.totalProtein }
            val totalCarbs = items.sumOf { it.totalCarbs }
            val totalFat = items.sumOf { it.totalFat }
            val fibers = items.mapNotNull { it.totalFiber }
            val sugars = items.mapNotNull { it.totalSugar }
            val salts = items.mapNotNull { it.totalSalt }
            val totalMicros = items.fold(MicroNutrients.EMPTY) { acc, it -> acc + it.totalMicros }
            val combinedName = items.joinToString(" + ") { it.name.trim() }.take(80)

            upsertRecentOrFavorite(
                name = combinedName,
                brand = "${items.size}×",
                barcode = null,
                defaultGrams = totalGrams,
                kcal100 = totalKcal * scaleTo100,
                protein100 = totalProtein * scaleTo100,
                carbs100 = totalCarbs * scaleTo100,
                fat100 = totalFat * scaleTo100,
                fiber100 = if (fibers.isEmpty()) null else fibers.sum() * scaleTo100,
                sugar100 = if (sugars.isEmpty()) null else sugars.sum() * scaleTo100,
                salt100 = if (salts.isEmpty()) null else salts.sum() * scaleTo100,
                micros100 = totalMicros.scaled(scaleTo100),
                source = FoodSource.PERSONAL,
                forceFavorite = false,
                lastUsedAt = now + 5L
            )
        }
        safeRefreshWidget()
    }

    suspend fun saveUserCorrection(
        name: String,
        preferredGrams: Double,
        kcalPer100g: Double,
        proteinPer100g: Double,
        carbsPer100g: Double,
        fatPer100g: Double
    ) {
        val key = normalizeName(name)
        if (key.length < 2 || preferredGrams <= 0.0) return
        db.aiCorrectionDao().upsert(
            AiCorrectionEntity(
                normalizedName = key,
                displayName = name.trim(),
                preferredGrams = preferredGrams,
                kcalPer100g = kcalPer100g.coerceAtLeast(0.0),
                proteinPer100g = proteinPer100g.coerceAtLeast(0.0),
                carbsPer100g = carbsPer100g.coerceAtLeast(0.0),
                fatPer100g = fatPer100g.coerceAtLeast(0.0)
            )
        )
    }

    suspend fun updateEntry(entry: FoodEntryEntity, rememberCorrection: Boolean = false) {
        db.foodEntryDao().update(entry)
        maybeWriteNutritionToHealthConnect(entry)
        if (rememberCorrection && entry.portionGrams > 0.0) {
            val scale = 100.0 / entry.portionGrams
            saveUserCorrection(
                name = entry.name,
                preferredGrams = entry.portionGrams,
                kcalPer100g = entry.calories * scale,
                proteinPer100g = entry.protein * scale,
                carbsPer100g = entry.carbs * scale,
                fatPer100g = entry.fat * scale
            )
        }
        safeRefreshWidget()
    }

    suspend fun restoreEntry(entry: FoodEntryEntity) {
        db.foodEntryDao().insert(entry.copy(id = 0))
        safeRefreshWidget()
    }

    suspend fun deleteEntry(id: Long) {
        db.foodEntryDao().deleteById(id)
        safeRefreshWidget()
    }

    suspend fun copyYesterdayMeal(targetDate: String, mealType: MealType): Int {
        val yesterday = offsetDate(targetDate, -1)
        val entries = db.foodEntryDao().getEntriesForDateAndMeal(yesterday, mealType.name)
        if (entries.isEmpty()) return 0
        val copied = entries.map { it.copy(id = 0, date = targetDate, createdAt = System.currentTimeMillis()) }
        db.foodEntryDao().insertAll(copied)
        safeRefreshWidget()
        return copied.size
    }

    suspend fun copyFullDay(sourceDate: String, targetDate: String): Int {
        val entries = db.foodEntryDao().getEntriesForDateOnce(sourceDate)
        if (entries.isEmpty()) return 0
        val copied = entries.map { it.copy(id = 0, date = targetDate, createdAt = System.currentTimeMillis()) }
        db.foodEntryDao().insertAll(copied)
        safeRefreshWidget()
        return copied.size
    }

    // --- Recipes ---

    suspend fun saveRecipe(recipe: RecipeEntity) {
        db.recipeDao().upsert(recipe)
    }

    suspend fun deleteRecipe(id: Long) {
        db.recipeDao().deleteById(id)
    }

    suspend fun logRecipeServing(date: String, mealType: MealType, recipe: RecipeEntity, servingsCount: Double = 1.0) {
        val scaled = NutritionTotals.scaleRecipeServings(recipe, servingsCount, ::parseMicros)
        val entry = FoodEntryEntity(
            date = date,
            mealType = mealType.name,
            name = recipe.name,
            brand = "",
            portionGrams = scaled.portionAmount,
            calories = scaled.calories,
            protein = scaled.protein,
            carbs = scaled.carbs,
            fat = scaled.fat,
            fiber = scaled.fiber,
            sugar = scaled.sugar,
            salt = scaled.salt,
            microsJson = serializeMicros(scaled.micros),
            source = FoodSource.RECIPE.name
        )
        val rowId = db.foodEntryDao().insert(entry)
        maybeWriteNutritionToHealthConnect(entry.copy(id = rowId))
        safeRefreshWidget()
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
        portionLabel = "${kotlin.math.round(fav.defaultGrams).toInt()} ${fav.unitSymbol}",
        kcalPer100g = fav.kcalPer100g,
        proteinPer100g = fav.proteinPer100g,
        carbsPer100g = fav.carbsPer100g,
        fatPer100g = fav.fatPer100g,
        fiberPer100g = fav.fiberPer100g,
        sugarPer100g = fav.sugarPer100g,
        saltPer100g = fav.saltPer100g,
        microsPer100g = parseMicros(fav.microsJson),
        source = FoodSource.fromKey(fav.source),
        unitSymbol = fav.unitSymbol,
        gramsPerPiece = fav.gramsPerPiece,
        proteinUnknown = fav.proteinUnknown,
        carbsUnknown = fav.carbsUnknown,
        fatUnknown = fav.fatUnknown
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
        source: FoodSource = FoodSource.LOCAL_DB,
        forceFavorite: Boolean,
        lastUsedAt: Long = System.currentTimeMillis(),
        unitSymbol: String = "g",
        gramsPerPiece: Double? = null,
        proteinUnknown: Boolean = false,
        carbsUnknown: Boolean = false,
        fatUnknown: Boolean = false
    ) {
        val existing = db.favoriteFoodDao().findByNameAndBrand(name, brand)
        val entity = FavoriteFoodEntity(
            id = existing?.id ?: 0,
            name = name,
            brand = brand,
            barcode = barcode ?: existing?.barcode,
            defaultGrams = defaultGrams,
            unitSymbol = unitSymbol,
            gramsPerPiece = gramsPerPiece ?: existing?.gramsPerPiece,
            kcalPer100g = kcal100,
            proteinPer100g = protein100,
            carbsPer100g = carbs100,
            fatPer100g = fat100,
            proteinUnknown = proteinUnknown,
            carbsUnknown = carbsUnknown,
            fatUnknown = fatUnknown,
            fiberPer100g = fiber100,
            sugarPer100g = sugar100,
            saltPer100g = salt100,
            microsJson = serializeMicros(micros100),
            source = source.name,
            isFavorite = forceFavorite || (existing?.isFavorite == true),
            lastUsedAt = lastUsedAt
        )
        db.favoriteFoodDao().upsert(entity)
    }

    // --- Personal Products (Explicit confirmation only, strictly local, never auto-uploaded) ---

    suspend fun savePersonalProduct(normalized: NormalizedPersonalProduct): PersonalProductEntity {
        val cleanBarcode = LabelNutritionNormalizer.normalizeBarcode(normalized.barcode)
        val existing = if (cleanBarcode != null) {
            db.personalProductDao().findByBarcode(cleanBarcode)
        } else {
            db.personalProductDao().findByNameAndBrand(normalized.name, normalized.brand)
        }
        val now = System.currentTimeMillis()
        val entity = PersonalProductEntity(
            id = existing?.id ?: 0,
            barcode = cleanBarcode,
            name = normalized.name,
            brand = normalized.brand,
            nutritionBasis = normalized.basis.storageKey,
            servingSizeAmount = normalized.servingSizeAmount,
            servingUnit = normalized.servingUnit,
            preferredEnergyUnit = normalized.preferredEnergyUnit.storageKey,
            preferredSaltUnit = normalized.preferredSaltUnit.storageKey,
            kcalPer100 = normalized.kcalPer100,
            proteinPer100 = normalized.proteinPer100,
            carbsPer100 = normalized.carbsPer100,
            fatPer100 = normalized.fatPer100,
            fiberPer100 = normalized.fiberPer100,
            sugarPer100 = normalized.sugarPer100,
            saltPer100 = normalized.saltPer100,
            microsJson = serializeMicros(normalized.microsPer100),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val savedId = db.personalProductDao().upsert(entity)
        return entity.copy(id = if (existing != null) existing.id else savedId)
    }

    suspend fun findPersonalProductByBarcode(barcode: String): PersonalProductEntity? {
        val clean = LabelNutritionNormalizer.normalizeBarcode(barcode) ?: return null
        return db.personalProductDao().findByBarcode(clean)
    }

    suspend fun deletePersonalProduct(id: Long) {
        db.personalProductDao().deleteById(id)
    }

    fun personalProductToSearchProduct(entity: PersonalProductEntity): SearchProduct {
        val basis = NutritionBasis.fromKey(entity.nutritionBasis)
        val unit = if (entity.servingUnit.equals("ml", ignoreCase = true) || basis == NutritionBasis.PER_100ML) "ml" else "g"
        val servingInt = kotlin.math.round(entity.servingSizeAmount).toInt().coerceAtLeast(1)
        val portionLabel = when (basis) {
            NutritionBasis.PER_100ML -> "100 ml"
            NutritionBasis.PER_SERVING -> "$servingInt $unit"
            NutritionBasis.PER_100G -> if (servingInt != 100) "$servingInt $unit" else "100 g"
        }
        return SearchProduct(
            id = "personal_${entity.id}",
            barcode = entity.barcode,
            name = entity.name,
            brand = entity.brand,
            defaultGrams = entity.servingSizeAmount.takeIf { it > 0.0 } ?: 100.0,
            portionLabel = portionLabel,
            kcalPer100g = entity.kcalPer100,
            proteinPer100g = entity.proteinPer100 ?: 0.0,
            carbsPer100g = entity.carbsPer100 ?: 0.0,
            fatPer100g = entity.fatPer100 ?: 0.0,
            fiberPer100g = entity.fiberPer100,
            sugarPer100g = entity.sugarPer100,
            saltPer100g = entity.saltPer100,
            microsPer100g = parseMicros(entity.microsJson),
            source = FoodSource.PERSONAL,
            unitSymbol = unit,
            proteinUnknown = entity.proteinPer100 == null,
            carbsUnknown = entity.carbsPer100 == null,
            fatUnknown = entity.fatPer100 == null
        )
    }

    fun personalProductToDraft(entity: PersonalProductEntity): LabelNutritionDraft {
        val basis = NutritionBasis.fromKey(entity.nutritionBasis)
        val energyUnit = EnergyUnit.fromKey(entity.preferredEnergyUnit)
        val saltUnit = SaltUnit.fromKey(entity.preferredSaltUnit)
        val factor = when (basis) {
            NutritionBasis.PER_100G, NutritionBasis.PER_100ML -> 1.0
            NutritionBasis.PER_SERVING -> (entity.servingSizeAmount.takeIf { it > 0.0 } ?: 100.0) / 100.0
        }
        val kcalInBasis = entity.kcalPer100 * factor
        val saltInBasisG = entity.saltPer100?.times(factor)
        return LabelNutritionDraft(
            barcode = entity.barcode,
            name = entity.name,
            brand = entity.brand,
            basis = basis,
            servingSizeAmount = entity.servingSizeAmount,
            servingUnit = entity.servingUnit,
            energyValue = LabelNutritionNormalizer.convertEnergy(kcalInBasis, EnergyUnit.KCAL, energyUnit),
            energyUnit = energyUnit,
            protein = entity.proteinPer100?.times(factor),
            carbs = entity.carbsPer100?.times(factor),
            fat = entity.fatPer100?.times(factor),
            fiber = entity.fiberPer100?.times(factor),
            sugar = entity.sugarPer100?.times(factor),
            saltValue = LabelNutritionNormalizer.convertSalt(saltInBasisG, SaltUnit.G, saltUnit),
            saltUnit = saltUnit,
            microsPerBasis = parseMicros(entity.microsJson).scaled(factor)
        )
    }

    // --- Search & Barcode (Personal first, then bundled local catalog, then Open Food Facts if online) ---

    private suspend fun searchPersonalProducts(query: String, limit: Int = 25): List<SearchProduct> {
        val all = db.personalProductDao().getAllOnce()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return all.take(limit).map { personalProductToSearchProduct(it) }
        }
        val q = normalizeName(trimmed)
        val digits = LabelNutritionNormalizer.normalizeBarcode(trimmed)
        val tokens = q.split(" ").filter { it.isNotBlank() }

        return all.mapNotNull { product ->
            val pName = normalizeName(product.name)
            val haystack = normalizeName("${product.name} ${product.brand} ${product.barcode.orEmpty()}")
            val score = when {
                digits != null && product.barcode == digits -> 2000
                pName == q && q.isNotBlank() -> 1000
                q.isNotBlank() && pName.startsWith(q) -> 600
                tokens.isNotEmpty() && tokens.all { haystack.contains(it) } -> 300 + tokens.size * 25
                else -> {
                    val matches = tokens.count { haystack.contains(it) }
                    if (matches > 0 && matches >= (tokens.size + 1) / 2) matches * 40 else 0
                }
            }
            if (score > 0) product to score else null
        }
            .sortedByDescending { it.second }
            .take(limit)
            .map { personalProductToSearchProduct(it.first) }
    }

    suspend fun searchProducts(query: String, isOnline: Boolean): List<SearchProduct> {
        val personalMatches = searchPersonalProducts(query)
        val seenBarcodes = personalMatches.mapNotNull { it.barcode }.toMutableSet()
        val seenKeys = personalMatches.map { normalizeName(it.name) }.toMutableSet()

        val localMatches = localCatalog.search(query)
            .map { it.toSearchProduct() }
            .filter { item ->
                val barcodeDup = item.barcode != null && item.barcode in seenBarcodes
                if (!barcodeDup) {
                    item.barcode?.let { seenBarcodes.add(it) }
                    val nameKey = normalizeName(item.name)
                    if (nameKey.isNotBlank()) seenKeys.add(nameKey)
                    true
                } else {
                    false
                }
            }

        val combinedLocal = personalMatches + localMatches
        if (!isOnline || query.trim().length < 2) return combinedLocal

        val offMatches = offClient.searchGerman(query)
        val dedupedOff = offMatches.filter { item ->
            val barcodeDup = item.barcode != null && item.barcode in seenBarcodes
            val nameKey = normalizeName(item.name)
            val nameDup = nameKey.length >= 4 && nameKey in seenKeys
            if (!barcodeDup && !nameDup) {
                item.barcode?.let { seenBarcodes.add(it) }
                if (nameKey.isNotBlank()) seenKeys.add(nameKey)
                true
            } else {
                false
            }
        }
        return combinedLocal + dedupedOff
    }

    suspend fun searchProductsDetailed(query: String, isOnline: Boolean): ProductSearchOutcome {
        val personalMatches = searchPersonalProducts(query)
        val seenBarcodes = personalMatches.mapNotNull { it.barcode }.toMutableSet()
        val seenKeys = personalMatches.map { normalizeName(it.name) }.toMutableSet()

        val localMatches = localCatalog.search(query)
            .map { it.toSearchProduct() }
            .filter { item ->
                val barcodeDup = item.barcode != null && item.barcode in seenBarcodes
                if (!barcodeDup) {
                    item.barcode?.let { seenBarcodes.add(it) }
                    val nameKey = normalizeName(item.name)
                    if (nameKey.isNotBlank()) seenKeys.add(nameKey)
                    true
                } else {
                    false
                }
            }

        val combinedLocal = personalMatches + localMatches
        if (query.trim().length < 2) {
            return ProductSearchOutcome(combinedLocal, RemoteSearchStatus.IDLE)
        }
        if (!isOnline) {
            return ProductSearchOutcome(combinedLocal, RemoteSearchStatus.OFFLINE)
        }

        return when (val offResult = offClient.searchGermanResult(query)) {
            is OffSearchResult.NetworkError -> {
                ProductSearchOutcome(combinedLocal, RemoteSearchStatus.NETWORK_ERROR)
            }
            is OffSearchResult.Success -> {
                val dedupedOff = offResult.products.filter { item ->
                    val barcodeDup = item.barcode != null && item.barcode in seenBarcodes
                    val nameKey = normalizeName(item.name)
                    val nameDup = nameKey.length >= 4 && nameKey in seenKeys
                    if (!barcodeDup && !nameDup) {
                        item.barcode?.let { seenBarcodes.add(it) }
                        if (nameKey.isNotBlank()) seenKeys.add(nameKey)
                        true
                    } else {
                        false
                    }
                }
                ProductSearchOutcome(combinedLocal + dedupedOff, RemoteSearchStatus.OK)
            }
        }
    }

    suspend fun lookupBarcode(barcode: String, isOnline: Boolean): SearchProduct? {
        val clean = LabelNutritionNormalizer.normalizeBarcode(barcode) ?: return null
        // Priority 1: Personal confirmed products (always offline, highest precedence)
        db.personalProductDao().findByBarcode(clean)?.let { return personalProductToSearchProduct(it) }
        // Priority 2: Bundled local catalog (offline)
        localCatalog.findByBarcode(clean)?.let { return it.toSearchProduct() }
        // Priority 3: Open Food Facts (external online lookup only when online)
        if (!isOnline) return null
        return offClient.lookupBarcode(clean)
    }

    suspend fun lookupBarcodeDetailed(barcode: String, isOnline: Boolean): BarcodeLookupOutcome {
        val clean = LabelNutritionNormalizer.normalizeBarcode(barcode)
            ?: return BarcodeLookupOutcome.NotFound(barcode.trim())
        // Priority 1: Personal confirmed products (always offline, highest precedence)
        db.personalProductDao().findByBarcode(clean)?.let {
            return BarcodeLookupOutcome.Found(personalProductToSearchProduct(it))
        }
        // Priority 2: Bundled local catalog (offline)
        localCatalog.findByBarcode(clean)?.let {
            return BarcodeLookupOutcome.Found(it.toSearchProduct())
        }
        // Priority 3: Open Food Facts (external online lookup only when online)
        if (!isOnline) return BarcodeLookupOutcome.Offline(clean)
        return when (val remote = offClient.lookupBarcodeResult(clean)) {
            is OffBarcodeResult.Found -> BarcodeLookupOutcome.Found(remote.product)
            is OffBarcodeResult.NotFound -> BarcodeLookupOutcome.NotFound(clean)
            is OffBarcodeResult.NetworkError -> BarcodeLookupOutcome.NetworkError(clean, remote.message)
        }
    }

    // --- Settings & Preferences ---

    suspend fun setThemeMode(mode: ThemeMode) = settings.setThemeMode(mode)
    suspend fun setDesignStyle(style: AppDesignStyle) = settings.setDesignStyle(style)
    suspend fun setAccentColor(accent: AppAccentColor) = settings.setAccentColor(accent)
    suspend fun setLanguage(language: AppLanguage) = settings.setLanguage(language)
    suspend fun setUnits(units: UnitSystem) = settings.setUnits(units)
    suspend fun setHealthConnectEnabled(enabled: Boolean) = settings.setHealthConnectEnabled(enabled)
    suspend fun setRemindersEnabled(enabled: Boolean) = settings.setRemindersEnabled(enabled)
    suspend fun setShowBreakdownBar(visible: Boolean) = settings.setShowBreakdownBar(visible)
    suspend fun setShowStepsStrip(visible: Boolean) = settings.setShowStepsStrip(visible)
    suspend fun setShowQuickActions(visible: Boolean) = settings.setShowQuickActions(visible)
    suspend fun setShowMacroCoach(visible: Boolean) = settings.setShowMacroCoach(visible)
    suspend fun setShowMicronutrients(visible: Boolean) = settings.setShowMicronutrients(visible)
    suspend fun setFastingEnabled(enabled: Boolean) = settings.setFastingEnabled(enabled)
    suspend fun setFastingStart(startMillis: Long?, targetHours: Int = 16) = settings.setFastingStart(startMillis, targetHours)
    suspend fun setWaterEnabled(enabled: Boolean) = settings.setWaterEnabled(enabled)
    suspend fun saveAiDraft(text: String, photoUri: String?, isLabelScan: Boolean, targetDate: String? = null) =
        settings.saveAiDraft(text, photoUri, isLabelScan, targetDate)
    suspend fun clearAiDraft() = settings.clearAiDraft()

    // --- AI ---

    suspend fun setAiProvider(provider: AiProvider) = settings.setProvider(provider)
    suspend fun setAiModel(provider: AiProvider, modelId: String) = settings.setSelectedModel(provider, modelId)
    suspend fun setCustomBaseUrl(baseUrl: String) = settings.setCustomBaseUrl(baseUrl)
    fun saveApiKey(provider: AiProvider, rawKey: String): Boolean = vault.saveKey(provider, rawKey)
    fun deleteApiKey(provider: AiProvider) = vault.deleteKey(provider)

    private fun resolveProviderKey(provider: AiProvider): String {
        val key = vault.getDecryptedKey(provider)
        if (key != null) return key
        if (!provider.requiresApiKey) return ""
        throw AiServiceException(AiErrorKind.MISSING_KEY)
    }

    suspend fun testApiKey(provider: AiProvider): Result<Int> {
        val currentSettings = settings.aiSettings.first()
        val key = runCatching { resolveProviderKey(provider) }
            .getOrElse { return Result.failure(it) }
        val res = aiClient.fetchFreeTierModels(provider, key, currentSettings.customBaseUrl)
        res.onSuccess { list ->
            if (list.isNotEmpty()) settings.saveFetchedModels(provider, list)
        }
        return res.map { it.size }
    }

    suspend fun refreshModelsIfNeeded(provider: AiProvider, force: Boolean = false): Result<List<AiModelInfo>> {
        val currentSettings = settings.aiSettings.first()
        if (!force && !currentSettings.needsRefresh(provider)) {
            return Result.success(currentSettings.modelsFor(provider))
        }
        val key = runCatching { resolveProviderKey(provider) }
            .getOrElse { return Result.failure(it) }
        val result = aiClient.fetchFreeTierModels(provider, key, currentSettings.customBaseUrl)
        result.onSuccess { list ->
            if (list.isNotEmpty()) settings.saveFetchedModels(provider, list)
        }
        return result
    }

    suspend fun runAiEstimation(
        userText: String,
        photoUri: Uri?,
        isLabelScan: Boolean,
        labelBarcode: String? = null,
        onPhase: (String, Float) -> Unit
    ): AiEstimationResult {
        val currentSettings = settings.aiSettings.first()
        val provider = currentSettings.selectedProvider
        val key = resolveProviderKey(provider)
        if (currentSettings.needsRefresh(provider)) {
            runCatching {
                aiClient.fetchFreeTierModels(provider, key, currentSettings.customBaseUrl)
                    .getOrNull()?.takeIf { it.isNotEmpty() }?.let {
                        settings.saveFetchedModels(provider, it)
                    }
            }
        }
        val updatedSettings = settings.aiSettings.first()
        return aiClient.estimateMeal(
            provider = provider,
            modelId = updatedSettings.currentModelId(),
            apiKey = key,
            userText = userText,
            photoUri = photoUri,
            isLabelScan = isLabelScan,
            labelBarcode = labelBarcode,
            customBaseUrl = updatedSettings.customBaseUrl,
            correctionLookup = { rawName ->
                db.aiCorrectionDao().findByNormalizedName(normalizeName(rawName))
            },
            onPhase = onPhase
        )
    }

    suspend fun runMacroCoach(
        remainingKcal: Int,
        remainingProteinG: Int,
        remainingCarbsG: Int,
        remainingFatG: Int,
        languageCode: String
    ): List<MealSuggestion> {
        val currentSettings = settings.aiSettings.first()
        val provider = currentSettings.selectedProvider
        val key = resolveProviderKey(provider)
        return aiClient.suggestMealsForRemainingMacros(
            provider = provider,
            modelId = currentSettings.currentModelId(),
            apiKey = key,
            remainingKcal = remainingKcal,
            remainingProteinG = remainingProteinG,
            remainingCarbsG = remainingCarbsG,
            remainingFatG = remainingFatG,
            languageCode = languageCode,
            customBaseUrl = currentSettings.customBaseUrl
        )
    }

    companion object {
        private val ISO_FORMAT = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        fun normalizeName(raw: String): String =
            raw.lowercase(Locale.ROOT)
                .replace("ä", "ae")
                .replace("ö", "oe")
                .replace("ü", "ue")
                .replace("ß", "ss")
                .replace(Regex("[^a-z0-9]+"), " ")
                .trim()

        fun todayIso(): String = ISO_FORMAT.format(Date())

        fun offsetDate(isoDate: String, deltaDays: Int): String {
            val cal = Calendar.getInstance()
            cal.time = runCatching { ISO_FORMAT.parse(isoDate) }.getOrNull() ?: Date()
            cal.add(Calendar.DAY_OF_YEAR, deltaDays)
            return ISO_FORMAT.format(cal.time)
        }

        fun calculateStreakWithRestDays(loggedDatesDesc: List<String>, restDates: List<String>): Int {
            val covered = (loggedDatesDesc + restDates).toSet()
            if (covered.isEmpty()) return 0
            val today = todayIso()
            val yesterday = offsetDate(today, -1)
            var cursor = when {
                today in covered -> today
                yesterday in covered -> yesterday
                else -> return 0
            }
            var streak = 0
            while (cursor in covered) {
                streak++
                cursor = offsetDate(cursor, -1)
            }
            return streak
        }
    }
}
