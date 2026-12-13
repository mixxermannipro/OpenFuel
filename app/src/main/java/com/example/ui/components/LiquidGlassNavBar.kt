package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.i18n.AppDesignStyle
import com.example.ui.i18n.tr
import com.example.ui.screens.AddFoodMode
import com.example.ui.theme.LocalGlassTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class AppTab(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val testTag: String,
    /** Visual slot index in the 5-slot dock [0, 1, (2 = Plus), 3, 4] */
    val dockSlot: Int
) {
    HEUTE(R.string.nav_today, Icons.Rounded.DonutLarge, "nav_tab_heute", 0),
    VERLAUF(R.string.nav_history, Icons.Rounded.ShowChart, "nav_tab_verlauf", 1),
    REZEPTE(R.string.nav_recipes, Icons.Rounded.MenuBook, "nav_tab_rezepte", 3),
    PROFIL(R.string.nav_profile, Icons.Rounded.Person, "nav_tab_profil", 4);

    companion object {
        fun nearestTabForDockSlot(slotFloat: Float): AppTab {
            return entries.minBy { abs(it.dockSlot.toFloat() - slotFloat) }
        }
    }
}

/**
 * Dual-spec Interactive Floating Dock with 120Hz GPU physics & tactile HapticEngine feedback:
 *
 * - Apple iOS 26 Liquid Glass:
 *   Translucent floating glass capsule with diagonal Fresnel specular rim, refractive droplet lens
 *   that inflates on press-hold, stretches organically with swipe velocity, magnifies icons beneath,
 *   and snaps with Apple fluid spring physics.
 *
 * - Google Material 3 Expressive:
 *   Vibrant floating toolbar (`surfaceContainerHighest`) with expressive active indicator pill
 *   and a morphing Squircle-to-Circle Expressive FAB in the center — retaining 100% of hold-and-swipe
 *   live navigation + crisp haptics.
 */
