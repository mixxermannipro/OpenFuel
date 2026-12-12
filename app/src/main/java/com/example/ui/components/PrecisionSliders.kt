package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.UserProfileEntity
import com.example.ui.i18n.AppDesignStyle
import com.example.ui.i18n.LocalAppFormatting
import com.example.ui.i18n.tr
import com.example.ui.theme.LocalGlassTokens
import kotlinx.coroutines.launch
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Buttery 120Hz horizontal precision ruler slider with inertial momentum fling,
 * spring snap-to-step, per-step haptic ticks, and design-aware visuals:
 * - Apple iOS 26 Liquid Glass: refractive glass capsule loupe with specular rim light
 * - Google Material 3 Expressive: bold tonal track + morphing pill handle
 *
 * Ideal for Height (cm / ft+in), Weight (kg / lb), Body Fat (%), and Calorie Delta (kcal).
 */
@Composable
fun ModernRulerSlider(
    label: String,
    valueIndex: Int,
    minIndex: Int,
    maxIndex: Int,
    majorStep: Int,
    onValueIndexChange: (Int) -> Unit,
    formatValue: (Int) -> String,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalGlassTokens.current.mint,
    accentContainer: Color = LocalGlassTokens.current.mintContainer,
    stepSpacingDp: Dp = 11.dp,
    formatMajorTick: ((Int) -> String)? = null,
    secondaryBadge: String? = null,
    testTag: String = "modern_ruler_slider"
) {
    val glass = LocalGlassTokens.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val isExpressive = glass.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE

    val stepPx = with(density) { stepSpacingDp.toPx() }
    val clampedIndex = valueIndex.coerceIn(minIndex, maxIndex)

    val latestOnChange by rememberUpdatedState(onValueIndexChange)
    val latestMin by rememberUpdatedState(minIndex)
    val latestMax by rememberUpdatedState(maxIndex)
    val latestMajor by rememberUpdatedState(majorStep)

    val animatedIndex = remember { Animatable(clampedIndex.toFloat()) }
    var isScrubbing by remember { mutableStateOf(false) }
    var lastHapticStep by remember { mutableIntStateOf(clampedIndex) }

    LaunchedEffect(clampedIndex, isScrubbing) {
        if (!isScrubbing && abs(animatedIndex.value - clampedIndex.toFloat()) > 0.01f) {
            animatedIndex.animateTo(
                targetValue = clampedIndex.toFloat(),
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f)
            )
        }
    }

    val valueScale by animateFloatAsState(
        targetValue = if (isScrubbing) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 480f),
        label = "rulerValueScale"
    )
    val loupeScaleX by animateFloatAsState(
        targetValue = if (isScrubbing) 1.18f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 460f),
        label = "loupeScaleX"
    )
    val containerRadius by animateDpAsState(
        targetValue = if (isExpressive) {
            if (isScrubbing) 20.dp else 24.dp
        } else {
            20.dp
        },
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "rulerCorner"
    )

    val displayIndex = animatedIndex.value.roundToInt().coerceIn(minIndex, maxIndex)
    val shape = RoundedCornerShape(containerRadius)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header row: Label + live spring-popped value + minus/plus micro-steppers
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatValue(displayIndex),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = if (isExpressive) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (isScrubbing) accentColor else glass.textPrimary,
                        maxLines = 1,
                        modifier = Modifier.graphicsLayer {
                            scaleX = valueScale
                            scaleY = valueScale
                        }
                    )
                    if (!secondaryBadge.isNullOrBlank()) {
                        MacroPillChip(
                            label = secondaryBadge,
                            color = accentColor,
                            containerColor = accentContainer
                        )
                    }
                }
            }

            // Tactile +/- single-step buttons for fine control
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RulerStepButton(
                    icon = Icons.Rounded.Remove,
                    enabled = clampedIndex > minIndex,
                    accentColor = accentColor,
                    onClick = {
                        val next = (clampedIndex - 1).coerceIn(minIndex, maxIndex)
                        if (next != clampedIndex) {
                            if (next % majorStep == 0) HapticEngine.majorTick(view) else HapticEngine.tick(view)
                            lastHapticStep = next
                            onValueIndexChange(next)
                        }
                    }
                )
                RulerStepButton(
                    icon = Icons.Rounded.Add,
                    enabled = clampedIndex < maxIndex,
                    accentColor = accentColor,
                    onClick = {
                        val next = (clampedIndex + 1).coerceIn(minIndex, maxIndex)
                        if (next != clampedIndex) {
                            if (next % majorStep == 0) HapticEngine.majorTick(view) else HapticEngine.tick(view)
                            lastHapticStep = next
                            onValueIndexChange(next)
                        }
                    }
                )
            }
        }

        // Interactive 120Hz Ruler Track with inertial fling & spring snap
        val trackBg = if (isExpressive) glass.surfaceElevated else glass.subtleFill
        val trackBorder = if (isScrubbing) accentColor.copy(alpha = 0.55f) else glass.border

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .clip(shape)
                .background(trackBg)
                .border(
                    width = if (isScrubbing) 1.15.dp else 0.8.dp,
                    color = trackBorder,
                    shape = shape
                )
                .pointerInput(stepPx, minIndex, maxIndex) {
                    val decay = exponentialDecay<Float>(frictionMultiplier = 2.6f)
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        scope.launch { animatedIndex.stop() }
                        isScrubbing = true
                        HapticEngine.tick(view)

                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)

                        var lastReported = animatedIndex.value.roundToInt().coerceIn(latestMin, latestMax)
                        lastHapticStep = lastReported

                        horizontalDrag(down.id) { change ->
                            val dragDx = change.positionChange().x
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val nextFloat = (animatedIndex.value - dragDx / stepPx)
                                .coerceIn(latestMin.toFloat(), latestMax.toFloat())
                            scope.launch { animatedIndex.snapTo(nextFloat) }

                            val stepped = nextFloat.roundToInt().coerceIn(latestMin, latestMax)
                            if (stepped != lastHapticStep) {
                                lastHapticStep = stepped
                                if (stepped % latestMajor == 0) {
                                    HapticEngine.majorTick(view)
                                } else {
                                    HapticEngine.tick(view)
                                }
                                if (stepped != lastReported) {
                                    lastReported = stepped
                                    latestOnChange(stepped)
                                }
                            }
                            change.consume()
                        }

                        val vxPx = velocityTracker.calculateVelocity().x
                        val indexVelocity = (-vxPx / stepPx).coerceIn(-45f, 45f)

                        scope.launch {
                            if (abs(indexVelocity) > 2.2f) {
                                animatedIndex.animateDecay(
                                    initialVelocity = indexVelocity,
                                    animationSpec = decay
                                ) {
                                    val cur = value.coerceIn(latestMin.toFloat(), latestMax.toFloat())
                                    val stepped = cur.roundToInt().coerceIn(latestMin, latestMax)
                                    if (stepped != lastHapticStep) {
                                        lastHapticStep = stepped
                                        if (stepped % latestMajor == 0) {
                                            HapticEngine.majorTick(view)
                                        } else {
                                            HapticEngine.tick(view)
                                        }
                                        latestOnChange(stepped)
                                    }
                                }
                            }
                            val snapped = animatedIndex.value.roundToInt().coerceIn(latestMin, latestMax)
                            latestOnChange(snapped)
                            animatedIndex.animateTo(
                                targetValue = snapped.toFloat(),
                                animationSpec = spring(dampingRatio = 0.66f, stiffness = 460f)
                            )
                            isScrubbing = false
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // Precision ticks canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerX = size.width / 2f
                val centerY = size.height / 2f
                val currentFloat = animatedIndex.value
                val visibleHalfSteps = ceil(centerX / stepPx).toInt() + 2
                val firstTick = maxOf(minIndex, floor(currentFloat).toInt() - visibleHalfSteps)
                val lastTick = minOf(maxIndex, ceil(currentFloat).toInt() + visibleHalfSteps)

                for (i in firstTick..lastTick) {
                    val deltaSteps = i - currentFloat
                    val x = centerX + deltaSteps * stepPx
                    if (x < -4f || x > size.width + 4f) continue

                    val distNorm = (abs(x - centerX) / centerX).coerceIn(0f, 1f)
                    val edgeFade = (1f - distNorm * distNorm).coerceIn(0.08f, 1f)
                    val centerBoost = (1f - (abs(deltaSteps) / 2.2f).coerceIn(0f, 1f))

                    val isMajor = i % majorStep == 0
                    val isMid = !isMajor && majorStep >= 4 && (i % (majorStep / 2) == 0)

                    val baseH = when {
                        isMajor -> 26.dp.toPx()
                        isMid -> 18.dp.toPx()
                        else -> 12.dp.toPx()
                    }
                    val tickHeight = baseH * (1f + 0.16f * centerBoost)
                    val strokeW = when {
                        isMajor -> 2.3.dp.toPx()
                        isMid -> 1.6.dp.toPx()
                        else -> 1.2.dp.toPx()
                    }
                    val color = when {
                        centerBoost > 0.65f -> accentColor.copy(alpha = 0.95f)
                        isMajor -> glass.textPrimary.copy(alpha = 0.58f * edgeFade)
                        else -> glass.textTertiary.copy(alpha = 0.52f * edgeFade)
                    }

                    drawLine(
                        color = color,
                        start = Offset(x, centerY - tickHeight / 2f),
                        end = Offset(x, centerY + tickHeight / 2f),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                }

                // Subtle edge vignette fade (design-matched)
                val fadeW = size.width * 0.20f
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(trackBg, Color.Transparent),
                        startX = 0f,
                        endX = fadeW
                    ),
                    topLeft = Offset.Zero,
                    size = Size(fadeW, size.height)
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, trackBg),
                        startX = size.width - fadeW,
                        endX = size.width
                    ),
                    topLeft = Offset(size.width - fadeW, 0f),
                    size = Size(fadeW, size.height)
                )
            }

            // Center precision indicator: Liquid Glass Refractive Loupe vs Material 3 Expressive Handle
            if (isExpressive) {
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .height(42.dp)
                        .graphicsLayer {
                            scaleX = loupeScaleX
                            scaleY = if (isScrubbing) 1.08f else 1f
                        }
                        .clip(CircleShape)
                        .background(accentColor)
                )
            } else {
                // Apple iOS 26 Liquid Glass floating magnifying loupe capsule
                Box(
                    modifier = Modifier
                        .width(26.dp)
                        .height(48.dp)
                        .graphicsLayer {
                            scaleX = loupeScaleX
                            scaleY = if (isScrubbing) 1.06f else 1f
                        }
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            if (glass.isDark) Color.White.copy(alpha = if (isScrubbing) 0.16f else 0.10f)
                            else Color.White.copy(alpha = if (isScrubbing) 0.72f else 0.56f)
                        )
                        .border(
                            width = if (isScrubbing) 1.25.dp else 0.9.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (glass.isDark) 0.62f else 0.95f),
                                    accentColor.copy(alpha = 0.50f),
                                    Color.White.copy(alpha = if (glass.isDark) 0.22f else 0.65f)
                                )
                            ),
                            shape = RoundedCornerShape(13.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(30.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }
            }
        }

        // Optional major reference labels row below ruler
        if (formatMajorTick != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatMajorTick(minIndex),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textTertiary
                )
                Text(
                    text = formatMajorTick((minIndex + maxIndex) / 2),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textTertiary
                )
                Text(
                    text = formatMajorTick(maxIndex),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textTertiary
                )
            }
        }
    }
}

