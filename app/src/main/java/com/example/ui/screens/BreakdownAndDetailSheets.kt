package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.data.repository.NutritionRepository
import com.example.domain.PortionCalculator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.FoodEntryEntity
import com.example.data.model.AiProvider
import com.example.data.model.FoodSource
import com.example.data.model.MacroCoachState
import com.example.data.model.MealSuggestion
import com.example.data.model.MealType
import com.example.domain.CalorieCalculator
import com.example.ui.components.ExpressiveGlassSlider
import com.example.ui.components.HapticEngine
import com.example.ui.components.LiquidGlassSheet
import com.example.ui.components.MacroPillChip
import com.example.ui.components.ModernRulerSlider
import com.example.ui.components.springClickable
import com.example.ui.i18n.AppDesignStyle
import com.example.ui.i18n.LocalAppFormatting
import com.example.ui.i18n.UnitSystem
import com.example.ui.i18n.tr
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.viewmodel.TodayUiState
import kotlin.math.roundToInt

@Composable
fun BreakdownDetailSheet(
    sheetType: BreakdownSheetType?,
    todayState: TodayUiState,
    onDismiss: () -> Unit,
    onSaveDelta: (Int) -> Unit,
    onSaveActive: (Int) -> Unit,
    onClearManualActiveOverride: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val targets = todayState.targets

    val title = when (sheetType) {
        BreakdownSheetType.CONSUMPTION -> tr(R.string.breakdown_burn_title)
        BreakdownSheetType.DELTA -> tr(R.string.breakdown_deficit_title)
        BreakdownSheetType.ACTIVE -> tr(R.string.breakdown_active_title)
        BreakdownSheetType.TARGET -> tr(R.string.breakdown_target_title)
        null -> ""
    }

    LiquidGlassSheet(
        visible = sheetType != null,
        title = title,
        subtitle = when (sheetType) {
            BreakdownSheetType.CONSUMPTION -> tr(R.string.breakdown_bmr)
            BreakdownSheetType.DELTA -> tr(R.string.breakdown_cap_hint)
            BreakdownSheetType.ACTIVE -> tr(R.string.breakdown_active_hint)
            BreakdownSheetType.TARGET -> tr(R.string.goal_tagline)
            null -> null
        },
        onDismiss = onDismiss
    ) {
        when (sheetType) {
            BreakdownSheetType.CONSUMPTION -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoRow(tr(R.string.breakdown_bmr), "${fmt.formatInt(targets.bmrKcal)} kcal")
                    InfoRow(tr(R.string.breakdown_everyday), "${fmt.formatOneDecimal(todayState.profile.activityFactor)}x")
                    if (targets.adaptiveOffsetKcal != 0) {
                        val sign = if (targets.adaptiveOffsetKcal > 0) "+" else ""
                        InfoRow(tr(R.string.breakdown_adaptive_bonus), "$sign${fmt.formatInt(targets.adaptiveOffsetKcal)} kcal")
                    }
                    HorizontalDivider(color = glass.divider)
                    InfoRow(tr(R.string.breakdown_consumption), "${fmt.formatInt(targets.baseConsumptionKcal)} kcal", highlight = true)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tr(R.string.breakdown_burn_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
            }

            BreakdownSheetType.DELTA -> {
                val view = LocalView.current
                val isExpressive = glass.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE
                var deltaSteps50 by remember(targets.calorieDelta) {
                    mutableIntStateOf((targets.calorieDelta / 50).coerceIn(CalorieCalculator.MIN_DELTA / 50, CalorieCalculator.MAX_DELTA / 50))
                }
                val snapped = deltaSteps50 * 50
                val preview = CalorieCalculator.calculate(
                    todayState.profile.copy(calorieDelta = snapped),
                    targets.activeCalories,
                    targets.adaptiveOffsetKcal
                )

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ModernRulerSlider(
                        label = if (snapped > 0) tr(R.string.breakdown_surplus) else tr(R.string.breakdown_deficit),
                        valueIndex = deltaSteps50,
                        minIndex = CalorieCalculator.MIN_DELTA / 50,
                        maxIndex = CalorieCalculator.MAX_DELTA / 50,
                        majorStep = 4,
                        stepSpacingDp = 12.dp,
                        accentColor = if (snapped <= 0) glass.mint else glass.carbs,
                        accentContainer = if (snapped <= 0) glass.mintContainer else glass.carbsContainer,
                        secondaryBadge = "${tr(R.string.breakdown_target)}: ${fmt.formatInt(preview.targetKcal)} kcal",
                        formatValue = { idx ->
                            val kcal = idx * 50
                            if (kcal > 0) "+${fmt.formatInt(kcal)} kcal" else "${fmt.formatInt(kcal)} kcal"
                        },
                        formatMajorTick = { idx ->
                            val kcal = idx * 50
                            if (kcal > 0) "+$kcal" else "$kcal"
                        },
                        testTag = "delta_slider",
                        onValueIndexChange = { deltaSteps50 = it }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(-700, -500, -300, 0, 300).forEach { preset ->
                            val selected = snapped == preset
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .springClickable(RoundedCornerShape(12.dp)) { deltaSteps50 = preset / 50 }
                                    .background(if (selected) glass.mintContainer else glass.subtleFill)
                                    .border(
                                        0.75.dp,
                                        if (selected) glass.mint.copy(alpha = 0.45f) else glass.border,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (preset > 0) "+$preset" else "$preset",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) glass.mint else glass.textSecondary
                                )
                            }
                        }
                    }

                    Text(
                        text = tr(R.string.breakdown_deficit_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )

                    if (preview.isCappedAtMax) {
                        Text(
                            text = tr(R.string.breakdown_target_cap_active),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.carbs
                        )
                    } else if (preview.isAtSafetyFloor) {
                        Text(
                            text = tr(R.string.breakdown_target_floor_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.protein
                        )
                    }

                    Button(
                        onClick = {
                            HapticEngine.confirm(view)
                            onSaveDelta(snapped)
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_delta_button"),
                        shape = RoundedCornerShape(if (isExpressive) 26.dp else 16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.mint,
                            contentColor = glass.onAccent
                        )
                    ) {
                        Text(tr(R.string.breakdown_deficit_save), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            BreakdownSheetType.ACTIVE -> {
                var activeInput by remember(targets.activeCalories) {
                    mutableStateOf(if (targets.activeCalories == 0) "" else targets.activeCalories.toString())
                }
                val currentInt = activeInput.toIntOrNull()?.coerceIn(0, 3000) ?: 0
                val hcActive = todayState.activity.healthConnectActiveCalories

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Explicit Conflict Resolution Card when manual active calories differ from Health Connect
                    if (todayState.hasActiveCaloriesConflict) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(glass.carbsContainer)
                                .border(0.75.dp, glass.carbs.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = glass.carbs, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr(R.string.hc_conflict_title), style = MaterialTheme.typography.labelLarge, color = glass.carbs)
                            }
                            Text(
                                text = tr(
                                    R.string.hc_conflict_body,
                                    fmt.formatInt(todayState.activity.activeCalories),
                                    fmt.formatInt(hcActive)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .springClickable(RoundedCornerShape(12.dp)) {
                                            onClearManualActiveOverride()
                                            onDismiss()
                                        }
                                        .background(glass.surfaceElevated)
                                        .border(0.75.dp, glass.carbs.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(tr(R.string.breakdown_active_use_hc), style = MaterialTheme.typography.labelSmall, color = glass.carbs)
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .springClickable(RoundedCornerShape(12.dp), onClick = onDismiss)
                                        .background(glass.subtleFill)
                                        .border(0.75.dp, glass.border, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(tr(R.string.breakdown_active_keep_manual), style = MaterialTheme.typography.labelSmall, color = glass.textPrimary)
                                }
                            }
                        }
                    } else if (hcActive > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(glass.proteinContainer)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr(R.string.breakdown_active_hc_value, fmt.formatInt(hcActive)),
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.protein,
                                modifier = Modifier.weight(1f)
                            )
                            if (todayState.activity.manualOverride) {
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .springClickable(RoundedCornerShape(10.dp)) {
                                            onClearManualActiveOverride()
                                            onDismiss()
                                        }
                                        .background(glass.surfaceElevated)
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(tr(R.string.breakdown_active_use_hc), style = MaterialTheme.typography.labelSmall, color = glass.protein)
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = activeInput,
                        onValueChange = { activeInput = it.filter { ch -> ch.isDigit() }.take(4) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("active_kcal_input"),
                        label = { Text(tr(R.string.breakdown_active_manual_label)) },
                        suffix = { Text("kcal", color = glass.textSecondary) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = glass.protein,
                            unfocusedBorderColor = glass.border,
                            focusedLabelColor = glass.protein,
                            unfocusedLabelColor = glass.textSecondary,
                            cursorColor = glass.protein
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "0", 150 to "+150", 300 to "+300", 500 to "+500").forEach { (amt, lbl) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .springClickable(RoundedCornerShape(12.dp)) {
                                        activeInput = if (amt == 0) "0" else (currentInt + amt).coerceAtMost(3000).toString()
                                    }
                                    .background(glass.subtleFill)
                                    .border(0.75.dp, glass.border, RoundedCornerShape(12.dp))
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, style = MaterialTheme.typography.labelMedium, color = glass.protein)
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onSaveActive(currentInt)
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_active_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.protein,
                            contentColor = glass.onAccent
                        )
                    ) {
                        Text(tr(R.string.breakdown_active_save), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            BreakdownSheetType.TARGET -> {
                val deltaStr = if (targets.calorieDelta > 0) "+${fmt.formatInt(targets.calorieDelta)}" else fmt.formatInt(targets.calorieDelta)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoRow(tr(R.string.breakdown_consumption), "${fmt.formatInt(targets.baseConsumptionKcal)} kcal")
                    InfoRow(
                        if (targets.calorieDelta <= 0) tr(R.string.breakdown_deficit) else tr(R.string.breakdown_surplus),
                        "$deltaStr kcal"
                    )
                    InfoRow(tr(R.string.breakdown_active), "+${fmt.formatInt(targets.activeCalories)} kcal")
                    HorizontalDivider(color = glass.divider)
                    InfoRow(tr(R.string.breakdown_target), "${fmt.formatInt(targets.targetKcal)} kcal", highlight = true)
                    Text(
                        text = tr(
                            R.string.breakdown_target_formula,
                            fmt.formatInt(targets.baseConsumptionKcal),
                            deltaStr,
                            fmt.formatInt(targets.activeCalories),
                            fmt.formatInt(targets.targetKcal)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textTertiary
                    )
                    if (targets.isCappedAtMax) {
                        Text(
                            text = tr(R.string.breakdown_target_cap_active),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.carbs
                        )
                    } else if (targets.isAtSafetyFloor) {
                        Text(
                            text = tr(R.string.breakdown_target_floor_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.protein
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    InfoRow(tr(R.string.macro_protein), "${targets.proteinTargetG} g")
                    InfoRow(tr(R.string.macro_carbs), "${targets.carbsTargetG} g")
                    InfoRow(tr(R.string.macro_fat), "${targets.fatTargetG} g")
                }
            }

            null -> Unit
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, highlight: Boolean = false) {
    val glass = LocalGlassTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (highlight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = if (highlight) glass.textPrimary else glass.textSecondary
        )
        Text(
            text = value,
            style = if (highlight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
            color = if (highlight) glass.mint else glass.textPrimary
        )
    }
}

@Composable
fun EditFoodEntrySheet(
    entry: FoodEntryEntity?,
    isSaving: Boolean = false,
    onSave: (FoodEntryEntity, updateTemplate: Boolean, onSaved: () -> Unit) -> Unit,
    onDelete: (FoodEntryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    var name by remember(entry) { mutableStateOf(entry?.name.orEmpty()) }
    var meal by remember(entry) { mutableStateOf(MealType.fromKey(entry?.mealType.orEmpty())) }
    var date by remember(entry) { mutableStateOf(entry?.date ?: NutritionRepository.todayIso()) }
    var grams by remember(entry) { mutableStateOf(entry?.let { formatEditableDouble(it.portionGrams) }.orEmpty()) }
    var kcal by remember(entry) { mutableStateOf(entry?.let { formatEditableDouble(it.calories) }.orEmpty()) }
    var protein by remember(entry) {
        mutableStateOf(if (entry == null || entry.proteinUnknown) "" else formatEditableDouble(entry.protein))
    }
    var carbs by remember(entry) {
        mutableStateOf(if (entry == null || entry.carbsUnknown) "" else formatEditableDouble(entry.carbs))
    }
    var fat by remember(entry) {
        mutableStateOf(if (entry == null || entry.fatUnknown) "" else formatEditableDouble(entry.fat))
    }
    // Default OFF: edits apply only to this meal unless user explicitly updates saved template
    var updateTemplate by remember(entry) { mutableStateOf(false) }
    var showDiscardDialog by remember(entry) { mutableStateOf(false) }

    val initialGrams = remember(entry) { entry?.let { formatEditableDouble(it.portionGrams) }.orEmpty() }
    val initialKcal = remember(entry) { entry?.let { formatEditableDouble(it.calories) }.orEmpty() }
    val initialProtein = remember(entry) { if (entry == null || entry.proteinUnknown) "" else formatEditableDouble(entry.protein) }
    val initialCarbs = remember(entry) { if (entry == null || entry.carbsUnknown) "" else formatEditableDouble(entry.carbs) }
    val initialFat = remember(entry) { if (entry == null || entry.fatUnknown) "" else formatEditableDouble(entry.fat) }

    val isDirty = entry != null && (
        name != entry.name ||
            meal != MealType.fromKey(entry.mealType) ||
            date != entry.date ||
            grams != initialGrams ||
            kcal != initialKcal ||
            protein != initialProtein ||
            carbs != initialCarbs ||
            fat != initialFat
        )

    val attemptDismiss: () -> Unit = {
        if (isDirty && !isSaving) showDiscardDialog = true
        else if (!isSaving) onDismiss()
    }

    val sourceBadge = entry?.let { tr(FoodSource.fromKey(it.source).labelRes) }
    val unitSuffix = entry?.unitSymbol?.takeIf { it.isNotBlank() } ?: "g"

    LiquidGlassSheet(
        visible = entry != null,
        title = tr(R.string.edit_entry_title),
        subtitle = listOfNotNull(entry?.brand?.takeIf { it.isNotBlank() }, sourceBadge).joinToString(" · ").ifBlank { null },
        onDismiss = attemptDismiss
    ) {
        if (entry != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MealSelectorRow(selectedMeal = meal, onSelect = { meal = it })

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(glass.subtleFill)
                        .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${tr(R.string.review_date_label)}: ${fmt.formatDisplayDate(date)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textPrimary
                    )
                    val todayIso = NutritionRepository.todayIso()
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { date = NutritionRepository.offsetDate(date, -1) }) { Text("−1d") }
                        if (date != todayIso) {
                            TextButton(onClick = { date = todayIso }) { Text(tr(R.string.today)) }
                        }
                        TextButton(
                            onClick = { if (date < todayIso) date = NutritionRepository.offsetDate(date, 1) },
                            enabled = date < todayIso
                        ) { Text("+1d") }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr(R.string.edit_entry_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = glass.mint,
                        unfocusedBorderColor = glass.border
                    )
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = grams,
                        onValueChange = { txt ->
                            val clean = txt.filter { it.isDigit() || it == '.' || it == ',' }.take(7)
                            grams = clean
                            val newG = PortionCalculator.parseDecimal(clean)
                            if (newG != null && newG > 0.0 && entry.portionGrams > 0.0) {
                                val ratio = newG / entry.portionGrams
                                kcal = formatEditableDouble(entry.calories * ratio)
                                if (!entry.proteinUnknown) protein = formatEditableDouble(entry.protein * ratio)
                                if (!entry.carbsUnknown) carbs = formatEditableDouble(entry.carbs * ratio)
                                if (!entry.fatUnknown) fat = formatEditableDouble(entry.fat * ratio)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text(tr(R.string.edit_entry_grams)) },
                        suffix = { Text(unitSuffix, color = glass.textTertiary) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = glass.mint,
                            unfocusedBorderColor = glass.border
                        )
                    )
                    OutlinedTextField(
                        value = kcal,
                        onValueChange = { kcal = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(7) },
                        modifier = Modifier.weight(1f),
                        label = { Text(tr(R.string.manual_calories_label)) },
                        suffix = { Text("kcal", color = glass.textTertiary) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = glass.mint,
                            unfocusedBorderColor = glass.border
                        )
                    )
                }

                Text(
                    text = "${tr(R.string.edit_entry_scale_hint)} · ${tr(R.string.review_unknown_hint)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textTertiary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditMacroBox(tr(R.string.macro_protein), protein, { protein = it }, Modifier.weight(1f))
                    EditMacroBox(tr(R.string.macro_carbs_short), carbs, { carbs = it }, Modifier.weight(1f))
                    EditMacroBox(tr(R.string.macro_fat), fat, { fat = it }, Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(glass.subtleFill)
                        .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = tr(R.string.template_update_toggle_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.textPrimary
                        )
                        Text(
                            text = tr(R.string.template_update_toggle_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = updateTemplate,
                        onCheckedChange = { updateTemplate = it },
                        modifier = Modifier.testTag("edit_entry_update_template_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = glass.onAccent,
                            checkedTrackColor = glass.mint
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .springClickable(RoundedCornerShape(16.dp)) {
                                if (!isSaving) {
                                    onDelete(entry)
                                    onDismiss()
                                }
                            }
                            .background(glass.warningContainer)
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = tr(R.string.delete), tint = glass.warning)
                    }

                    Button(
                        onClick = {
                            val parsedP = PortionCalculator.parseDecimal(protein)
                            val parsedC = PortionCalculator.parseDecimal(carbs)
                            val parsedF = PortionCalculator.parseDecimal(fat)
                            val updated = entry.copy(
                                date = date,
                                name = name.trim().ifBlank { entry.name },
                                mealType = meal.name,
                                portionGrams = PortionCalculator.parseDecimal(grams)?.coerceAtLeast(0.1) ?: entry.portionGrams,
                                calories = PortionCalculator.parseDecimal(kcal)?.coerceAtLeast(0.0) ?: entry.calories,
                                protein = parsedP?.coerceAtLeast(0.0) ?: 0.0,
                                carbs = parsedC?.coerceAtLeast(0.0) ?: 0.0,
                                fat = parsedF?.coerceAtLeast(0.0) ?: 0.0,
                                proteinUnknown = protein.isBlank() || parsedP == null,
                                carbsUnknown = carbs.isBlank() || parsedC == null,
                                fatUnknown = fat.isBlank() || parsedF == null
                            )
                            onSave(updated, updateTemplate) { onDismiss() }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("edit_entry_save"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.mint,
                            contentColor = glass.onAccent
                        )
                    ) {
                        Text(
                            if (isSaving) tr(R.string.review_saving) else tr(R.string.save),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(tr(R.string.review_discard_title)) },
            text = { Text(tr(R.string.review_discard_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onDismiss()
                }) {
                    Text(tr(R.string.review_discard_confirm), color = glass.warning)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(tr(R.string.review_continue_editing))
                }
            }
        )
    }
}

internal fun formatEditableDouble(value: Double): String {
    val rounded = (value * 10.0).roundToInt() / 10.0
    return if (rounded == rounded.toLong().toDouble()) {
        rounded.toLong().toString()
    } else {
        String.format(java.util.Locale.US, "%.1f", rounded)
    }
}

@Composable
private fun EditMacroBox(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val glass = LocalGlassTokens.current
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(5)) },
        modifier = modifier,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        suffix = { Text("g", style = MaterialTheme.typography.labelSmall, color = glass.textTertiary) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = glass.mint,
            unfocusedBorderColor = glass.border
        )
    )
}

@Composable
fun MacroCoachSheet(
    visible: Boolean,
    todayState: TodayUiState,
    coachState: MacroCoachState,
    isOnline: Boolean,
    selectedMeal: MealType,
    onSelectMeal: (MealType) -> Unit,
    onRunCoach: () -> Unit,
    onLogSuggestion: (MealSuggestion, MealType) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val pShort = tr(R.string.macro_protein_short)
    val cShort = tr(R.string.macro_carbs_short)
    val fShort = tr(R.string.macro_fat_short)
    val remKcal = todayState.remainingKcal.coerceAtLeast(0)
    val remP = (todayState.targets.proteinTargetG - todayState.eatenProtein.roundToInt()).coerceAtLeast(0)
    val remC = (todayState.targets.carbsTargetG - todayState.eatenCarbs.roundToInt()).coerceAtLeast(0)
    val remF = (todayState.targets.fatTargetG - todayState.eatenFat.roundToInt()).coerceAtLeast(0)

    LiquidGlassSheet(
        visible = visible,
        title = tr(R.string.what_can_i_eat),
        subtitle = tr(R.string.what_can_i_eat_sub),
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(glass.subtleFill)
                    .border(0.75.dp, glass.border, RoundedCornerShape(16.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = tr(R.string.what_can_i_eat_budget, fmt.formatInt(remKcal), remP, remC, remF),
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.mint
                )
            }

            if (!isOnline) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(glass.warningContainer)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = glass.warning, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr(R.string.online_needed_hint), style = MaterialTheme.typography.bodySmall, color = glass.warning)
                }
            }

            when (coachState) {
                is MacroCoachState.Idle -> {
                    Text(
                        text = tr(R.string.what_can_i_eat_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                    Button(
                        onClick = onRunCoach,
                        enabled = isOnline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("macro_coach_run_btn"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.mint,
                            contentColor = glass.onAccent
                        )
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr(R.string.what_can_i_eat_cta), style = MaterialTheme.typography.labelLarge)
                    }
                }

                is MacroCoachState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = glass.mint)
                        Spacer(Modifier.width(12.dp))
                        Text(tr(R.string.what_can_i_eat_loading), style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                    }
                }

                is MacroCoachState.Error -> {
                    val errText = coachState.errorKind?.let { tr(it.messageRes) } ?: coachState.message
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.warningContainer)
                            .padding(12.dp)
                    ) {
                        Text(errText, style = MaterialTheme.typography.bodySmall, color = glass.warning)
                    }
                    Button(
                        onClick = onRunCoach,
                        enabled = isOnline,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = glass.mint, contentColor = glass.onAccent)
                    ) {
                        Text(tr(R.string.retry), style = MaterialTheme.typography.labelLarge)
                    }
                }

                is MacroCoachState.Success -> {
                    MealSelectorRow(selectedMeal = selectedMeal, onSelect = onSelectMeal)
                    coachState.suggestions.forEach { idea ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(glass.subtleFill)
                                .border(0.75.dp, glass.border, RoundedCornerShape(18.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(idea.title, style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                                    if (idea.description.isNotBlank()) {
                                        Text(idea.description, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Text("${idea.kcal} kcal", style = MaterialTheme.typography.titleSmall, color = glass.mint)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MacroPillChip("$pShort ${idea.proteinG}g", glass.protein, glass.proteinContainer)
                                    MacroPillChip("$cShort ${idea.carbsG}g", glass.carbs, glass.carbsContainer)
                                    MacroPillChip("$fShort ${idea.fatG}g", glass.fat, glass.fatContainer)
                                }
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .springClickable(RoundedCornerShape(12.dp)) {
                                            onLogSuggestion(idea, selectedMeal)
                                            onDismiss()
                                        }
                                        .background(glass.mintContainer)
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(tr(R.string.add), style = MaterialTheme.typography.labelMedium, color = glass.mint)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MicronutrientsDetailSheet(
    visible: Boolean,
    state: TodayUiState,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val rows = state.dailyMicros.toDisplayRows()

    LiquidGlassSheet(
        visible = visible,
        title = tr(R.string.micronutrients),
        subtitle = tr(R.string.micros_details_hint),
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MacroSummaryPill(tr(R.string.fiber), state.eatenFiber?.let { "${fmt.formatOneDecimal(it)} g" } ?: "–", Modifier.weight(1f))
                MacroSummaryPill(tr(R.string.sugar), state.eatenSugar?.let { "${fmt.formatOneDecimal(it)} g" } ?: "–", Modifier.weight(1f))
                MacroSummaryPill(tr(R.string.salt), state.eatenSalt?.let { "${fmt.formatOneDecimal(it)} g" } ?: "–", Modifier.weight(1f))
            }

            HorizontalDivider(color = glass.divider)

            rows.forEach { row ->
                val hasValue = row.value != null && row.value > 0.0
                val frac = if (hasValue) ((row.value ?: 0.0) / row.dailyRef).toFloat().coerceIn(0f, 1f) else 0f
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = row.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textPrimary
                        )
                        Text(
                            text = if (hasValue) {
                                "${fmt.formatOneDecimal(row.value ?: 0.0)} / ${row.dailyRef.roundToInt()} ${row.unit} (${row.percent ?: 0} %)"
                            } else {
                                "${tr(R.string.micros_not_specified)} · ${row.dailyRef.roundToInt()} ${row.unit}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasValue) glass.mint else glass.textTertiary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(glass.ringTrack)
                    ) {
                        if (hasValue) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(glass.mint)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun MacroSummaryPill(label: String, value: String, modifier: Modifier = Modifier) {
    val glass = LocalGlassTokens.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(glass.subtleFill)
            .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
    }
}

@Composable
fun WeightEntrySheet(
    visible: Boolean,
    currentWeightKg: Double,
    onDismiss: () -> Unit,
    onSave: (weightKg: Double, bodyFatPercent: Double?) -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val view = LocalView.current
    val isImperial = fmt.units == UnitSystem.IMPERIAL
    val isExpressive = glass.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE

    var weightTenthsKg by remember(visible, currentWeightKg) {
        mutableIntStateOf((currentWeightKg * 10.0).roundToInt().coerceIn(350, 2000))
    }
    var includeBodyFat by remember(visible) { mutableStateOf(false) }
    var bodyFatTenths by remember(visible) { mutableIntStateOf(180) } // 18.0%

    LiquidGlassSheet(
        visible = visible,
        title = tr(R.string.weight_sheet_title),
        subtitle = tr(R.string.health_connect_desc),
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (!isImperial) {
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
                    testTag = "weight_entry_slider",
                    onValueIndexChange = { weightTenthsKg = it }
                )
            } else {
                val weightHalfLb = (((weightTenthsKg / 10.0) * 2.20462) * 2.0).roundToInt().coerceIn(160, 880)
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
                    testTag = "weight_entry_slider",
                    onValueIndexChange = { halfLb ->
                        weightTenthsKg = ((halfLb / 2.0) / 2.20462 * 10.0).roundToInt().coerceIn(350, 2000)
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = tr(R.string.body_fat_optional),
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary
                )
                Switch(
                    checked = includeBodyFat,
                    onCheckedChange = {
                        HapticEngine.toggle(view, it)
                        includeBodyFat = it
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = glass.onAccent, checkedTrackColor = glass.protein)
                )
            }

            if (includeBodyFat) {
                ExpressiveGlassSlider(
                    label = tr(R.string.body_fat_optional),
                    valueText = "${fmt.formatOneDecimal(bodyFatTenths / 10.0)} %",
                    value = bodyFatTenths,
                    min = 50,
                    max = 550,
                    majorStep = 50,
                    accentColor = glass.protein,
                    testTag = "body_fat_entry_slider",
                    onValueChange = { bodyFatTenths = it }
                )
            }

            Button(
                onClick = {
                    HapticEngine.confirm(view)
                    val kg = weightTenthsKg / 10.0
                    val bf = if (includeBodyFat) bodyFatTenths / 10.0 else null
                    onSave(kg, bf)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("weight_entry_save"),
                shape = RoundedCornerShape(if (isExpressive) 26.dp else 16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = glass.protein,
                    contentColor = glass.onAccent
                )
            ) {
                Text(tr(R.string.weight_save), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun ApiKeyVaultSheet(
    provider: AiProvider?,
    onDismiss: () -> Unit,
    onSaveKey: (AiProvider, String) -> Unit
) {
    val glass = LocalGlassTokens.current
    var keyInput by remember(provider) { mutableStateOf("") }

    LiquidGlassSheet(
        visible = provider != null,
        title = provider?.let { "${it.displayName} · ${tr(R.string.api_vault_title)}" } ?: "",
        subtitle = tr(R.string.ai_setup_subtitle),
        onDismiss = {
            keyInput = ""
            onDismiss()
        }
    ) {
        if (provider != null) {
            val minLen = if (provider.requiresApiKey) 8 else 4
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!provider.requiresApiKey) {
                    Text(
                        text = tr(R.string.ai_key_optional_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_key_input"),
                    label = { Text(tr(R.string.ai_paste_key_label)) },
                    placeholder = {
                        Text(
                            provider.keyPlaceholder,
                            color = glass.textTertiary
                        )
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = glass.mint,
                        unfocusedBorderColor = glass.border,
                        focusedLabelColor = glass.mint,
                        unfocusedLabelColor = glass.textSecondary,
                        cursorColor = glass.mint
                    )
                )

                Button(
                    onClick = {
                        val trimmed = keyInput.trim()
                        keyInput = ""
                        onSaveKey(provider, trimmed)
                        onDismiss()
                    },
                    enabled = keyInput.trim().length >= minLen,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("vault_key_save"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = glass.mint,
                        contentColor = glass.onAccent
                    )
                ) {
                    Text(tr(R.string.ai_save_key), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
