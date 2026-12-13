package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.AppDesignStyle
import com.example.ui.theme.LocalGlassTokens

/**
 * Dual-architecture adaptive surface card:
 * 1. Apple iOS 26 Liquid Glass:
 *    - Translucent layered glass fill, concentric continuous curvature,
 *      angled Fresnel specular rim border, and crisp top catch-light edge.
 * 2. Google Material 3 Expressive:
 *    - Tonal surface container hierarchy, generous organic corner radius,
 *      and M3 Expressive shape-morphing on press (corners tighten smoothly via physics spring).
 *
 * Optimized for 120Hz LazyColumn scrolling: zero animation/interaction allocations when non-clickable,
 * and GPU graphicsLayer shadows/transforms only.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    elevated: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalGlassTokens.current
    val isExpressive = glass.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE
    val baseRadius = if (isExpressive) {
        (cornerRadius + 4.dp).coerceAtMost(32.dp)
    } else {
        cornerRadius.coerceAtLeast(20.dp)
    }
    val fill = if (elevated) glass.surfaceElevated else glass.surface
    val elevationDp = if (isExpressive) {
        if (elevated) 3.dp else 1.dp
    } else {
        if (elevated) 12.dp else 5.dp
    }

    val specularBrush = remember(glass.specularStart, glass.border, glass.specularEnd) {
        Brush.linearGradient(
            colors = listOf(glass.specularStart, glass.border, glass.specularEnd)
        )
    }

    val interactiveMod = if (onClick != null) {
        val view = LocalView.current
        val reducedMotion = LocalReducedMotion.current
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (isPressed && !reducedMotion) {
                if (isExpressive) 0.978f else 0.968f
            } else 1f,
            animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.58f, stiffness = 460f),
            label = "cardPressScale"
        )
        // Signature M3 Expressive shape-morphing on press!
        val animatedRadius by animateDpAsState(
            targetValue = if (isExpressive && isPressed && !reducedMotion) (baseRadius - 8.dp).coerceAtLeast(14.dp) else baseRadius,
            animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.62f, stiffness = 440f),
            label = "cardShapeMorph"
        )
        val shape = RoundedCornerShape(animatedRadius)
        val rippleColor = if (glass.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)

        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                shadowElevation = elevationDp.toPx()
                this.shape = shape
                clip = true
                ambientShadowColor = glass.shadowAmbient
                spotShadowColor = glass.shadowSpot
            }
            .clip(shape)
            .background(fill)
            .then(
                if (!isExpressive) {
                    Modifier.border(width = 0.9.dp, brush = specularBrush, shape = shape)
                } else {
                    Modifier.border(width = 0.6.dp, color = glass.border, shape = shape)
                }
            )
            .then(
                if (!isExpressive && glass.topHighlight != Color.Transparent) {
                    Modifier.drawWithContent {
                        drawContent()
                        val inset = animatedRadius.toPx() * 0.45f
                        drawLine(
                            color = glass.topHighlight,
                            start = Offset(inset, 0.9.dp.toPx()),
                            end = Offset(size.width - inset, 0.9.dp.toPx()),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                } else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = rippleColor),
                onClick = {
                    HapticEngine.tap(view)
                    onClick()
                }
            )
    } else {
        val shape = remember(baseRadius) { RoundedCornerShape(baseRadius) }
        Modifier
            .graphicsLayer {
                shadowElevation = elevationDp.toPx()
                this.shape = shape
                clip = true
                ambientShadowColor = glass.shadowAmbient
                spotShadowColor = glass.shadowSpot
            }
            .clip(shape)
            .background(fill)
            .then(
                if (!isExpressive) {
                    Modifier.border(width = 0.9.dp, brush = specularBrush, shape = shape)
                } else {
                    Modifier.border(width = 0.6.dp, color = glass.border, shape = shape)
                }
            )
            .then(
                if (!isExpressive && glass.topHighlight != Color.Transparent) {
                    Modifier.drawWithContent {
                        drawContent()
                        val inset = baseRadius.toPx() * 0.45f
                        drawLine(
                            color = glass.topHighlight,
                            start = Offset(inset, 0.9.dp.toPx()),
                            end = Offset(size.width - inset, 0.9.dp.toPx()),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                } else Modifier
            )
    }

    Box(
        modifier = modifier
            .then(interactiveMod)
            .padding(contentPadding),
        content = content
    )
}

fun Modifier.springClickable(
    shape: Shape = RoundedCornerShape(16.dp),
    enableHaptic: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val glass = LocalGlassTokens.current
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.95f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.56f, stiffness = 480f),
        label = "springPress"
    )
    val rippleColor = if (glass.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(shape)
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(color = rippleColor),
            onClick = {
                if (enableHaptic) HapticEngine.tap(view)
                onClick()
            }
        )
}

/**
 * Zero-jank container for LazyColumn items at 120Hz.
 */
@Composable
fun StaggeredGlassAppear(
    @Suppress("UNUSED_PARAMETER") index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier) {
        content()
    }
}

@Composable
fun AnimatedIntText(
    value: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.headlineMedium,
    color: Color = LocalGlassTokens.current.textPrimary,
    format: (Int) -> String = { it.toString() }
) {
    val reducedMotion = LocalReducedMotion.current
    val animated by animateIntAsState(
        targetValue = value,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessLow
            )
        },
        label = "animatedInt"
    )
    Text(
        text = format(animated),
        modifier = modifier,
        style = style,
        color = color,
        maxLines = 1
    )
}

@Composable
fun MacroPillChip(
    label: String,
    color: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val shape = if (glass.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE) {
        RoundedCornerShape(50)
    } else {
        RoundedCornerShape(10.dp)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(0.75.dp, color.copy(alpha = 0.30f), shape)
            .padding(horizontal = 9.dp, vertical = 3.5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1
        )
    }
}
