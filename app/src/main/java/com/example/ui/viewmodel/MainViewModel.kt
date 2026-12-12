package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.AiDraftState
import com.example.data.local.AiSettingsState
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferencesState
import com.example.data.local.BackupManager
import com.example.data.local.DailyActivityEntity
import com.example.data.local.FavoriteFoodEntity
import com.example.data.local.FoodEntryEntity
import com.example.data.local.LocalProductCatalog
import com.example.data.local.NetworkMonitor
import com.example.data.local.RecipeEntity
import com.example.data.local.SecureApiKeyVault
import com.example.data.local.SettingsDataStore
import com.example.data.local.UserProfileEntity
import com.example.data.local.VaultKeySummary
import com.example.data.local.WeightLogEntity
import com.example.data.model.AiErrorKind
import com.example.data.model.AiEstimatedItem
import com.example.data.model.AiEstimationState
import com.example.data.model.AiProvider
import com.example.data.model.AiServiceException
import com.example.data.model.KeyTestState
import com.example.data.model.MacroCoachState
import com.example.data.model.MealSuggestion
import com.example.data.model.MealType
import com.example.data.model.MicroNutrients
import com.example.data.model.SearchProduct
import com.example.data.network.AiServiceClient
import com.example.data.network.OpenFoodFactsClient
import com.example.data.repository.NutritionRepository
import com.example.domain.AdaptiveInsight
import com.example.domain.CalorieCalculator
import com.example.domain.DailyNutritionTargets
import com.example.domain.WeeklyReviewSummary
import com.example.health.HealthConnectManager
import com.example.health.HealthConnectStatus
import com.example.notifications.ReminderScheduler
import androidx.compose.runtime.Immutable
import com.example.ui.i18n.AppAccentColor
import com.example.ui.i18n.AppDesignStyle
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.ThemeMode
import com.example.ui.i18n.UnitSystem
import com.example.ui.i18n.getLocalizedString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

enum class AssumptionChipKind {
    REMOVE_OIL, ADD_OIL, ADD_SAUCE
}

@Immutable
data class TodayUiState(
    val date: String = NutritionRepository.todayIso(),
    val dateLabel: String = NutritionRepository.todayIso(),
    val isToday: Boolean = true,
    val profile: UserProfileEntity = UserProfileEntity(),
    val targets: DailyNutritionTargets = CalorieCalculator.calculate(UserProfileEntity(), 0),
    val adaptiveInsight: AdaptiveInsight = AdaptiveInsight(false, 0, null, 0, 0),
    val activity: DailyActivityEntity = DailyActivityEntity(date = NutritionRepository.todayIso()),
    val usingHealthConnectActive: Boolean = false,
    val hasActiveCaloriesConflict: Boolean = false,
    val entries: List<FoodEntryEntity> = emptyList(),
    val entriesByMeal: Map<MealType, List<FoodEntryEntity>> = emptyMap(),
    val eatenKcal: Int = 0,
    val remainingKcal: Int = 0,
    val eatenProtein: Double = 0.0,
    val eatenCarbs: Double = 0.0,
    val eatenFat: Double = 0.0,
    val eatenFiber: Double? = null,
    val eatenSugar: Double? = null,
    val eatenSalt: Double? = null,
    val dailyMicros: MicroNutrients = MicroNutrients.EMPTY,
    val isRestDay: Boolean = false,
    val waterMl: Int = 0
)

@Immutable
data class DayBarPoint(
    val date: String,
    val shortLabel: String,
    val calories: Int,
    val protein: Int,
    val carbs: Int,
    val fat: Int
)

@Immutable
data class HistoryUiState(
    val days7: List<DayBarPoint> = emptyList(),
    val days30: List<DayBarPoint> = emptyList(),
    val streakDays: Int = 0,
    val restDates: Set<String> = emptySet(),
    val avg7Kcal: Int = 0,
    val avg30Kcal: Int = 0,
    val targetKcal: Int = 2000,
    val weights: List<WeightLogEntity> = emptyList(),
    val weeklyReview: WeeklyReviewSummary = WeeklyReviewSummary(0, 0, null, null, null)
)

