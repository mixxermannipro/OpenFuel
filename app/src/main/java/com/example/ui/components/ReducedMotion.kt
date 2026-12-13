package com.example.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Reflects the system "Remove animations" / reduced motion preference
 * (`Settings.Global.ANIMATOR_DURATION_SCALE == 0f`).
 */
val LocalReducedMotion = compositionLocalOf { false }

fun isSystemReducedMotionEnabled(context: Context): Boolean {
    return runCatching {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        scale == 0f
    }.getOrDefault(false)
}

@Composable
fun ProvideReducedMotion(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val reduced = remember(context) { isSystemReducedMotionEnabled(context) }
    CompositionLocalProvider(LocalReducedMotion provides reduced, content = content)
}
