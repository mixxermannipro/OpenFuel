package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.i18n.AppDesignStyle
import com.example.ui.i18n.tr
import com.example.ui.theme.LocalGlassTokens
import kotlinx.coroutines.launch

@Composable
fun LiquidGlassSheet(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val glass = LocalGlassTokens.current
    val reducedMotion = LocalReducedMotion.current
    val isExpressive = glass.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }
    val dismissThresholdPx = with(LocalDensity.current) { 105.dp.toPx() }
    var crossedDismissThreshold by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) {
            dragOffsetY.snapTo(0f)
            crossedDismissThreshold = false
        }
    }

    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    val specularBrush = remember(glass.specularStart, glass.border, glass.specularEnd) {
        Brush.linearGradient(listOf(glass.specularStart, glass.border, glass.specularEnd))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(if (reducedMotion) snap() else spring(stiffness = Spring.StiffnessMedium)),
            exit = fadeOut(if (reducedMotion) snap() else spring(stiffness = Spring.StiffnessMedium))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (glass.isDark) 0.62f else 0.34f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            HapticEngine.tick(view)
                            onDismiss()
                        }
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = if (reducedMotion) {
                fadeIn(snap())
            } else {
                slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(dampingRatio = if (isExpressive) 0.66f else 0.72f, stiffness = 360f)
                ) + fadeIn(spring(stiffness = Spring.StiffnessMedium))
            },
            exit = if (reducedMotion) {
                fadeOut(snap())
            } else {
                slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f)
                ) + fadeOut(spring(stiffness = Spring.StiffnessMedium))
            }
        ) {
            val shape = if (isExpressive) {
                RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
            } else {
                RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
            }
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .heightIn(max = 720.dp)
                    .graphicsLayer {
                        translationY = dragOffsetY.value.coerceAtLeast(0f)
                        shadowElevation = if (isExpressive) 12.dp.toPx() else 22.dp.toPx()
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
                            Modifier.border(0.6.dp, glass.border, shape)
                        }
                    )
                    .drawWithContent {
                        drawContent()
                        if (!isExpressive && glass.topHighlight != Color.Transparent) {
                            drawLine(
                                color = glass.topHighlight,
                                start = Offset(32.dp.toPx(), 0.9.dp.toPx()),
                                end = Offset(size.width - 32.dp.toPx(), 0.9.dp.toPx()),
                                strokeWidth = 1.1.dp.toPx()
                            )
                        }
                    }
                    .imePadding()
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    scope.launch {
                                        if (dragOffsetY.value > dismissThresholdPx) {
                                            HapticEngine.tick(view)
                                            onDismiss()
                                        } else {
                                            dragOffsetY.animateTo(
                                                0f,
                                                spring(dampingRatio = 0.65f, stiffness = 420f)
                                            )
                                        }
                                        crossedDismissThreshold = false
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        crossedDismissThreshold = false
                                        dragOffsetY.animateTo(
                                            0f,
                                            spring(dampingRatio = 0.65f, stiffness = 420f)
                                        )
                                    }
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    scope.launch {
                                        val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                                        val nowCrossed = next > dismissThresholdPx
                                        if (nowCrossed != crossedDismissThreshold) {
                                            crossedDismissThreshold = nowCrossed
                                            HapticEngine.tick(view)
                                        }
                                        dragOffsetY.snapTo(next)
                                    }
                                }
                            )
                        }
                        .padding(top = 10.dp, bottom = 8.dp, start = 20.dp, end = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .width(if (isExpressive) 36.dp else 44.dp)
                            .height(if (isExpressive) 4.dp else 4.5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(glass.textTertiary.copy(alpha = 0.45f))
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = glass.textPrimary
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                HapticEngine.tick(view)
                                onDismiss()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = tr(R.string.close),
                                tint = glass.textSecondary
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 18.dp),
                    content = content
                )
            }
        }
    }
}
