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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MealType
import com.example.domain.EnergyUnit
import com.example.domain.LabelNormalizationResult
import com.example.domain.LabelNutritionDraft
import com.example.domain.LabelNutritionNormalizer
import com.example.domain.LabelValidationError
import com.example.domain.NutritionBasis
import com.example.domain.SaltUnit
import com.example.ui.components.HapticEngine
import com.example.ui.components.MacroPillChip
import com.example.ui.components.springClickable
import com.example.ui.i18n.LocalAppFormatting
import com.example.ui.i18n.tr
import com.example.ui.theme.LocalGlassTokens
import kotlin.math.roundToInt

/**
 * Interactive review and manual-entry editor for personal barcode products and nutrition labels.
 * Supports explicit nutrition basis (100 g / 100 ml / serving), unit toggles (kcal/kJ, g/mg),
 * preserves unreadable/absent fields as missing (null) instead of zero, and saves ONLY after
 * explicit user confirmation (cancelling writes nothing).
 */
@Composable
fun PersonalProductLabelEditor(
    initialDraft: LabelNutritionDraft,
    selectedMeal: MealType,
    showSwitchToScanButton: Boolean,
    onSelectMeal: (MealType) -> Unit,
    onSwitchToScan: () -> Unit,
    onConfirmSave: (draft: LabelNutritionDraft, logToMeal: MealType?, portionAmount: Double?) -> Unit,
    onCancel: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val view = LocalView.current

    var barcodeText by remember(initialDraft) { mutableStateOf(initialDraft.barcode.orEmpty()) }
    var nameText by remember(initialDraft) { mutableStateOf(initialDraft.name) }
    var brandText by remember(initialDraft) { mutableStateOf(initialDraft.brand) }
    var basis by remember(initialDraft) { mutableStateOf(initialDraft.basis) }
    var servingUnit by remember(initialDraft) { mutableStateOf(initialDraft.effectiveUnitSymbol) }
    var servingSizeText by remember(initialDraft) {
        mutableStateOf(LabelNutritionNormalizer.formatEditableNumber(initialDraft.servingSizeAmount, maxDecimals = 1))
    }
    var energyUnit by remember(initialDraft) { mutableStateOf(initialDraft.energyUnit) }
    var energyText by remember(initialDraft) {
        mutableStateOf(LabelNutritionNormalizer.formatEditableNumber(initialDraft.energyValue, maxDecimals = 1))
    }
    var proteinText by remember(initialDraft) {
        mutableStateOf(LabelNutritionNormalizer.formatEditableNumber(initialDraft.protein, maxDecimals = 1))
    }
    var carbsText by remember(initialDraft) {
        mutableStateOf(LabelNutritionNormalizer.formatEditableNumber(initialDraft.carbs, maxDecimals = 1))
    }
    var fatText by remember(initialDraft) {
        mutableStateOf(LabelNutritionNormalizer.formatEditableNumber(initialDraft.fat, maxDecimals = 1))
    }
    var fiberText by remember(initialDraft) {
        mutableStateOf(LabelNutritionNormalizer.formatEditableNumber(initialDraft.fiber, maxDecimals = 1))
    }
    var sugarText by remember(initialDraft) {
        mutableStateOf(LabelNutritionNormalizer.formatEditableNumber(initialDraft.sugar, maxDecimals = 1))
    }
    var saltUnit by remember(initialDraft) { mutableStateOf(initialDraft.saltUnit) }
    var saltText by remember(initialDraft) {
        mutableStateOf(LabelNutritionNormalizer.formatEditableNumber(initialDraft.saltValue, maxDecimals = 2))
    }
    var logPortionText by remember(initialDraft) {
        mutableStateOf(
            LabelNutritionNormalizer.formatEditableNumber(
                initialDraft.servingSizeAmount ?: 100.0,
                maxDecimals = 0
            )
        )
    }
    var showValidationErrors by remember(initialDraft) { mutableStateOf(false) }

    val currentDraft = LabelNutritionDraft(
        barcode = LabelNutritionNormalizer.normalizeBarcode(barcodeText),
        name = nameText,
        brand = brandText,
        basis = basis,
        servingSizeAmount = LabelNutritionNormalizer.parseOptionalDecimal(servingSizeText, allowNegative = true),
        servingUnit = when (basis) {
            NutritionBasis.PER_100G -> "g"
            NutritionBasis.PER_100ML -> "ml"
            NutritionBasis.PER_SERVING -> servingUnit
        },
        energyValue = LabelNutritionNormalizer.parseOptionalDecimal(energyText, allowNegative = true),
        energyUnit = energyUnit,
        protein = LabelNutritionNormalizer.parseOptionalDecimal(proteinText, allowNegative = true),
        carbs = LabelNutritionNormalizer.parseOptionalDecimal(carbsText, allowNegative = true),
        fat = LabelNutritionNormalizer.parseOptionalDecimal(fatText, allowNegative = true),
        fiber = LabelNutritionNormalizer.parseOptionalDecimal(fiberText, allowNegative = true),
        sugar = LabelNutritionNormalizer.parseOptionalDecimal(sugarText, allowNegative = true),
        saltValue = LabelNutritionNormalizer.parseOptionalDecimal(saltText, allowNegative = true),
        saltUnit = saltUnit,
        microsPerBasis = initialDraft.microsPerBasis
    )

    val normResult = remember(currentDraft) { LabelNutritionNormalizer.normalize(currentDraft) }
    val unitSymbol = currentDraft.effectiveUnitSymbol
    val missingCoreCount = currentDraft.missingCoreFields.size

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Optional shortcut back to AI label photo scan when available
        if (showSwitchToScanButton) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .springClickable(RoundedCornerShape(14.dp)) {
                        HapticEngine.tick(view)
                        onSwitchToScan()
                    }
                    .background(glass.subtleFill)
                    .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                    .testTag("label_switch_to_ai_scan")
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.DocumentScanner, contentDescription = null, tint = glass.mint, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = tr(R.string.label_use_ai_photo_scan),
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textPrimary
                    )
                }
                MacroPillChip(tr(R.string.source_ai), glass.mint, glass.mintContainer)
            }
        }

        // Unreadable / missing values notice (strictly null, never fabricated as 0)
        if (missingCoreCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.carbsContainer)
                    .border(0.75.dp, glass.carbs.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = glass.carbs, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = tr(R.string.label_missing_values_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.carbs
                )
            }
        }

        // Barcode field (pre-filled from scanner if available)
        OutlinedTextField(
            value = barcodeText,
            onValueChange = { barcodeText = it.filter { ch -> ch.isDigit() }.take(18) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("label_barcode_input"),
            label = { Text(tr(R.string.label_barcode_field)) },
            leadingIcon = { Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = glass.mint) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = glass.mint,
                unfocusedBorderColor = glass.border
            )
        )

        // Product name & brand
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = nameText,
                onValueChange = { nameText = it },
                modifier = Modifier
                    .weight(1.25f)
                    .testTag("label_name_input"),
                label = { Text(tr(R.string.product_name)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = glass.mint,
                    unfocusedBorderColor = glass.border
                )
            )
            OutlinedTextField(
                value = brandText,
                onValueChange = { brandText = it },
                modifier = Modifier
                    .weight(0.75f)
                    .testTag("label_brand_input"),
                label = { Text(tr(R.string.label_brand_optional)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = glass.mint,
                    unfocusedBorderColor = glass.border
                )
            )
        }

        // Nutrition basis selector: per 100 g | per 100 ml | per serving
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = tr(R.string.label_basis_title),
                style = MaterialTheme.typography.labelMedium,
                color = glass.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BasisOptionPill(
                    label = tr(R.string.label_basis_100g),
                    selected = basis == NutritionBasis.PER_100G,
                    testTag = "basis_100g",
                    onClick = {
                        HapticEngine.tick(view)
                        basis = NutritionBasis.PER_100G
                        servingUnit = "g"
                    },
                    modifier = Modifier.weight(1f)
                )
                BasisOptionPill(
                    label = tr(R.string.label_basis_100ml),
                    selected = basis == NutritionBasis.PER_100ML,
                    testTag = "basis_100ml",
                    onClick = {
                        HapticEngine.tick(view)
                        basis = NutritionBasis.PER_100ML
                        servingUnit = "ml"
                    },
                    modifier = Modifier.weight(1f)
                )
                BasisOptionPill(
                    label = tr(R.string.label_basis_serving),
                    selected = basis == NutritionBasis.PER_SERVING,
                    testTag = "basis_serving",
                    onClick = {
                        HapticEngine.tick(view)
                        basis = NutritionBasis.PER_SERVING
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Serving size row (required for PER_SERVING, default portion for 100 g / 100 ml)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = servingSizeText,
                onValueChange = { raw ->
                    servingSizeText = filterDecimalInput(raw)
                    val parsed = LabelNutritionNormalizer.parseOptionalDecimal(raw)
                    if (parsed != null && parsed > 0.0) {
                        logPortionText = LabelNutritionNormalizer.formatEditableNumber(parsed, maxDecimals = 0)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("label_serving_size_input"),
                label = {
                    Text(
                        if (basis == NutritionBasis.PER_SERVING) tr(R.string.label_serving_size_required)
                        else tr(R.string.label_default_portion)
                    )
                },
                placeholder = { Text("100", color = glass.textTertiary) },
                suffix = { Text(unitSymbol, color = glass.textSecondary) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = glass.mint,
                    unfocusedBorderColor = glass.border
                )
            )
            if (basis == NutritionBasis.PER_SERVING) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallUnitPill(
                        label = "g",
                        selected = servingUnit == "g",
                        testTag = "serving_unit_g",
                        onClick = {
                            HapticEngine.tick(view)
                            servingUnit = "g"
                        }
                    )
                    SmallUnitPill(
                        label = "ml",
                        selected = servingUnit == "ml",
                        testTag = "serving_unit_ml",
                        onClick = {
                            HapticEngine.tick(view)
                            servingUnit = "ml"
                        }
                    )
                }
            }
        }

        // Energy input + kcal / kJ switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = energyText,
                onValueChange = { energyText = filterDecimalInput(it) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("label_energy_input"),
                label = { Text(tr(R.string.label_energy_field)) },
                placeholder = { Text(tr(R.string.label_missing_badge), color = glass.textTertiary) },
                suffix = { Text(energyUnit.symbol, color = glass.textSecondary) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = glass.mint,
                    unfocusedBorderColor = glass.border
                )
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallUnitPill(
                    label = "kcal",
                    selected = energyUnit == EnergyUnit.KCAL,
                    testTag = "unit_kcal",
                    onClick = {
                        if (energyUnit != EnergyUnit.KCAL) {
                            HapticEngine.tick(view)
                            val converted = LabelNutritionNormalizer.convertEnergy(
                                LabelNutritionNormalizer.parseOptionalDecimal(energyText),
                                from = energyUnit,
                                to = EnergyUnit.KCAL
                            )
                            energyUnit = EnergyUnit.KCAL
                            energyText = LabelNutritionNormalizer.formatEditableNumber(converted, maxDecimals = 1)
                        }
                    }
                )
                SmallUnitPill(
                    label = "kJ",
                    selected = energyUnit == EnergyUnit.KJ,
                    testTag = "unit_kj",
                    onClick = {
                        if (energyUnit != EnergyUnit.KJ) {
                            HapticEngine.tick(view)
                            val converted = LabelNutritionNormalizer.convertEnergy(
                                LabelNutritionNormalizer.parseOptionalDecimal(energyText),
                                from = energyUnit,
                                to = EnergyUnit.KJ
                            )
                            energyUnit = EnergyUnit.KJ
                            energyText = LabelNutritionNormalizer.formatEditableNumber(converted, maxDecimals = 0)
                        }
                    }
                )
            }
        }

        // Macros (Protein / Carbs / Fat) — empty means missing, never forced to 0
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NullableMacroField(
                value = proteinText,
                onValueChange = { proteinText = filterDecimalInput(it) },
                label = tr(R.string.macro_protein),
                suffix = "g",
                testTag = "label_protein_input",
                modifier = Modifier.weight(1f)
            )
            NullableMacroField(
                value = carbsText,
                onValueChange = { carbsText = filterDecimalInput(it) },
                label = tr(R.string.macro_carbs_short),
                suffix = "g",
                testTag = "label_carbs_input",
                modifier = Modifier.weight(1f)
            )
            NullableMacroField(
                value = fatText,
                onValueChange = { fatText = filterDecimalInput(it) },
                label = tr(R.string.macro_fat),
                suffix = "g",
                testTag = "label_fat_input",
                modifier = Modifier.weight(1f)
            )
        }

        // Optional Fiber / Sugar / Salt (with g / mg switcher)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NullableMacroField(
                value = fiberText,
                onValueChange = { fiberText = filterDecimalInput(it) },
                label = tr(R.string.fiber),
                suffix = "g",
                testTag = "label_fiber_input",
                modifier = Modifier.weight(1f)
            )
            NullableMacroField(
                value = sugarText,
                onValueChange = { sugarText = filterDecimalInput(it) },
                label = tr(R.string.sugar),
                suffix = "g",
                testTag = "label_sugar_input",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = saltText,
                onValueChange = { saltText = filterDecimalInput(it) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("label_salt_input"),
                label = { Text(tr(R.string.salt)) },
                placeholder = { Text(tr(R.string.label_missing_badge), color = glass.textTertiary) },
                suffix = { Text(saltUnit.symbol, color = glass.textSecondary) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = glass.mint,
                    unfocusedBorderColor = glass.border
                )
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallUnitPill(
                    label = "g",
                    selected = saltUnit == SaltUnit.G,
                    testTag = "unit_salt_g",
                    onClick = {
                        if (saltUnit != SaltUnit.G) {
                            HapticEngine.tick(view)
                            val converted = LabelNutritionNormalizer.convertSalt(
                                LabelNutritionNormalizer.parseOptionalDecimal(saltText),
                                from = saltUnit,
                                to = SaltUnit.G
                            )
                            saltUnit = SaltUnit.G
                            saltText = LabelNutritionNormalizer.formatEditableNumber(converted, maxDecimals = 2)
                        }
                    }
                )
                SmallUnitPill(
                    label = "mg",
                    selected = saltUnit == SaltUnit.MG,
                    testTag = "unit_salt_mg",
                    onClick = {
                        if (saltUnit != SaltUnit.MG) {
                            HapticEngine.tick(view)
                            val converted = LabelNutritionNormalizer.convertSalt(
                                LabelNutritionNormalizer.parseOptionalDecimal(saltText),
                                from = saltUnit,
                                to = SaltUnit.MG
                            )
                            saltUnit = SaltUnit.MG
                            saltText = LabelNutritionNormalizer.formatEditableNumber(converted, maxDecimals = 0)
                        }
                    }
                )
            }
        }

        // Live normalized preview card (per 100 g / 100 ml)
        when (normResult) {
            is LabelNormalizationResult.Success -> {
                val p = normResult.product
                val pShort = tr(R.string.macro_protein_short)
                val cShort = tr(R.string.macro_carbs_short)
                val fShort = tr(R.string.macro_fat_short)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(glass.subtleFill)
                        .border(0.75.dp, glass.border, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr(R.string.label_normalized_preview_title, "100 ${p.servingUnit}"),
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textSecondary
                        )
                        Text(
                            text = "${fmt.formatInt(p.kcalPer100.roundToInt())} kcal",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.mint
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MacroPillChip(
                            label = "$pShort ${p.proteinPer100?.let { "${fmt.formatOneDecimal(it)} g" } ?: "–"}",
                            color = glass.protein,
                            containerColor = glass.proteinContainer
                        )
                        MacroPillChip(
                            label = "$cShort ${p.carbsPer100?.let { "${fmt.formatOneDecimal(it)} g" } ?: "–"}",
                            color = glass.carbs,
                            containerColor = glass.carbsContainer
                        )
                        MacroPillChip(
                            label = "$fShort ${p.fatPer100?.let { "${fmt.formatOneDecimal(it)} g" } ?: "–"}",
                            color = glass.fat,
                            containerColor = glass.fatContainer
                        )
                    }
                }
            }

            is LabelNormalizationResult.Invalid -> {
                if (showValidationErrors) {
                    val errorMsg = when {
                        LabelValidationError.MISSING_NAME in normResult.errors -> tr(R.string.label_err_name)
                        LabelValidationError.MISSING_ENERGY in normResult.errors -> tr(R.string.label_err_energy)
                        LabelValidationError.INVALID_SERVING_SIZE in normResult.errors -> tr(R.string.label_err_serving)
                        else -> tr(R.string.label_err_negative)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.warningContainer)
                            .border(0.75.dp, glass.warning.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(10.dp)
                    ) {
                        Text(text = errorMsg, style = MaterialTheme.typography.bodySmall, color = glass.warning)
                    }
                }
            }
        }

        // Honest local-only privacy disclosure for personal products
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(glass.subtleFill)
                .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = glass.mint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = tr(R.string.personal_product_local_only_note),
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary
            )
        }

        // Portion to log right away + meal selector
        MealSelectorRow(selectedMeal = selectedMeal, onSelect = onSelectMeal)

        OutlinedTextField(
            value = logPortionText,
            onValueChange = { logPortionText = filterDecimalInput(it) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("label_log_portion_input"),
            label = { Text(tr(R.string.label_log_portion_field)) },
            suffix = { Text(unitSymbol, color = glass.textSecondary) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = glass.mint,
                unfocusedBorderColor = glass.border
            )
        )

        // Explicit confirmation vs cancel (cancelling saves NOTHING)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(0.42f)
                    .height(48.dp)
                    .springClickable(RoundedCornerShape(16.dp)) {
                        HapticEngine.tick(view)
                        onCancel()
                    }
                    .background(glass.subtleFill)
                    .border(0.75.dp, glass.border, RoundedCornerShape(16.dp))
                    .testTag("label_cancel_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(tr(R.string.cancel), style = MaterialTheme.typography.labelLarge, color = glass.textSecondary)
            }

            Box(
                modifier = Modifier
                    .weight(0.58f)
                    .height(48.dp)
                    .springClickable(RoundedCornerShape(16.dp)) {
                        if (normResult is LabelNormalizationResult.Success) {
                            HapticEngine.confirm(view)
                            onConfirmSave(currentDraft, null, null)
                        } else {
                            HapticEngine.reject(view)
                            showValidationErrors = true
                        }
                    }
                    .background(glass.mintContainer)
                    .border(0.75.dp, glass.mint.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .testTag("label_save_only_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tr(R.string.label_save_product_only),
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.mint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Button(
            onClick = {
                if (normResult is LabelNormalizationResult.Success) {
                    HapticEngine.confirm(view)
                    val logAmount = LabelNutritionNormalizer.parseOptionalDecimal(logPortionText)
                        ?.takeIf { it > 0.0 }
                        ?: normResult.product.defaultPortionAmount
                    onConfirmSave(currentDraft, selectedMeal, logAmount)
                } else {
                    HapticEngine.reject(view)
                    showValidationErrors = true
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("label_save_and_log_button"),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = glass.mint,
                contentColor = glass.onAccent
            )
        ) {
            Text(
                text = tr(R.string.label_save_and_log, mealLabelLocalized(selectedMeal)),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BasisOptionPill(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .springClickable(RoundedCornerShape(14.dp), onClick = onClick)
            .background(if (selected) glass.mintContainer else glass.subtleFill)
            .border(
                0.75.dp,
                if (selected) glass.mint.copy(alpha = 0.5f) else glass.border,
                RoundedCornerShape(14.dp)
            )
            .testTag(testTag)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) glass.mint else glass.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SmallUnitPill(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val glass = LocalGlassTokens.current
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .springClickable(RoundedCornerShape(14.dp), onClick = onClick)
            .background(if (selected) glass.mintContainer else glass.subtleFill)
            .border(
                0.75.dp,
                if (selected) glass.mint.copy(alpha = 0.5f) else glass.border,
                RoundedCornerShape(14.dp)
            )
            .testTag(testTag)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) glass.mint else glass.textSecondary
        )
    }
}

@Composable
private fun NullableMacroField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    suffix: String,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.testTag(testTag),
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        placeholder = { Text("–", color = glass.textTertiary) },
        suffix = { Text(suffix, color = glass.textSecondary) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = glass.mint,
            unfocusedBorderColor = glass.border
        )
    )
}

private fun filterDecimalInput(raw: String): String =
    raw.filter { it.isDigit() || it == '.' || it == ',' }.take(8)
