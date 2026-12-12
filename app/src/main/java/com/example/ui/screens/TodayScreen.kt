package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.BreakfastDining
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FoodEntryEntity
import com.example.data.model.MealType
import com.example.domain.DailyNutritionTargets
import com.example.ui.components.AnimatedIntText
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.StaggeredGlassAppear
import com.example.ui.components.springClickable
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.viewmodel.TodayUiState
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class BreakdownSheetType {
    CONSUMPTION, DELTA, ACTIVE, TARGET
}

@Composable
fun TodayScreen(
    state: TodayUiState,
    listState: LazyListState,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onJumpToday: () -> Unit,
    onOpenBreakdown: (BreakdownSheetType) -> Unit,
    onAddToMeal: (MealType) -> Unit,
    onCopyYesterday: (MealType) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onOpenMicrosDetail: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 128.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Compact Date Header
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = state.dateLabel,
                        style = MaterialTheme.typography.headlineLarge,
                        color = glass.textPrimary
                    )
                    Text(
                        text = "Fett verlieren ohne Muskelverlust",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!state.isToday) {
                        Box(
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .springClickable(RoundedCornerShape(14.dp), onClick = onJumpToday)
                                .background(glass.mintContainer)
                                .border(0.75.dp, glass.mint.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Heute",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.mint
                            )
                        }
                    }
                    IconButton(
                        onClick = onPrevDay,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("today_prev_day")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Vorheriger Tag",
                            tint = glass.textPrimary
                        )
                    }
                    IconButton(
                        onClick = onNextDay,
                        enabled = !state.isToday,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("today_next_day")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Nächster Tag",
                            tint = if (state.isToday) glass.textTertiary else glass.textPrimary
                        )
                    }
                }
            }
        }

        // Hero Calorie Ring + Macro Bar + 3 Colored Macro Tiles
        item(key = "hero_ring") {
            StaggeredGlassAppear(index = 0) {
                CalorieHeroCard(state = state)
            }
        }

        // Breakdown Bar: Verbrauch | Defizit/Aufbau › | Aktiv › | Ziel
        item(key = "breakdown_bar") {
            StaggeredGlassAppear(index = 1) {
                BreakdownStrip(
                    targets = state.targets,
                    onOpen = onOpenBreakdown
                )
            }
        }

        // Meals: Frühstück, Mittagessen, Abendessen, Snacks
        item(key = "meals_title") {
            Text(
                text = "Mahlzeiten",
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }

        MealType.entries.forEachIndexed { idx, meal ->
            item(key = "meal_${meal.name}") {
                StaggeredGlassAppear(index = 2 + idx) {
                    MealGlassCard(
                        mealType = meal,
                        entries = state.entriesByMeal[meal].orEmpty(),
                        onAdd = { onAddToMeal(meal) },
                        onCopyYesterday = { onCopyYesterday(meal) },
                        onDeleteEntry = onDeleteEntry
                    )
                }
            }
        }

        // Daily Micronutrients Summary (No water tracker)
        item(key = "micros_summary") {
            StaggeredGlassAppear(index = 6) {
                MicronutrientsSummaryCard(
                    state = state,
                    onClick = onOpenMicrosDetail
                )
            }
        }
    }
}

