package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.AppAccentColor
import com.example.ui.i18n.AppDesignStyle
import com.example.ui.i18n.ThemeMode

@Immutable
data class AccentPalette(
    val accent: Color,
    val container: Color,
    val onAccent: Color
)

@Immutable
data class GlassTokens(
    val isDark: Boolean,
    val designStyle: AppDesignStyle,
    val accentColor: AppAccentColor,
    val canvas: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val pillFill: Color,
    val lensFill: Color,
    val topHighlight: Color,
    val specularStart: Color,
    val specularEnd: Color,
    val border: Color,
    val divider: Color,
    val subtleFill: Color,
    val shadowAmbient: Color,
    val shadowSpot: Color,
    val protein: Color,
    val proteinContainer: Color,
    val carbs: Color,
    val carbsContainer: Color,
    val fat: Color,
    val fatContainer: Color,
    val mint: Color,
    val mintContainer: Color,
    val onAccent: Color,
    val warning: Color,
    val warningContainer: Color,
    val ringTrack: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color
)

fun accentPreviewColor(accent: AppAccentColor, isDark: Boolean, dynamicFallback: Color? = null): Color {
    return when (accent) {
        AppAccentColor.SAGE -> if (isDark) AccentTealDark else AccentTealLight
        AppAccentColor.OCEAN -> if (isDark) Color(0xFF5FA2E8) else Color(0xFF2869AE)
        AppAccentColor.INDIGO -> if (isDark) Color(0xFF8C92F5) else Color(0xFF4C53B8)
        AppAccentColor.TERRACOTTA -> if (isDark) Color(0xFFD98B6C) else Color(0xFFB55D3C)
        AppAccentColor.BERRY -> if (isDark) Color(0xFFD67FA7) else Color(0xFFA64673)
        AppAccentColor.AMBER -> if (isDark) Color(0xFFD9AC5B) else Color(0xFFAD7B22)
        AppAccentColor.DYNAMIC -> dynamicFallback ?: if (isDark) Color(0xFF7FA8E8) else Color(0xFF3E68B0)
    }
}

private fun resolveAccentPalette(
    accent: AppAccentColor,
    isDark: Boolean,
    dynamicScheme: ColorScheme?
): AccentPalette {
    if (accent == AppAccentColor.DYNAMIC && dynamicScheme != null) {
        return AccentPalette(
            accent = dynamicScheme.primary,
            container = dynamicScheme.primaryContainer.copy(alpha = if (isDark) 0.65f else 0.78f),
            onAccent = dynamicScheme.onPrimary
        )
    }
    return when (accent) {
        AppAccentColor.SAGE -> if (isDark) {
            AccentPalette(AccentTealDark, AccentTealContainerDark, OnAccentDark)
        } else {
            AccentPalette(AccentTealLight, AccentTealContainerLight, OnAccentLight)
        }

        AppAccentColor.OCEAN -> if (isDark) {
            AccentPalette(Color(0xFF64A8EE), Color(0x2864A8EE), Color(0xFF061629))
        } else {
            AccentPalette(Color(0xFF2465AA), Color(0x1D2465AA), Color.White)
        }

        AppAccentColor.INDIGO -> if (isDark) {
            AccentPalette(Color(0xFF9096F8), Color(0x2A9096F8), Color(0xFF0E1033))
        } else {
            AccentPalette(Color(0xFF4950B5), Color(0x1D4950B5), Color.White)
        }

        AppAccentColor.TERRACOTTA -> if (isDark) {
            AccentPalette(Color(0xFFDC8E6E), Color(0x2ADC8E6E), Color(0xFF261108))
        } else {
            AccentPalette(Color(0xFFB35A39), Color(0x1DB35A39), Color.White)
        }

        AppAccentColor.BERRY -> if (isDark) {
            AccentPalette(Color(0xFFD982AA), Color(0x2AD982AA), Color(0xFF290B1A))
        } else {
            AccentPalette(Color(0xFFA44471), Color(0x1DA44471), Color.White)
        }

        AppAccentColor.AMBER -> if (isDark) {
            AccentPalette(Color(0xFFDCAD5B), Color(0x2ADCAD5B), Color(0xFF241804))
        } else {
            AccentPalette(Color(0xFFAA7820), Color(0x1DAA7820), Color.White)
        }

        AppAccentColor.DYNAMIC -> if (isDark) {
            AccentPalette(Color(0xFF82ACEB), Color(0x2A82ACEB), Color(0xFF09182E))
        } else {
            AccentPalette(Color(0xFF3C66AE), Color(0x1D3C66AE), Color.White)
        }
    }
}

