package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalGlassTokens
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class AppTab(
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    HEUTE("Heute", Icons.Rounded.DonutLarge, "nav_tab_heute"),
    VERLAUF("Verlauf", Icons.Rounded.ShowChart, "nav_tab_verlauf"),
    PROFIL("Profil", Icons.Rounded.Person, "nav_tab_profil")
}

/**
 * Floating Liquid Glass Pill Bottom Navigation Bar.
 *
 * Physics:
 * - Hold finger & swipe left/right: glass lens follows finger 1:1, stretches horizontally
 *   proportional to swipe velocity, icons scale up as the lens approaches them, and tabs
 *   switch live with subtle haptic tick so screen content slides in swipe direction.
 * - Release: springs smoothly to exact tab slot.
 * - Cancel: restores the initial starting tab seamlessly.
 * - Scroll hiding: slides out smoothly when scrolling down, returns when scrolling up.
 */
@Composable
fun LiquidGlassNavBar(
    selectedTab: AppTab,
    isVisible: Boolean,
    onSelectTab: (tab: AppTab, direction: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tabs = AppTab.entries
    val tabCount = tabs.size

    val hideOffsetY by animateDpAsState(
        targetValue = if (isVisible) 0.dp else 112.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
        label = "navBarHideOffset"
    )
    val hideAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = spring(stiffness = 380f),
        label = "navBarHideAlpha"
    )

    // Continuous normalized lens position in [0f, tabCount - 1]
    val lensPos = remember { Animatable(selectedTab.ordinal.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var rawVelocityStretch by remember { mutableFloatStateOf(0f) }

    val stretchX by animateFloatAsState(
        targetValue = if (isDragging) (1.03f + rawVelocityStretch).coerceIn(1.0f, 1.16f) else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 450f),
        label = "lensStretchX"
    )
    val stretchY by animateFloatAsState(
        targetValue = if (isDragging) (1.0f - rawVelocityStretch * 0.35f).coerceIn(0.92f, 1f) else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 450f),
        label = "lensStretchY"
    )

    // Sync lens when tab changes via tap or external navigation
    LaunchedEffect(selectedTab, isDragging) {
        if (!isDragging) {
            lensPos.animateTo(
                targetValue = selectedTab.ordinal.toFloat(),
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 420f)
            )
        }
    }

    val pillShape = RoundedCornerShape(34.dp)

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 14.dp, start = 20.dp, end = 20.dp)
            .offset(y = hideOffsetY)
            .graphicsLayer { alpha = hideAlpha },
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .width(292.dp)
                .height(66.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = pillShape,
                    ambientColor = Color.Black.copy(alpha = 0.55f),
                    spotColor = Color.Black.copy(alpha = 0.70f)
                )
                .clip(pillShape)
                .background(glass.pillFill)
                .border(0.85.dp, glass.border, pillShape)
                .drawWithContent {
                    drawContent()
                    drawLine(
                        color = glass.topHighlight,
                        start = Offset(30.dp.toPx(), 0.8.dp.toPx()),
                        end = Offset(size.width - 30.dp.toPx(), 0.8.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                .padding(5.dp)
        ) {
            val innerWidthPx = with(density) { maxWidth.toPx() }
            val slotWidthPx = innerWidthPx / tabCount
            val slotWidthDp = maxWidth / tabCount

            // Interactive 1:1 finger tracking + velocity stretch + tap + cancel restore
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(tabCount, innerWidthPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startTab = selectedTab
                            var currentLiveTab = selectedTab
                            val velocityTracker = VelocityTracker()
                            velocityTracker.addPosition(down.uptimeMillis, down.position)

                            val downSlot = ((down.position.x / slotWidthPx).toInt())
                                .coerceIn(0, tabCount - 1)
                            var movedSignificantly = false
                            var canceled = false
                            val touchSlop = viewConfiguration.touchSlop

                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: break

                                if (!change.pressed) {
                                    // Finger lifted normally
                                    break
                                }

                                if (change.isConsumed) {
                                    canceled = true
                                    break
                                }

                                val dx = change.position.x - down.position.x
                                if (!movedSignificantly && abs(dx) > touchSlop * 0.6f) {
                                    movedSignificantly = true
                                    isDragging = true
                                }

                                if (movedSignificantly) {
                                    val delta = change.positionChange()
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    val vx = abs(velocityTracker.calculateVelocity().x)
                                    rawVelocityStretch = (vx / 4800f).coerceIn(0f, 0.14f)

                                    // 1:1 finger tracking across pill slots
                                    val normalized = ((change.position.x - slotWidthPx * 0.5f) / slotWidthPx)
                                        .coerceIn(0f, (tabCount - 1).toFloat())

                                    scope.launch { lensPos.snapTo(normalized) }

                                    val nearestIdx = normalized.roundToInt().coerceIn(0, tabCount - 1)
                                    val targetTab = tabs[nearestIdx]
                                    if (targetTab != currentLiveTab) {
                                        val dir = if (targetTab.ordinal > currentLiveTab.ordinal) 1 else -1
                                        currentLiveTab = targetTab
                                        triggerTabHaptic(context)
                                        onSelectTab(targetTab, dir)
                                    }
                                    if (abs(delta.x) > 0f) {
                                        change.consume()
                                    }
                                }
                            }

                            isDragging = false
                            rawVelocityStretch = 0f

                            if (canceled) {
                                // Gesture cancelled: restore starting tab cleanly
                                if (currentLiveTab != startTab) {
                                    val dir = if (startTab.ordinal > currentLiveTab.ordinal) 1 else -1
                                    onSelectTab(startTab, dir)
                                }
                                scope.launch {
                                    lensPos.animateTo(
                                        startTab.ordinal.toFloat(),
                                        spring(dampingRatio = 0.72f, stiffness = 420f)
                                    )
                                }
                            } else if (!movedSignificantly) {
                                // Clean tap on tab slot
                                val tappedTab = tabs[downSlot]
                                if (tappedTab != selectedTab) {
                                    val dir = if (tappedTab.ordinal > selectedTab.ordinal) 1 else -1
                                    triggerTabHaptic(context)
                                    onSelectTab(tappedTab, dir)
                                }
                            } else {
                                // Snap lens smoothly to active slot
                                scope.launch {
                                    lensPos.animateTo(
                                        currentLiveTab.ordinal.toFloat(),
                                        spring(dampingRatio = 0.68f, stiffness = 420f)
                                    )
                                }
                            }
                        }
                    }
            ) {
                // Moving Liquid Glass Lens Pill
                val lensShape = RoundedCornerShape(28.dp)
                Box(
                    modifier = Modifier
                        .offset { IntOffset((lensPos.value * slotWidthPx).roundToInt(), 0) }
                        .width(slotWidthDp)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = stretchX
                            scaleY = stretchY
                        }
                        .clip(lensShape)
                        .background(glass.lensFill)
                        .border(0.75.dp, Color.White.copy(alpha = 0.22f), lensShape)
                        .drawWithContent {
                            drawContent()
                            drawLine(
                                color = Color.White.copy(alpha = 0.34f),
                                start = Offset(18.dp.toPx(), 0.75.dp.toPx()),
                                end = Offset(size.width - 18.dp.toPx(), 0.75.dp.toPx()),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                )

                // Tab Icons & Labels (growing smoothly toward the lens)
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val distance = abs(lensPos.value - index.toFloat()).coerceIn(0f, 1f)
                        val proximity = 1f - distance // 1f when lens is centered on this tab
                        val iconScale = 1f + 0.16f * proximity
                        val tint = if (proximity > 0.5f) glass.textPrimary else glass.textSecondary

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag(tab.testTag),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = tint,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = tint,
                                maxLines = 1,
                                modifier = Modifier.graphicsLayer {
                                    val txtScale = 0.96f + 0.06f * proximity
                                    scaleX = txtScale
                                    scaleY = txtScale
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
private fun triggerTabHaptic(context: Context) {
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            val vibrator = vm?.defaultVibrator ?: return
            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
        } else {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(12L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                vibrator.vibrate(12L)
            }
        }
    }
}
