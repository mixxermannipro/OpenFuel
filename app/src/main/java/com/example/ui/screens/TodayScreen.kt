package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.example.ui.components.LocalReducedMotion
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BreakfastDining
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppPreferencesState
import com.example.data.local.FoodEntryEntity
import com.example.data.model.FoodSource
import com.example.data.model.MealType
import com.example.data.repository.NutritionRepository
import com.example.domain.DailyNutritionTargets
import com.example.ui.components.AnimatedIntText
import com.example.ui.components.HapticEngine
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.StaggeredGlassAppear
import com.example.ui.components.springClickable
import com.example.ui.i18n.LocalAppFormatting
import com.example.ui.i18n.tr
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.viewmodel.TodayUiState
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

enum class BreakdownSheetType {
    CONSUMPTION, DELTA, ACTIVE, TARGET
}

@Composable
fun TodayScreen(
    state: TodayUiState,
    appPreferences: AppPreferencesState,
    isOnline: Boolean,
    listState: LazyListState,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onJumpToday: () -> Unit,
    onOpenBreakdown: (BreakdownSheetType) -> Unit,
    onAddToMeal: (MealType) -> Unit,
    onCopyYesterday: (MealType) -> Unit,
    onCopyFullDay: () -> Unit,
    onToggleRestDay: () -> Unit,
    onEditEntry: (FoodEntryEntity) -> Unit,
    onDeleteEntry: (FoodEntryEntity) -> Unit,
    onOpenMicrosDetail: () -> Unit,
    onOpenMacroCoach: () -> Unit,
    onToggleFasting: () -> Unit,
    onAddWater: (Int) -> Unit,
    onOpenQuickAdd: () -> Unit = {},
    onOpenGoalsSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val todayIso = remember(state.date) { NutritionRepository.todayIso() }
    val yesterdayIso = remember(todayIso) { NutritionRepository.offsetDate(todayIso, -1) }
    val localizedDateTitle = fmt.formatShortDate(
        isoDate = state.date,
        todayIso = todayIso,
        yesterdayIso = yesterdayIso,
        todayWord = tr(R.string.today),
        yesterdayWord = tr(R.string.yesterday)
    )
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = navBottomPadding + 148.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Honest offline indicator pill when device is offline
        if (!isOnline) {
            item(key = "offline_pill") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(glass.subtleFill)
                        .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = glass.textSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = tr(R.string.offline_banner),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }
            }
        }

        // Compact Date Header
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = localizedDateTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tr(R.string.goal_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!state.isToday) {
                        Box(
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .springClickable(RoundedCornerShape(14.dp), onClick = onJumpToday)
                                .background(glass.mintContainer)
                                .border(0.75.dp, glass.mint.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = tr(R.string.today),
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.mint
                            )
                        }
                    }
                    IconButton(
                        onClick = onPrevDay,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("today_prev_day")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = tr(R.string.prev_day),
                            tint = glass.textPrimary
                        )
                    }
                    IconButton(
                        onClick = onNextDay,
                        enabled = !state.isToday,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("today_next_day")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = tr(R.string.next_day),
                            tint = if (state.isToday) glass.textTertiary else glass.textPrimary
                        )
                    }
                }
            }
        }

        // Hero Calorie Ring (when goal enabled) or Calm Logged Summary (when no goal set)
        item(key = "hero_ring") {
            if (state.goalEnabled) {
                CalorieHeroCard(state = state)
            } else {
                LoggedSummaryCard(
                    state = state,
                    onOpenGoalsSettings = onOpenGoalsSettings
                )
            }
        }

        // Empty day calm prompt ("Noch nichts eingetragen")
        if (state.isDayEmpty) {
            item(key = "empty_day_card") {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("today_empty_state_card"),
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = tr(R.string.today_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textPrimary
                        )
                        Text(
                            text = tr(R.string.today_empty_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        Button(
                            onClick = onOpenQuickAdd,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("today_empty_cta"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = glass.mint,
                                contentColor = glass.onAccent
                            )
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr(R.string.today_empty_cta), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Breakdown Bar: Verbrauch | Defizit/Aufbau › | Aktiv › | Essensziel (only when goal is enabled)
        if (state.goalEnabled && appPreferences.showBreakdownBar) {
            item(key = "breakdown_bar") {
                BreakdownStrip(
                    targets = state.targets,
                    steps = if (appPreferences.healthConnectEnabled && appPreferences.showStepsStrip) state.activity.steps else 0,
                    usingHealthConnect = appPreferences.showStepsStrip && state.usingHealthConnectActive,
                    hasActiveConflict = state.hasActiveCaloriesConflict,
                    onOpen = onOpenBreakdown
                )
            }
        }

        // Compact Day Utilities: Copy Full Day + Rest Day + single "Was kann ich noch essen?" (customizable)
        val showMacroCoachCard = state.goalEnabled && appPreferences.showMacroCoach && state.remainingKcal >= 150
        if (appPreferences.showQuickActions || showMacroCoachCard) {
            item(key = "day_utilities") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (appPreferences.showQuickActions) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .springClickable(RoundedCornerShape(16.dp), onClick = onCopyFullDay)
                                    .background(glass.surface)
                                    .border(0.75.dp, glass.border, RoundedCornerShape(16.dp))
                                    .testTag("today_copy_full_day")
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = glass.textSecondary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = tr(R.string.copy_full_day),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .springClickable(RoundedCornerShape(16.dp), onClick = onToggleRestDay)
                                    .background(if (state.isRestDay) glass.mintContainer else glass.surface)
                                    .border(
                                        0.75.dp,
                                        if (state.isRestDay) glass.mint.copy(alpha = 0.45f) else glass.border,
                                        RoundedCornerShape(16.dp)
                                    )
                                    .testTag("today_rest_day_toggle")
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SelfImprovement,
                                    contentDescription = null,
                                    tint = if (state.isRestDay) glass.mint else glass.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (state.isRestDay) tr(R.string.rest_day_active) else tr(R.string.mark_rest_day),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (state.isRestDay) glass.mint else glass.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Single "Was kann ich noch essen?" card (only on TodayScreen, customizable)
                    if (showMacroCoachCard) {
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("today_macro_coach_btn"),
                            cornerRadius = 18.dp,
                            onClick = onOpenMacroCoach,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = glass.protein,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tr(R.string.what_can_i_eat),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = glass.textPrimary
                                    )
                                    Text(
                                        text = tr(R.string.what_can_i_eat_sub),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.textSecondary,
                                        maxLines = 2
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = glass.textTertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Optional Fasting Timer Module (strictly OFF by default)
        if (appPreferences.fastingEnabled) {
            item(key = "optional_fasting") {
                FastingTimerCard(
                    startMillis = appPreferences.fastingStartMillis,
                    targetHours = appPreferences.fastingTargetHours,
                    onToggle = onToggleFasting
                )
            }
        }

        // Optional Water Tracker Module (strictly OFF by default)
        if (appPreferences.waterEnabled) {
            item(key = "optional_water") {
                WaterTrackerCard(
                    waterMl = state.waterMl,
                    goalMl = appPreferences.waterGoalMl,
                    onAddWater = onAddWater
                )
            }
        }

        // Meals: Frühstück, Mittagessen, Abendessen, Snacks
        item(key = "meals_title") {
            Text(
                text = tr(R.string.meals_section),
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }

        MealType.entries.forEach { meal ->
            item(key = "meal_${meal.name}") {
                MealGlassCard(
                    mealType = meal,
                    entries = state.entriesByMeal[meal].orEmpty(),
                    onAdd = { onAddToMeal(meal) },
                    onCopyYesterday = { onCopyYesterday(meal) },
                    onEditEntry = onEditEntry,
                    onDeleteEntry = onDeleteEntry
                )
            }
        }

        // Daily Micronutrients Summary (customizable in Homescreen settings)
        if (appPreferences.showMicronutrients) {
            item(key = "micros_summary") {
                MicronutrientsSummaryCard(
                    state = state,
                    onClick = onOpenMicrosDetail
                )
            }
        }
    }
}

@Composable
private fun LoggedSummaryCard(
    state: TodayUiState,
    onOpenGoalsSettings: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val hasEntries = state.entries.isNotEmpty()
    val proteinText = when {
        !hasEntries -> "0 g"
        state.eatenKnownProtein == null -> "–"
        else -> "${state.eatenKnownProtein.roundToInt()} g"
    }
    val carbsText = when {
        !hasEntries -> "0 g"
        state.eatenKnownCarbs == null -> "–"
        else -> "${state.eatenKnownCarbs.roundToInt()} g"
    }
    val fatText = when {
        !hasEntries -> "0 g"
        state.eatenKnownFat == null -> "–"
        else -> "${state.eatenKnownFat.roundToInt()} g"
    }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today_logged_summary_card"),
        cornerRadius = 26.dp,
        elevated = true,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr(R.string.today_logged_summary_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        AnimatedIntText(
                            value = state.eatenKcal,
                            style = MaterialTheme.typography.displayLarge,
                            color = glass.textPrimary,
                            format = { fmt.formatInt(it) }
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "kcal",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textSecondary,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .springClickable(RoundedCornerShape(14.dp), onClick = onOpenGoalsSettings)
                        .background(glass.subtleFill)
                        .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                        .testTag("today_set_goal_optional")
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tr(R.string.today_set_goal_optional),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.mint,
                        maxLines = 1
                    )
                }
            }

            MacroSegmentedBar(
                proteinG = state.eatenKnownProtein ?: 0.0,
                carbsG = state.eatenKnownCarbs ?: 0.0,
                fatG = state.eatenKnownFat ?: 0.0,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CalmMacroTile(tr(R.string.macro_protein), proteinText, glass.protein, glass.proteinContainer, Modifier.weight(1f))
                CalmMacroTile(tr(R.string.macro_carbs), carbsText, glass.carbs, glass.carbsContainer, Modifier.weight(1f))
                CalmMacroTile(tr(R.string.macro_fat), fatText, glass.fat, glass.fatContainer, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CalmMacroTile(
    label: String,
    valueText: String,
    accent: Color,
    container: Color,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(container)
            .border(0.75.dp, accent.copy(alpha = 0.28f), shape)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = valueText,
            style = MaterialTheme.typography.titleLarge,
            color = glass.textPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun CalorieHeroCard(state: TodayUiState) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val reducedMotion = LocalReducedMotion.current
    val targetKcal = state.targets.targetKcal.coerceAtLeast(1)
    val isOver = state.remainingKcal < 0
    val rawProgress = (state.eatenKcal.toFloat() / targetKcal.toFloat()).coerceIn(0f, 1f)
    val animatedSweep by animateFloatAsState(
        targetValue = rawProgress * 360f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessLow),
        label = "ringSweep"
    )
    val ringColor = if (isOver) glass.warning else glass.mint

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today_calorie_hero_card"),
        cornerRadius = 28.dp,
        elevated = true,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(196.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 15.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    val topLeft = Offset(inset, inset)

                    drawArc(
                        color = glass.ringTrack,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    if (animatedSweep > 0.5f) {
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = animatedSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedIntText(
                        value = abs(state.remainingKcal),
                        style = MaterialTheme.typography.displayLarge,
                        color = if (isOver) glass.warning else glass.textPrimary,
                        format = { fmt.formatInt(it) }
                    )
                    Text(
                        text = if (isOver) tr(R.string.kcal_over) else tr(R.string.kcal_remaining),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isOver) glass.warning else glass.textSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tr(R.string.kcal_eaten_of_target, fmt.formatInt(state.eatenKcal), fmt.formatInt(targetKcal)),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textTertiary
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            MacroSegmentedBar(
                proteinG = state.eatenProtein,
                carbsG = state.eatenCarbs,
                fatG = state.eatenFat,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MacroTile(
                    label = tr(R.string.macro_protein),
                    eatenG = state.eatenProtein.roundToInt(),
                    targetG = state.targets.proteinTargetG,
                    accent = glass.protein,
                    container = glass.proteinContainer,
                    modifier = Modifier.weight(1f)
                )
                MacroTile(
                    label = tr(R.string.macro_carbs),
                    eatenG = state.eatenCarbs.roundToInt(),
                    targetG = state.targets.carbsTargetG,
                    accent = glass.carbs,
                    container = glass.carbsContainer,
                    modifier = Modifier.weight(1f)
                )
                MacroTile(
                    label = tr(R.string.macro_fat),
                    eatenG = state.eatenFat.roundToInt(),
                    targetG = state.targets.fatTargetG,
                    accent = glass.fat,
                    container = glass.fatContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun MacroSegmentedBar(
    proteinG: Double,
    carbsG: Double,
    fatG: Double,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val reducedMotion = LocalReducedMotion.current
    val pKcal = (proteinG * 4.0).coerceAtLeast(0.0)
    val cKcal = (carbsG * 4.0).coerceAtLeast(0.0)
    val fKcal = (fatG * 9.0).coerceAtLeast(0.0)
    val sum = (pKcal + cKcal + fKcal)

    val pRatio by animateFloatAsState(
        targetValue = if (sum > 0.0) (pKcal / sum).toFloat() else 0.34f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "pRatio"
    )
    val cRatio by animateFloatAsState(
        targetValue = if (sum > 0.0) (cKcal / sum).toFloat() else 0.33f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "cRatio"
    )
    val fRatio by animateFloatAsState(
        targetValue = if (sum > 0.0) (fKcal / sum).toFloat() else 0.33f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "fRatio"
    )

    Row(
        modifier = modifier
            .height(9.dp)
            .clip(RoundedCornerShape(50))
            .background(glass.ringTrack),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (sum <= 0.0) {
            Box(modifier = Modifier.fillMaxSize().background(glass.ringTrack))
        } else {
            if (pRatio > 0.01f) {
                Box(modifier = Modifier.weight(pRatio.coerceAtLeast(0.02f)).fillMaxSize().background(glass.protein))
            }
            if (cRatio > 0.01f) {
                Box(modifier = Modifier.weight(cRatio.coerceAtLeast(0.02f)).fillMaxSize().background(glass.carbs))
            }
            if (fRatio > 0.01f) {
                Box(modifier = Modifier.weight(fRatio.coerceAtLeast(0.02f)).fillMaxSize().background(glass.fat))
            }
        }
    }
}

@Composable
fun MacroTile(
    label: String,
    eatenG: Int,
    targetG: Int,
    accent: Color,
    container: Color,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val pct = if (targetG > 0) ((eatenG.toFloat() / targetG.toFloat()) * 100f).roundToInt() else 0
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(container)
            .border(0.75.dp, accent.copy(alpha = 0.28f), shape)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            AnimatedIntText(
                value = eatenG,
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary,
                format = { "${it}g" }
            )
            if (targetG > 0) {
                Text(
                    text = " / ${targetG}g",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun BreakdownStrip(
    targets: DailyNutritionTargets,
    steps: Int,
    usingHealthConnect: Boolean,
    hasActiveConflict: Boolean,
    onOpen: (BreakdownSheetType) -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val deltaLabel = if (targets.calorieDelta > 0) {
        tr(R.string.breakdown_surplus)
    } else {
        tr(R.string.breakdown_deficit)
    }
    val deltaText = if (targets.calorieDelta > 0) {
        "+${fmt.formatInt(targets.calorieDelta)}"
    } else {
        fmt.formatInt(targets.calorieDelta)
    }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today_breakdown_strip"),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BreakdownCell(
                    title = tr(R.string.breakdown_consumption),
                    value = fmt.formatInt(targets.baseConsumptionKcal),
                    showChevron = false,
                    valueColor = glass.textPrimary,
                    testTag = "breakdown_consumption",
                    onClick = { onOpen(BreakdownSheetType.CONSUMPTION) },
                    modifier = Modifier.weight(1f)
                )
                VerticalHairline()
                BreakdownCell(
                    title = deltaLabel,
                    value = deltaText,
                    showChevron = true,
                    valueColor = if (targets.calorieDelta <= 0) glass.mint else glass.carbs,
                    testTag = "breakdown_delta",
                    onClick = { onOpen(BreakdownSheetType.DELTA) },
                    modifier = Modifier.weight(1f)
                )
                VerticalHairline()
                BreakdownCell(
                    title = tr(R.string.breakdown_active),
                    value = "+${fmt.formatInt(targets.activeCalories)}",
                    showChevron = true,
                    showConflictDot = hasActiveConflict,
                    valueColor = if (hasActiveConflict) glass.carbs else glass.protein,
                    testTag = "breakdown_active",
                    onClick = { onOpen(BreakdownSheetType.ACTIVE) },
                    modifier = Modifier.weight(1f)
                )
                VerticalHairline()
                BreakdownCell(
                    title = tr(R.string.breakdown_target),
                    value = fmt.formatInt(targets.targetKcal),
                    showChevron = false,
                    valueColor = if (targets.isCappedAtMax) glass.carbs else glass.textPrimary,
                    testTag = "breakdown_target",
                    onClick = { onOpen(BreakdownSheetType.TARGET) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (steps > 0 || usingHealthConnect || hasActiveConflict) {
                HorizontalDivider(
                    color = glass.divider.copy(alpha = 0.6f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .springClickable(RoundedCornerShape(10.dp)) { onOpen(BreakdownSheetType.ACTIVE) }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.DirectionsWalk, contentDescription = null, tint = glass.protein, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = when {
                                hasActiveConflict -> tr(R.string.hc_conflict_title)
                                steps > 0 -> tr(R.string.steps_today, fmt.formatInt(steps))
                                else -> "${tr(R.string.health_connect)} · ${tr(R.string.hc_connected)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasActiveConflict) glass.carbs else glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (usingHealthConnect) tr(R.string.health_connect) else tr(R.string.source_manual),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textTertiary
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalHairline() {
    val glass = LocalGlassTokens.current
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(28.dp)
            .background(glass.divider)
    )
}

@Composable
private fun BreakdownCell(
    title: String,
    value: String,
    showChevron: Boolean,
    valueColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showConflictDot: Boolean = false
) {
    val glass = LocalGlassTokens.current
    Column(
        modifier = modifier
            .heightIn(min = 52.dp)
            .springClickable(RoundedCornerShape(14.dp), onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showConflictDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(glass.carbs)
                )
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showChevron) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = glass.textTertiary,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = valueColor,
            maxLines = 1
        )
    }
}

@Composable
private fun FastingTimerCard(
    startMillis: Long?,
    targetHours: Int,
    onToggle: () -> Unit
) {
    val glass = LocalGlassTokens.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startMillis) {
        while (startMillis != null) {
            nowMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    val elapsedMs = if (startMillis != null) (nowMs - startMillis).coerceAtLeast(0L) else 0L
    val elapsedHours = (elapsedMs / 3_600_000L).toInt()
    val elapsedMins = ((elapsedMs % 3_600_000L) / 60_000L).toInt()
    val reachedGoal = startMillis != null && elapsedHours >= targetHours

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(glass.carbsContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = glass.carbs, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(tr(R.string.fasting_timer), style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                Text(
                    text = when {
                        startMillis == null -> tr(R.string.fasting_ready, targetHours)
                        reachedGoal -> tr(R.string.fasting_goal_reached, elapsedHours, elapsedMins)
                        else -> tr(R.string.fasting_running, elapsedHours, elapsedMins, targetHours)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (reachedGoal) glass.mint else glass.textSecondary
                )
            }
            val view = LocalView.current
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .springClickable(RoundedCornerShape(12.dp), enableHaptic = false) {
                        HapticEngine.confirm(view)
                        onToggle()
                    }
                    .background(if (startMillis != null) glass.warningContainer else glass.carbsContainer)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (startMillis != null) tr(R.string.fasting_stop) else tr(R.string.fasting_start),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (startMillis != null) glass.warning else glass.carbs
                )
            }
        }
    }
}

@Composable
private fun WaterTrackerCard(
    waterMl: Int,
    goalMl: Int,
    onAddWater: (Int) -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val view = LocalView.current
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(glass.proteinContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = glass.protein, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(tr(R.string.water_tracker), style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                Text(
                    text = tr(R.string.water_goal_of, fmt.formatInt(waterMl), fmt.formatInt(goalMl)),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.protein
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .springClickable(CircleShape, enableHaptic = false) {
                        HapticEngine.tick(view)
                        onAddWater(-250)
                    }
                    .background(glass.subtleFill)
                    .border(0.75.dp, glass.border, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "-250 ml", tint = glass.textSecondary, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .springClickable(RoundedCornerShape(12.dp), enableHaptic = false) {
                        HapticEngine.majorTick(view)
                        onAddWater(250)
                    }
                    .background(glass.proteinContainer)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("+250 ml", style = MaterialTheme.typography.labelMedium, color = glass.protein)
            }
        }
    }
}

@Composable
private fun MealGlassCard(
    mealType: MealType,
    entries: List<FoodEntryEntity>,
    onAdd: () -> Unit,
    onCopyYesterday: () -> Unit,
    onEditEntry: (FoodEntryEntity) -> Unit,
    onDeleteEntry: (FoodEntryEntity) -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val totalKcal = entries.sumOf { it.calories }.roundToInt()
    val mealTitle = mealLabelLocalized(mealType)
    val pShort = tr(R.string.macro_protein_short)
    val cShort = tr(R.string.macro_carbs_short)
    val fShort = tr(R.string.macro_fat_short)

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("meal_card_${mealType.name.lowercase()}"),
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(glass.subtleFill),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = mealIcon(mealType),
                        contentDescription = null,
                        tint = glass.textPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mealTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = if (entries.isEmpty()) tr(R.string.meal_empty)
                        else "${fmt.formatInt(totalKcal)} kcal · ${entries.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }

                Row(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .springClickable(RoundedCornerShape(12.dp), onClick = onCopyYesterday)
                        .background(glass.subtleFill)
                        .border(0.75.dp, glass.border, RoundedCornerShape(12.dp))
                        .testTag("copy_yesterday_${mealType.name.lowercase()}")
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = tr(R.string.copy_yesterday),
                        tint = glass.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = tr(R.string.copy_yesterday),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }

                Spacer(Modifier.width(6.dp))

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .springClickable(CircleShape, onClick = onAdd)
                        .background(glass.mintContainer)
                        .border(0.75.dp, glass.mint.copy(alpha = 0.35f), CircleShape)
                        .testTag("add_to_${mealType.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "$mealTitle +",
                        tint = glass.mint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (entries.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = glass.divider, thickness = 0.75.dp)
                Spacer(Modifier.height(6.dp))
                entries.forEachIndexed { idx, entry ->
                    val source = FoodSource.fromKey(entry.source)
                    val isTrustedSource = source == FoodSource.LABEL || source == FoodSource.LOCAL_DB
                    val portionText = if (entry.unitSymbol.equals("g", ignoreCase = true)) {
                        fmt.formatPortion(entry.portionGrams)
                    } else {
                        "${formatEditableDouble(entry.portionGrams)} ${entry.unitSymbol}"
                    }
                    val pLabel = if (entry.proteinUnknown) "–" else "${entry.protein.roundToInt()}g"
                    val cLabel = if (entry.carbsUnknown) "–" else "${entry.carbs.roundToInt()}g"
                    val fLabel = if (entry.fatUnknown) "–" else "${entry.fat.roundToInt()}g"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .springClickable(RoundedCornerShape(12.dp)) { onEditEntry(entry) }
                            .padding(vertical = 6.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isTrustedSource) glass.mintContainer else glass.subtleFill)
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = tr(source.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isTrustedSource) glass.mint else glass.textTertiary,
                                        maxLines = 1
                                    )
                                }
                            }
                            Text(
                                text = "$portionText · $pShort $pLabel · $cShort $cLabel · $fShort $fLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${entry.calories.roundToInt()} kcal",
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textPrimary
                        )
                        val deleteView = LocalView.current
                        IconButton(
                            onClick = {
                                HapticEngine.reject(deleteView)
                                onDeleteEntry(entry)
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = tr(R.string.delete),
                                tint = glass.textTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (idx < entries.lastIndex) {
                        HorizontalDivider(color = glass.divider.copy(alpha = 0.5f), thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun MicronutrientsSummaryCard(
    state: TodayUiState,
    onClick: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val rows = state.dailyMicros.toDisplayRows()
    val trackedCount = rows.count { it.value != null && it.value > 0.0 }
    val previewRows = rows.filter { it.value != null && it.value > 0.0 }.take(4)

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today_micros_card"),
        cornerRadius = 22.dp,
        onClick = onClick,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(glass.proteinContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Science,
                        contentDescription = null,
                        tint = glass.protein,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr(R.string.micronutrients),
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = if (trackedCount == 0) {
                            tr(R.string.micros_empty_hint)
                        } else {
                            tr(R.string.micros_tracked_count, trackedCount)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary,
                        maxLines = 2
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = glass.textSecondary
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniStatPill(
                    label = tr(R.string.fiber),
                    value = state.eatenFiber?.let { "${fmt.formatOneDecimal(it)} g" } ?: "–",
                    modifier = Modifier.weight(1f)
                )
                MiniStatPill(
                    label = tr(R.string.sugar),
                    value = state.eatenSugar?.let { "${fmt.formatOneDecimal(it)} g" } ?: "–",
                    modifier = Modifier.weight(1f)
                )
                MiniStatPill(
                    label = tr(R.string.salt),
                    value = state.eatenSalt?.let { "${fmt.formatOneDecimal(it)} g" } ?: "–",
                    modifier = Modifier.weight(1f)
                )
            }

            if (previewRows.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                previewRows.forEach { row ->
                    val frac = ((row.value ?: 0.0) / row.dailyRef).toFloat().coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = row.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary,
                            modifier = Modifier.width(86.dp)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(glass.ringTrack)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(glass.mint)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${row.percent ?: 0} %",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textPrimary,
                            modifier = Modifier.width(40.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    val glass = LocalGlassTokens.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(glass.subtleFill)
            .border(0.75.dp, glass.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = glass.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(text = value, style = MaterialTheme.typography.labelLarge, color = glass.textPrimary, maxLines = 1)
    }
}

@Composable
fun mealLabelLocalized(mealType: MealType): String = tr(mealType.labelRes)

private fun mealIcon(mealType: MealType): ImageVector = when (mealType) {
    MealType.FRUEHSTUECK -> Icons.Rounded.BreakfastDining
    MealType.MITTAGESSEN -> Icons.Rounded.LunchDining
    MealType.ABENDESSEN -> Icons.Rounded.DinnerDining
    MealType.SNACKS -> Icons.Rounded.Cookie
}
