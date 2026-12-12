package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.WeightLogEntity
import com.example.data.repository.NutritionRepository
import com.example.ui.components.AnimatedIntText
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.StaggeredGlassAppear
import com.example.ui.components.springClickable
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.viewmodel.DayBarPoint
import com.example.ui.viewmodel.HistoryUiState
import kotlin.math.max

@Composable
fun HistoryScreen(
    state: HistoryUiState,
    listState: LazyListState,
    onOpenWeightSheet: () -> Unit,
    onDeleteWeight: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    var show30Days by remember { mutableStateOf(false) }
    val activePoints = if (show30Days) state.days30 else state.days7
    val activeAvg = if (show30Days) state.avg30Kcal else state.avg7Kcal
    var selectedBarIndex by remember(show30Days, activePoints.size) {
        mutableIntStateOf((activePoints.size - 1).coerceAtLeast(0))
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 128.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "history_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Verlauf",
                        style = MaterialTheme.typography.headlineLarge,
                        color = glass.textPrimary
                    )
                    Text(
                        text = "Kalorien, Serie & Gewicht",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }

                // 7 / 30 Days Segmented Pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(glass.surfaceElevated)
                        .border(0.75.dp, glass.border, RoundedCornerShape(16.dp))
                        .padding(3.dp)
                ) {
                    SegmentOption(
                        label = "7 Tage",
                        selected = !show30Days,
                        testTag = "history_toggle_7d",
                        onClick = { show30Days = false }
                    )
                    SegmentOption(
                        label = "30 Tage",
                        selected = show30Days,
                        testTag = "history_toggle_30d",
                        onClick = { show30Days = true }
                    )
                }
            }
        }

        // Streak + Average Row
        item(key = "streak_row") {
            StaggeredGlassAppear(index = 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiquidGlassCard(
                        modifier = Modifier.weight(1f),
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = glass.carbs,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Serie",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glass.textSecondary
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            AnimatedIntText(
                                value = state.streakDays,
                                style = MaterialTheme.typography.displayMedium,
                                color = glass.textPrimary,
                                format = { if (it == 1) "1 Tag" else "$it Tage" }
                            )
                        }
                    }

                    LiquidGlassCard(
                        modifier = Modifier.weight(1f),
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.TrendingUp,
                                    contentDescription = null,
                                    tint = glass.mint,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (show30Days) "Ø 30 Tage" else "Ø 7 Tage",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glass.textSecondary
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            AnimatedIntText(
                                value = activeAvg,
                                style = MaterialTheme.typography.displayMedium,
                                color = glass.textPrimary,
                                format = { if (it == 0) "–" else "${formatDeInt(it)}" }
                            )
                        }
                    }
                }
            }
        }

        // Animated Calorie Bar Chart
        item(key = "calorie_bar_chart") {
            StaggeredGlassAppear(index = 1) {
                CalorieBarChartCard(
                    points = activePoints,
                    targetKcal = state.targetKcal,
                    selectedIndex = selectedBarIndex,
                    onSelectIndex = { selectedBarIndex = it }
                )
            }
        }

        // Animated Weight Line Chart + Log
        item(key = "weight_chart") {
            StaggeredGlassAppear(index = 2) {
                WeightLogCard(
                    weights = state.weights,
                    onAddWeight = onOpenWeightSheet,
                    onDeleteWeight = onDeleteWeight
                )
            }
        }
    }
}

@Composable
private fun SegmentOption(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val glass = LocalGlassTokens.current
    Box(
        modifier = Modifier
            .springClickable(RoundedCornerShape(13.dp), onClick = onClick)
            .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
            .testTag(testTag)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) glass.textPrimary else glass.textSecondary
        )
    }
}

@Composable
private fun CalorieBarChartCard(
    points: List<DayBarPoint>,
    targetKcal: Int,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    val glass = LocalGlassTokens.current
    val growAnim = remember(points.size) { Animatable(0f) }
    LaunchedEffect(points) {
        growAnim.snapTo(0f)
        growAnim.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow)
        )
    }

    val selected = points.getOrNull(selectedIndex)
    val maxVal = max(targetKcal, points.maxOfOrNull { it.calories } ?: targetKcal).coerceAtLeast(1000)

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_calorie_chart"),
        cornerRadius = 24.dp,
        elevated = true,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Kalorienverlauf",
                        style = MaterialTheme.typography.titleLarge,
                        color = glass.textPrimary
                    )
                    if (selected != null) {
                        Text(
                            text = "${NutritionRepository.formatGermanDateShort(selected.date)} · ${formatDeInt(selected.calories)} kcal",
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.mint
                        )
                    }
                }
                Text(
                    text = "Ziel ${formatDeInt(targetKcal)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary
                )
            }

            Spacer(Modifier.height(16.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            if (points.isNotEmpty() && size.width > 0) {
                                val idx = ((offset.x / size.width) * points.size)
                                    .toInt()
                                    .coerceIn(0, points.lastIndex)
                                onSelectIndex(idx)
                            }
                        }
                    }
            ) {
                val count = points.size.coerceAtLeast(1)
                val slotW = size.width / count
                val barW = (slotW * if (count <= 7) 0.48f else 0.62f).coerceIn(4.dp.toPx(), 26.dp.toPx())
                val chartH = size.height - 16.dp.toPx()

                // Target reference dashed line
                val targetY = chartH * (1f - (targetKcal.toFloat() / maxVal.toFloat())).coerceIn(0f, 1f)
                drawLine(
                    color = glass.textTertiary.copy(alpha = 0.5f),
                    start = Offset(0f, targetY),
                    end = Offset(size.width, targetY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                )

                points.forEachIndexed { idx, pt ->
                    val ratio = (pt.calories.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * growAnim.value
                    val barH = max(if (pt.calories > 0) 6.dp.toPx() else 3.dp.toPx(), chartH * ratio)
                    val left = idx * slotW + (slotW - barW) / 2f
                    val top = chartH - barH

                    val isSel = idx == selectedIndex
                    val barColor = when {
                        pt.calories == 0 -> glass.ringTrack
                        pt.calories > targetKcal + 120 -> if (isSel) glass.warning else glass.warning.copy(alpha = 0.72f)
                        else -> if (isSel) glass.mint else glass.mint.copy(alpha = 0.68f)
                    }

                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(left, top),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }

            // Compact X-axis labels
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val step = if (points.size <= 7) 1 else 5
                points.forEachIndexed { idx, pt ->
                    if (idx % step == 0 || idx == points.lastIndex) {
                        Text(
                            text = pt.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (idx == selectedIndex) glass.textPrimary else glass.textTertiary
                        )
                    }
                }
            }

            if (selected != null && selected.calories > 0) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Protein ${selected.protein} g", style = MaterialTheme.typography.labelSmall, color = glass.protein)
                    Text("KH ${selected.carbs} g", style = MaterialTheme.typography.labelSmall, color = glass.carbs)
                    Text("Fett ${selected.fat} g", style = MaterialTheme.typography.labelSmall, color = glass.fat)
                }
            }
        }
    }
}

