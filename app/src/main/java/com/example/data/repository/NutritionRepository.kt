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
import com.example.data.local.RecipeEntity
import com.example.data.local.RestDayEntity
import com.example.data.local.SecureApiKeyVault
import com.example.data.local.SettingsDataStore
import com.example.data.local.UserProfileEntity
import com.example.data.local.VaultKeySummary
import com.example.data.local.WeightLogEntity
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
    val recipes: Flow<List<RecipeEntity>> = db.recipeDao().observeRecipes()
    val restDates: Flow<List<String>> = db.restDayDao().observeRestDates()
    val loggedDatesDesc: Flow<List<String>> = db.foodEntryDao().observeLoggedDatesDesc()
    val aiSettings: Flow<AiSettingsState> = settings.aiSettings
    val aiDraft: Flow<AiDraftState> = settings.aiDraft
    val appPreferences: Flow<AppPreferencesState> = settings.appPreferences
    val vaultSummary: StateFlow<VaultKeySummary> = vault.summary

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

    suspend fun localCatalogCount(): Int = localCatalog.getAll().size

    suspend fun saveProfile(profile: UserProfileEntity) {
        db.userProfileDao().upsert(profile)
        OpenFuelWidgetProvider.requestRefresh(context)
    }

    suspend fun completeOnboarding(profile: UserProfileEntity) {
        val completed = profile.copy(onboardingCompleted = true)
        db.userProfileDao().upsert(completed)
        db.weightLogDao().upsert(WeightLogEntity(date = todayIso(), weightKg = completed.weightKg))
        OpenFuelWidgetProvider.requestRefresh(context)
    }

    suspend fun updateCalorieDelta(delta: Int) {
        val current = db.userProfileDao().getProfileOnce() ?: UserProfileEntity(onboardingCompleted = true)
        db.userProfileDao().upsert(current.copy(calorieDelta = delta.coerceIn(-1000, 800)))
        OpenFuelWidgetProvider.requestRefresh(context)
    }

    suspend fun setAdaptiveEnabled(enabled: Boolean) {
        val current = db.userProfileDao().getProfileOnce() ?: UserProfileEntity(onboardingCompleted = true)
        db.userProfileDao().upsert(current.copy(adaptiveEnabled = enabled))
        OpenFuelWidgetProvider.requestRefresh(context)
    }

    suspend fun saveManualActiveCalories(date: String, activeCalories: Int) {
        val existing = db.dailyActivityDao().getActivityOnce(date) ?: DailyActivityEntity(date = date)
        db.dailyActivityDao().upsert(
            existing.copy(
                activeCalories = activeCalories.coerceAtLeast(0),
                manualOverride = true
            )
        )
        OpenFuelWidgetProvider.requestRefresh(context)
    }

    suspend fun clearManualActiveOverride(date: String) {
        val existing = db.dailyActivityDao().getActivityOnce(date) ?: DailyActivityEntity(date = date)
        db.dailyActivityDao().upsert(existing.copy(manualOverride = false))
        OpenFuelWidgetProvider.requestRefresh(context)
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
        OpenFuelWidgetProvider.requestRefresh(context)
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
        OpenFuelWidgetProvider.requestRefresh(context)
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
        val factor = grams / 100.0
        val scaledMicros = product.microsPer100g.scaled(factor)
        val entry = FoodEntryEntity(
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
        val rowId = db.foodEntryDao().insert(entry)
        maybeWriteNutritionToHealthConnect(entry.copy(id = rowId))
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
        OpenFuelWidgetProvider.requestRefresh(context)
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
        val entry = FoodEntryEntity(
            date = date,
            mealType = mealType.name,
            name = name.trim(),
            brand = "",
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
        val rowId = db.foodEntryDao().insert(entry)
        maybeWriteNutritionToHealthConnect(entry.copy(id = rowId))
        val factor = if (grams > 0.0) 100.0 / grams else 1.0
        upsertRecentOrFavorite(
            name = name.trim(),
            brand = "",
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
        OpenFuelWidgetProvider.requestRefresh(context)
    }

    suspend fun addAiItems(date: String, mealType: MealType, items: List<AiEstimatedItem>) {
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
            val rowId = db.foodEntryDao().insert(entity)
            maybeWriteNutritionToHealthConnect(entity.copy(id = rowId))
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
        OpenFuelWidgetProvider.requestRefresh(context)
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

    suspend fun updateEntry(entry: FoodEntryEntity, rememberCorrection: Boolean = true) {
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
        OpenFuelWidgetProvider.requestRefresh(context)
    }

    suspend fun restoreEntry(entry: FoodEntryEntity) {
        db.foodEntryDao().insert(entry.copy(id = 0))
        OpenFuelWidgetProvider.requestRefresh(context)
    }

    suspend fun deleteEntry(id: Long) {
        db.foodEntryDao().deleteById(id)
        OpenFuelWidgetProvider.requestRefresh(context)
    }

    suspend fun copyYesterdayMeal(targetDate: String, mealType: MealType): Int {
        val yesterday = offsetDate(targetDate, -1)
        val entries = db.foodEntryDao().getEntriesForDateAndMeal(yesterday, mealType.name)
        if (entries.isEmpty()) return 0
        val copied = entries.map { it.copy(id = 0, date = targetDate, createdAt = System.currentTimeMillis()) }
        db.foodEntryDao().insertAll(copied)
        OpenFuelWidgetProvider.requestRefresh(context)
        return copied.size
    }

    suspend fun copyFullDay(sourceDate: String, targetDate: String): Int {
        val entries = db.foodEntryDao().getEntriesForDateOnce(sourceDate)
        if (entries.isEmpty()) return 0
        val copied = entries.map { it.copy(id = 0, date = targetDate, createdAt = System.currentTimeMillis()) }
        db.foodEntryDao().insertAll(copied)
        OpenFuelWidgetProvider.requestRefresh(context)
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
        val factor = servingsCount / recipe.servings.coerceAtLeast(1).toDouble()
        val entry = FoodEntryEntity(
            date = date,
            mealType = mealType.name,
            name = recipe.name,
            brand = "",
            portionGrams = recipe.totalGrams * factor,
            calories = recipe.totalCalories * factor,
            protein = recipe.totalProtein * factor,
            carbs = recipe.totalCarbs * factor,
            fat = recipe.totalFat * factor,
            fiber = recipe.totalFiber?.times(factor),
            sugar = recipe.totalSugar?.times(factor),
            salt = recipe.totalSalt?.times(factor),
            microsJson = recipe.microsJson,
            source = FoodSource.RECIPE.name
        )
        val rowId = db.foodEntryDao().insert(entry)
        maybeWriteNutritionToHealthConnect(entry.copy(id = rowId))
        OpenFuelWidgetProvider.requestRefresh(context)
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

    // --- Search & Barcode (deduplicated by barcode + normalized name/brand) ---

    suspend fun searchProducts(query: String, isOnline: Boolean): List<SearchProduct> {
        val localMatches = localCatalog.search(query).map { it.toSearchProduct() }
        if (!isOnline || query.trim().length < 2) return localMatches

        val offMatches = offClient.searchGerman(query)
        val seenBarcodes = localMatches.mapNotNull { it.barcode }.toMutableSet()
        val seenKeys = localMatches.map { normalizeName(it.name) }.toMutableSet()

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
        return localMatches + dedupedOff
    }

    suspend fun lookupBarcode(barcode: String, isOnline: Boolean): SearchProduct? {
        localCatalog.findByBarcode(barcode)?.let { return it.toSearchProduct() }
        if (!isOnline) return null
        return offClient.lookupBarcode(barcode)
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
    suspend fun saveAiDraft(text: String, photoUri: String?, isLabelScan: Boolean) = settings.saveAiDraft(text, photoUri, isLabelScan)
    suspend fun clearAiDraft() = settings.clearAiDraft()

    // --- AI ---

    suspend fun setAiProvider(provider: AiProvider) = settings.setProvider(provider)
    suspend fun setAiModel(provider: AiProvider, modelId: String) = settings.setSelectedModel(provider, modelId)
    fun saveApiKey(provider: AiProvider, rawKey: String): Boolean = vault.saveKey(provider, rawKey)
    fun deleteApiKey(provider: AiProvider) = vault.deleteKey(provider)

    suspend fun testApiKey(provider: AiProvider): Result<Int> {
        val key = vault.getDecryptedKey(provider)
            ?: return Result.failure(AiServiceException(AiErrorKind.MISSING_KEY))
        val res = aiClient.fetchFreeTierModels(provider, key)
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
        val key = vault.getDecryptedKey(provider)
            ?: return Result.failure(AiServiceException(AiErrorKind.MISSING_KEY))
        val result = aiClient.fetchFreeTierModels(provider, key)
        result.onSuccess { list ->
            if (list.isNotEmpty()) settings.saveFetchedModels(provider, list)
        }
        return result
    }

    suspend fun runAiEstimation(
        userText: String,
        photoUri: Uri?,
        isLabelScan: Boolean,
        onPhase: (String, Float) -> Unit
    ): AiEstimationResult {
        val currentSettings = settings.aiSettings.first()
        val provider = currentSettings.selectedProvider
        val key = vault.getDecryptedKey(provider)
            ?: throw AiServiceException(AiErrorKind.MISSING_KEY)
        if (currentSettings.needsRefresh(provider)) {
            runCatching {
                aiClient.fetchFreeTierModels(provider, key).getOrNull()?.takeIf { it.isNotEmpty() }?.let {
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
        val key = vault.getDecryptedKey(provider)
            ?: throw AiServiceException(AiErrorKind.MISSING_KEY)
        return aiClient.suggestMealsForRemainingMacros(
            provider = provider,
            modelId = currentSettings.currentModelId(),
            apiKey = key,
            remainingKcal = remainingKcal,
            remainingProteinG = remainingProteinG,
            remainingCarbsG = remainingCarbsG,
            remainingFatG = remainingFatG,
            languageCode = languageCode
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
