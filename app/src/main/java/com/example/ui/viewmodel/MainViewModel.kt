package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AiSettingsState
import com.example.data.local.AppDatabase
import com.example.data.local.FavoriteFoodEntity
import com.example.data.local.FoodEntryEntity
import com.example.data.local.LocalProductCatalog
import com.example.data.local.SecureApiKeyVault
import com.example.data.local.SettingsDataStore
import com.example.data.local.UserProfileEntity
import com.example.data.local.VaultKeySummary
import com.example.data.local.WeightLogEntity
import com.example.data.model.AiEstimatedItem
import com.example.data.model.AiEstimationState
import com.example.data.model.AiProvider
import com.example.data.model.MealType
import com.example.data.model.MicroNutrients
import com.example.data.model.SearchProduct
import com.example.data.network.AiServiceClient
import com.example.data.network.OpenFoodFactsClient
import com.example.data.repository.NutritionRepository
import com.example.domain.CalorieCalculator
import com.example.domain.DailyNutritionTargets
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class TodayUiState(
    val date: String = NutritionRepository.todayIso(),
    val dateLabel: String = "Heute",
    val isToday: Boolean = true,
    val profile: UserProfileEntity = UserProfileEntity(),
    val targets: DailyNutritionTargets = CalorieCalculator.calculate(UserProfileEntity(), 0),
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
    val dailyMicros: MicroNutrients = MicroNutrients.EMPTY
)

data class DayBarPoint(
    val date: String,
    val shortLabel: String,
    val calories: Int,
    val protein: Int,
    val carbs: Int,
    val fat: Int
)

