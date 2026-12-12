package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.local.AiSettingsState
import com.example.data.model.AiEstimatedItem
import com.example.data.model.AiEstimationResult
import com.example.data.model.AiEstimationState
import com.example.data.model.MealType
import com.example.ui.components.AnimatedIntText
import com.example.ui.components.LiquidGlassSheet
import com.example.ui.components.MacroPillChip
import com.example.ui.components.springClickable
import com.example.ui.theme.LocalGlassTokens
import java.io.File
import kotlin.math.roundToInt

@Composable
fun AiEstimationSheet(
    visible: Boolean,
    photoMode: Boolean,
    selectedMeal: MealType,
    aiSettings: AiSettingsState,
    aiState: AiEstimationState,
    onSelectMeal: (MealType) -> Unit,
    onStartEstimation: (userText: String, photoUri: Uri?) -> Unit,
    onUpdateItem: (AiEstimatedItem) -> Unit,
    onRemoveItem: (String) -> Unit,
    onSaveItems: (MealType) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val context = LocalContext.current

    var noteText by remember(visible, photoMode) { mutableStateOf("") }
    var selectedPhotoUri by remember(visible, photoMode) { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) selectedPhotoUri = uri
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) selectedPhotoUri = pendingCameraUri
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createTempPhotoUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }
    }

    val sheetTitle = when (aiState) {
        is AiEstimationState.Success -> "Ergebnis prüfen"
        is AiEstimationState.Running -> "KI-Schätzung läuft"
        else -> if (photoMode) "Foto schätzen" else "Text schätzen"
    }

    LiquidGlassSheet(
        visible = visible,
        title = sheetTitle,
        subtitle = when (aiState) {
            is AiEstimationState.Success -> "Schätzung fertig in ${"%.1f".format(aiState.result.durationSeconds)} s · ${aiState.result.modelUsed}"
            is AiEstimationState.Running -> "${aiSettings.selectedProvider.displayName} · ${aiSettings.currentModelId()}"
            else -> "${aiSettings.selectedProvider.displayName} · ${aiSettings.currentModelId()}"
        },
        onDismiss = {
            onReset()
            onDismiss()
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (aiState) {
                is AiEstimationState.Idle, is AiEstimationState.Error -> {
                    MealSelectorRow(selectedMeal = selectedMeal, onSelect = onSelectMeal)

                    if (photoMode) {
                        // Photo preview + Gallery (Photo Picker) + Camera capture
                        if (selectedPhotoUri != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(0.75.dp, glass.border, RoundedCornerShape(18.dp))
                            ) {
                                AsyncImage(
                                    model = selectedPhotoUri,
                                    contentDescription = "Gewähltes Essensfoto",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(170.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .springClickable(RoundedCornerShape(14.dp)) {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            val uri = createTempPhotoUri(context)
                                            pendingCameraUri = uri
                                            cameraLauncher.launch(uri)
                                        } else {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    }
                                    .background(glass.mintContainer)
                                    .border(0.75.dp, glass.mint.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                    .testTag("ai_take_photo_btn"),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = glass.mint, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Kamera", style = MaterialTheme.typography.labelLarge, color = glass.mint)
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .springClickable(RoundedCornerShape(14.dp)) {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                                    .testTag("ai_pick_gallery_btn"),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = glass.textPrimary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Galerie", style = MaterialTheme.typography.labelLarge, color = glass.textPrimary)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_text_input"),
                        label = { Text(if (photoMode) "Optionaler Hinweis (z. B. Soße, Gewicht)" else "Was hast du gegessen?") },
                        placeholder = {
                            Text(
                                if (photoMode) "z. B. 200 g Hähnchen, wenig Öl" else "z. B. 2 Weißwürste, 1 Breze und 1 EL süßer Senf",
                                color = glass.textTertiary
                            )
                        },
                        minLines = if (photoMode) 2 else 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = glass.mint,
                            unfocusedBorderColor = glass.border,
                            cursorColor = glass.mint
                        )
                    )

                    if (aiState is AiEstimationState.Error) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(glass.warningContainer)
                                .border(0.75.dp, glass.warning.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = aiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.warning
                            )
                        }
                    }

                    val canStart = if (photoMode) {
                        selectedPhotoUri != null || noteText.isNotBlank()
                    } else {
                        noteText.isNotBlank()
                    }

                    Button(
                        onClick = { onStartEstimation(noteText, selectedPhotoUri) },
                        enabled = canStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("ai_estimate_submit"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.mint,
                            contentColor = Color(0xFF06160B)
                        )
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Mit KI schätzen", style = MaterialTheme.typography.labelLarge)
                    }
                }

                is AiEstimationState.Running -> {
                    val animProgress by animateFloatAsState(
                        targetValue = aiState.progress.coerceIn(0.05f, 0.96f),
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 220f),
                        label = "aiProgress"
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .border(0.75.dp, glass.border, RoundedCornerShape(20.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = aiState.phaseText,
                                style = MaterialTheme.typography.titleMedium,
                                color = glass.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${"%.1f".format(aiState.elapsedSeconds)} s",
                                style = MaterialTheme.typography.titleMedium,
                                color = glass.mint
                            )
                        }

                        LinearProgressIndicator(
                            progress = { animProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = glass.mint,
                            trackColor = glass.ringTrack
                        )

                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(50)),
                            color = glass.protein.copy(alpha = 0.65f),
                            trackColor = Color.Transparent
                        )

                        Text(
                            text = "Bekannte Supermarkt- & Bäckerprodukte werden automatisch mit exakten Etikett-Werten abgeglichen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                }

                is AiEstimationState.Success -> {
                    AiResultOverview(
                        result = aiState.result,
                        selectedMeal = selectedMeal,
                        onSelectMeal = onSelectMeal,
                        onUpdateItem = onUpdateItem,
                        onRemoveItem = onRemoveItem,
                        onSave = {
                            onSaveItems(selectedMeal)
                            onDismiss()
                        },
                        onRetry = onReset
                    )
                }
            }
        }
    }
}

@Composable
private fun AiResultOverview(
    result: AiEstimationResult,
    selectedMeal: MealType,
    onSelectMeal: (MealType) -> Unit,
    onUpdateItem: (AiEstimatedItem) -> Unit,
    onRemoveItem: (String) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit
) {
    val glass = LocalGlassTokens.current
    var showMicros by remember { mutableStateOf(false) }

    val totalP = result.totalProtein
    val totalC = result.totalCarbs
    val totalF = result.totalFat
    val macroKcalSum = (totalP * 4.0 + totalC * 4.0 + totalF * 9.0).coerceAtLeast(1.0)
    val pPct = ((totalP * 4.0 / macroKcalSum) * 100.0).roundToInt()
    val cPct = ((totalC * 4.0 / macroKcalSum) * 100.0).roundToInt()
    val fPct = ((totalF * 9.0 / macroKcalSum) * 100.0).roundToInt()

    // Completion badge
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(glass.mintContainer)
            .border(0.75.dp, glass.mint.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = glass.mint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Schätzung fertig in ${"%.1f".format(result.durationSeconds)} s",
            style = MaterialTheme.typography.labelLarge,
            color = glass.mint
        )
    }

    // Large total calories + macro bar + 3 colored macro tiles with g & %
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(0.75.dp, glass.border, RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Gesamt", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                AnimatedIntText(
                    value = result.totalKcal.roundToInt(),
                    style = MaterialTheme.typography.displayMedium,
                    color = glass.textPrimary,
                    format = { "${formatDeInt(it)} kcal" }
                )
            }
            Text(
                text = "${result.items.size} Positionen",
                style = MaterialTheme.typography.labelMedium,
                color = glass.textSecondary
            )
        }

        MacroSegmentedBar(proteinG = totalP, carbsG = totalC, fatG = totalF)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ResultMacroTile("Protein", totalP.roundToInt(), pPct, glass.protein, glass.proteinContainer, Modifier.weight(1f))
            ResultMacroTile("Kohlenhydr.", totalC.roundToInt(), cPct, glass.carbs, glass.carbsContainer, Modifier.weight(1f))
            ResultMacroTile("Fett", totalF.roundToInt(), fPct, glass.fat, glass.fatContainer, Modifier.weight(1f))
        }
    }

    // Individual editable food items with colored P / KH / F chips
    result.items.forEach { item ->
        EditableEstimatedItemCard(
            item = item,
            onUpdate = onUpdateItem,
            onRemove = { onRemoveItem(item.id) }
        )
    }

    // Expandable Micronutrients section
    val microRows = result.totalMicros.toDisplayRows().filter { it.value != null && it.value > 0.0 }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.03f))
            .border(0.75.dp, glass.border, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .springClickable(RoundedCornerShape(16.dp)) { showMicros = !showMicros }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Mikronährstoffe (${microRows.size} Werte)",
                style = MaterialTheme.typography.titleSmall,
                color = glass.textPrimary
            )
            Icon(
                imageVector = if (showMicros) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = glass.textSecondary
            )
        }
        AnimatedVisibility(visible = showMicros) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HorizontalDivider(color = glass.divider)
                Text(
                    text = "Ballaststoffe: ${result.totalFiber?.let { "${"%.1f".format(it)} g" } ?: "–"} · Zucker: ${result.totalSugar?.let { "${"%.1f".format(it)} g" } ?: "–"} · Salz: ${result.totalSalt?.let { "${"%.1f".format(it)} g" } ?: "–"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary
                )
                if (microRows.isEmpty()) {
                    Text(
                        text = "Keine gesicherten Mikronährstoff-Werte bekannt (unbekannte Werte bleiben leer).",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textTertiary
                    )
                } else {
                    microRows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(row.label, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                            Text(
                                "${"%.1f".format(row.value)} ${row.unit} (${row.percent ?: 0} %)",
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.mint
                            )
                        }
                    }
                }
            }
        }
    }

    MealSelectorRow(selectedMeal = selectedMeal, onSelect = onSelectMeal)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(0.35f)
                .height(48.dp)
                .springClickable(RoundedCornerShape(16.dp), onClick = onRetry)
                .background(Color.White.copy(alpha = 0.06f))
                .border(0.75.dp, glass.border, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("Neu", style = MaterialTheme.typography.labelLarge, color = glass.textSecondary)
        }
        Button(
            onClick = onSave,
            enabled = result.items.isNotEmpty(),
            modifier = Modifier
                .weight(0.65f)
                .height(48.dp)
                .testTag("ai_result_save_button"),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = glass.mint,
                contentColor = Color(0xFF06160B)
            )
        ) {
            Text("Speichern", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ResultMacroTile(
    label: String,
    grams: Int,
    percent: Int,
    accent: Color,
    container: Color,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(container)
            .border(0.75.dp, accent.copy(alpha = 0.28f), shape)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text("${grams}g", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
        Text("$percent %", style = MaterialTheme.typography.labelSmall, color = accent)
    }
}

@Composable
private fun EditableEstimatedItemCard(
    item: AiEstimatedItem,
    onUpdate: (AiEstimatedItem) -> Unit,
    onRemove: () -> Unit
) {
    val glass = LocalGlassTokens.current
    var gramsField by remember(item.id, item.portionGrams) {
        mutableStateOf(item.portionGrams.roundToInt().toString())
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(0.75.dp, glass.border, RoundedCornerShape(18.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.brand.isNotBlank() || item.matchedLocalDb) {
                    Text(
                        text = if (item.matchedLocalDb) "Exakt aus Supermarkt-DB · ${item.brand}" else item.brand,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.matchedLocalDb) glass.mint else glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = "${item.totalKcal.roundToInt()} kcal",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
            IconButton(onClick = onRemove, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Entfernen",
                    tint = glass.textTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Colored P / KH / F chips per item
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MacroPillChip("P ${item.totalProtein.roundToInt()} g", glass.protein, glass.proteinContainer)
            MacroPillChip("KH ${item.totalCarbs.roundToInt()} g", glass.carbs, glass.carbsContainer)
            MacroPillChip("F ${item.totalFat.roundToInt()} g", glass.fat, glass.fatContainer)
        }

        // Quick gram correction controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .springClickable(CircleShape) {
                        val next = (item.portionGrams - 10.0).coerceAtLeast(5.0)
                        onUpdate(item.copy(portionGrams = next))
                    }
                    .background(Color.White.copy(alpha = 0.06f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "-10 g", tint = glass.textPrimary, modifier = Modifier.size(16.dp))
            }

            OutlinedTextField(
                value = gramsField,
                onValueChange = { txt ->
                    val filtered = txt.filter { it.isDigit() }.take(4)
                    gramsField = filtered
                    filtered.toDoubleOrNull()?.takeIf { it > 0.0 }?.let { g ->
                        onUpdate(item.copy(portionGrams = g))
                    }
                },
                modifier = Modifier.width(104.dp),
                suffix = { Text("g", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary) },
                singleLine = true,
                textStyle = MaterialTheme.typography.labelLarge.copy(color = glass.textPrimary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = glass.mint,
                    unfocusedBorderColor = glass.border
                )
            )

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .springClickable(CircleShape) {
                        val next = (item.portionGrams + 10.0).coerceAtMost(2500.0)
                        onUpdate(item.copy(portionGrams = next))
                    }
                    .background(Color.White.copy(alpha = 0.06f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "+10 g", tint = glass.textPrimary, modifier = Modifier.size(16.dp))
            }

            Spacer(Modifier.weight(1f))
            Text(
                text = "${item.kcalPer100g.roundToInt()} / 100g",
                style = MaterialTheme.typography.labelSmall,
                color = glass.textTertiary
            )
        }
    }
}

private fun createTempPhotoUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
    val file = File(dir, "meal_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
