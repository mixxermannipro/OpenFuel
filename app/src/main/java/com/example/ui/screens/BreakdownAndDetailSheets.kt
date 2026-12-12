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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.AiProvider
import com.example.domain.CalorieCalculator
import com.example.ui.components.LiquidGlassSheet
import com.example.ui.components.springClickable
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.viewmodel.TodayUiState
import kotlin.math.roundToInt

@Composable
fun BreakdownDetailSheet(
    sheetType: BreakdownSheetType?,
    todayState: TodayUiState,
    onDismiss: () -> Unit,
    onSaveDelta: (Int) -> Unit,
    onSaveActive: (Int) -> Unit
) {
    val glass = LocalGlassTokens.current
    val targets = todayState.targets

    val title = when (sheetType) {
        BreakdownSheetType.CONSUMPTION -> "Tagesverbrauch"
        BreakdownSheetType.DELTA -> "Defizit & Aufbau"
        BreakdownSheetType.ACTIVE -> "Aktivkalorien"
        BreakdownSheetType.TARGET -> "Tagesziel & Makros"
        null -> ""
    }

    LiquidGlassSheet(
        visible = sheetType != null,
        title = title,
        subtitle = when (sheetType) {
            BreakdownSheetType.CONSUMPTION -> "Berechnet nach Mifflin-St Jeor (ohne Sport)"
            BreakdownSheetType.DELTA -> "Regler von -1.000 bis +800 kcal · max. 3.500 kcal/Tag"
            BreakdownSheetType.ACTIVE -> "Wert direkt von deiner Sportuhr ablesen"
            BreakdownSheetType.TARGET -> "Fett verlieren ohne Muskelverlust"
            null -> null
        },
        onDismiss = onDismiss
    ) {
        when (sheetType) {
            BreakdownSheetType.CONSUMPTION -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoRow("Grundumsatz (BMR)", "${formatDeInt(targets.bmrKcal)} kcal")
                    InfoRow("Alltagsfaktor", "${"%.2f".format(todayState.profile.activityFactor)}x")
                    HorizontalDivider(color = glass.divider)
                    InfoRow("Verbrauch ohne Aktiv", "${formatDeInt(targets.baseConsumptionKcal)} kcal", highlight = true)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Aktivkalorien aus Training oder Schritten werden nicht doppelt gezählt, sondern separat über die Aktiv-Zelle ergänzt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
            }

            BreakdownSheetType.DELTA -> {
                var sliderVal by remember(targets.calorieDelta) {
                    mutableFloatStateOf(targets.calorieDelta.toFloat())
                }
                val snapped = (sliderVal / 50f).roundToInt() * 50
                val preview = CalorieCalculator.calculate(
                    todayState.profile.copy(calorieDelta = snapped),
                    targets.activeCalories
                )

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = when {
                                snapped < 0 -> "${formatDeInt(snapped)} kcal Defizit"
                                snapped > 0 -> "+${formatDeInt(snapped)} kcal Aufbau"
                                else -> "0 kcal Erhalt"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (snapped <= 0) glass.mint else glass.carbs
                        )
                        Text(
                            text = "Ziel: ${formatDeInt(preview.targetKcal)} kcal",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.textPrimary
                        )
                    }

                    Slider(
                        value = sliderVal,
                        onValueChange = { sliderVal = it },
                        valueRange = CalorieCalculator.MIN_DELTA.toFloat()..CalorieCalculator.MAX_DELTA.toFloat(),
                        steps = 35,
                        modifier = Modifier.testTag("delta_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = glass.mint,
                            activeTrackColor = glass.mint,
                            inactiveTrackColor = glass.ringTrack
                        )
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
                                    .springClickable(RoundedCornerShape(12.dp)) { sliderVal = preset.toFloat() }
                                    .background(if (selected) glass.mintContainer else Color.White.copy(alpha = 0.05f))
                                    .border(
                                        0.75.dp,
                                        if (selected) glass.mint.copy(alpha = 0.4f) else glass.border,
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

                    if (preview.isCappedAtMax) {
                        Text(
                            text = "Hart gedeckelt: Tagesziel ist auf maximal 3.500 kcal begrenzt.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.carbs
                        )
                    }

                    Button(
                        onClick = {
                            onSaveDelta(snapped)
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_delta_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.mint,
                            contentColor = Color(0xFF06160B)
                        )
                    ) {
                        Text("Übernehmen", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            BreakdownSheetType.ACTIVE -> {
                var activeInput by remember(targets.activeCalories) {
                    mutableStateOf(if (targets.activeCalories == 0) "" else targets.activeCalories.toString())
                }
                val currentInt = activeInput.toIntOrNull()?.coerceIn(0, 3000) ?: 0

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = activeInput,
                        onValueChange = { activeInput = it.filter { ch -> ch.isDigit() }.take(4) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("active_kcal_input"),
                        label = { Text("Aktivkalorien (Sportuhr)") },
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
                                    .springClickable(RoundedCornerShape(12.dp)) {
                                        activeInput = if (amt == 0) "0" else (currentInt + amt).coerceAtMost(3000).toString()
                                    }
                                    .background(Color.White.copy(alpha = 0.05f))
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
                            contentColor = Color(0xFF041326)
                        )
                    ) {
                        Text("Aktivkalorien speichern", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            BreakdownSheetType.TARGET -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoRow("Verbrauch", "${formatDeInt(targets.baseConsumptionKcal)} kcal")
                    InfoRow(
                        if (targets.calorieDelta <= 0) "Defizit" else "Aufbau",
                        "${if (targets.calorieDelta > 0) "+" else ""}${formatDeInt(targets.calorieDelta)} kcal"
                    )
                    InfoRow("Aktivkalorien", "+${formatDeInt(targets.activeCalories)} kcal")
                    HorizontalDivider(color = glass.divider)
                    InfoRow("Essensziel heute", "${formatDeInt(targets.targetKcal)} kcal", highlight = true)
                    if (targets.isCappedAtMax) {
                        Text(
                            text = "Deckel aktiv: Essensziel ist strikt auf maximal 3.500 kcal pro Tag begrenzt.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.carbs
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    InfoRow("Protein-Ziel (Muskelschutz)", "${targets.proteinTargetG} g")
                    InfoRow("Kohlenhydrate-Ziel", "${targets.carbsTargetG} g")
                    InfoRow("Fett-Ziel", "${targets.fatTargetG} g")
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
fun MicronutrientsDetailSheet(
    visible: Boolean,
    state: TodayUiState,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val rows = state.dailyMicros.toDisplayRows()

    LiquidGlassSheet(
        visible = visible,
        title = "Mikronährstoffe",
        subtitle = "Tagessumme · unbekannte Werte bleiben leer (–)",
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
                MacroSummaryPill("Ballaststoffe", state.eatenFiber?.let { "${"%.1f".format(it)} g" } ?: "–", Modifier.weight(1f))
                MacroSummaryPill("Zucker", state.eatenSugar?.let { "${"%.1f".format(it)} g" } ?: "–", Modifier.weight(1f))
                MacroSummaryPill("Salz", state.eatenSalt?.let { "${"%.1f".format(it)} g" } ?: "–", Modifier.weight(1f))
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
                                "${"%.1f".format(row.value)} / ${row.dailyRef.roundToInt()} ${row.unit} (${row.percent ?: 0} %)"
                            } else {
                                "– / ${row.dailyRef.roundToInt()} ${row.unit}"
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
            .background(Color.White.copy(alpha = 0.04f))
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
    onSave: (Double) -> Unit
) {
    val glass = LocalGlassTokens.current
    var weightText by remember(visible, currentWeightKg) {
        mutableStateOf("%.1f".format(currentWeightKg))
    }

    LiquidGlassSheet(
        visible = visible,
        title = "Gewicht eintragen",
        subtitle = "Wird lokal für heute gespeichert & im Profil aktualisiert",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = weightText,
                onValueChange = { weightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(6) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weight_entry_input"),
                label = { Text("Körpergewicht") },
                suffix = { Text("kg", color = glass.textSecondary) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = glass.protein,
                    unfocusedBorderColor = glass.border,
                    focusedLabelColor = glass.protein,
                    unfocusedLabelColor = glass.textSecondary,
                    cursorColor = glass.protein
                )
            )
            Button(
                onClick = {
                    val parsed = weightText.replace(",", ".").toDoubleOrNull()
                    if (parsed != null && parsed in 30.0..260.0) {
                        onSave(parsed)
                        onDismiss()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("weight_entry_save"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = glass.protein,
                    contentColor = Color(0xFF041326)
                )
            ) {
                Text("Speichern", style = MaterialTheme.typography.labelLarge)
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
        title = provider?.let { "${it.displayName} API-Key" } ?: "",
        subtitle = "Wird per Android Keystore (AES-256) verschlüsselt und nie wieder im Klartext angezeigt.",
        onDismiss = {
            keyInput = ""
            onDismiss()
        }
    ) {
        if (provider != null) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_key_input"),
                    label = { Text("API-Key einfügen") },
                    placeholder = {
                        Text(
                            if (provider == AiProvider.GOOGLE) "AIza…" else "gsk_…",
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
                    enabled = keyInput.trim().length >= 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("vault_key_save"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = glass.mint,
                        contentColor = Color(0xFF06160B)
                    )
                ) {
                    Text("Verschlüsselt speichern", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