@Composable
fun LiquidGlassNavBar(
    selectedTab: AppTab,
    isVisible: Boolean,
    isAddMenuOpen: Boolean,
    onSelectTab: (tab: AppTab, direction: Int) -> Unit,
    onToggleAddMenu: () -> Unit,
    onDismissAddMenu: () -> Unit,
    onPickAddMode: (AddFoodMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val reducedMotion = LocalReducedMotion.current
    val isExpressive = glass.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val totalSlots = 5

    val latestSelectedTab by rememberUpdatedState(selectedTab)
    val latestAddMenuOpen by rememberUpdatedState(isAddMenuOpen)
    val latestOnSelectTab by rememberUpdatedState(onSelectTab)
    val latestOnToggleAddMenu by rememberUpdatedState(onToggleAddMenu)
    val latestOnDismissAddMenu by rememberUpdatedState(onDismissAddMenu)

    // GPU-only hide/reveal animation (zero layout passes during 120Hz fling scrolling)
    val hideOffsetY by animateDpAsState(
        targetValue = if (isVisible || isAddMenuOpen) 0.dp else 118.dp,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "dockHideY"
    )
    val hideAlpha by animateFloatAsState(
        targetValue = if (isVisible || isAddMenuOpen) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else spring(stiffness = 440f),
        label = "dockHideAlpha"
    )

    val lensSlot = remember { Animatable(selectedTab.dockSlot.toFloat()) }
    var isPressingLens by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var rawVelocityStretch by remember { mutableFloatStateOf(0f) }
    var velocityDirection by remember { mutableFloatStateOf(0f) }

    val lensActive = isPressingLens || isDragging

    // Fluid liquid tension squash-and-stretch
    val lensScaleX by animateFloatAsState(
        targetValue = when {
            reducedMotion -> 1f
            isDragging -> (1.14f + rawVelocityStretch).coerceIn(1.08f, 1.30f)
            isPressingLens -> 1.12f
            else -> 1f
        },
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.54f, stiffness = 460f),
        label = "lensStretchX"
    )
    val lensScaleY by animateFloatAsState(
        targetValue = when {
            reducedMotion -> 1f
            isDragging -> (1.10f - rawVelocityStretch * 0.42f).coerceIn(0.94f, 1.14f)
            isPressingLens -> 1.11f
            else -> 1f
        },
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.54f, stiffness = 460f),
        label = "lensStretchY"
    )
    val dockPressScale by animateFloatAsState(
        targetValue = if (lensActive && !reducedMotion) 1.018f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.60f, stiffness = 420f),
        label = "dockPressScale"
    )
    val lensTiltDeg by animateFloatAsState(
        targetValue = if (isDragging && !reducedMotion) (velocityDirection * rawVelocityStretch * 16f).coerceIn(-2.5f, 2.5f) else 0f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.55f, stiffness = 460f),
        label = "lensTilt"
    )
    val plusRotation by animateFloatAsState(
        targetValue = if (isAddMenuOpen) 45f else 0f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.56f, stiffness = 430f),
        label = "plusRotation"
    )
    // M3 Expressive FAB morphs from rounded squircle (16dp) to full circle (25dp) when open!
    val expressiveFabCorner by animateDpAsState(
        targetValue = if (isAddMenuOpen) 25.dp else 16.dp,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.58f, stiffness = 420f),
        label = "expressiveFabMorph"
    )

    LaunchedEffect(selectedTab, isDragging, isPressingLens, reducedMotion) {
        if (!isDragging && !isPressingLens) {
            if (reducedMotion) {
                lensSlot.snapTo(selectedTab.dockSlot.toFloat())
            } else {
                lensSlot.animateTo(
                    targetValue = selectedTab.dockSlot.toFloat(),
                    animationSpec = spring(dampingRatio = 0.64f, stiffness = 440f)
                )
            }
        }
    }

    val dockSpecularBrush = remember(glass.specularStart, glass.border, glass.specularEnd, lensActive) {
        Brush.linearGradient(
            colors = if (lensActive) {
                listOf(
                    Color.White.copy(alpha = if (glass.isDark) 0.56f else 0.96f),
                    glass.mint.copy(alpha = 0.35f),
                    glass.specularEnd
                )
            } else {
                listOf(glass.specularStart, glass.border, glass.specularEnd)
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = isAddMenuOpen,
            enter = fadeIn(spring(stiffness = 400f)),
            exit = fadeOut(spring(stiffness = 440f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (glass.isDark) 0.44f else 0.22f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            HapticEngine.tick(view)
                            onDismissAddMenu()
                        }
                    )
            )
        }

        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(bottom = 14.dp, start = 14.dp, end = 14.dp)
                .graphicsLayer {
                    translationY = with(density) { hideOffsetY.toPx() }
                    alpha = hideAlpha
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(
                visible = isAddMenuOpen,
                enter = slideInVertically(
                    initialOffsetY = { it / 2 },
                    animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f)
                ) + scaleIn(
                    initialScale = 0.85f,
                    animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f)
                ) + fadeIn(spring(stiffness = 440f)),
                exit = slideOutVertically(
                    targetOffsetY = { it / 2 },
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 480f)
                ) + scaleOut(
                    targetScale = 0.88f,
                    animationSpec = spring(stiffness = 480f)
                ) + fadeOut(spring(stiffness = 480f))
            ) {
                BouncyDockAddMenu(
                    onPickMode = { mode ->
                        HapticEngine.confirm(view)
                        onPickAddMode(mode)
                    },
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            // Concentric outer stadium pill
            val pillShape = remember { RoundedCornerShape(36.dp) }

            BoxWithConstraints(
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .height(70.dp)
                    .graphicsLayer {
                        scaleX = dockPressScale
                        scaleY = dockPressScale
                        shadowElevation = when {
                            isExpressive -> if (lensActive) 12.dp.toPx() else 8.dp.toPx()
                            lensActive -> 24.dp.toPx()
                            else -> 16.dp.toPx()
                        }
                        shape = pillShape
                        clip = false
                        ambientShadowColor = glass.shadowAmbient
                        spotShadowColor = glass.shadowSpot
                    }
                    .clip(pillShape)
                    .background(glass.pillFill)
                    .then(
                        if (!isExpressive) {
                            Modifier.border(
                                width = if (lensActive) 1.15.dp else 0.9.dp,
                                brush = dockSpecularBrush,
                                shape = pillShape
                            )
                        } else {
                            Modifier.border(
                                width = 0.75.dp,
                                color = glass.border,
                                shape = pillShape
                            )
                        }
                    )
                    .drawWithContent {
                        drawContent()
                        if (!isExpressive && glass.topHighlight != Color.Transparent) {
                            drawLine(
                                color = glass.topHighlight,
                                start = Offset(30.dp.toPx(), 1.dp.toPx()),
                                end = Offset(size.width - 30.dp.toPx(), 1.dp.toPx()),
                                strokeWidth = 1.1.dp.toPx()
                            )
                        }
                    }
                    .padding(5.dp)
            ) {
                val innerWidthPx = with(density) { maxWidth.toPx() }
                val slotWidthPx = innerWidthPx / totalSlots
                val slotWidthDp = maxWidth / totalSlots

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(innerWidthPx) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val startTab = latestSelectedTab
                                var currentLiveTab = startTab
                                val velocityTracker = VelocityTracker()
                                velocityTracker.addPosition(down.uptimeMillis, down.position)

                                val downSlot = ((down.position.x / slotWidthPx).toInt())
                                    .coerceIn(0, totalSlots - 1)
                                var movedSignificantly = false
                                var canceled = false
                                val touchSlop = viewConfiguration.touchSlop

                                // Press-hold activation: holding finger on a tab slot inflates the Liquid Glass droplet
                                val holdJob = scope.launch {
                                    delay(90L)
                                    if (!movedSignificantly && downSlot != 2) {
                                        isPressingLens = true
                                        HapticEngine.tick(view)
                                        val downNorm = ((down.position.x - slotWidthPx * 0.5f) / slotWidthPx)
                                            .coerceIn(0f, (totalSlots - 1).toFloat())
                                        lensSlot.animateTo(
                                            downNorm,
                                            spring(dampingRatio = 0.64f, stiffness = 520f)
                                        )
                                    }
                                }

                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    if (change.isConsumed) {
                                        canceled = true
                                        break
                                    }

                                    val dx = change.position.x - down.position.x
                                    val dy = change.position.y - down.position.y

                                    if (dy < -115.dp.toPx()) {
                                        canceled = true
                                        break
                                    }

                                    if (!movedSignificantly && abs(dx) > touchSlop * 0.40f) {
                                        movedSignificantly = true
                                        holdJob.cancel()
                                        isPressingLens = true
                                        isDragging = true
                                        HapticEngine.tick(view)
                                        if (latestAddMenuOpen) latestOnDismissAddMenu()
                                    }

                                    if (movedSignificantly || isPressingLens) {
                                        val delta = change.positionChange()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        val vxSigned = velocityTracker.calculateVelocity().x
                                        val vx = abs(vxSigned)
                                        rawVelocityStretch = (vx / 3200f).coerceIn(0f, 0.17f)
                                        velocityDirection = if (vxSigned >= 0f) 1f else -1f

                                        val normalized = ((change.position.x - slotWidthPx * 0.5f) / slotWidthPx)
                                            .coerceIn(0f, (totalSlots - 1).toFloat())

                                        scope.launch { lensSlot.snapTo(normalized) }

                                        if (movedSignificantly) {
                                            val targetTab = AppTab.nearestTabForDockSlot(normalized)
                                            if (targetTab != currentLiveTab) {
                                                val dir = if (targetTab.ordinal > currentLiveTab.ordinal) 1 else -1
                                                currentLiveTab = targetTab
                                                HapticEngine.majorTick(view)
                                                latestOnSelectTab(targetTab, dir)
                                            }
                                            if (abs(delta.x) > 0f) change.consume()
                                        }
                                    }
                                }

                                holdJob.cancel()
                                val wasHolding = isPressingLens
                                isPressingLens = false
                                isDragging = false
                                rawVelocityStretch = 0f
                                velocityDirection = 0f

                                if (canceled) {
                                    HapticEngine.reject(view)
                                    if (currentLiveTab != startTab) {
                                        val dir = if (startTab.ordinal > currentLiveTab.ordinal) 1 else -1
                                        latestOnSelectTab(startTab, dir)
                                    }
                                    scope.launch {
                                        lensSlot.animateTo(
                                            startTab.dockSlot.toFloat(),
                                            spring(dampingRatio = 0.66f, stiffness = 440f)
                                        )
                                    }
                                } else if (!movedSignificantly) {
                                    if (downSlot == 2 && !wasHolding) {
                                        HapticEngine.confirm(view)
                                        latestOnToggleAddMenu()
                                    } else {
                                        if (latestAddMenuOpen) latestOnDismissAddMenu()
                                        val tappedTab = AppTab.entries.firstOrNull { it.dockSlot == downSlot }
                                        if (tappedTab != null && tappedTab != latestSelectedTab) {
                                            val dir = if (tappedTab.ordinal > latestSelectedTab.ordinal) 1 else -1
                                            HapticEngine.majorTick(view)
                                            latestOnSelectTab(tappedTab, dir)
                                        } else {
                                            HapticEngine.tick(view)
                                            scope.launch {
                                                lensSlot.animateTo(
                                                    latestSelectedTab.dockSlot.toFloat(),
                                                    spring(dampingRatio = 0.62f, stiffness = 440f)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    HapticEngine.tick(view)
                                    scope.launch {
                                        lensSlot.animateTo(
                                            currentLiveTab.dockSlot.toFloat(),
                                            spring(dampingRatio = 0.58f, stiffness = 430f)
                                        )
                                    }
                                }
                            }
                        }
                ) {
                    // Concentric inner pill (36dp outer - 5dp padding = 31dp inner curvature!)
                    val centerProximity = (1f - abs(lensSlot.value - 2f)).coerceIn(0f, 1f)
                    val lensShape = remember { RoundedCornerShape(31.dp) }

                    val lensBaseFill = if (!isExpressive) {
                        if (lensActive) {
                            if (glass.isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.82f)
                        } else {
                            glass.lensFill
                        }
                    } else {
                        if (lensActive) glass.mintContainer else glass.mintContainer.copy(alpha = 0.90f)
                    }

                    val lensSpecularBrush = remember(lensActive, glass.isDark, glass.mint) {
                        Brush.linearGradient(
                            colors = if (lensActive) {
                                listOf(
                                    Color.White.copy(alpha = if (glass.isDark) 0.72f else 0.98f),
                                    glass.mint.copy(alpha = if (glass.isDark) 0.45f else 0.35f),
                                    Color.White.copy(alpha = if (glass.isDark) 0.28f else 0.55f)
                                )
                            } else {
                                listOf(
                                    Color.White.copy(alpha = if (glass.isDark) 0.34f else 0.85f),
                                    Color.White.copy(alpha = if (glass.isDark) 0.12f else 0.20f)
                                )
                            }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(slotWidthDp)
                            .fillMaxHeight()
                            .graphicsLayer {
                                translationX = lensSlot.value * slotWidthPx
                                scaleX = lensScaleX * (1f - centerProximity * 0.14f)
                                scaleY = lensScaleY * (1f - centerProximity * 0.12f)
                                rotationZ = lensTiltDeg
                                alpha = (1f - centerProximity * 0.52f).coerceIn(0.30f, 1f)
                                if (lensActive && !isExpressive) {
                                    shadowElevation = 12.dp.toPx()
                                    shape = lensShape
                                    clip = true
                                    ambientShadowColor = glass.shadowAmbient
                                    spotShadowColor = glass.mint.copy(alpha = 0.35f)
                                }
                            }
                            .clip(lensShape)
                            .background(lensBaseFill)
                            .then(
                                if (!isExpressive) {
                                    Modifier.border(
                                        width = if (lensActive) 1.25.dp else 0.8.dp,
                                        brush = lensSpecularBrush,
                                        shape = lensShape
                                    )
                                } else if (lensActive) {
                                    Modifier.border(1.dp, glass.mint.copy(alpha = 0.45f), lensShape)
                                } else {
                                    Modifier
                                }
                            )
                            .drawWithContent {
                                drawContent()
                                if (!isExpressive) {
                                    // Apple iOS 26 Liquid Glass upper refractive specular catch-light
                                    drawLine(
                                        color = if (lensActive) {
                                            Color.White.copy(alpha = if (glass.isDark) 0.65f else 0.98f)
                                        } else {
                                            glass.topHighlight
                                        },
                                        start = Offset(14.dp.toPx(), 1.dp.toPx()),
                                        end = Offset(size.width - 14.dp.toPx(), 1.dp.toPx()),
                                        strokeWidth = if (lensActive) 1.6.dp.toPx() else 1.dp.toPx()
                                    )
                                    // Subtle refractive optical caustic ring while held/dragged
                                    if (lensActive) {
                                        drawRoundRect(
                                            color = glass.mint.copy(alpha = if (glass.isDark) 0.28f else 0.20f),
                                            topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                                            size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                                            cornerRadius = CornerRadius(29.dp.toPx()),
                                            style = Stroke(width = 1.dp.toPx())
                                        )
                                    }
                                }
                            }
                    )

                    // 5 Dock Slots: [Heute, Verlauf, Center (+), Rezepte, Profil]
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DockTabSlot(AppTab.HEUTE, lensSlot.value, lensActive, Modifier.weight(1f))
                        DockTabSlot(AppTab.VERLAUF, lensSlot.value, lensActive, Modifier.weight(1f))

                        // Center Action Button:
                        // - iOS 26 Liquid Glass: Specular circular glass orb
                        // - Material 3 Expressive: Morphing Squircle-to-Circle primary FAB
                        val plusScale by animateFloatAsState(
                            targetValue = if (centerProximity > 0.35f && isDragging) 0.88f else 1f,
                            animationSpec = spring(dampingRatio = 0.60f, stiffness = 460f),
                            label = "plusProximityScale"
                        )
                        val plusShape = if (isExpressive) {
                            RoundedCornerShape(expressiveFabCorner)
                        } else {
                            CircleShape
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("dock_plus_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            val plusBg = when {
                                isAddMenuOpen -> glass.mint
                                isExpressive -> glass.mint
                                else -> glass.surfaceElevated
                            }
                            val plusIconTint = when {
                                isAddMenuOpen -> glass.onAccent
                                isExpressive -> glass.onAccent
                                else -> glass.mint
                            }

                            Box(
                                modifier = Modifier
                                    .size(if (isExpressive) 50.dp else 48.dp)
                                    .graphicsLayer {
                                        scaleX = plusScale
                                        scaleY = plusScale
                                        shadowElevation = if (isExpressive) 6.dp.toPx() else 8.dp.toPx()
                                        shape = plusShape
                                        clip = true
                                        ambientShadowColor = glass.shadowAmbient
                                        spotShadowColor = glass.shadowSpot
                                    }
                                    .clip(plusShape)
                                    .background(plusBg)
                                    .then(
                                        if (!isExpressive) {
                                            Modifier.border(
                                                width = 1.dp,
                                                brush = Brush.linearGradient(
                                                    colors = listOf(
                                                        Color.White.copy(alpha = if (glass.isDark) 0.45f else 0.90f),
                                                        glass.mint.copy(alpha = 0.55f)
                                                    )
                                                ),
                                                shape = plusShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .drawWithContent {
                                        drawContent()
                                        if (!isExpressive) {
                                            drawLine(
                                                color = glass.topHighlight,
                                                start = Offset(size.width * 0.28f, 1.dp.toPx()),
                                                end = Offset(size.width * 0.72f, 1.dp.toPx()),
                                                strokeWidth = 1.dp.toPx()
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = tr(R.string.nav_add),
                                    tint = plusIconTint,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .graphicsLayer { rotationZ = plusRotation }
                                )
                            }
                        }

                        DockTabSlot(AppTab.REZEPTE, lensSlot.value, lensActive, Modifier.weight(1f))
                        DockTabSlot(AppTab.PROFIL, lensSlot.value, lensActive, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun DockTabSlot(
    tab: AppTab,
    lensSlot: Float,
    lensActive: Boolean,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val isExpressive = glass.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE
    val distance = abs(lensSlot - tab.dockSlot.toFloat()).coerceIn(0f, 1f)
    val proximity = 1f - distance
    val extraMagnify = if (lensActive) 0.16f * proximity else 0f
    val iconScale = 1f + 0.14f * proximity + extraMagnify
    val liftY = if (lensActive) -2.8f * proximity else 0f

    val isSelected = proximity > 0.52f
    val tint = when {
        isSelected && isExpressive -> glass.mint
        isSelected -> glass.textPrimary
        else -> glass.textSecondary
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .testTag(tab.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tr(tab.labelRes),
            tint = tint,
            modifier = Modifier
                .size(21.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                    translationY = liftY
                }
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = tr(tab.labelRes),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isSelected && isExpressive) FontWeight.Bold else FontWeight.Medium
            ),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.graphicsLayer {
                val txtScale = 0.94f + 0.08f * proximity + (if (lensActive) 0.04f * proximity else 0f)
                scaleX = txtScale
                scaleY = txtScale
            }
        )
    }
}

@Composable
private fun BouncyDockAddMenu(
    onPickMode: (AddFoodMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val isExpressive = glass.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE
    val shape = remember(isExpressive) { RoundedCornerShape(if (isExpressive) 30.dp else 28.dp) }
    val specularBrush = remember(glass.specularStart, glass.border, glass.specularEnd) {
        Brush.linearGradient(listOf(glass.specularStart, glass.border, glass.specularEnd))
    }

    Column(
        modifier = modifier
            .widthIn(max = 388.dp)
            .fillMaxWidth()
            .graphicsLayer {
                shadowElevation = if (isExpressive) 10.dp.toPx() else 18.dp.toPx()
                this.shape = shape
                clip = true
                ambientShadowColor = glass.shadowAmbient
                spotShadowColor = glass.shadowSpot
            }
            .clip(shape)
            .background(glass.surfaceElevated)
            .then(
                if (!isExpressive) {
                    Modifier.border(0.9.dp, specularBrush, shape)
                } else {
                    Modifier.border(0.75.dp, glass.border, shape)
                }
            )
            .drawWithContent {
                drawContent()
                if (!isExpressive && glass.topHighlight != Color.Transparent) {
                    drawLine(
                        color = glass.topHighlight,
                        start = Offset(24.dp.toPx(), 0.9.dp.toPx()),
                        end = Offset(size.width - 24.dp.toPx(), 0.9.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DockQuickTile(
                icon = Icons.Rounded.CameraAlt,
                title = tr(R.string.mode_photo),
                subtitle = tr(R.string.mode_photo_sub),
                accent = glass.mint,
                container = glass.mintContainer,
                testTag = "dock_option_photo",
                onClick = { onPickMode(AddFoodMode.PHOTO) },
                modifier = Modifier.weight(1f)
            )
            DockQuickTile(
                icon = Icons.Rounded.EditNote,
                title = tr(R.string.mode_write),
                subtitle = tr(R.string.mode_write_sub),
                accent = glass.protein,
                container = glass.proteinContainer,
                testTag = "dock_option_write",
                onClick = { onPickMode(AddFoodMode.WRITE) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DockQuickTile(
                icon = Icons.Rounded.QrCodeScanner,
                title = tr(R.string.mode_search),
                subtitle = tr(R.string.mode_search_sub),
                accent = glass.carbs,
                container = glass.carbsContainer,
                testTag = "dock_option_search",
                onClick = { onPickMode(AddFoodMode.SEARCH_BARCODE) },
                modifier = Modifier.weight(1f)
            )
            DockQuickTile(
                icon = Icons.Rounded.Edit,
                title = tr(R.string.mode_manual),
                subtitle = tr(R.string.mode_manual_sub),
                accent = glass.fat,
                container = glass.fatContainer,
                testTag = "dock_option_manual",
                onClick = { onPickMode(AddFoodMode.MANUAL) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DockQuickTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    container: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = modifier
            .springClickable(shape, enableHaptic = false, onClick = onClick)
            .background(glass.subtleFill)
            .border(0.75.dp, glass.border, shape)
            .testTag(testTag)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(container),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = glass.textPrimary,
                maxLines = 2,
                softWrap = true
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary,
                maxLines = 2,
                softWrap = true
            )
        }
    }
}