@Composable
private fun WeightLogCard(
    weights: List<WeightLogEntity>,
    onAddWeight: () -> Unit,
    onDeleteWeight: (String) -> Unit
) {
    val glass = LocalGlassTokens.current
    val drawProgress = remember(weights.size) { Animatable(0f) }
    LaunchedEffect(weights) {
        drawProgress.snapTo(0f)
        drawProgress.animateTo(1f, animationSpec = tween(durationMillis = 850))
    }

    val latest = weights.lastOrNull()
    val first = weights.firstOrNull()
    val diff = if (latest != null && first != null && weights.size >= 2) latest.weightKg - first.weightKg else null

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_weight_card"),
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(glass.proteinContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MonitorWeight,
                            contentDescription = null,
                            tint = glass.protein,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Gewichts-Log",
                            style = MaterialTheme.typography.titleLarge,
                            color = glass.textPrimary
                        )
                        Text(
                            text = when {
                                latest == null -> "Noch kein Eintrag"
                                diff != null -> {
                                    val sign = if (diff > 0) "+" else ""
                                    "Aktuell ${"%.1f".format(latest.weightKg)} kg ($sign${"%.1f".format(diff)} kg)"
                                }
                                else -> "Aktuell ${"%.1f".format(latest.weightKg)} kg"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .springClickable(RoundedCornerShape(14.dp), onClick = onAddWeight)
                        .background(glass.proteinContainer)
                        .border(0.75.dp, glass.protein.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .testTag("add_weight_button")
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = glass.protein,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Wiegen",
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.protein
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            if (weights.size >= 2) {
                val minW = (weights.minOf { it.weightKg } - 0.8)
                val maxW = (weights.maxOf { it.weightKg } + 0.8)
                val span = (maxW - minW).coerceAtLeast(1.0)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(144.dp)
                ) {
                    val padH = 12.dp.toPx()
                    val padV = 14.dp.toPx()
                    val usableW = size.width - padH * 2
                    val usableH = size.height - padV * 2

                    val pts = weights.mapIndexed { idx, w ->
                        val x = padH + (idx.toFloat() / (weights.lastIndex).toFloat()) * usableW
                        val normY = ((w.weightKg - minW) / span).toFloat().coerceIn(0f, 1f)
                        val y = padV + usableH * (1f - normY)
                        Offset(x, y)
                    }

                    // Smooth cubic curve path
                    val fullPath = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        for (i in 1 until pts.size) {
                            val prev = pts[i - 1]
                            val cur = pts[i]
                            val midX = (prev.x + cur.x) / 2f
                            cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
                        }
                    }

                    // Progressive draw along path length
                    val measure = PathMeasure()
                    measure.setPath(fullPath, false)
                    val animatedPath = Path()
                    measure.getSegment(0f, measure.length * drawProgress.value, animatedPath, true)

                    drawPath(
                        path = animatedPath,
                        color = glass.protein,
                        style = Stroke(
                            width = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    val visibleCount = (pts.size * drawProgress.value).toInt().coerceAtLeast(1)
                    pts.take(visibleCount).forEach { pt ->
                        drawCircle(
                            color = glass.canvas,
                            radius = 5.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = glass.protein,
                            radius = 3.5.dp.toPx(),
                            center = pt
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.03f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (weights.isEmpty()) {
                            "Trage dein Gewicht ein, um die Kurve zu zeichnen."
                        } else {
                            "Ab dem 2. Eintrag wird die Gewichtslinie gezeichnet."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
            }

            if (weights.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = glass.divider, thickness = 0.75.dp)
                Spacer(Modifier.height(4.dp))
                weights.reversed().take(5).forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = NutritionRepository.formatGermanDateShort(entry.date),
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${"%.1f".format(entry.weightKg)} kg",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.textPrimary
                        )
                        IconButton(
                            onClick = { onDeleteWeight(entry.date) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Gewicht löschen",
                                tint = glass.textTertiary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