@Composable
private fun RulerStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val isExpressive = glass.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE
    val btnShape = if (isExpressive) RoundedCornerShape(12.dp) else CircleShape
    Box(
        modifier = Modifier
            .size(36.dp)
            .then(
                if (enabled) Modifier.springClickable(btnShape, enableHaptic = false, onClick = onClick)
                else Modifier.clip(btnShape)
            )
            .background(if (enabled) glass.subtleFill else glass.subtleFill.copy(alpha = 0.4f))
            .border(
                width = 0.75.dp,
                color = if (enabled) glass.border else glass.divider,
                shape = btnShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) accentColor else glass.textTertiary.copy(alpha = 0.4f),
            modifier = Modifier.size(16.dp)
        )
    }
}

/**
 * Modern, ultra-smooth discrete capsule slider with custom Liquid Glass / M3 Expressive track,
 * spring-morphing thumb, and crisp per-step haptic ticks.
 */
@Composable
fun ExpressiveGlassSlider(
    label: String,
    valueText: String,
    value: Int,
    min: Int,
    max: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalGlassTokens.current.mint,
    majorStep: Int = 5,
    testTag: String = "expressive_slider"
) {
    val glass = LocalGlassTokens.current
    val view = LocalView.current
    val isExpressive = glass.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE
    val clamped = value.coerceIn(min, max)
    val span = (max - min).coerceAtLeast(1)

    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestMin by rememberUpdatedState(min)
    val latestMax by rememberUpdatedState(max)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf((clamped - min).toFloat() / span.toFloat()) }
    var lastHapticVal by remember { mutableIntStateOf(clamped) }

    LaunchedEffect(clamped, min, max, isDragging) {
        if (!isDragging) {
            dragFraction = ((clamped - min).toFloat() / (max - min).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            lastHapticVal = clamped
        }
    }

    val smoothFraction by animateFloatAsState(
        targetValue = dragFraction,
        animationSpec = if (isDragging) spring(dampingRatio = 0.92f, stiffness = 1400f)
        else spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "sliderFraction"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.24f else 1f,
        animationSpec = spring(dampingRatio = 0.54f, stiffness = 460f),
        label = "sliderThumbScale"
    )
    val trackHeight by animateDpAsState(
        targetValue = when {
            isExpressive && isDragging -> 16.dp
            isExpressive -> 13.dp
            isDragging -> 10.dp
            else -> 8.dp
        },
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 460f),
        label = "sliderTrackH"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = glass.textSecondary
            )
            AnimatedContent(
                targetState = valueText,
                transitionSpec = {
                    (fadeIn(spring(stiffness = 700f)) + slideInVertically { it / 5 }) togetherWith
                        (fadeOut(spring(stiffness = 700f)) + slideOutVertically { -it / 5 })
                },
                label = "sliderValText"
            ) { txt ->
                Text(
                    text = txt,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (isExpressive) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (isDragging) accentColor else glass.textPrimary,
                    maxLines = 1
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .pointerInput(min, max) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isDragging = true
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val padPx = 14.dp.toPx()
                        val usableW = (widthPx - padPx * 2f).coerceAtLeast(1f)

                        fun updateAt(x: Float) {
                            val frac = ((x - padPx) / usableW).coerceIn(0f, 1f)
                            dragFraction = frac
                            val mapped = (latestMin + (frac * (latestMax - latestMin))).roundToInt()
                                .coerceIn(latestMin, latestMax)
                            if (mapped != lastHapticVal) {
                                lastHapticVal = mapped
                                if (mapped % majorStep == 0 || mapped == latestMin || mapped == latestMax) {
                                    HapticEngine.majorTick(view)
                                } else {
                                    HapticEngine.tick(view)
                                }
                                latestOnChange(mapped)
                            }
                        }

                        updateAt(down.position.x)
                        horizontalDrag(down.id) { change ->
                            updateAt(change.position.x)
                            change.consume()
                        }
                        isDragging = false
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            val density = LocalDensity.current
            val padPx = with(density) { 14.dp.toPx() }
            val totalWidthPx = with(density) { maxWidth.toPx() }
            val usableW = (totalWidthPx - padPx * 2f).coerceAtLeast(1f)
            val thumbCenterX = padPx + smoothFraction * usableW

            Canvas(modifier = Modifier.fillMaxSize()) {
                val cy = size.height / 2f
                val tH = trackHeight.toPx()
                val corner = CornerRadius(tH / 2f, tH / 2f)

                // Inactive track
                drawRoundRect(
                    color = glass.ringTrack,
                    topLeft = Offset(padPx, cy - tH / 2f),
                    size = Size(usableW, tH),
                    cornerRadius = corner
                )

                // Active filled track
                val activeW = (thumbCenterX - padPx).coerceIn(0f, usableW)
                if (activeW > 1f) {
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(padPx, cy - tH / 2f),
                        size = Size(activeW, tH),
                        cornerRadius = corner
                    )
                }

                // M3 Expressive end-stop indicator dot on inactive track
                if (isExpressive && smoothFraction < 0.96f) {
                    drawCircle(
                        color = accentColor.copy(alpha = 0.55f),
                        radius = 2.4.dp.toPx(),
                        center = Offset(padPx + usableW - tH * 0.45f, cy)
                    )
                }

                // Thumb: M3 Expressive tall pill handle vs iOS 26 Liquid Glass refractive glass droplet
                if (isExpressive) {
                    val hW = 5.5.dp.toPx() * thumbScale
                    val hH = 28.dp.toPx() * (1f + (thumbScale - 1f) * 0.45f)
                    // Expressive gap halo around handle
                    drawRoundRect(
                        color = glass.surfaceElevated,
                        topLeft = Offset(thumbCenterX - hW / 2f - 3.dp.toPx(), cy - hH / 2f),
                        size = Size(hW + 6.dp.toPx(), hH),
                        cornerRadius = CornerRadius(hW, hW)
                    )
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(thumbCenterX - hW / 2f, cy - hH / 2f),
                        size = Size(hW, hH),
                        cornerRadius = CornerRadius(hW / 2f, hW / 2f)
                    )
                } else {
                    val thumbW = (if (isDragging) 34.dp else 26.dp).toPx()
                    val thumbH = (if (isDragging) 24.dp else 22.dp).toPx()
                    val tl = Offset(thumbCenterX - thumbW / 2f, cy - thumbH / 2f)
                    val sz = Size(thumbW, thumbH)
                    val r = CornerRadius(thumbH / 2f, thumbH / 2f)

                    // Subtle glass drop shadow
                    drawRoundRect(
                        color = Color.Black.copy(alpha = if (glass.isDark) 0.38f else 0.16f),
                        topLeft = tl.copy(y = tl.y + 2.dp.toPx()),
                        size = sz,
                        cornerRadius = r
                    )
                    // Translucent liquid glass body
                    drawRoundRect(
                        color = if (glass.isDark) Color(0xF0FFFFFF) else Color(0xFFFFFFFF),
                        topLeft = tl,
                        size = sz,
                        cornerRadius = r
                    )
                    // Specular Fresnel rim
                    drawRoundRect(
                        color = if (isDragging) accentColor else glass.border,
                        topLeft = tl,
                        size = sz,
                        cornerRadius = r,
                        style = Stroke(width = if (isDragging) 1.5.dp.toPx() else 0.9.dp.toPx())
                    )
                }
            }
        }
    }
}

