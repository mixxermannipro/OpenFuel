package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class GlassTokens(
    val canvas: Color = CanvasDark,
    val surface: Color = GlassSurface,
    val surfaceElevated: Color = GlassSurfaceElevated,
    val pillFill: Color = GlassPillFill,
    val lensFill: Color = GlassLensFill,
    val topHighlight: Color = GlassTopHighlight,
    val border: Color = GlassBorder,
    val divider: Color = GlassDivider,
    val protein: Color = ProteinBlue,
    val proteinContainer: Color = ProteinBlueContainer,
    val carbs: Color = CarbsAmber,
    val carbsContainer: Color = CarbsAmberContainer,
    val fat: Color = FatCoral,
    val fatContainer: Color = FatCoralContainer,
    val mint: Color = AccentMint,
    val mintContainer: Color = AccentMintContainer,
    val warning: Color = WarningRed,
    val warningContainer: Color = WarningRedContainer,
    val ringTrack: Color = RingTrack,
    val textPrimary: Color = TextPrimary,
    val textSecondary: Color = TextSecondary,
    val textTertiary: Color = TextTertiary
)

val LocalGlassTokens = staticCompositionLocalOf { GlassTokens() }

private val KlarKalDarkScheme = darkColorScheme(
    primary = AccentMint,
    onPrimary = Color(0xFF06160B),
    primaryContainer = AccentMintContainer,
    onPrimaryContainer = AccentMint,
    secondary = ProteinBlue,
    onSecondary = Color(0xFF041326),
    secondaryContainer = ProteinBlueContainer,
    onSecondaryContainer = ProteinBlue,
    tertiary = CarbsAmber,
    onTertiary = Color(0xFF1F1300),
    background = CanvasDark,
    onBackground = TextPrimary,
    surface = GlassSurface,
    onSurface = TextPrimary,
    surfaceVariant = GlassSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    outlineVariant = GlassDivider,
    error = WarningRed,
    onError = Color(0xFF210404),
    errorContainer = WarningRedContainer,
    onErrorContainer = WarningRed
)

private val KlarKalShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun KlarKalTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalGlassTokens provides GlassTokens()) {
        MaterialTheme(
            colorScheme = KlarKalDarkScheme,
            typography = KlarKalTypography,
            shapes = KlarKalShapes,
            content = content
        )
    }
}
