package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AiProvider
import com.example.data.model.MealType
import com.example.ui.components.AppTab
import com.example.ui.components.LiquidGlassNavBar
import com.example.ui.components.springClickable
import com.example.ui.screens.AddFoodChooserSheet
import com.example.ui.screens.AddFoodMode
import com.example.ui.screens.AiEstimationSheet
import com.example.ui.screens.ApiKeyVaultSheet
import com.example.ui.screens.BarcodeCameraOverlay
import com.example.ui.screens.BreakdownDetailSheet
import com.example.ui.screens.BreakdownSheetType
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ManualEntrySheet
import com.example.ui.screens.MicronutrientsDetailSheet
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SearchBarcodeSheet
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.WeightEntrySheet
import com.example.ui.theme.KlarKalTheme
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            KlarKalTheme {
                KlarKalApp()
            }
        }
    }
}

@Composable
private fun KlarKalApp(
    viewModel: MainViewModel = viewModel()
) {
    val glass = LocalGlassTokens.current

    val todayState by viewModel.todayUiState.collectAsStateWithLifecycle()
    val historyState by viewModel.historyUiState.collectAsStateWithLifecycle()
    val aiSettings by viewModel.aiSettings.collectAsStateWithLifecycle()
    val vaultSummary by viewModel.vaultSummary.collectAsStateWithLifecycle()
    val localProductCount by viewModel.localProductCount.collectAsStateWithLifecycle()
    val isRefreshingModels by viewModel.isRefreshingModels.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val scannedProduct by viewModel.scannedProduct.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val recents by viewModel.recents.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.HEUTE) }
    var slideDirection by remember { mutableIntStateOf(1) }
    var chromeVisible by remember { mutableStateOf(true) }

    // Scroll states per tab so each tab preserves its scroll position
    val todayListState = rememberLazyListState()
    val historyListState = rememberLazyListState()
    val profileListState = rememberLazyListState()

    // Sheet states
    var breakdownSheet by remember { mutableStateOf<BreakdownSheetType?>(null) }
    var showMicrosSheet by remember { mutableStateOf(false) }
    var showWeightSheet by remember { mutableStateOf(false) }
    var vaultSheetProvider by remember { mutableStateOf<AiProvider?>(null) }
    var activeAddMode by remember { mutableStateOf<AddFoodMode?>(null) }
    var selectedMeal by remember { mutableStateOf(MealType.MITTAGESSEN) }
    var showBarcodeScanner by remember { mutableStateOf(false) }

    // Hide floating Liquid Glass bar on scroll down, reveal on scroll up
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
        // Live Directional Tab Content Transition
        AnimatedContent(
            targetState = currentTab,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            transitionSpec = {
                val dir = slideDirection
                (slideInHorizontally(
                    initialOffsetX = { fullWidth -> (fullWidth * 0.28f * dir).toInt() },
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 360f)
                ) + fadeIn(spring(stiffness = 380f))) togetherWith
                    (slideOutHorizontally(
                        targetOffsetX = { fullWidth -> (-fullWidth * 0.22f * dir).toInt() },
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                    ) + fadeOut(spring(stiffness = 420f)))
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
                        listState = todayListState,
                        onPrevDay = { viewModel.shiftDate(-1) },
                        onNextDay = { viewModel.shiftDate(1) },
                        onJumpToday = { viewModel.jumpToToday() },
                        onOpenBreakdown = { breakdownSheet = it },
                        onAddToMeal = { meal ->
                            selectedMeal = meal
                            activeAddMode = AddFoodMode.MENU
                        },
                        onCopyYesterday = { viewModel.copyYesterdayMeal(it) },
                        onDeleteEntry = { viewModel.deleteFoodEntry(it) },
                        onOpenMicrosDetail = { showMicrosSheet = true }
                    )

                    AppTab.VERLAUF -> HistoryScreen(
                        state = historyState,
                        listState = historyListState,
                        onOpenWeightSheet = { showWeightSheet = true },
                        onDeleteWeight = { viewModel.deleteWeight(it) }
                    )

                    AppTab.PROFIL -> ProfileScreen(
                        profile = todayState.profile,
                        aiSettings = aiSettings,
                        vaultSummary = vaultSummary,
                        localProductCount = localProductCount,
                        isRefreshingModels = isRefreshingModels,
                        listState = profileListState,
                        onSaveProfile = { viewModel.saveProfile(it) },
                        onSelectProvider = { viewModel.selectAiProvider(it) },
                        onSelectModel = { p, m -> viewModel.selectAiModel(p, m) },
                        onRefreshModels = { viewModel.refreshModels(it, force = true) },
                        onOpenKeySheet = { vaultSheetProvider = it },
                        onDeleteKey = { viewModel.deleteApiKey(it) }
                    )
                }
            }
        }

        // Floating Plus Button (Liquid Glass) on Today screen
        val fabVisible = currentTab == AppTab.HEUTE && chromeVisible
        val fabOffsetY by animateDpAsState(
            targetValue = if (fabVisible) 0.dp else 110.dp,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
            label = "fabHideY"
        )
        val fabAlpha by animateFloatAsState(
            targetValue = if (fabVisible) 1f else 0f,
            animationSpec = spring(stiffness = 380f),
            label = "fabHideAlpha"
        )

        if (currentTab == AppTab.HEUTE) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 18.dp, bottom = 92.dp)
                    .offset(y = fabOffsetY)
                    .graphicsLayer { alpha = fabAlpha }
                    .size(56.dp)
                    .shadow(
                        elevation = 16.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.55f),
                        spotColor = Color.Black.copy(alpha = 0.70f)
                    )
                    .springClickable(CircleShape) { activeAddMode = AddFoodMode.MENU }
                    .background(glass.mint)
                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                    .drawWithContent {
                        drawContent()
                        drawLine(
                            color = Color.White.copy(alpha = 0.45f),
                            start = Offset(size.width * 0.28f, 1.dp.toPx()),
                            end = Offset(size.width * 0.72f, 1.dp.toPx()),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    .testTag("today_plus_fab"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Essen eintragen",
                    tint = Color(0xFF06160B),
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        // Floating Liquid Glass Pill Bottom Navigation Bar
        LiquidGlassNavBar(
            selectedTab = currentTab,
            isVisible = chromeVisible,
            onSelectTab = { newTab, dir ->
                slideDirection = dir
                currentTab = newTab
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
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .shadow(12.dp, RoundedCornerShape(22.dp))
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
            onSaveActive = { viewModel.saveActiveCalories(it) }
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
            onSave = { viewModel.logWeight(it) }
        )

        ApiKeyVaultSheet(
            provider = vaultSheetProvider,
            onDismiss = { vaultSheetProvider = null },
            onSaveKey = { p, raw -> viewModel.saveApiKey(p, raw) }
        )

        AddFoodChooserSheet(
            visible = activeAddMode == AddFoodMode.MENU,
            selectedMeal = selectedMeal,
            onSelectMeal = { selectedMeal = it },
            onChooseMode = { mode -> activeAddMode = mode },
            onDismiss = { activeAddMode = null }
        )

        SearchBarcodeSheet(
            visible = activeAddMode == AddFoodMode.SEARCH_BARCODE,
            selectedMeal = selectedMeal,
            query = searchQuery,
            results = searchResults,
            favorites = favorites,
            recents = recents,
            isSearching = isSearching,
            scannedProduct = scannedProduct,
            onSelectMeal = { selectedMeal = it },
            onQueryChange = { viewModel.updateSearchQuery(it) },
            onLookupBarcode = { viewModel.lookupBarcode(it) },
            onOpenCameraScanner = { showBarcodeScanner = true },
            onClearScanned = { viewModel.clearScannedProduct() },
            onAddProduct = { prod, meal, grams, fav ->
                viewModel.addProductToMeal(prod, meal, grams, fav)
            },
            onAddFavorite = { fav, meal, grams ->
                viewModel.addFavoriteToMeal(fav, meal, grams)
            },
            onToggleFavorite = { viewModel.toggleFavorite(it) },
            onDismiss = { activeAddMode = null }
        )

        ManualEntrySheet(
            visible = activeAddMode == AddFoodMode.MANUAL,
            selectedMeal = selectedMeal,
            onSelectMeal = { selectedMeal = it },
            onSave = { meal, name, g, kcal, p, c, f, fib, sug, salt, fav ->
                viewModel.addManualFood(meal, name, g, kcal, p, c, f, fib, sug, salt, fav)
            },
            onDismiss = { activeAddMode = null }
        )

        AiEstimationSheet(
            visible = activeAddMode == AddFoodMode.PHOTO || activeAddMode == AddFoodMode.WRITE,
            photoMode = activeAddMode == AddFoodMode.PHOTO,
            selectedMeal = selectedMeal,
            aiSettings = aiSettings,
            aiState = aiState,
            onSelectMeal = { selectedMeal = it },
            onStartEstimation = { txt, uri -> viewModel.startAiEstimation(txt, uri) },
            onUpdateItem = { viewModel.updateAiEstimatedItem(it) },
            onRemoveItem = { viewModel.removeAiEstimatedItem(it) },
            onSaveItems = { viewModel.saveAiEstimatedItems(it) },
            onReset = { viewModel.resetAiState() },
            onDismiss = { activeAddMode = null }
        )

        // Fullscreen Camera Barcode Scanner Overlay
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