private val DefaultDarkTokens = GlassTokens(
    isDark = true,
    designStyle = AppDesignStyle.LIQUID_GLASS,
    accentColor = AppAccentColor.SAGE,
    canvas = CanvasDark,
    surface = GlassSurfaceDark,
    surfaceElevated = GlassSurfaceElevatedDark,
    pillFill = GlassPillFillDark,
    lensFill = GlassLensFillDark,
    topHighlight = GlassTopHighlightDark,
    specularStart = GlassSpecularStartDark,
    specularEnd = GlassSpecularEndDark,
    border = GlassBorderDark,
    divider = GlassDividerDark,
    subtleFill = GlassSubtleFillDark,
    shadowAmbient = Color.Black.copy(alpha = 0.50f),
    shadowSpot = Color.Black.copy(alpha = 0.68f),
    protein = ProteinBlueDark,
    proteinContainer = ProteinBlueContainerDark,
    carbs = CarbsAmberDark,
    carbsContainer = CarbsAmberContainerDark,
    fat = FatCoralDark,
    fatContainer = FatCoralContainerDark,
    mint = AccentTealDark,
    mintContainer = AccentTealContainerDark,
    onAccent = OnAccentDark,
    warning = WarningRedDark,
    warningContainer = WarningRedContainerDark,
    ringTrack = RingTrackDark,
    textPrimary = TextPrimaryDark,
    textSecondary = TextSecondaryDark,
    textTertiary = TextTertiaryDark
)

val LocalGlassTokens = staticCompositionLocalOf { DefaultDarkTokens }

/**
 * Apple iOS 26 Liquid Glass concentric rounded geometry.
 */
private val LiquidGlassShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

/**
 * Google Material 3 Expressive bold organic shape scale.
 */
private val ExpressiveShapes = Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(26.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(38.dp)
)