/**
 * Complete typing-free Birthdate selector powered by 3 modern, spring-animated sliders
 * (Year, Month, Day) with automatic leap-year clamping, live localized date readout,
 * automatic age calculation, and haptic feedback on every tick.
 */
@Composable
fun BirthDateSliderPicker(
    year: Int,
    month: Int,
    day: Int,
    onDateChange: (year: Int, month: Int, day: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val isExpressive = glass.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE

    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val minYear = currentYear - 95
    val maxYear = currentYear - 13

    val safeYear = year.coerceIn(minYear, maxYear)
    val safeMonth = month.coerceIn(1, 12)
    val maxDayInMonth = remember(safeYear, safeMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, safeYear)
            set(Calendar.MONTH, safeMonth - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    val safeDay = day.coerceIn(1, maxDayInMonth)

    val isoDate = remember(safeYear, safeMonth, safeDay) {
        String.format(Locale.US, "%04d-%02d-%02d", safeYear, safeMonth, safeDay)
    }
    val calculatedAge = remember(isoDate) {
        UserProfileEntity.calculateAgeFromIso(isoDate) ?: (currentYear - safeYear)
    }
    val formattedDate = remember(isoDate, fmt) {
        fmt.formatBirthDate(isoDate) ?: String.format(Locale.US, "%02d.%02d.%04d", safeDay, safeMonth, safeYear)
    }
    val monthNames = remember(fmt.locale) {
        DateFormatSymbols(fmt.locale).months.filter { it.isNotBlank() }
    }
    val currentMonthName = monthNames.getOrElse(safeMonth - 1) { safeMonth.toString() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("birthdate_slider_picker"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Hero Date Readout + Automatic Age Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(if (isExpressive) 20.dp else 16.dp))
                .background(if (isExpressive) glass.surfaceElevated else glass.subtleFill)
                .border(0.8.dp, glass.border, RoundedCornerShape(if (isExpressive) 20.dp else 16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr(R.string.birthdate_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary
                )
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = if (isExpressive) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            MacroPillChip(
                label = tr(R.string.birthdate_auto_age_fmt, calculatedAge),
                color = glass.mint,
                containerColor = glass.mintContainer
            )
        }

        // Year Slider
        ExpressiveGlassSlider(
            label = tr(R.string.birthdate_year),
            valueText = safeYear.toString(),
            value = safeYear,
            min = minYear,
            max = maxYear,
            majorStep = 5,
            accentColor = glass.mint,
            testTag = "birthdate_year_slider",
            onValueChange = { newYear ->
                val maxD = daysInMonth(newYear, safeMonth)
                onDateChange(newYear, safeMonth, safeDay.coerceAtMost(maxD))
            }
        )

        // Month Slider
        ExpressiveGlassSlider(
            label = tr(R.string.birthdate_month),
            valueText = currentMonthName,
            value = safeMonth,
            min = 1,
            max = 12,
            majorStep = 3,
            accentColor = glass.protein,
            testTag = "birthdate_month_slider",
            onValueChange = { newMonth ->
                val maxD = daysInMonth(safeYear, newMonth)
                onDateChange(safeYear, newMonth, safeDay.coerceAtMost(maxD))
            }
        )

        // Day Slider
        ExpressiveGlassSlider(
            label = tr(R.string.birthdate_day),
            valueText = String.format(Locale.US, "%02d", safeDay),
            value = safeDay,
            min = 1,
            max = maxDayInMonth,
            majorStep = 5,
            accentColor = glass.carbs,
            testTag = "birthdate_day_slider",
            onValueChange = { newDay ->
                onDateChange(safeYear, safeMonth, newDay.coerceIn(1, maxDayInMonth))
            }
        )
    }
}

private fun daysInMonth(year: Int, month: Int): Int {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
}
