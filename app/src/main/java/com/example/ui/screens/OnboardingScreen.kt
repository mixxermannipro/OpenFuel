package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.UserProfileEntity
import com.example.domain.CalorieCalculator
import com.example.ui.components.AnimatedIntText
import com.example.ui.components.BirthDateSliderPicker
import com.example.ui.components.HapticEngine
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.MacroPillChip
import com.example.ui.components.ModernRulerSlider
import com.example.ui.components.springClickable
import com.example.ui.i18n.AppDesignStyle
import com.example.ui.i18n.LocalAppFormatting
import com.example.ui.i18n.UnitSystem
import com.example.ui.i18n.tr
import com.example.ui.theme.LocalGlassTokens
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Typing-free, 120Hz spring-animated local-first onboarding:
 * - Step 0: Units, Sex & modern Birthdate Slider Picker (auto-calculates age)
 * - Step 1: Precision Ruler Sliders for Height & Weight + Activity level
 * - Step 2: Precision Ruler Slider for Calorie Deficit / Surplus with live macro preview
 */
@Composable
fun OnboardingScreen(
    onComplete: (UserProfileEntity, UnitSystem) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val view = LocalView.current
    val isExpressive = glass.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE

    var step by remember { mutableIntStateOf(0) }
    var units by remember { mutableStateOf(UnitSystem.METRIC) }
    var sex by remember { mutableStateOf("MALE") }

    // Birthdate state controlled smoothly via BirthDateSliderPicker
    var birthYear by remember { mutableIntStateOf(1998) }
    var birthMonth by remember { mutableIntStateOf(6) }
    var birthDay by remember { mutableIntStateOf(15) }

    // Height & weight state controlled smoothly via ModernRulerSlider
    var heightCm by remember { mutableIntStateOf(175) }
    var weightTenthsKg by remember { mutableIntStateOf(720) } // 72.0 kg
    var activityFactor by remember { mutableDoubleStateOf(1.28) }
    var deltaSteps50 by remember { mutableIntStateOf(-10) } // -500 kcal (-10 * 50)

    val birthIso = remember(birthYear, birthMonth, birthDay) {
        String.format(Locale.US, "%04d-%02d-%02d", birthYear, birthMonth, birthDay)
    }
    val calculatedAge = remember(birthIso) {
        UserProfileEntity.calculateAgeFromIso(birthIso) ?: 28
    }
    val weightKg = weightTenthsKg / 10.0
    val snappedDelta = deltaSteps50 * 50

    val previewProfile = UserProfileEntity(
        age = calculatedAge,
        birthDate = birthIso,
        heightCm = heightCm,
        weightKg = weightKg,
        sex = sex,
        activityFactor = activityFactor,
        calorieDelta = snappedDelta,
        onboardingCompleted = true,
        adaptiveEnabled = true
    )
    val previewTargets = CalorieCalculator.calculate(previewProfile, 0)

    val pShort = tr(R.string.macro_protein_short)
    val cShort = tr(R.string.macro_carbs_short)
    val fShort = tr(R.string.macro_fat_short)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(glass.canvas)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar with spring-animated step pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (step > 0) {
                    IconButton(
                        onClick = {
                            HapticEngine.tick(view)
                            step--
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = tr(R.string.back),
                            tint = glass.textPrimary
                        )
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0..2).forEach { i ->
                        val indicatorW by animateDpAsState(
                            targetValue = if (i == step) 30.dp else 10.dp,
                            animationSpec = spring(dampingRatio = 0.62f, stiffness = 440f),
                            label = "stepPillWidth"
                        )
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(indicatorW)
                                .clip(CircleShape)
                                .background(if (i <= step) glass.mint else glass.ringTrack)
                        )
                    }
                }
                Spacer(Modifier.size(48.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr(R.string.onboarding_welcome),
                    style = MaterialTheme.typography.headlineLarge,
                    color = glass.textPrimary
                )
                Text(
                    text = tr(R.string.onboarding_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary
                )
            }

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(
                        initialOffsetX = { (it * 0.24f * dir).toInt() },
                        animationSpec = spring(dampingRatio = 0.76f, stiffness = 380f)
                    ) + fadeIn(spring(stiffness = 440f))) togetherWith (slideOutHorizontally(
                        targetOffsetX = { (-it * 0.18f * dir).toInt() },
                        animationSpec = spring(dampingRatio = 0.84f, stiffness = 400f)
                    ) + fadeOut(spring(stiffness = 460f)))
                },
                label = "onboardingStep"
            ) { currentStep ->
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 26.dp,
                    elevated = true,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    when (currentStep) {
                        0 -> {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text(tr(R.string.units), style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OnboardingChoice(
                                        label = tr(R.string.units_metric),
                                        selected = units == UnitSystem.METRIC,
                                        onClick = { units = UnitSystem.METRIC },
                                        modifier = Modifier.weight(1f)
                                    )
                                    OnboardingChoice(
                                        label = tr(R.string.units_imperial),
                                        selected = units == UnitSystem.IMPERIAL,
                                        onClick = { units = UnitSystem.IMPERIAL },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Text(tr(R.string.sex_label), style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OnboardingChoice(
                                        label = tr(R.string.sex_male),
                                        selected = sex == "MALE",
                                        onClick = { sex = "MALE" },
                                        modifier = Modifier.weight(1f)
                                    )
                                    OnboardingChoice(
                                        label = tr(R.string.sex_female),
                                        selected = sex == "FEMALE",
                                        onClick = { sex = "FEMALE" },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                BirthDateSliderPicker(
                                    year = birthYear,
                                    month = birthMonth,
                                    day = birthDay,
                                    onDateChange = { y, m, d ->
                                        birthYear = y
                                        birthMonth = m
                                        birthDay = d
                                    }
                                )
                            }
                        }

                        1 -> {
                            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                Text(tr(R.string.onboarding_step_body), style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)

                                if (units == UnitSystem.METRIC) {
                                    ModernRulerSlider(
                                        label = tr(R.string.height_label_cm),
                                        valueIndex = heightCm,
                                        minIndex = 120,
                                        maxIndex = 230,
                                        majorStep = 10,
                                        accentColor = glass.mint,
                                        accentContainer = glass.mintContainer,
                                        formatValue = { "$it cm" },
                                        formatMajorTick = { "$it cm" },
                                        testTag = "onboarding_height_slider",
                                        onValueIndexChange = { heightCm = it }
                                    )

                                    ModernRulerSlider(
                                        label = tr(R.string.weight_label_kg),
                                        valueIndex = weightTenthsKg,
                                        minIndex = 350,
                                        maxIndex = 2000,
                                        majorStep = 10,
                                        stepSpacingDp = 8.dp,
                                        accentColor = glass.protein,
                                        accentContainer = glass.proteinContainer,
                                        formatValue = { "${fmt.formatOneDecimal(it / 10.0)} kg" },
                                        formatMajorTick = { "${it / 10} kg" },
                                        testTag = "onboarding_weight_slider",
                                        onValueIndexChange = { weightTenthsKg = it }
                                    )
                                } else {
                                    val heightInches = (heightCm / 2.54).roundToInt().coerceIn(48, 90)
                                    ModernRulerSlider(
                                        label = "${tr(R.string.height_label_ft)} / ${tr(R.string.height_label_in)}",
                                        valueIndex = heightInches,
                                        minIndex = 48,
                                        maxIndex = 90,
                                        majorStep = 12,
                                        accentColor = glass.mint,
                                        accentContainer = glass.mintContainer,
                                        formatValue = { "${it / 12}′ ${it % 12}″" },
                                        formatMajorTick = { "${it / 12}′" },
                                        testTag = "onboarding_height_slider",
                                        onValueIndexChange = { inches ->
                                            heightCm = (inches * 2.54).roundToInt().coerceIn(120, 235)
                                        }
                                    )

                                    val weightHalfLb = ((weightKg * 2.20462) * 2.0).roundToInt().coerceIn(160, 880)
                                    ModernRulerSlider(
                                        label = tr(R.string.weight_label_lb),
                                        valueIndex = weightHalfLb,
                                        minIndex = 160,
                                        maxIndex = 880,
                                        majorStep = 10,
                                        stepSpacingDp = 8.dp,
                                        accentColor = glass.protein,
                                        accentContainer = glass.proteinContainer,
                                        formatValue = { "${fmt.formatOneDecimal(it / 2.0)} lb" },
                                        formatMajorTick = { "${it / 2} lb" },
                                        testTag = "onboarding_weight_slider",
                                        onValueIndexChange = { halfLb ->
                                            weightTenthsKg = ((halfLb / 2.0) / 2.20462 * 10.0).roundToInt().coerceIn(350, 2600)
                                        }
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = tr(R.string.activity_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.textSecondary
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OnboardingChoice(
                                            label = tr(R.string.activity_calm),
                                            selected = activityFactor <= 1.21,
                                            onClick = { activityFactor = 1.20 },
                                            modifier = Modifier.weight(1f)
                                        )
                                        OnboardingChoice(
                                            label = tr(R.string.activity_normal),
                                            selected = activityFactor in 1.22..1.32,
                                            onClick = { activityFactor = 1.28 },
                                            modifier = Modifier.weight(1f)
                                        )
                                        OnboardingChoice(
                                            label = tr(R.string.activity_active),
                                            selected = activityFactor > 1.32,
                                            onClick = { activityFactor = 1.38 },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        else -> {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Text(tr(R.string.onboarding_step_goal), style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                                    val kcalPerDayLabel = tr(R.string.kcal_per_day)
                                    AnimatedIntText(
                                        value = previewTargets.targetKcal,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = glass.mint,
                                        format = { "${fmt.formatInt(it)} $kcalPerDayLabel" }
                                    )
                                }

                                ModernRulerSlider(
                                    label = if (snappedDelta > 0) tr(R.string.breakdown_surplus) else tr(R.string.breakdown_deficit),
                                    valueIndex = deltaSteps50,
                                    minIndex = CalorieCalculator.MIN_DELTA / 50,
                                    maxIndex = CalorieCalculator.MAX_DELTA / 50,
                                    majorStep = 4,
                                    stepSpacingDp = 12.dp,
                                    accentColor = if (snappedDelta <= 0) glass.mint else glass.carbs,
                                    accentContainer = if (snappedDelta <= 0) glass.mintContainer else glass.carbsContainer,
                                    formatValue = { stepIdx ->
                                        val kcal = stepIdx * 50
                                        if (kcal > 0) "+${fmt.formatInt(kcal)} kcal" else "${fmt.formatInt(kcal)} kcal"
                                    },
                                    formatMajorTick = { stepIdx ->
                                        val kcal = stepIdx * 50
                                        if (kcal > 0) "+$kcal" else "$kcal"
                                    },
                                    testTag = "onboarding_delta_slider",
                                    onValueIndexChange = { deltaSteps50 = it }
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MacroPillChip("$pShort ${previewTargets.proteinTargetG} g", glass.protein, glass.proteinContainer)
                                    MacroPillChip("$cShort ${previewTargets.carbsTargetG} g", glass.carbs, glass.carbsContainer)
                                    MacroPillChip("$fShort ${previewTargets.fatTargetG} g", glass.fat, glass.fatContainer)
                                }

                                Text(
                                    text = "${tr(R.string.bmr_label)} ${fmt.formatInt(previewTargets.bmrKcal)} kcal · ${tr(R.string.burn_label)} ${fmt.formatInt(previewTargets.baseConsumptionKcal)} kcal",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary
                                )
                                Text(
                                    text = tr(R.string.breakdown_deficit_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textTertiary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Text(
                text = tr(R.string.onboarding_no_account_note),
                style = MaterialTheme.typography.labelSmall,
                color = glass.textTertiary
            )

            Button(
                onClick = {
                    if (step < 2) {
                        HapticEngine.majorTick(view)
                        step++
                    } else {
                        HapticEngine.confirm(view)
                        onComplete(previewProfile, units)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag(if (step < 2) "onboarding_next_btn" else "onboarding_finish_btn"),
                shape = RoundedCornerShape(if (isExpressive) 28.dp else 18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = glass.mint,
                    contentColor = glass.onAccent
                )
            ) {
                Text(
                    text = if (step < 2) tr(R.string.onboarding_next) else tr(R.string.onboarding_finish),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun OnboardingChoice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val isExpressive = glass.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE
    val corner by animateDpAsState(
        targetValue = if (isExpressive && selected) 24.dp else 14.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 440f),
        label = "choiceCorner"
    )
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .height(48.dp)
            .springClickable(shape, onClick = onClick)
            .background(if (selected) glass.mintContainer else glass.subtleFill)
            .border(
                width = if (selected) 1.dp else 0.75.dp,
                color = if (selected) glass.mint.copy(alpha = 0.55f) else glass.border,
                shape = shape
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) glass.mint else glass.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
