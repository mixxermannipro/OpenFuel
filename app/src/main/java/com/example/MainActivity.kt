package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.FoodEntryEntity
import com.example.data.model.AiProvider
import com.example.data.model.MealType
import com.example.data.model.SearchProduct
import com.example.ui.components.AppTab
import com.example.ui.components.DisplayRefreshRateHelper
import com.example.ui.components.LiquidGlassNavBar
import com.example.ui.components.LocalReducedMotion
import com.example.ui.components.ProvideReducedMotion
import com.example.ui.components.springClickable
import com.example.ui.i18n.ProvideAppLocalization
import com.example.ui.i18n.tr
import com.example.ui.screens.AddFoodChooserSheet
import com.example.ui.screens.AddFoodMode
import com.example.ui.screens.AiEstimationSheet
import com.example.ui.screens.ApiKeyVaultSheet
import com.example.ui.screens.BarcodeCameraOverlay
import com.example.ui.screens.BreakdownDetailSheet
import com.example.ui.screens.BreakdownSheetType
import com.example.ui.screens.EditFoodEntrySheet
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MacroCoachSheet
import com.example.ui.screens.ManualEntrySheet
import com.example.ui.screens.MicronutrientsDetailSheet
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProfileSubmenu
import com.example.ui.screens.RecipesScreen
import com.example.ui.screens.SearchBarcodeSheet
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.WeightEntrySheet
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.OpenFuelTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.widget.OpenFuelWidgetProvider
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val openAddSignal = mutableIntStateOf(0)
    private val resumeSignal = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.getBooleanExtra(OpenFuelWidgetProvider.EXTRA_OPEN_ADD, false) == true) {
            openAddSignal.intValue++
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        DisplayRefreshRateHelper.enableHighRefreshRate(this)
        setContent {
            val vm: MainViewModel = viewModel()
            val prefs by vm.appPreferences.collectAsStateWithLifecycle()

            OpenFuelTheme(
                themeMode = prefs.themeMode,
                designStyle = prefs.designStyle,
                accentColor = prefs.accentColor
            ) {
                val isDark = LocalGlassTokens.current.isDark
                LaunchedEffect(isDark) {
                    if (isDark) {
                        enableEdgeToEdge(
                            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        )
                    } else {
                        enableEdgeToEdge(
                            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
                            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        )
                    }
                }
                ProvideReducedMotion {
                    ProvideAppLocalization(language = prefs.language, units = prefs.units) {
                        OpenFuelApp(
                            viewModel = vm,
                            widgetOpenAddSignal = openAddSignal.intValue,
                            resumeSignal = resumeSignal.intValue
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        DisplayRefreshRateHelper.enableHighRefreshRate(this)
        resumeSignal.intValue++
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(OpenFuelWidgetProvider.EXTRA_OPEN_ADD, false)) {
            openAddSignal.intValue++
        }
    }
}

@Composable
private fun OpenFuelApp(
    viewModel: MainViewModel,
    widgetOpenAddSignal: Int,
    resumeSignal: Int
) {
    val glass = LocalGlassTokens.current
    val reducedMotion = LocalReducedMotion.current

    val appPreferences by viewModel.appPreferences.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val todayState by viewModel.todayUiState.collectAsStateWithLifecycle()
    val historyState by viewModel.historyUiState.collectAsStateWithLifecycle()
    val recipes by viewModel.recipes.collectAsStateWithLifecycle()
    val aiSettings by viewModel.aiSettings.collectAsStateWithLifecycle()
    val aiDraft by viewModel.aiDraft.collectAsStateWithLifecycle()
    val vaultSummary by viewModel.vaultSummary.collectAsStateWithLifecycle()
    val keyTestState by viewModel.keyTestState.collectAsStateWithLifecycle()
    val localProductCount by viewModel.localProductCount.collectAsStateWithLifecycle()
    val isRefreshingModels by viewModel.isRefreshingModels.collectAsStateWithLifecycle()
    val healthStatus by viewModel.healthConnectStatus.collectAsStateWithLifecycle()
    val grantedHealthPermissions by viewModel.grantedHealthPermissions.collectAsStateWithLifecycle()
    val isSyncingHealth by viewModel.isSyncingHealthConnect.collectAsStateWithLifecycle()
    val pendingBackupPreview by viewModel.pendingBackupPreview.collectAsStateWithLifecycle()
    val backupError by viewModel.backupError.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val searchRemoteStatus by viewModel.searchRemoteStatus.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val isSavingEntry by viewModel.isSavingEntry.collectAsStateWithLifecycle()
    val scannedProduct by viewModel.scannedProduct.collectAsStateWithLifecycle()
    val barcodeOutcome by viewModel.barcodeOutcome.collectAsStateWithLifecycle()
    val lastBarcodeNotFound by viewModel.lastBarcodeNotFound.collectAsStateWithLifecycle()
    val pendingLabelBarcode by viewModel.pendingLabelBarcode.collectAsStateWithLifecycle()
    val pendingLabelDraft by viewModel.pendingLabelDraft.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val recents by viewModel.recents.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val macroCoachState by viewModel.macroCoachState.collectAsStateWithLifecycle()
    val undoCandidate by viewModel.undoEntryCandidate.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    LaunchedEffect(resumeSignal) {
        if (resumeSignal > 0) {
            viewModel.refreshHealthConnectPermissions()
        }
    }

    var currentTab by remember { mutableStateOf(AppTab.HEUTE) }
    var slideDirection by remember { mutableIntStateOf(1) }
    var chromeVisible by remember { mutableStateOf(true) }
    var profileInitialSubmenu by remember { mutableStateOf<ProfileSubmenu?>(null) }

    val todayListState = rememberLazyListState()
    val historyListState = rememberLazyListState()
    val recipesListState = rememberLazyListState()
    val profileListState = rememberLazyListState()

    // Sheet states
    var breakdownSheet by remember { mutableStateOf<BreakdownSheetType?>(null) }
    var showMicrosSheet by remember { mutableStateOf(false) }
    var showWeightSheet by remember { mutableStateOf(false) }
    var showMacroCoach by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<FoodEntryEntity?>(null) }
    var vaultSheetProvider by remember { mutableStateOf<AiProvider?>(null) }
    var activeAddMode by remember { mutableStateOf<AddFoodMode?>(null) }
    var initialSearchPickedProduct by remember { mutableStateOf<SearchProduct?>(null) }
    var openPhotoInLabelMode by remember { mutableStateOf(false) }
    var selectedMeal by remember { mutableStateOf(MealType.MITTAGESSEN) }
    var showBarcodeScanner by remember { mutableStateOf(false) }

    // Widget deep-link opens Recents & Favorites quick-log chooser directly
    LaunchedEffect(widgetOpenAddSignal) {
        if (widgetOpenAddSignal > 0) {
            currentTab = AppTab.HEUTE
            chromeVisible = true
            openPhotoInLabelMode = false
            activeAddMode = AddFoodMode.MENU
        }
    }

    BackHandler(enabled = currentTab != AppTab.HEUTE) {
        slideDirection = -1
        currentTab = AppTab.HEUTE
    }

    // Hide floating Liquid Glass dock on scroll down, reveal smoothly on scroll up
    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            private var accumulated = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy < -4f) {
                    accumulated += dy
                    if (accumulated < -32f) {
                        chromeVisible = false
                        accumulated = 0f
                    }
                } else if (dy > 4f) {
                    accumulated += dy
                    if (accumulated > 24f) {
                        chromeVisible = true
                        accumulated = 0f
                    }
                }
                return Offset.Zero
            }
        }
    }

    LaunchedEffect(currentTab) {
        chromeVisible = true
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2600L)
            viewModel.clearToast()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(glass.canvas)
            .nestedScroll(nestedScrollConnection)
    ) {
        // Live Directional Tab Content Transition (instant when reduced motion is enabled)
        AnimatedContent(
            targetState = currentTab,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                    val dir = slideDirection
                    (slideInHorizontally(
                        initialOffsetX = { fullWidth -> (fullWidth * 0.26f * dir).toInt() },
                        animationSpec = spring(dampingRatio = 0.74f, stiffness = 360f)
                    ) + fadeIn(spring(stiffness = 380f))) togetherWith
                        (slideOutHorizontally(
                            targetOffsetX = { fullWidth -> (-fullWidth * 0.20f * dir).toInt() },
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f)
                        ) + fadeOut(spring(stiffness = 420f)))
                }
            },
            label = "tabContentTransition"
        ) { tab ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                when (tab) {
                    AppTab.HEUTE -> TodayScreen(
                        state = todayState,
                        appPreferences = appPreferences,
                        isOnline = isOnline,
                        listState = todayListState,
                        onPrevDay = { viewModel.shiftDate(-1) },
                        onNextDay = { viewModel.shiftDate(1) },
                        onJumpToday = { viewModel.jumpToToday() },
                        onOpenBreakdown = { breakdownSheet = it },
                        onAddToMeal = { meal ->
                            selectedMeal = meal
                            openPhotoInLabelMode = false
                            activeAddMode = AddFoodMode.MENU
                        },
                        onCopyYesterday = { viewModel.copyYesterdayMeal(it) },
                        onCopyFullDay = { viewModel.copyFullDayFromYesterday() },
                        onToggleRestDay = { viewModel.toggleTodayRestDay() },
                        onEditEntry = { editingEntry = it },
                        onDeleteEntry = { viewModel.deleteFoodEntryWithUndo(it) },
                        onOpenMicrosDetail = { showMicrosSheet = true },
                        onOpenMacroCoach = {
                            viewModel.resetMacroCoach()
                            showMacroCoach = true
                        },
                        onToggleFasting = { viewModel.toggleFasting(appPreferences.fastingTargetHours) },
                        onAddWater = { viewModel.addWater(it) },
                        onOpenQuickAdd = {
                            openPhotoInLabelMode = false
                            activeAddMode = AddFoodMode.MENU
                        },
                        onOpenGoalsSettings = {
                            profileInitialSubmenu = ProfileSubmenu.BODY_GOALS
                            slideDirection = 1
                            currentTab = AppTab.PROFIL
                        }
                    )

                    AppTab.VERLAUF -> HistoryScreen(
                        state = historyState,
                        listState = historyListState,
                        onOpenWeightSheet = { showWeightSheet = true },
                        onDeleteWeight = { viewModel.deleteWeight(it) },
                        onOpenDate = { isoDate ->
                            viewModel.selectDate(isoDate)
                            slideDirection = -1
                            currentTab = AppTab.HEUTE
                        }
                    )

                    AppTab.REZEPTE -> RecipesScreen(
                        recipes = recipes,
                        searchResults = searchResults,
                        searchQuery = searchQuery,
                        listState = recipesListState,
                        selectedDate = todayState.date,
                        isSaving = isSavingEntry,
                        onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                        onSaveRecipe = { viewModel.saveRecipe(it) },
                        onDeleteRecipe = { viewModel.deleteRecipe(it) },
                        onLogRecipe = { recipe, meal, servings, date, onSaved ->
                            viewModel.logRecipeServing(recipe, meal, servings, date, onSaved)
                        }
                    )

                    AppTab.PROFIL -> ProfileScreen(
                        todayState = todayState,
                        adaptiveInsight = todayState.adaptiveInsight,
                        appPreferences = appPreferences,
                        aiSettings = aiSettings,
                        vaultSummary = vaultSummary,
                        keyTestState = keyTestState,
                        localProductCount = localProductCount,
                        isRefreshingModels = isRefreshingModels,
                        healthConnectStatus = healthStatus,
                        healthConnectPermissions = viewModel.healthConnect.requiredPermissions,
                        grantedHealthPermissions = grantedHealthPermissions,
                        healthReadPermissions = viewModel.healthConnect.readPermissions,
                        healthWritePermissions = viewModel.healthConnect.writePermissions,
                        isSyncingHealthConnect = isSyncingHealth,
                        pendingBackupPreview = pendingBackupPreview,
                        backupError = backupError,
                        initialSubmenu = profileInitialSubmenu,
                        onConsumedInitialSubmenu = { profileInitialSubmenu = null },
                        listState = profileListState,
                        onSaveProfile = { viewModel.saveProfile(it) },
                        onToggleGoalEnabled = { viewModel.setGoalEnabled(it) },
                        onToggleAdaptive = { viewModel.setAdaptiveEnabled(it) },
                        onHealthConnectPermissionResult = { viewModel.onHealthConnectPermissionResult(it) },
                        onRefreshHealthConnect = { viewModel.refreshHealthConnectPermissions() },
                        onDisableHealthConnect = { viewModel.disableHealthConnect() },
                        onSyncHealthConnect = { viewModel.syncHealthConnectNow(showFeedback = true) },
                        onUseHealthConnectActive = { viewModel.clearManualActiveOverride() },
                        onSelectTheme = { viewModel.setThemeMode(it) },
                        onSelectDesignStyle = { viewModel.setDesignStyle(it) },
                        onSelectAccentColor = { viewModel.setAccentColor(it) },
                        onSelectLanguage = { viewModel.setLanguage(it) },
                        onSelectUnits = { viewModel.setUnits(it) },
                        onToggleShowBreakdown = { viewModel.setShowBreakdownBar(it) },
                        onToggleShowSteps = { viewModel.setShowStepsStrip(it) },
                        onToggleShowQuickActions = { viewModel.setShowQuickActions(it) },
                        onToggleShowMacroCoach = { viewModel.setShowMacroCoach(it) },
                        onToggleShowMicros = { viewModel.setShowMicronutrients(it) },
                        onToggleFasting = { viewModel.setFastingEnabled(it) },
                        onToggleWater = { viewModel.setWaterEnabled(it) },
                        onToggleReminders = { viewModel.setRemindersEnabled(it) },
                        onExportJson = { viewModel.exportJson(it) },
                        onExportCsv = { viewModel.exportCsv(it) },
                        onImportJson = { viewModel.inspectBackupJson(it) },
                        onConfirmBackupImport = { viewModel.confirmBackupImport(it) },
                        onDismissBackupPreview = { viewModel.dismissBackupPreview() },
                        onClearBackupError = { viewModel.clearBackupError() },
                        onDeleteAllLocalData = { viewModel.deleteAllLocalData() },
                        onSelectProvider = { viewModel.selectAiProvider(it) },
                        onSelectModel = { p, m -> viewModel.selectAiModel(p, m) },
                        onSaveCustomBaseUrl = { viewModel.setCustomAiBaseUrl(it) },
                        onRefreshModels = { viewModel.refreshModels(it, force = true) },
                        onTestKey = { viewModel.testApiKey(it) },
                        onOpenKeySheet = { vaultSheetProvider = it },
                        onDeleteKey = { viewModel.deleteApiKey(it) }
                    )
                }
            }
        }

        // Undo Delete Floating Liquid Glass Pill above the Dock
        AnimatedVisibility(
            visible = undoCandidate != null && activeAddMode == null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 96.dp, start = 20.dp, end = 20.dp),
            enter = if (reducedMotion) fadeIn(snap()) else slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = if (reducedMotion) fadeOut(snap()) else slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            val candidate = undoCandidate
            if (candidate != null) {
                Row(
                    modifier = Modifier
                        .shadow(14.dp, RoundedCornerShape(20.dp), ambientColor = glass.shadowAmbient, spotColor = glass.shadowSpot)
                        .clip(RoundedCornerShape(20.dp))
                        .background(glass.surfaceElevated)
                        .border(0.75.dp, glass.topHighlight, RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = tr(R.string.toast_deleted_entry, candidate.name),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textPrimary
                    )
                    Box(
                        modifier = Modifier
                            .springClickable(RoundedCornerShape(10.dp)) { viewModel.undoDeleteEntry() }
                            .background(glass.mintContainer)
                            .testTag("undo_delete_button")
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(tr(R.string.undo), style = MaterialTheme.typography.labelMedium, color = glass.mint)
                    }
                }
            }
        }

        // Floating Liquid Glass Pill Dock — center (+) opens Recents & Favorites first without starting camera/network
        LiquidGlassNavBar(
            selectedTab = currentTab,
            isVisible = chromeVisible,
            isAddMenuOpen = false,
            onSelectTab = { newTab, dir ->
                slideDirection = dir
                currentTab = newTab
            },
            onToggleAddMenu = {
                openPhotoInLabelMode = false
                activeAddMode = AddFoodMode.MENU
            },
            onDismissAddMenu = {},
            onPickAddMode = { mode ->
                openPhotoInLabelMode = false
                activeAddMode = mode
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        // Subtle Liquid Glass Toast Pill at top
        AnimatedVisibility(
            visible = toastMessage != null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp, start = 20.dp, end = 20.dp),
            enter = if (reducedMotion) fadeIn(snap()) else slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = if (reducedMotion) fadeOut(snap()) else slideOutVertically(targetOffsetY = { -it }) + fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .shadow(12.dp, RoundedCornerShape(22.dp), ambientColor = glass.shadowAmbient, spotColor = glass.shadowSpot)
                    .clip(RoundedCornerShape(22.dp))
                    .background(glass.surfaceElevated)
                    .border(0.75.dp, glass.topHighlight, RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(
                    text = toastMessage.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.textPrimary
                )
            }
        }

        // --- Modal Liquid Glass Sheets ---

        BreakdownDetailSheet(
            sheetType = breakdownSheet,
            todayState = todayState,
            onDismiss = { breakdownSheet = null },
            onSaveDelta = { viewModel.updateCalorieDelta(it) },
            onSaveActive = { viewModel.saveActiveCalories(it) },
            onClearManualActiveOverride = { viewModel.clearManualActiveOverride() }
        )

        EditFoodEntrySheet(
            entry = editingEntry,
            isSaving = isSavingEntry,
            onSave = { updated, updateTemplate, onSaved ->
                viewModel.updateFoodEntry(updated, updateTemplate, onSaved)
            },
            onDelete = { viewModel.deleteFoodEntryWithUndo(it) },
            onDismiss = { editingEntry = null }
        )

        MacroCoachSheet(
            visible = showMacroCoach,
            todayState = todayState,
            coachState = macroCoachState,
            isOnline = isOnline,
            selectedMeal = selectedMeal,
            onSelectMeal = { selectedMeal = it },
            onRunCoach = { viewModel.runMacroCoach() },
            onLogSuggestion = { idea, meal -> viewModel.logMacroSuggestion(idea, meal) },
            onDismiss = { showMacroCoach = false }
        )

        MicronutrientsDetailSheet(
            visible = showMicrosSheet,
            state = todayState,
            onDismiss = { showMicrosSheet = false }
        )

        WeightEntrySheet(
            visible = showWeightSheet,
            currentWeightKg = todayState.profile.weightKg,
            onDismiss = { showWeightSheet = false },
            onSave = { kg, bf -> viewModel.logWeight(kg, bf) }
        )

        ApiKeyVaultSheet(
            provider = vaultSheetProvider,
            onDismiss = { vaultSheetProvider = null },
            onSaveKey = { p, raw -> viewModel.saveApiKey(p, raw) }
        )

        AddFoodChooserSheet(
            visible = activeAddMode == AddFoodMode.MENU,
            selectedMeal = selectedMeal,
            favorites = favorites,
            recents = recents,
            isSaving = isSavingEntry,
            onSelectMeal = { selectedMeal = it },
            onQuickLogFavorite = { fav, meal, onSaved ->
                viewModel.addFavoriteToMeal(fav, meal, fav.defaultGrams, todayState.date, onSaved)
            },
            onReviewFavorite = { fav ->
                initialSearchPickedProduct = viewModel.favoriteToSearchProduct(fav)
                activeAddMode = AddFoodMode.SEARCH_BARCODE
            },
            onOpenBarcodeDirect = {
                activeAddMode = AddFoodMode.SEARCH_BARCODE
                showBarcodeScanner = true
            },
            onChooseMode = { mode ->
                openPhotoInLabelMode = false
                activeAddMode = mode
            },
            onDismiss = { activeAddMode = null }
        )

        SearchBarcodeSheet(
            visible = activeAddMode == AddFoodMode.SEARCH_BARCODE,
            selectedMeal = selectedMeal,
            selectedDate = todayState.date,
            query = searchQuery,
            results = searchResults,
            favorites = favorites,
            recents = recents,
            localProductCount = localProductCount,
            isSearching = isSearching,
            isOnline = isOnline,
            isSaving = isSavingEntry,
            searchRemoteStatus = searchRemoteStatus,
            barcodeOutcome = barcodeOutcome,
            scannedProduct = scannedProduct,
            initialPickedProduct = initialSearchPickedProduct,
            lastBarcodeNotFound = lastBarcodeNotFound,
            onSelectMeal = { selectedMeal = it },
            onQueryChange = { viewModel.updateSearchQuery(it) },
            onLookupBarcode = { viewModel.lookupBarcode(it) },
            onOpenCameraScanner = { showBarcodeScanner = true },
            onOpenLabelScanner = { barcode ->
                viewModel.prepareLabelDialog(barcode)
                openPhotoInLabelMode = true
                activeAddMode = AddFoodMode.PHOTO
            },
            onClearScanned = { viewModel.clearScannedProduct() },
            onClearInitialPickedProduct = { initialSearchPickedProduct = null },
            onClearBarcodeNotFound = { viewModel.clearBarcodeNotFound() },
            onAddProduct = { prod, meal, grams, fav, date, onSaved ->
                viewModel.addProductToMeal(prod, meal, grams, fav, date, onSaved)
            },
            onAddFavorite = { fav, meal, grams, date, onSaved ->
                viewModel.addFavoriteToMeal(fav, meal, grams, date, onSaved)
            },
            onToggleFavorite = { viewModel.toggleFavorite(it) },
            onDismiss = { activeAddMode = null }
        )

        ManualEntrySheet(
            visible = activeAddMode == AddFoodMode.MANUAL,
            selectedMeal = selectedMeal,
            selectedDate = todayState.date,
            isSaving = isSavingEntry,
            onSelectMeal = { selectedMeal = it },
            onQuickAdd = { meal, kcal, protein, label, date, onSaved ->
                viewModel.addQuickCalorieEntry(meal, kcal, protein, label, date, onSaved)
            },
            onSave = { meal, name, g, kcal, p, c, f, fib, sug, salt, fav, brand, unitSym, gPerPiece, pUnk, cUnk, fUnk, date, onSaved ->
                viewModel.addManualFood(
                    mealType = meal,
                    name = name,
                    grams = g,
                    kcal = kcal,
                    protein = p,
                    carbs = c,
                    fat = f,
                    fiber = fib,
                    sugar = sug,
                    salt = salt,
                    saveAsFavorite = fav,
                    brand = brand,
                    unitSymbol = unitSym,
                    gramsPerPiece = gPerPiece,
                    proteinUnknown = pUnk,
                    carbsUnknown = cUnk,
                    fatUnknown = fUnk,
                    date = date,
                    onSaved = onSaved
                )
            },
            onDismiss = { activeAddMode = null }
        )

        AiEstimationSheet(
            visible = activeAddMode == AddFoodMode.PHOTO || activeAddMode == AddFoodMode.WRITE,
            photoMode = activeAddMode == AddFoodMode.PHOTO,
            initialLabelMode = openPhotoInLabelMode,
            initialBarcode = pendingLabelBarcode,
            initialPersonalDraft = pendingLabelDraft,
            selectedMeal = selectedMeal,
            selectedDate = todayState.date,
            aiSettings = aiSettings,
            aiState = aiState,
            aiDraft = aiDraft,
            hasActiveApiKey = vaultSummary.hasKey(aiSettings.selectedProvider),
            isOnline = isOnline,
            isSaving = isSavingEntry,
            onSelectMeal = { selectedMeal = it },
            onSaveDraft = { txt, uri, isLabel, date ->
                viewModel.saveAiDraft(txt, uri, isLabel, date)
            },
            onClearDraft = { viewModel.clearAiDraft() },
            onStartEstimation = { txt, uri, isLabel, barcode, date ->
                viewModel.startAiEstimation(txt, uri, isLabel, barcode, date)
            },
            onUpdateItem = { viewModel.updateAiEstimatedItem(it) },
            onAddCustomItem = { name, grams, kcal100, p100, c100, f100 ->
                viewModel.addCustomAiItem(name, grams, kcal100, p100, c100, f100)
            },
            onApplyAssumption = { viewModel.applyAiAssumptionDelta(it) },
            onRemoveItem = { viewModel.removeAiEstimatedItem(it) },
            onSaveItems = { meal, updateTemplates, date, onSaved ->
                viewModel.saveAiEstimatedItems(meal, updateTemplates, date, onSaved)
            },
            onOpenManualEntry = {
                viewModel.clearPendingLabelContext()
                openPhotoInLabelMode = false
                activeAddMode = AddFoodMode.MANUAL
            },
            onConfirmPersonalProduct = { draft, meal, portion, date, onSaved ->
                viewModel.confirmPersonalProduct(draft, meal, portion, date, onSaved)
            },
            onReset = { viewModel.resetAiState() },
            onDismiss = {
                viewModel.clearPendingLabelContext()
                openPhotoInLabelMode = false
                activeAddMode = null
            }
        )

        // Fullscreen Camera Barcode Scanner Overlay (launched ONLY after user selects Barcode)
        if (showBarcodeScanner) {
            BarcodeCameraOverlay(
                onBarcodeDetected = { code ->
                    showBarcodeScanner = false
                    viewModel.lookupBarcode(code)
                },
                onDismiss = { showBarcodeScanner = false }
            )
        }
    }
}