data class HistoryUiState(
    val days7: List<DayBarPoint> = emptyList(),
    val days30: List<DayBarPoint> = emptyList(),
    val streakDays: Int = 0,
    val avg7Kcal: Int = 0,
    val avg30Kcal: Int = 0,
    val targetKcal: Int = 2000,
    val weights: List<WeightLogEntity> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val localCatalog = LocalProductCatalog(application)
    private val offClient = OpenFoodFactsClient()
    private val aiClient = AiServiceClient(application, localCatalog)
    private val vault = SecureApiKeyVault(application)
    private val settings = SettingsDataStore(application)
    private val repo = NutritionRepository(db, localCatalog, offClient, aiClient, vault, settings)

    private val _selectedDate = MutableStateFlow(NutritionRepository.todayIso())
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    val todayUiState: StateFlow<TodayUiState> = _selectedDate
        .flatMapLatest { date ->
            combine(
                repo.profile,
                repo.observeEntriesForDate(date),
                repo.observeActivityForDate(date)
            ) { profile, entries, activeCalories ->
                val targets = CalorieCalculator.calculate(profile, activeCalories)
                val eatenKcal = entries.sumOf { it.calories }.roundToInt()
                val eatenProtein = entries.sumOf { it.protein }
                val eatenCarbs = entries.sumOf { it.carbs }
                val eatenFat = entries.sumOf { it.fat }
                val fibers = entries.mapNotNull { it.fiber }
                val sugars = entries.mapNotNull { it.sugar }
                val salts = entries.mapNotNull { it.salt }
                val micros = entries.fold(MicroNutrients.EMPTY) { acc, entry ->
                    acc + repo.parseMicros(entry.microsJson)
                }
                val grouped = MealType.entries.associateWith { meal ->
                    entries.filter { it.mealType == meal.name }
                }
                TodayUiState(
                    date = date,
                    dateLabel = NutritionRepository.formatGermanDateShort(date),
                    isToday = date == NutritionRepository.todayIso(),
                    profile = profile,
                    targets = targets,
                    entries = entries,
                    entriesByMeal = grouped,
                    eatenKcal = eatenKcal,
                    remainingKcal = targets.targetKcal - eatenKcal,
                    eatenProtein = eatenProtein,
                    eatenCarbs = eatenCarbs,
                    eatenFat = eatenFat,
                    eatenFiber = if (fibers.isEmpty()) null else fibers.sum(),
                    eatenSugar = if (sugars.isEmpty()) null else sugars.sum(),
                    eatenSalt = if (salts.isEmpty()) null else salts.sum(),
                    dailyMicros = micros
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TodayUiState())

    private val thirtyDaysAgo: String
        get() = NutritionRepository.offsetDate(NutritionRepository.todayIso(), -29)

    val historyUiState: StateFlow<HistoryUiState> = combine(
        repo.observeDailySummariesSince(thirtyDaysAgo),
        repo.loggedDatesDesc,
        repo.allWeights,
        repo.profile
    ) { summaries, loggedDates, weights, profile ->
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
        val target = CalorieCalculator.calculate(profile, 0).targetKcal

        HistoryUiState(
            days7 = last7,
            days30 = full30,
            streakDays = NutritionRepository.calculateStreak(loggedDates),
            avg7Kcal = if (nonZero7.isEmpty()) 0 else nonZero7.map { it.calories }.average().roundToInt(),
            avg30Kcal = if (nonZero30.isEmpty()) 0 else nonZero30.map { it.calories }.average().roundToInt(),
            targetKcal = target,
            weights = weights
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HistoryUiState())

    val favorites: StateFlow<List<FavoriteFoodEntity>> = repo.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recents: StateFlow<List<FavoriteFoodEntity>> = repo.recents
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

    private val _aiState = MutableStateFlow<AiEstimationState>(AiEstimationState.Idle)
    val aiState: StateFlow<AiEstimationState> = _aiState.asStateFlow()

    private val _isRefreshingModels = MutableStateFlow(false)
    val isRefreshingModels: StateFlow<Boolean> = _isRefreshingModels.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var searchJob: Job? = null
    private var aiJob: Job? = null

    init {
        viewModelScope.launch {
            repo.ensureDefaultProfile()
            _localProductCount.value = repo.localCatalogCount()
            _searchResults.value = repo.searchProducts("")
            // Auto-refresh Free-Tier models silently if a key is present and cache > 24h
            val summary = vaultSummary.value
            if (summary.hasKey(AiProvider.GOOGLE)) {
                repo.refreshModelsIfNeeded(AiProvider.GOOGLE, force = false)
            }
            if (summary.hasKey(AiProvider.GROQ)) {
                repo.refreshModelsIfNeeded(AiProvider.GROQ, force = false)
            }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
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

    fun saveActiveCalories(activeCalories: Int) {
        viewModelScope.launch {
            repo.saveActiveCalories(_selectedDate.value, activeCalories)
            showToast("Aktivkalorien gespeichert")
        }
    }

    fun saveProfile(profile: UserProfileEntity) {
        viewModelScope.launch {
            repo.saveProfile(profile)
            showToast("Profil aktualisiert")
        }
    }

    fun logWeight(weightKg: Double, date: String = NutritionRepository.todayIso()) {
        viewModelScope.launch {
            repo.logWeight(date, weightKg)
            showToast("Gewicht gespeichert (${"%.1f".format(weightKg)} kg)")
        }
    }

    fun deleteWeight(date: String) {
        viewModelScope.launch { repo.deleteWeight(date) }
    }

    fun deleteFoodEntry(id: Long) {
        viewModelScope.launch { repo.deleteEntry(id) }
    }

    fun copyYesterdayMeal(mealType: MealType) {
        viewModelScope.launch {
            val count = repo.copyYesterdayMeal(_selectedDate.value, mealType)
            if (count > 0) {
                showToast("$count Einträge von gestern übernommen")
            } else {
                showToast("Gestern gab es bei ${mealType.label} keine Einträge")
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (query.trim().length >= 2) delay(280L)
            _isSearching.value = true
            _searchResults.value = repo.searchProducts(query)
            _isSearching.value = false
        }
    }

    fun lookupBarcode(barcode: String) {
        viewModelScope.launch {
            _isSearching.value = true
            val found = repo.lookupBarcode(barcode)
            _isSearching.value = false
            if (found != null) {
                _scannedProduct.value = found
            } else {
                showToast("Barcode $barcode nicht gefunden")
            }
        }
    }

    fun clearScannedProduct() {
        _scannedProduct.value = null
    }

    fun addProductToMeal(
        product: SearchProduct,
        mealType: MealType,
        grams: Double,
        markFavorite: Boolean
    ) {
        viewModelScope.launch {
            repo.addSearchProductEntry(_selectedDate.value, mealType, product, grams, markFavorite)
            showToast("${product.name} eingetragen")
        }
    }

    fun addFavoriteToMeal(fav: FavoriteFoodEntity, mealType: MealType, grams: Double) {
        val product = repo.favoriteToSearchProduct(fav)
        addProductToMeal(product, mealType, grams, markFavorite = fav.isFavorite)
    }

    fun toggleFavorite(fav: FavoriteFoodEntity) {
        viewModelScope.launch { repo.toggleFavorite(fav.id, !fav.isFavorite) }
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
            showToast("$name gespeichert")
        }
    }

    // --- AI Settings & Vault ---

    fun selectAiProvider(provider: AiProvider) {
        viewModelScope.launch {
            repo.setAiProvider(provider)
            if (vaultSummary.value.hasKey(provider)) {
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
            showToast("${provider.displayName}-Key verschlüsselt gespeichert")
            refreshModels(provider, force = true)
        } else {
            showToast("Bitte einen gültigen API-Key eingeben")
        }
    }

    fun deleteApiKey(provider: AiProvider) {
        repo.deleteApiKey(provider)
        showToast("${provider.displayName}-Key entfernt")
    }

    fun refreshModels(provider: AiProvider, force: Boolean = true) {
        viewModelScope.launch {
            _isRefreshingModels.value = true
            val res = repo.refreshModelsIfNeeded(provider, force = force)
            _isRefreshingModels.value = false
            res.onSuccess { list ->
                if (force) {
                    showToast("${list.size} Free-Tier-Modelle geladen")
                }
            }.onFailure { err ->
                if (force) {
                    showToast(err.message ?: "Modelle konnten nicht geladen werden")
                }
            }
        }
    }

    // --- AI Estimation (runs ONLY when explicitly tapped by user) ---

    fun resetAiState() {
        aiJob?.cancel()
        _aiState.value = AiEstimationState.Idle
    }

    fun startAiEstimation(userText: String, photoUri: Uri?) {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            val startMs = System.currentTimeMillis()
            var currentPhase = "Vorbereitung…"
            var currentProgress = 0.08f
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
                    onPhase = { phase, progress ->
                        currentPhase = phase
                        currentProgress = progress
                    }
                )
                ticker.cancel()
                _aiState.value = AiEstimationState.Success(result)
            } catch (e: Exception) {
                ticker.cancel()
                val elapsed = (System.currentTimeMillis() - startMs) / 1000.0
                _aiState.value = AiEstimationState.Error(
                    message = e.message ?: "Schätzung fehlgeschlagen.",
                    elapsedSeconds = elapsed
                )
            }
        }
    }

    fun updateAiEstimatedItem(updated: AiEstimatedItem) {
        val current = _aiState.value as? AiEstimationState.Success ?: return
        val newList = current.result.items.map { if (it.id == updated.id) updated else it }
        _aiState.value = AiEstimationState.Success(current.result.copy(items = newList))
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
            showToast("${current.result.items.size} Einträge gespeichert")
            _aiState.value = AiEstimationState.Idle
        }
    }
}