@Immutable
data class OnboardingGateState(
    val loaded: Boolean = false,
    val needsOnboarding: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val localCatalog = LocalProductCatalog(application)
    private val offClient = OpenFoodFactsClient()
    private val aiClient = AiServiceClient(application, localCatalog)
    private val vault = SecureApiKeyVault(application)
    private val settings = SettingsDataStore(application)
    val healthConnect = HealthConnectManager(application)
    private val backupManager = BackupManager(application, db)
    private val networkMonitor = NetworkMonitor(application)
    private val repo = NutritionRepository(
        context = application,
        db = db,
        localCatalog = localCatalog,
        offClient = offClient,
        aiClient = aiClient,
        vault = vault,
        settings = settings,
        healthConnect = healthConnect,
        backupManager = backupManager
    )

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    val appPreferences: StateFlow<AppPreferencesState> = repo.appPreferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppPreferencesState())

    val aiDraft: StateFlow<AiDraftState> = repo.aiDraft
        .stateIn(viewModelScope, SharingStarted.Eagerly, AiDraftState())

    val onboardingGate: StateFlow<OnboardingGateState> = repo.profile
        .map { profile ->
            OnboardingGateState(
                loaded = true,
                needsOnboarding = profile == null || !profile.onboardingCompleted
            )
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, OnboardingGateState())

    private val _selectedDate = MutableStateFlow(NutritionRepository.todayIso())
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    private val thirtyDaysAgo: String
        get() = NutritionRepository.offsetDate(NutritionRepository.todayIso(), -29)

    val adaptiveInsight: StateFlow<AdaptiveInsight> = combine(
        repo.profile,
        repo.observeDailySummariesSince(thirtyDaysAgo),
        repo.allWeights
    ) { profile, summaries, weights ->
        val p = profile ?: UserProfileEntity()
        CalorieCalculator.computeAdaptiveInsight(p, summaries, weights)
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AdaptiveInsight(false, 0, null, 0, 0)
    )

    private data class TodayCoreBundle(
        val profile: UserProfileEntity,
        val entries: List<FoodEntryEntity>,
        val activity: DailyActivityEntity,
        val adaptive: AdaptiveInsight,
        val prefs: AppPreferencesState
    )

    val todayUiState: StateFlow<TodayUiState> = _selectedDate
        .flatMapLatest { date ->
            val coreFlow = combine(
                repo.profile,
                repo.observeEntriesForDate(date),
                repo.observeActivityForDate(date),
                adaptiveInsight,
                repo.appPreferences
            ) { profile, entries, activity, adaptive, prefs ->
                TodayCoreBundle(
                    profile = profile ?: UserProfileEntity(),
                    entries = entries,
                    activity = activity,
                    adaptive = adaptive,
                    prefs = prefs
                )
            }
            combine(
                coreFlow,
                repo.restDates,
                repo.observeWaterForDate(date)
            ) { core, restDates, waterMl ->
                val useHcActive = core.prefs.healthConnectEnabled &&
                    !core.activity.manualOverride &&
                    core.activity.healthConnectActiveCalories > 0
                val hasConflict = core.prefs.healthConnectEnabled &&
                    core.activity.manualOverride &&
                    core.activity.healthConnectActiveCalories > 0 &&
                    abs(core.activity.activeCalories - core.activity.healthConnectActiveCalories) >= 30
                val effectiveActive = if (useHcActive) {
                    core.activity.healthConnectActiveCalories
                } else {
                    core.activity.activeCalories
                }
                val targets = CalorieCalculator.calculate(
                    profile = core.profile,
                    activeCalories = effectiveActive,
                    adaptiveOffsetKcal = core.adaptive.offsetKcal
                )
                val eatenKcal = core.entries.sumOf { it.calories }.roundToInt()
                val eatenProtein = core.entries.sumOf { it.protein }
                val eatenCarbs = core.entries.sumOf { it.carbs }
                val eatenFat = core.entries.sumOf { it.fat }
                val fibers = core.entries.mapNotNull { it.fiber }
                val sugars = core.entries.mapNotNull { it.sugar }
                val salts = core.entries.mapNotNull { it.salt }
                val micros = core.entries.fold(MicroNutrients.EMPTY) { acc, entry ->
                    acc + repo.parseMicros(entry.microsJson)
                }
                val grouped = MealType.entries.associateWith { meal ->
                    core.entries.filter { it.mealType == meal.name }
                }
                TodayUiState(
                    date = date,
                    dateLabel = date,
                    isToday = date == NutritionRepository.todayIso(),
                    profile = core.profile,
                    targets = targets,
                    adaptiveInsight = core.adaptive,
                    activity = core.activity,
                    usingHealthConnectActive = useHcActive,
                    hasActiveCaloriesConflict = hasConflict,
                    entries = core.entries,
                    entriesByMeal = grouped,
                    eatenKcal = eatenKcal,
                    remainingKcal = targets.targetKcal - eatenKcal,
                    eatenProtein = eatenProtein,
                    eatenCarbs = eatenCarbs,
                    eatenFat = eatenFat,
                    eatenFiber = if (fibers.isEmpty()) null else fibers.sum(),
                    eatenSugar = if (sugars.isEmpty()) null else sugars.sum(),
                    eatenSalt = if (salts.isEmpty()) null else salts.sum(),
                    dailyMicros = micros,
                    isRestDay = date in restDates,
                    waterMl = waterMl
                )
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TodayUiState())

    val historyUiState: StateFlow<HistoryUiState> = combine(
        repo.observeDailySummariesSince(thirtyDaysAgo),
        repo.loggedDatesDesc,
        repo.restDates,
        repo.allWeights,
        repo.profile
    ) { summaries, loggedDates, restDates, weights, profile ->
        val map = summaries.associateBy { it.date }
        val today = NutritionRepository.todayIso()
        val full30 = (29 downTo 0).map { back ->
            val iso = NutritionRepository.offsetDate(today, -back)
            val row = map[iso]
            val dayNum = iso.takeLast(2).trimStart('0').ifEmpty { "0" }
            DayBarPoint(
                date = iso,
                shortLabel = dayNum,
                calories = row?.totalCalories?.roundToInt() ?: 0,
                protein = row?.totalProtein?.roundToInt() ?: 0,
                carbs = row?.totalCarbs?.roundToInt() ?: 0,
                fat = row?.totalFat?.roundToInt() ?: 0
            )
        }
        val last7 = full30.takeLast(7)
        val nonZero7 = last7.filter { it.calories > 0 }
        val nonZero30 = full30.filter { it.calories > 0 }
        val p = profile ?: UserProfileEntity()
        val targets = CalorieCalculator.calculate(p, 0)
        val review = CalorieCalculator.computeWeeklyReview(
            days7 = last7,
            targetKcal = targets.targetKcal,
            proteinTargetG = targets.proteinTargetG,
            weights = weights
        )

        HistoryUiState(
            days7 = last7,
            days30 = full30,
            streakDays = NutritionRepository.calculateStreakWithRestDays(loggedDates, restDates),
            restDates = restDates.toSet(),
            avg7Kcal = if (nonZero7.isEmpty()) 0 else nonZero7.map { it.calories }.average().roundToInt(),
            avg30Kcal = if (nonZero30.isEmpty()) 0 else nonZero30.map { it.calories }.average().roundToInt(),
            targetKcal = targets.targetKcal,
            weights = weights,
            weeklyReview = review
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HistoryUiState())

    val favorites: StateFlow<List<FavoriteFoodEntity>> = repo.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recents: StateFlow<List<FavoriteFoodEntity>> = repo.recents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recipes: StateFlow<List<RecipeEntity>> = repo.recipes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aiSettings: StateFlow<AiSettingsState> = repo.aiSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AiSettingsState())

    val vaultSummary: StateFlow<VaultKeySummary> = repo.vaultSummary

    private val _localProductCount = MutableStateFlow(0)
    val localProductCount: StateFlow<Int> = _localProductCount.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<SearchProduct>>(emptyList())
    val searchResults: StateFlow<List<SearchProduct>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _scannedProduct = MutableStateFlow<SearchProduct?>(null)
    val scannedProduct: StateFlow<SearchProduct?> = _scannedProduct.asStateFlow()

    private val _lastBarcodeNotFound = MutableStateFlow<String?>(null)
    val lastBarcodeNotFound: StateFlow<String?> = _lastBarcodeNotFound.asStateFlow()

    private val _aiState = MutableStateFlow<AiEstimationState>(AiEstimationState.Idle)
    val aiState: StateFlow<AiEstimationState> = _aiState.asStateFlow()

    private val _keyTestState = MutableStateFlow<KeyTestState>(KeyTestState.Idle)
    val keyTestState: StateFlow<KeyTestState> = _keyTestState.asStateFlow()

    private val _macroCoachState = MutableStateFlow<MacroCoachState>(MacroCoachState.Idle)
    val macroCoachState: StateFlow<MacroCoachState> = _macroCoachState.asStateFlow()

    private val _isRefreshingModels = MutableStateFlow(false)
    val isRefreshingModels: StateFlow<Boolean> = _isRefreshingModels.asStateFlow()

    private val _healthConnectStatus = MutableStateFlow(healthConnect.getStatus())
    val healthConnectStatus: StateFlow<HealthConnectStatus> = _healthConnectStatus.asStateFlow()

    private val _healthConnectGranted = MutableStateFlow(false)
    val healthConnectGranted: StateFlow<Boolean> = _healthConnectGranted.asStateFlow()

    private val _isSyncingHealthConnect = MutableStateFlow(false)
    val isSyncingHealthConnect: StateFlow<Boolean> = _isSyncingHealthConnect.asStateFlow()

    private val _undoEntryCandidate = MutableStateFlow<FoodEntryEntity?>(null)
    val undoEntryCandidate: StateFlow<FoodEntryEntity?> = _undoEntryCandidate.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var searchJob: Job? = null
    private var aiJob: Job? = null
    private var undoClearJob: Job? = null

    init {
        viewModelScope.launch {
            _localProductCount.value = repo.localCatalogCount()
            _searchResults.value = repo.searchProducts("", isOnline = false)

            _healthConnectStatus.value = healthConnect.getStatus()
            val granted = healthConnect.hasAllPermissions()
            _healthConnectGranted.value = granted
            if (granted && appPreferences.value.healthConnectEnabled) {
                repo.syncFromHealthConnect()
            }

            if (isOnline.value) {
                val summary = vaultSummary.value
                if (summary.hasKey(AiProvider.GOOGLE)) {
                    repo.refreshModelsIfNeeded(AiProvider.GOOGLE, force = false)
                }
                if (summary.hasKey(AiProvider.GROQ)) {
                    repo.refreshModelsIfNeeded(AiProvider.GROQ, force = false)
                }
            }
        }
    }

    private fun t(@StringRes id: Int, vararg args: Any): String {
        return getApplication<Application>().getLocalizedString(appPreferences.value.language, id, *args)
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun completeOnboarding(profile: UserProfileEntity, units: UnitSystem) {
        viewModelScope.launch {
            repo.setUnits(units)
            repo.completeOnboarding(profile)
        }
    }

    fun shiftDate(deltaDays: Int) {
        val next = NutritionRepository.offsetDate(_selectedDate.value, deltaDays)
        val today = NutritionRepository.todayIso()
        if (next <= today) {
            _selectedDate.value = next
        }
    }

    fun jumpToToday() {
        _selectedDate.value = NutritionRepository.todayIso()
    }

    fun updateCalorieDelta(delta: Int) {
        viewModelScope.launch { repo.updateCalorieDelta(delta) }
    }

    fun setAdaptiveEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setAdaptiveEnabled(enabled) }
    }

    fun saveActiveCalories(activeCalories: Int) {
        viewModelScope.launch {
            repo.saveManualActiveCalories(_selectedDate.value, activeCalories)
            showToast(t(R.string.toast_saved))
        }
    }

    fun clearManualActiveOverride() {
        viewModelScope.launch {
            repo.clearManualActiveOverride(_selectedDate.value)
            showToast(t(R.string.toast_hc_synced))
        }
    }

    fun saveProfile(profile: UserProfileEntity) {
        viewModelScope.launch {
            repo.saveProfile(profile.copy(onboardingCompleted = true))
            showToast(t(R.string.toast_profile_saved))
        }
    }

    fun logWeight(weightKg: Double, bodyFatPercent: Double? = null, date: String = NutritionRepository.todayIso()) {
        viewModelScope.launch {
            repo.logWeight(date, weightKg, bodyFatPercent)
            showToast(t(R.string.toast_weight_saved))
        }
    }

    fun deleteWeight(date: String) {
        viewModelScope.launch { repo.deleteWeight(date) }
    }

    fun updateFoodEntry(entry: FoodEntryEntity) {
        viewModelScope.launch {
            repo.updateEntry(entry, rememberCorrection = true)
            showToast(t(R.string.toast_correction_saved))
        }
    }

    fun deleteFoodEntryWithUndo(entry: FoodEntryEntity) {
        viewModelScope.launch {
            repo.deleteEntry(entry.id)
            _undoEntryCandidate.value = entry
            undoClearJob?.cancel()
            undoClearJob = viewModelScope.launch {
                delay(5000L)
                _undoEntryCandidate.value = null
            }
        }
    }

    fun undoDeleteEntry() {
        val candidate = _undoEntryCandidate.value ?: return
        undoClearJob?.cancel()
        _undoEntryCandidate.value = null
        viewModelScope.launch {
            repo.restoreEntry(candidate)
            showToast(t(R.string.toast_restored))
        }
    }

    fun dismissUndo() {
        undoClearJob?.cancel()
        _undoEntryCandidate.value = null
    }

    fun copyYesterdayMeal(mealType: MealType) {
        viewModelScope.launch {
            val count = repo.copyYesterdayMeal(_selectedDate.value, mealType)
            if (count > 0) {
                showToast(t(R.string.toast_copied_count, count))
            } else {
                showToast(t(R.string.toast_nothing_yesterday))
            }
        }
    }

    fun copyFullDayFromYesterday() {
        viewModelScope.launch {
            val target = _selectedDate.value
            val yesterday = NutritionRepository.offsetDate(target, -1)
            val count = repo.copyFullDay(yesterday, target)
            if (count > 0) {
                showToast(t(R.string.toast_copied_count, count))
            } else {
                showToast(t(R.string.toast_nothing_yesterday))
            }
        }
    }

    fun toggleTodayRestDay() {
        viewModelScope.launch {
            repo.toggleRestDay(_selectedDate.value)
        }
    }

    // --- Optional Modules (OFF by default) ---

    fun setFastingEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setFastingEnabled(enabled) }
    }

    fun toggleFasting(targetHours: Int = 16) {
        viewModelScope.launch {
            val current = appPreferences.value.fastingStartMillis
            if (current == null) {
                repo.setFastingStart(System.currentTimeMillis(), targetHours)
            } else {
                repo.setFastingStart(null, targetHours)
            }
        }
    }

    fun setWaterEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setWaterEnabled(enabled) }
    }

    fun addWater(deltaMl: Int) {
        viewModelScope.launch { repo.addWater(_selectedDate.value, deltaMl) }
    }

    // --- Recipes ---

    fun saveRecipe(recipe: RecipeEntity) {
        viewModelScope.launch {
            repo.saveRecipe(recipe)
            showToast(t(R.string.toast_recipe_saved))
        }
    }

    fun deleteRecipe(id: Long) {
        viewModelScope.launch {
            repo.deleteRecipe(id)
            showToast(t(R.string.toast_saved))
        }
    }

    fun logRecipeServing(recipe: RecipeEntity, mealType: MealType, servings: Double = 1.0) {
        viewModelScope.launch {
            repo.logRecipeServing(_selectedDate.value, mealType, recipe, servings)
            showToast(t(R.string.toast_recipe_logged, recipe.name))
        }
    }

    // --- Search, Barcode & Quick Entry ---

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.isBlank()) _lastBarcodeNotFound.value = null
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (query.trim().length >= 2) delay(240L)
            _isSearching.value = true
            _searchResults.value = repo.searchProducts(query, isOnline = isOnline.value)
            _isSearching.value = false
        }
    }

    fun lookupBarcode(barcode: String) {
        viewModelScope.launch {
            _isSearching.value = true
            _lastBarcodeNotFound.value = null
            val found = repo.lookupBarcode(barcode, isOnline = isOnline.value)
            _isSearching.value = false
            if (found != null) {
                _scannedProduct.value = found
            } else {
                _lastBarcodeNotFound.value = barcode
            }
        }
    }

    fun clearScannedProduct() {
        _scannedProduct.value = null
    }

    fun clearBarcodeNotFound() {
        _lastBarcodeNotFound.value = null
    }

    fun addProductToMeal(
        product: SearchProduct,
        mealType: MealType,
        grams: Double,
        markFavorite: Boolean
    ) {
        viewModelScope.launch {
            repo.addSearchProductEntry(_selectedDate.value, mealType, product, grams, markFavorite)
            showToast(t(R.string.toast_saved))
        }
    }

    fun addFavoriteToMeal(fav: FavoriteFoodEntity, mealType: MealType, grams: Double) {
        val product = repo.favoriteToSearchProduct(fav)
        addProductToMeal(product, mealType, grams, markFavorite = fav.isFavorite)
    }

    fun toggleFavorite(fav: FavoriteFoodEntity) {
        viewModelScope.launch { repo.toggleFavorite(fav.id, !fav.isFavorite) }
    }

    fun addQuickCalorieEntry(mealType: MealType, kcal: Double, proteinG: Double, label: String) {
        val title = label.trim().ifBlank { t(R.string.quick_entry) }
        addManualFood(
            mealType = mealType,
            name = title,
            grams = 100.0,
            kcal = kcal,
            protein = proteinG,
            carbs = 0.0,
            fat = 0.0,
            fiber = null,
            sugar = null,
            salt = null,
            saveAsFavorite = false
        )
    }

    fun addManualFood(
        mealType: MealType,
        name: String,
        grams: Double,
        kcal: Double,
        protein: Double,
        carbs: Double,
        fat: Double,
        fiber: Double?,
        sugar: Double?,
        salt: Double?,
        saveAsFavorite: Boolean
    ) {
        viewModelScope.launch {
            repo.addManualEntry(
                date = _selectedDate.value,
                mealType = mealType,
                name = name,
                grams = grams,
                totalKcal = kcal,
                totalProtein = protein,
                totalCarbs = carbs,
                totalFat = fat,
                totalFiber = fiber,
                totalSugar = sugar,
                totalSalt = salt,
                saveAsFavorite = saveAsFavorite
            )
            showToast(t(R.string.toast_saved))
        }
    }

    // --- Health Connect (Optional, fully toggleable) ---

    fun onHealthConnectPermissionResult(grantedPermissions: Set<String>) {
        viewModelScope.launch {
            val allGranted = grantedPermissions.containsAll(healthConnect.requiredPermissions) ||
                healthConnect.hasAllPermissions()
            _healthConnectGranted.value = allGranted
            if (allGranted) {
                repo.setHealthConnectEnabled(true)
                syncHealthConnectNow(showFeedback = true)
            } else {
                repo.setHealthConnectEnabled(false)
                showToast(t(R.string.toast_hc_permission_denied))
            }
        }
    }

    fun disableHealthConnect() {
        viewModelScope.launch {
            repo.setHealthConnectEnabled(false)
            showToast(t(R.string.hc_disconnected))
        }
    }

    fun syncHealthConnectNow(showFeedback: Boolean = true) {
        viewModelScope.launch {
            _isSyncingHealthConnect.value = true
            _healthConnectStatus.value = healthConnect.getStatus()
            val granted = healthConnect.hasAllPermissions()
            _healthConnectGranted.value = granted
            val snap = if (granted) repo.syncFromHealthConnect() else null
            _isSyncingHealthConnect.value = false
            if (showFeedback) {
                if (snap != null) {
                    showToast(t(R.string.toast_hc_synced))
                } else {
                    showToast(t(R.string.toast_hc_permission_denied))
                }
            }
        }
    }

    // --- Appearance, Language, Units, Reminders, Backup ---

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repo.setThemeMode(mode) }
    }

    fun setDesignStyle(style: AppDesignStyle) {
        viewModelScope.launch { repo.setDesignStyle(style) }
    }

    fun setAccentColor(accent: AppAccentColor) {
        viewModelScope.launch { repo.setAccentColor(accent) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { repo.setLanguage(language) }
    }

    fun setUnits(units: UnitSystem) {
        viewModelScope.launch { repo.setUnits(units) }
    }

    fun setShowBreakdownBar(visible: Boolean) {
        viewModelScope.launch { repo.setShowBreakdownBar(visible) }
    }

    fun setShowStepsStrip(visible: Boolean) {
        viewModelScope.launch { repo.setShowStepsStrip(visible) }
    }

    fun setShowQuickActions(visible: Boolean) {
        viewModelScope.launch { repo.setShowQuickActions(visible) }
    }

    fun setShowMacroCoach(visible: Boolean) {
        viewModelScope.launch { repo.setShowMacroCoach(visible) }
    }

    fun setShowMicronutrients(visible: Boolean) {
        viewModelScope.launch { repo.setShowMicronutrients(visible) }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repo.setRemindersEnabled(enabled)
            val app = getApplication<Application>()
            if (enabled) {
                ReminderScheduler.scheduleEvening(app, 19, 30)
            } else {
                ReminderScheduler.cancel(app)
            }
            showToast(t(R.string.toast_saved))
        }
    }

    fun exportJson(uri: Uri) {
        viewModelScope.launch {
            repo.backupManager.exportJson(uri)
                .onSuccess { showToast(t(R.string.toast_export_ok)) }
                .onFailure { showToast(t(R.string.toast_import_error)) }
        }
    }

    fun exportCsv(uri: Uri) {
        viewModelScope.launch {
            repo.backupManager.exportCsv(uri)
                .onSuccess { showToast(t(R.string.toast_export_ok)) }
                .onFailure { showToast(t(R.string.toast_import_error)) }
        }
    }

    fun importJson(uri: Uri) {
        viewModelScope.launch {
            repo.backupManager.importJson(uri)
                .onSuccess { showToast(t(R.string.toast_import_ok)) }
                .onFailure { showToast(t(R.string.toast_import_error)) }
        }
    }

    // --- AI Settings, Vault & Key Test ---

    fun selectAiProvider(provider: AiProvider) {
        _keyTestState.value = KeyTestState.Idle
        viewModelScope.launch {
            repo.setAiProvider(provider)
            if (vaultSummary.value.hasKey(provider) && isOnline.value) {
                refreshModels(provider, force = false)
            }
        }
    }

    fun selectAiModel(provider: AiProvider, modelId: String) {
        viewModelScope.launch { repo.setAiModel(provider, modelId) }
    }

    fun saveApiKey(provider: AiProvider, rawKey: String) {
        val ok = repo.saveApiKey(provider, rawKey)
        if (ok) {
            showToast(t(R.string.toast_key_saved))
            if (isOnline.value) testApiKey(provider)
        } else {
            showToast(t(R.string.toast_key_invalid))
        }
    }

    fun deleteApiKey(provider: AiProvider) {
        repo.deleteApiKey(provider)
        _keyTestState.value = KeyTestState.Idle
        showToast(t(R.string.toast_key_deleted))
    }

    fun resetKeyTestState() {
        _keyTestState.value = KeyTestState.Idle
    }

    fun testApiKey(provider: AiProvider) {
        viewModelScope.launch {
            if (!isOnline.value) {
                _keyTestState.value = KeyTestState.Failure(AiErrorKind.NETWORK)
                return@launch
            }
            _keyTestState.value = KeyTestState.Testing
            val result = repo.testApiKey(provider)
            result.onSuccess { count ->
                _keyTestState.value = KeyTestState.Success(count)
            }.onFailure { err ->
                val kind = (err as? AiServiceException)?.kind ?: AiErrorKind.NETWORK
                _keyTestState.value = KeyTestState.Failure(kind)
            }
        }
    }

    fun refreshModels(provider: AiProvider, force: Boolean = true) {
        viewModelScope.launch {
            if (!isOnline.value) {
                if (force) showToast(t(R.string.ai_err_network))
                return@launch
            }
            _isRefreshingModels.value = true
            val res = repo.refreshModelsIfNeeded(provider, force = force)
            _isRefreshingModels.value = false
            res.onSuccess { list ->
                if (force) showToast(t(R.string.ai_test_ok_fmt, list.size))
            }.onFailure { err ->
                val kind = (err as? AiServiceException)?.kind ?: AiErrorKind.NETWORK
                if (force) showToast(t(kind.messageRes))
            }
        }
    }

    // --- AI Draft Persistence ---

    fun saveAiDraft(text: String, photoUri: String?, isLabelScan: Boolean) {
        viewModelScope.launch {
            repo.saveAiDraft(text, photoUri, isLabelScan)
        }
    }

    fun clearAiDraft() {
        viewModelScope.launch {
            repo.clearAiDraft()
        }
    }

    // --- AI Estimation & Label Scanner (runs ONLY on explicit user tap) ---

    fun resetAiState() {
        aiJob?.cancel()
        _aiState.value = AiEstimationState.Idle
    }

    fun startAiEstimation(userText: String, photoUri: Uri?, isLabelScan: Boolean = false) {
        viewModelScope.launch {
            repo.saveAiDraft(userText, photoUri?.toString(), isLabelScan)
        }
        if (!isOnline.value) {
            _aiState.value = AiEstimationState.Error(
                message = t(AiErrorKind.NETWORK.messageRes),
                elapsedSeconds = 0.0,
                errorKind = AiErrorKind.NETWORK
            )
            return
        }
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            val startMs = System.currentTimeMillis()
            var currentPhase = if (isLabelScan) t(R.string.ai_start_label_scan) else t(R.string.ai_start_estimate)
            var currentProgress = 0.12f
            _aiState.value = AiEstimationState.Running(currentPhase, 0.0, currentProgress)

            val ticker = launch {
                while (true) {
                    delay(100L)
                    val elapsed = (System.currentTimeMillis() - startMs) / 1000.0
                    val cur = _aiState.value
                    if (cur is AiEstimationState.Running) {
                        _aiState.value = cur.copy(
                            phaseText = currentPhase,
                            elapsedSeconds = elapsed,
                            progress = currentProgress
                        )
                    } else {
                        break
                    }
                }
            }

            try {
                val result = repo.runAiEstimation(
                    userText = userText,
                    photoUri = photoUri,
                    isLabelScan = isLabelScan,
                    onPhase = { _, progress ->
                        currentProgress = progress
                    }
                )
                ticker.cancel()
                _aiState.value = AiEstimationState.Success(result)
            } catch (e: Exception) {
                ticker.cancel()
                val elapsed = (System.currentTimeMillis() - startMs) / 1000.0
                val kind = (e as? AiServiceException)?.kind ?: AiErrorKind.NETWORK
                _aiState.value = AiEstimationState.Error(
                    message = t(kind.messageRes),
                    elapsedSeconds = elapsed,
                    errorKind = kind
                )
            }
        }
    }

    fun updateAiEstimatedItem(updated: AiEstimatedItem, rememberCorrection: Boolean = true) {
        val current = _aiState.value as? AiEstimationState.Success ?: return
        val marked = updated.copy(fromUserCorrection = true)
        val newList = current.result.items.map { if (it.id == updated.id) marked else it }
        _aiState.value = AiEstimationState.Success(current.result.copy(items = newList))
        if (rememberCorrection) {
            viewModelScope.launch {
                repo.saveUserCorrection(
                    name = updated.name,
                    preferredGrams = updated.portionGrams,
                    kcalPer100g = updated.kcalPer100g,
                    proteinPer100g = updated.proteinPer100g,
                    carbsPer100g = updated.carbsPer100g,
                    fatPer100g = updated.fatPer100g
                )
            }
        }
    }

    fun applyAiAssumptionDelta(kind: AssumptionChipKind) {
        val current = _aiState.value as? AiEstimationState.Success ?: return
        val items = current.result.items.toMutableList()
        when (kind) {
            AssumptionChipKind.REMOVE_OIL -> {
                val oilIdx = items.indexOfFirst { item ->
                    val n = item.name.lowercase()
                    n.contains("öl") || n.contains("oil") || n.contains("butter") || n.contains("huile") || n.contains("aceite") || n.contains("olio") || n.contains("yağ")
                }
                if (oilIdx >= 0) {
                    items.removeAt(oilIdx)
                } else {
                    val fatIdx = items.indices.maxByOrNull { items[it].totalFat }
                    if (fatIdx != null && items[fatIdx].totalKcal > 95.0) {
                        val target = items[fatIdx]
                        val factor = (target.portionGrams / 100.0).coerceAtLeast(0.01)
                        val newTotalKcal = (target.totalKcal - 90.0).coerceAtLeast(10.0)
                        val newTotalFat = (target.totalFat - 10.0).coerceAtLeast(0.0)
                        items[fatIdx] = target.copy(
                            kcalPer100g = newTotalKcal / factor,
                            fatPer100g = newTotalFat / factor,
                            fromUserCorrection = true
                        )
                    }
                }
            }

            AssumptionChipKind.ADD_OIL -> {
                items.add(
                    AiEstimatedItem(
                        id = UUID.randomUUID().toString(),
                        name = t(R.string.ai_oil_item_name),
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
                        fromUserCorrection = true
                    )
                )
            }

            AssumptionChipKind.ADD_SAUCE -> {
                items.add(
                    AiEstimatedItem(
                        id = UUID.randomUUID().toString(),
                        name = t(R.string.ai_sauce_item_name),
                        brand = "",
                        portionGrams = 30.0,
                        kcalPer100g = 200.0,
                        proteinPer100g = 2.0,
                        carbsPer100g = 16.0,
                        fatPer100g = 14.0,
                        fiberPer100g = null,
                        sugarPer100g = null,
                        saltPer100g = null,
                        microsPer100g = MicroNutrients.EMPTY,
                        fromUserCorrection = true
                    )
                )
            }
        }
        _aiState.value = AiEstimationState.Success(current.result.copy(items = items))
    }

    fun removeAiEstimatedItem(id: String) {
        val current = _aiState.value as? AiEstimationState.Success ?: return
        val newList = current.result.items.filterNot { it.id == id }
        _aiState.value = AiEstimationState.Success(current.result.copy(items = newList))
    }

    fun saveAiEstimatedItems(mealType: MealType) {
        val current = _aiState.value as? AiEstimationState.Success ?: return
        if (current.result.items.isEmpty()) return
        viewModelScope.launch {
            repo.addAiItems(_selectedDate.value, mealType, current.result.items)
            repo.clearAiDraft()
            showToast(t(R.string.toast_saved))
            _aiState.value = AiEstimationState.Idle
        }
    }

    // --- "Was kann ich noch essen?" AI Macro Coach (explicit tap only) ---

    fun resetMacroCoach() {
        _macroCoachState.value = MacroCoachState.Idle
    }

    fun runMacroCoach() {
        if (!isOnline.value) {
            _macroCoachState.value = MacroCoachState.Error(
                message = t(AiErrorKind.NETWORK.messageRes),
                errorKind = AiErrorKind.NETWORK
            )
            return
        }
        val state = todayUiState.value
        val remKcal = state.remainingKcal.coerceAtLeast(150)
        val remP = (state.targets.proteinTargetG - state.eatenProtein.roundToInt()).coerceAtLeast(0)
        val remC = (state.targets.carbsTargetG - state.eatenCarbs.roundToInt()).coerceAtLeast(0)
        val remF = (state.targets.fatTargetG - state.eatenFat.roundToInt()).coerceAtLeast(0)
        val langCode = appPreferences.value.language.toLocale().language

        viewModelScope.launch {
            _macroCoachState.value = MacroCoachState.Loading
            runCatching {
                repo.runMacroCoach(remKcal, remP, remC, remF, langCode)
            }.onSuccess { suggestions ->
                if (suggestions.isEmpty()) {
                    _macroCoachState.value = MacroCoachState.Error(
                        message = t(AiErrorKind.EMPTY_RESPONSE.messageRes),
                        errorKind = AiErrorKind.EMPTY_RESPONSE
                    )
                } else {
                    _macroCoachState.value = MacroCoachState.Success(suggestions)
                }
            }.onFailure { err ->
                val kind = (err as? AiServiceException)?.kind ?: AiErrorKind.NETWORK
                _macroCoachState.value = MacroCoachState.Error(
                    message = t(kind.messageRes),
                    errorKind = kind
                )
            }
        }
    }

    fun logMacroSuggestion(suggestion: MealSuggestion, mealType: MealType) {
        addManualFood(
            mealType = mealType,
            name = suggestion.title,
            grams = suggestion.portionGrams,
            kcal = suggestion.kcal.toDouble(),
            protein = suggestion.proteinG.toDouble(),
            carbs = suggestion.carbsG.toDouble(),
            fat = suggestion.fatG.toDouble(),
            fiber = null,
            sugar = null,
            salt = null,
            saveAsFavorite = false
        )
    }
}