@Composable
private fun CalorieHeroCard(state: TodayUiState) {
    val glass = LocalGlassTokens.current
    val targetKcal = state.targets.targetKcal.coerceAtLeast(1)
    val isOver = state.remainingKcal < 0
    val rawProgress = (state.eatenKcal.toFloat() / targetKcal.toFloat()).coerceIn(0f, 1f)
    val animatedSweep by animateFloatAsState(
        targetValue = rawProgress * 360f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessLow),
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
            // Precision Calorie Ring (no glow, no gradient)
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
                        format = { formatDeInt(it) }
                    )
                    Text(
                        text = if (isOver) "kcal drüber" else "kcal übrig",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isOver) glass.warning else glass.textSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${formatDeInt(state.eatenKcal)} / ${formatDeInt(targetKcal)} kcal",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textTertiary
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Segmented Macro Bar
            MacroSegmentedBar(
                proteinG = state.eatenProtein,
                carbsG = state.eatenCarbs,
                fatG = state.eatenFat,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            // 3 Colored Macro Tiles: Protein, Kohlenhydrate, Fett (g & %)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MacroTile(
                    label = "Protein",
                    eatenG = state.eatenProtein.roundToInt(),
                    targetG = state.targets.proteinTargetG,
                    accent = glass.protein,
                    container = glass.proteinContainer,
                    modifier = Modifier.weight(1f)
                )
                MacroTile(
                    label = "Kohlenhydr.",
                    eatenG = state.eatenCarbs.roundToInt(),
                    targetG = state.targets.carbsTargetG,
                    accent = glass.carbs,
                    container = glass.carbsContainer,
                    modifier = Modifier.weight(1f)
                )
                MacroTile(
                    label = "Fett",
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
    val pKcal = (proteinG * 4.0).coerceAtLeast(0.0)
    val cKcal = (carbsG * 4.0).coerceAtLeast(0.0)
    val fKcal = (fatG * 9.0).coerceAtLeast(0.0)
    val sum = (pKcal + cKcal + fKcal)

    val pRatio by animateFloatAsState(
        targetValue = if (sum > 0.0) (pKcal / sum).toFloat() else 0.34f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow),
        label = "pRatio"
    )
    val cRatio by animateFloatAsState(
        targetValue = if (sum > 0.0) (cKcal / sum).toFloat() else 0.33f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow),
        label = "cRatio"
    )
    val fRatio by animateFloatAsState(
        targetValue = if (sum > 0.0) (fKcal / sum).toFloat() else 0.33f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow),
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(glass.ringTrack)
            )
        } else {
            if (pRatio > 0.01f) {
                Box(
                    modifier = Modifier
                        .weight(pRatio.coerceAtLeast(0.02f))
                        .fillMaxSize()
                        .background(glass.protein)
                )
            }
            if (cRatio > 0.01f) {
                Box(
                    modifier = Modifier
                        .weight(cRatio.coerceAtLeast(0.02f))
                        .fillMaxSize()
                        .background(glass.carbs)
                )
            }
            if (fRatio > 0.01f) {
                Box(
                    modifier = Modifier
                        .weight(fRatio.coerceAtLeast(0.02f))
                        .fillMaxSize()
                        .background(glass.fat)
                )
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
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$pct %",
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
    onOpen: (BreakdownSheetType) -> Unit
) {
    val glass = LocalGlassTokens.current
    val deltaLabel = when {
        targets.calorieDelta < 0 -> "Defizit"
        targets.calorieDelta > 0 -> "Aufbau"
        else -> "Erhalt"
    }
    val deltaText = when {
        targets.calorieDelta > 0 -> "+${formatDeInt(targets.calorieDelta)}"
        else -> formatDeInt(targets.calorieDelta)
    }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today_breakdown_strip"),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BreakdownCell(
                title = "Verbrauch",
                value = formatDeInt(targets.baseConsumptionKcal),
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
                title = "Aktiv",
                value = "+${formatDeInt(targets.activeCalories)}",
                showChevron = true,
                valueColor = glass.protein,
                testTag = "breakdown_active",
                onClick = { onOpen(BreakdownSheetType.ACTIVE) },
                modifier = Modifier.weight(1f)
            )
            VerticalHairline()
            BreakdownCell(
                title = "Ziel",
                value = formatDeInt(targets.targetKcal),
                showChevron = false,
                valueColor = if (targets.isCappedAtMax) glass.carbs else glass.textPrimary,
                testTag = "breakdown_target",
                onClick = { onOpen(BreakdownSheetType.TARGET) },
                modifier = Modifier.weight(1f)
            )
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
    modifier: Modifier = Modifier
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
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary,
                maxLines = 1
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
private fun MealGlassCard(
    mealType: MealType,
    entries: List<FoodEntryEntity>,
    onAdd: () -> Unit,
    onCopyYesterday: () -> Unit,
    onDeleteEntry: (Long) -> Unit
) {
    val glass = LocalGlassTokens.current
    val totalKcal = entries.sumOf { it.calories }.roundToInt()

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
                        .background(Color.White.copy(alpha = 0.06f)),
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
                        text = mealType.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = if (entries.isEmpty()) "Noch nichts eingetragen" else "${formatDeInt(totalKcal)} kcal · ${entries.size} Einträge",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }

                // Compact "Gestern übernehmen" button
                Row(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .springClickable(RoundedCornerShape(12.dp), onClick = onCopyYesterday)
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(0.75.dp, glass.border, RoundedCornerShape(12.dp))
                        .testTag("copy_yesterday_${mealType.name.lowercase()}")
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = "Gestern übernehmen",
                        tint = glass.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Gestern",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }

                Spacer(Modifier.width(6.dp))

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .springClickable(CircleShape, onClick = onAdd)
                        .background(glass.mintContainer)
                        .border(0.75.dp, glass.mint.copy(alpha = 0.35f), CircleShape)
                        .testTag("add_to_${mealType.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "${mealType.label} hinzufügen",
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${entry.portionGrams.roundToInt()} g · P ${entry.protein.roundToInt()}g · KH ${entry.carbs.roundToInt()}g · F ${entry.fat.roundToInt()}g",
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
                        IconButton(
                            onClick = { onDeleteEntry(entry.id) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Eintrag löschen",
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
                        text = "Mikronährstoffe",
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = "$trackedCount von 20 erfasst · Details ansehen",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Details öffnen",
                    tint = glass.textSecondary
                )
            }

            Spacer(Modifier.height(12.dp))

            // Ballaststoffe / Zucker / Salz compact strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniStatPill(
                    label = "Ballaststoffe",
                    value = state.eatenFiber?.let { "${"%.1f".format(it)} g" } ?: "–",
                    modifier = Modifier.weight(1f)
                )
                MiniStatPill(
                    label = "Zucker",
                    value = state.eatenSugar?.let { "${"%.1f".format(it)} g" } ?: "–",
                    modifier = Modifier.weight(1f)
                )
                MiniStatPill(
                    label = "Salz",
                    value = state.eatenSalt?.let { "${"%.1f".format(it)} g" } ?: "–",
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
            .background(Color.White.copy(alpha = 0.04f))
            .border(0.75.dp, glass.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = glass.textTertiary, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(text = value, style = MaterialTheme.typography.labelLarge, color = glass.textPrimary, maxLines = 1)
    }
}

private fun mealIcon(mealType: MealType): ImageVector = when (mealType) {
    MealType.FRUEHSTUECK -> Icons.Rounded.BreakfastDining
    MealType.MITTAGESSEN -> Icons.Rounded.LunchDining
    MealType.ABENDESSEN -> Icons.Rounded.DinnerDining
    MealType.SNACKS -> Icons.Rounded.Cookie
}

fun formatDeInt(value: Int): String = NumberFormat.getIntegerInstance(Locale.GERMANY).format(value)