@Composable
fun OpenFuelTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    designStyle: AppDesignStyle = AppDesignStyle.LIQUID_GLASS,
    accentColor: AppAccentColor = AppAccentColor.SAGE,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val dynamicScheme = remember(context, isDark, accentColor, designStyle) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (accentColor == AppAccentColor.DYNAMIC || designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE)
        ) {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            null
        }
    }

    val tokens = remember(isDark, designStyle, accentColor, dynamicScheme) {
        val accent = resolveAccentPalette(
            accent = accentColor,
            isDark = isDark,
            dynamicScheme = if (accentColor == AppAccentColor.DYNAMIC) dynamicScheme else null
        )

        when (designStyle) {
            AppDesignStyle.LIQUID_GLASS -> {
                if (isDark) {
                    DefaultDarkTokens.copy(
                        designStyle = designStyle,
                        accentColor = accentColor,
                        mint = accent.accent,
                        mintContainer = accent.container,
                        onAccent = accent.onAccent
                    )
                } else {
                    GlassTokens(
                        isDark = false,
                        designStyle = designStyle,
                        accentColor = accentColor,
                        canvas = CanvasLight,
                        surface = GlassSurfaceLight,
                        surfaceElevated = GlassSurfaceElevatedLight,
                        pillFill = GlassPillFillLight,
                        lensFill = GlassLensFillLight,
                        topHighlight = GlassTopHighlightLight,
                        specularStart = GlassSpecularStartLight,
                        specularEnd = GlassSpecularEndLight,
                        border = GlassBorderLight,
                        divider = GlassDividerLight,
                        subtleFill = GlassSubtleFillLight,
                        shadowAmbient = Color(0xFF0E1726).copy(alpha = 0.09f),
                        shadowSpot = Color(0xFF0E1726).copy(alpha = 0.16f),
                        protein = ProteinBlueLight,
                        proteinContainer = ProteinBlueContainerLight,
                        carbs = CarbsAmberLight,
                        carbsContainer = CarbsAmberContainerLight,
                        fat = FatCoralLight,
                        fatContainer = FatCoralContainerLight,
                        mint = accent.accent,
                        mintContainer = accent.container,
                        onAccent = accent.onAccent,
                        warning = WarningRedLight,
                        warningContainer = WarningRedContainerLight,
                        ringTrack = RingTrackLight,
                        textPrimary = TextPrimaryLight,
                        textSecondary = TextSecondaryLight,
                        textTertiary = TextTertiaryLight
                    )
                }
            }

            AppDesignStyle.MATERIAL_EXPRESSIVE -> {
                // Google Material 3 Expressive 5-step tonal surface container ladder:
                // Harmonizes neutral surfaces with subtle accent chroma (HCT-style) or Android 12+ Dynamic Color.
                val useSystemDynamic = accentColor == AppAccentColor.DYNAMIC && dynamicScheme != null
                val m3Canvas = if (useSystemDynamic) {
                    dynamicScheme!!.surfaceContainerLowest
                } else {
                    val base = if (isDark) Color(0xFF0F1115) else Color(0xFFF7F8FC)
                    lerp(base, accent.accent, if (isDark) 0.03f else 0.025f)
                }
                val m3SurfaceLow = if (useSystemDynamic) {
                    dynamicScheme!!.surfaceContainerLow
                } else {
                    val base = if (isDark) Color(0xFF171A21) else Color(0xFFEDF0F7)
                    lerp(base, accent.accent, if (isDark) 0.055f else 0.045f)
                }
                val m3Surface = if (useSystemDynamic) {
                    dynamicScheme!!.surfaceContainer
                } else {
                    val base = if (isDark) Color(0xFF1C2029) else Color(0xFFE7ECF5)
                    lerp(base, accent.accent, if (isDark) 0.075f else 0.06f)
                }
                val m3Elevated = if (useSystemDynamic) {
                    dynamicScheme!!.surfaceContainerHigh
                } else {
                    val base = if (isDark) Color(0xFF232834) else Color(0xFFFFFFFF)
                    lerp(base, accent.accent, if (isDark) 0.095f else 0.03f)
                }
                val m3Toolbar = if (useSystemDynamic) {
                    dynamicScheme!!.surfaceContainerHighest
                } else {
                    val base = if (isDark) Color(0xFF2A303E) else Color(0xFFE2E8F4)
                    lerp(base, accent.accent, if (isDark) 0.12f else 0.08f)
                }
                val expressiveContainer = if (useSystemDynamic) {
                    dynamicScheme!!.primaryContainer
                } else {
                    lerp(m3Elevated, accent.accent, if (isDark) 0.28f else 0.18f)
                }

                GlassTokens(
                    isDark = isDark,
                    designStyle = designStyle,
                    accentColor = accentColor,
                    canvas = m3Canvas,
                    surface = m3Surface,
                    surfaceElevated = m3Elevated,
                    pillFill = m3Toolbar,
                    lensFill = expressiveContainer,
                    topHighlight = Color.Transparent,
                    specularStart = Color.Transparent,
                    specularEnd = Color.Transparent,
                    border = if (useSystemDynamic) {
                        dynamicScheme!!.outlineVariant.copy(alpha = 0.55f)
                    } else if (isDark) {
                        Color.White.copy(alpha = 0.09f)
                    } else {
                        Color.Black.copy(alpha = 0.07f)
                    },
                    divider = if (useSystemDynamic) {
                        dynamicScheme!!.outlineVariant.copy(alpha = 0.70f)
                    } else if (isDark) {
                        Color.White.copy(alpha = 0.11f)
                    } else {
                        Color.Black.copy(alpha = 0.09f)
                    },
                    subtleFill = m3SurfaceLow,
                    shadowAmbient = Color.Black.copy(alpha = if (isDark) 0.28f else 0.08f),
                    shadowSpot = Color.Black.copy(alpha = if (isDark) 0.36f else 0.12f),
                    protein = if (isDark) ProteinBlueDark else ProteinBlueLight,
                    proteinContainer = if (isDark) ProteinBlueContainerDark else ProteinBlueContainerLight,
                    carbs = if (isDark) CarbsAmberDark else CarbsAmberLight,
                    carbsContainer = if (isDark) CarbsAmberContainerDark else CarbsAmberContainerLight,
                    fat = if (isDark) FatCoralDark else FatCoralLight,
                    fatContainer = if (isDark) FatCoralContainerDark else FatCoralContainerLight,
                    mint = accent.accent,
                    mintContainer = expressiveContainer,
                    onAccent = accent.onAccent,
                    warning = if (isDark) WarningRedDark else WarningRedLight,
                    warningContainer = if (isDark) WarningRedContainerDark else WarningRedContainerLight,
                    ringTrack = if (isDark) lerp(Color(0xFF2B313F), accent.accent, 0.08f) else lerp(Color(0xFFD9E0EC), accent.accent, 0.08f),
                    textPrimary = if (useSystemDynamic) dynamicScheme!!.onSurface else if (isDark) TextPrimaryDark else TextPrimaryLight,
                    textSecondary = if (useSystemDynamic) dynamicScheme!!.onSurfaceVariant else if (isDark) TextSecondaryDark else TextSecondaryLight,
                    textTertiary = if (isDark) TextTertiaryDark else TextTertiaryLight
                )
            }
        }
    }

    val colorScheme = remember(tokens, dynamicScheme) {
        if (designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE && accentColor == AppAccentColor.DYNAMIC && dynamicScheme != null) {
            dynamicScheme
        } else if (tokens.isDark) {
            darkColorScheme(
                primary = tokens.mint,
                onPrimary = tokens.onAccent,
                primaryContainer = tokens.mintContainer,
                onPrimaryContainer = tokens.mint,
                secondary = tokens.protein,
                onSecondary = Color(0xFF041326),
                secondaryContainer = tokens.proteinContainer,
                onSecondaryContainer = tokens.protein,
                tertiary = tokens.carbs,
                onTertiary = Color(0xFF1F1300),
                background = tokens.canvas,
                onBackground = tokens.textPrimary,
                surface = tokens.surface,
                onSurface = tokens.textPrimary,
                surfaceVariant = tokens.surfaceElevated,
                onSurfaceVariant = tokens.textSecondary,
                outline = tokens.border,
                outlineVariant = tokens.divider,
                error = tokens.warning,
                onError = Color(0xFF210404),
                errorContainer = tokens.warningContainer,
                onErrorContainer = tokens.warning
            )
        } else {
            lightColorScheme(
                primary = tokens.mint,
                onPrimary = tokens.onAccent,
                primaryContainer = tokens.mintContainer,
                onPrimaryContainer = tokens.mint,
                secondary = tokens.protein,
                onSecondary = Color.White,
                secondaryContainer = tokens.proteinContainer,
                onSecondaryContainer = tokens.protein,
                tertiary = tokens.carbs,
                onTertiary = Color.White,
                background = tokens.canvas,
                onBackground = tokens.textPrimary,
                surface = tokens.surface,
                onSurface = tokens.textPrimary,
                surfaceVariant = tokens.surfaceElevated,
                onSurfaceVariant = tokens.textSecondary,
                outline = tokens.border,
                outlineVariant = tokens.divider,
                error = tokens.warning,
                onError = Color.White,
                errorContainer = tokens.warningContainer,
                onErrorContainer = tokens.warning
            )
        }
    }

    val shapes = when (designStyle) {
        AppDesignStyle.LIQUID_GLASS -> LiquidGlassShapes
        AppDesignStyle.MATERIAL_EXPRESSIVE -> ExpressiveShapes
    }
    val typography = when (designStyle) {
        AppDesignStyle.LIQUID_GLASS -> KlarKalTypography
        AppDesignStyle.MATERIAL_EXPRESSIVE -> ExpressiveTypography
    }

    CompositionLocalProvider(LocalGlassTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
