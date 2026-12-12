package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restore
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
import androidx.compose.runtime.LaunchedEffect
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
import com.example.R
import com.example.data.local.AiDraftState
import com.example.data.local.AiSettingsState
import com.example.data.model.AiEstimatedItem
import com.example.data.model.AiEstimationResult
import com.example.data.model.AiEstimationState
import com.example.data.model.FoodSource
import com.example.data.model.MealType
import com.example.ui.components.AnimatedIntText
import com.example.ui.components.LiquidGlassSheet
import com.example.ui.components.MacroPillChip
import com.example.ui.components.springClickable
import com.example.ui.i18n.LocalAppFormatting
import com.example.ui.i18n.tr
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.viewmodel.AssumptionChipKind
import java.io.File
import kotlin.math.roundToInt

@Composable
fun AiEstimationSheet(
    visible: Boolean,
    photoMode: Boolean,
    initialLabelMode: Boolean,
    selectedMeal: MealType,
    aiSettings: AiSettingsState,
    aiState: AiEstimationState,
    aiDraft: AiDraftState,
    hasActiveApiKey: Boolean,
    isOnline: Boolean,
    onSelectMeal: (MealType) -> Unit,
    onSaveDraft: (text: String, photoUri: String?, isLabelScan: Boolean) -> Unit,
    onClearDraft: () -> Unit,
    onStartEstimation: (userText: String, photoUri: Uri?, isLabelScan: Boolean) -> Unit,
    onUpdateItem: (AiEstimatedItem) -> Unit,
    onApplyAssumption: (AssumptionChipKind) -> Unit,
    onRemoveItem: (String) -> Unit,
    onSaveItems: (MealType) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val context = LocalContext.current

    var noteText by remember { mutableStateOf("") }
    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var isLabelScan by remember { mutableStateOf(false) }
    var restoredFromDraft by remember { mutableStateOf(false) }

    // Restore persisted draft automatically whenever sheet opens
    LaunchedEffect(visible, photoMode, initialLabelMode) {
        if (visible) {
            if (initialLabelMode) {
                isLabelScan = true
                if (aiDraft.hasContent) {
                    noteText = aiDraft.text
                    selectedPhotoUri = aiDraft.photoUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                    restoredFromDraft = true
                } else {
                    noteText = ""
                    selectedPhotoUri = null
                    restoredFromDraft = false
                }
            } else if (aiDraft.hasContent) {
                noteText = aiDraft.text
                selectedPhotoUri = if (photoMode) aiDraft.photoUri?.let { runCatching { Uri.parse(it) }.getOrNull() } else null
                isLabelScan = photoMode && aiDraft.isLabelScan
                restoredFromDraft = true
            } else {
                noteText = ""
                selectedPhotoUri = null
                isLabelScan = false
                restoredFromDraft = false
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedPhotoUri = uri
            onSaveDraft(noteText, uri.toString(), isLabelScan)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            selectedPhotoUri = pendingCameraUri
            onSaveDraft(noteText, pendingCameraUri?.toString(), isLabelScan)
        }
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

    val voicePromptText = tr(R.string.voice_input)
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                val updated = if (noteText.isBlank()) spoken else "$noteText, $spoken"
                noteText = updated
                onSaveDraft(updated, selectedPhotoUri?.toString(), isLabelScan)
            }
        }
    }

    val sheetTitle = when {
        photoMode && isLabelScan -> tr(R.string.ai_sheet_title_label)
        photoMode -> tr(R.string.ai_sheet_title_photo)
        else -> tr(R.string.ai_sheet_title_write)
    }

    LiquidGlassSheet(
        visible = visible,
        title = sheetTitle,
        subtitle = when (aiState) {
            is AiEstimationState.Success -> tr(R.string.ai_finished_in, aiState.result.durationSeconds)
            else -> "${aiSettings.selectedProvider.displayName} · ${aiSettings.currentModelId()}"
        },
        onDismiss = {
            if (aiState !is AiEstimationState.Success && (noteText.isNotBlank() || selectedPhotoUri != null)) {
                onSaveDraft(noteText, selectedPhotoUri?.toString(), photoMode && isLabelScan)
            }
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
                    if (!isOnline) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(glass.warningContainer)
                                .border(0.75.dp, glass.warning.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = glass.warning, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(tr(R.string.online_needed_hint), style = MaterialTheme.typography.bodySmall, color = glass.warning)
                        }
                    }

                    if (!hasActiveApiKey) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(glass.carbsContainer)
                                .border(0.75.dp, glass.carbs.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = tr(R.string.ai_no_key_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.carbs
                            )
                        }
                    }

                    // Draft restored indicator pill
                    if (restoredFromDraft && (noteText.isNotBlank() || selectedPhotoUri != null)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(glass.proteinContainer)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Restore, contentDescription = null, tint = glass.protein, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr(R.string.ai_draft_restored), style = MaterialTheme.typography.labelSmall, color = glass.protein)
                            }
                            Text(
                                text = tr(R.string.ai_clear_draft),
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.textSecondary,
                                modifier = Modifier
                                    .springClickable(RoundedCornerShape(8.dp)) {
                                        noteText = ""
                                        selectedPhotoUri = null
                                        restoredFromDraft = false
                                        onClearDraft()
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    MealSelectorRow(selectedMeal = selectedMeal, onSelect = onSelectMeal)

                    if (photoMode) {
                        // Photo Mode Switch: Meal Photo vs Nutrition Label OCR ("Most Accurate")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ModePill(
                                label = tr(R.string.ai_mode_plate),
                                badge = null,
                                selected = !isLabelScan,
                                onClick = {
                                    isLabelScan = false
                                    onSaveDraft(noteText, selectedPhotoUri?.toString(), false)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            ModePill(
                                label = tr(R.string.ai_mode_label),
                                badge = tr(R.string.most_accurate_badge),
                                selected = isLabelScan,
                                onClick = {
                                    isLabelScan = true
                                    onSaveDraft(noteText, selectedPhotoUri?.toString(), true)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (isLabelScan) {
                            Text(
                                text = tr(R.string.ai_label_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.mint
                            )
                        }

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
                                    contentDescription = tr(R.string.mode_photo),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(170.dp)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(glass.subtleFill)
                                    .border(0.75.dp, glass.border, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tr(R.string.ai_no_photo_yet),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary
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
                                Icon(
                                    imageVector = if (isLabelScan) Icons.Rounded.DocumentScanner else Icons.Rounded.CameraAlt,
                                    contentDescription = null,
                                    tint = glass.mint,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(tr(R.string.ai_take_photo), style = MaterialTheme.typography.labelLarge, color = glass.mint)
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
                                    .background(glass.subtleFill)
                                    .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                                    .testTag("ai_pick_gallery_btn"),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = glass.textPrimary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr(R.string.ai_from_gallery), style = MaterialTheme.typography.labelLarge, color = glass.textPrimary)
                            }
                        }
                    }

                    // Input box + Voice Input button
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = {
                                noteText = it
                                onSaveDraft(it, selectedPhotoUri?.toString(), photoMode && isLabelScan)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_text_input"),
                            placeholder = {
                                Text(
                                    when {
                                        photoMode && isLabelScan -> tr(R.string.ai_text_placeholder_label)
                                        photoMode -> tr(R.string.ai_text_placeholder_photo)
                                        else -> tr(R.string.ai_text_placeholder_write)
                                    },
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

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .springClickable(RoundedCornerShape(14.dp)) {
                                    runCatching {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, fmt.language.speechTag)
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, voicePromptText)
                                        }
                                        speechLauncher.launch(intent)
                                    }
                                }
                                .background(glass.proteinContainer)
                                .border(0.75.dp, glass.protein.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .testTag("ai_voice_input_btn"),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Mic, contentDescription = tr(R.string.voice_input), tint = glass.protein, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr(R.string.voice_input), style = MaterialTheme.typography.labelLarge, color = glass.protein)
                        }
                    }

                    if (aiState is AiEstimationState.Error) {
                        val plainErr = aiState.errorKind?.let { tr(it.messageRes) } ?: aiState.message
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(glass.warningContainer)
                                .border(0.75.dp, glass.warning.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = plainErr,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.warning
                            )
                        }
                    }

                    val canStart = isOnline && if (photoMode) {
                        if (isLabelScan) selectedPhotoUri != null
                        else selectedPhotoUri != null || noteText.isNotBlank()
                    } else {
                        noteText.isNotBlank()
                    }

                    Button(
                        onClick = { onStartEstimation(noteText, selectedPhotoUri, photoMode && isLabelScan) },
                        enabled = canStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("ai_estimate_submit"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.mint,
                            contentColor = glass.onAccent
                        )
                    ) {
                        Icon(
                            imageVector = if (photoMode && isLabelScan) Icons.Rounded.DocumentScanner else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (photoMode && isLabelScan) tr(R.string.ai_start_label_scan) else tr(R.string.ai_start_estimate),
                            style = MaterialTheme.typography.labelLarge
                        )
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
                            .background(glass.subtleFill)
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
                                text = tr(R.string.ai_estimating_seconds, aiState.elapsedSeconds),
                                style = MaterialTheme.typography.labelLarge,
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
                    }
                }

                is AiEstimationState.Success -> {
                    AiResultOverview(
                        result = aiState.result,
                        selectedMeal = selectedMeal,
                        onSelectMeal = onSelectMeal,
                        onUpdateItem = onUpdateItem,
                        onApplyAssumption = onApplyAssumption,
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
private fun ModePill(
    label: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .springClickable(RoundedCornerShape(14.dp), onClick = onClick)
            .background(if (selected) glass.mintContainer else glass.subtleFill)
            .border(
                0.75.dp,
                if (selected) glass.mint.copy(alpha = 0.45f) else glass.border,
                RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) glass.mint else glass.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (badge != null) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = glass.mint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiResultOverview(
    result: AiEstimationResult,
    selectedMeal: MealType,
    onSelectMeal: (MealType) -> Unit,
    onUpdateItem: (AiEstimatedItem) -> Unit,
    onApplyAssumption: (AssumptionChipKind) -> Unit,
    onRemoveItem: (String) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    var showMicros by remember { mutableStateOf(false) }

    val totalP = result.totalProtein
    val totalC = result.totalCarbs
    val totalF = result.totalFat
    val macroKcalSum = (totalP * 4.0 + totalC * 4.0 + totalF * 9.0).coerceAtLeast(1.0)
    val pPct = ((totalP * 4.0 / macroKcalSum) * 100.0).roundToInt()
    val cPct = ((totalC * 4.0 / macroKcalSum) * 100.0).roundToInt()
    val fPct = ((totalF * 9.0 / macroKcalSum) * 100.0).roundToInt()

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
            text = tr(R.string.ai_finished_in, result.durationSeconds),
            style = MaterialTheme.typography.labelLarge,
            color = glass.mint
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(glass.subtleFill)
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
                Text(tr(R.string.ai_total_label), style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                AnimatedIntText(
                    value = result.totalKcal.roundToInt(),
                    style = MaterialTheme.typography.displayMedium,
                    color = glass.textPrimary,
                    format = { "${fmt.formatInt(it)} kcal" }
                )
            }
            Text(
                text = "${result.items.size}",
                style = MaterialTheme.typography.labelMedium,
                color = glass.textSecondary
            )
        }

        MacroSegmentedBar(proteinG = totalP, carbsG = totalC, fatG = totalF)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ResultMacroTile(tr(R.string.macro_protein), totalP.roundToInt(), pPct, glass.protein, glass.proteinContainer, Modifier.weight(1f))
            ResultMacroTile(tr(R.string.macro_carbs), totalC.roundToInt(), cPct, glass.carbs, glass.carbsContainer, Modifier.weight(1f))
            ResultMacroTile(tr(R.string.macro_fat), totalF.roundToInt(), fPct, glass.fat, glass.fatContainer, Modifier.weight(1f))
        }
    }

    // Honest Assumptions & Hidden Oils/Sauces 1-tap Adjustment Chips
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(glass.subtleFill)
            .border(0.75.dp, glass.border, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = tr(R.string.ai_assumptions_title),
            style = MaterialTheme.typography.labelLarge,
            color = glass.textPrimary
        )
        if (result.assumptions.isNotEmpty()) {
            result.assumptions.forEach { note ->
                Text(
                    text = "• $note",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AssumptionChip(
                label = tr(R.string.ai_chip_no_oil),
                color = glass.mint,
                container = glass.mintContainer,
                testTag = "ai_chip_no_oil",
                onClick = { onApplyAssumption(AssumptionChipKind.REMOVE_OIL) }
            )
            AssumptionChip(
                label = tr(R.string.ai_chip_plus_oil),
                color = glass.carbs,
                container = glass.carbsContainer,
                testTag = "ai_chip_plus_oil",
                onClick = { onApplyAssumption(AssumptionChipKind.ADD_OIL) }
            )
            AssumptionChip(
                label = tr(R.string.ai_chip_plus_sauce),
                color = glass.protein,
                container = glass.proteinContainer,
                testTag = "ai_chip_plus_sauce",
                onClick = { onApplyAssumption(AssumptionChipKind.ADD_SAUCE) }
            )
        }
    }

    Text(
        text = tr(R.string.ai_review_hint),
        style = MaterialTheme.typography.labelSmall,
        color = glass.textTertiary
    )

    result.items.forEach { item ->
        EditableEstimatedItemCard(
            item = item,
            onUpdate = onUpdateItem,
            onRemove = { onRemoveItem(item.id) }
        )
    }

    val microRows = result.totalMicros.toDisplayRows().filter { it.value != null && it.value > 0.0 }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(glass.subtleFill)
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
                text = "${tr(R.string.micronutrients)} (${microRows.size})",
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
                    text = "${tr(R.string.fiber)}: ${result.totalFiber?.let { "${fmt.formatOneDecimal(it)} g" } ?: "–"} · ${tr(R.string.sugar)}: ${result.totalSugar?.let { "${fmt.formatOneDecimal(it)} g" } ?: "–"} · ${tr(R.string.salt)}: ${result.totalSalt?.let { "${fmt.formatOneDecimal(it)} g" } ?: "–"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary
                )
                if (microRows.isEmpty()) {
                    Text(
                        text = tr(R.string.micros_not_specified),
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
                                "${fmt.formatOneDecimal(row.value ?: 0.0)} ${row.unit} (${row.percent ?: 0} %)",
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
                .weight(0.34f)
                .height(48.dp)
                .springClickable(RoundedCornerShape(16.dp), onClick = onRetry)
                .background(glass.subtleFill)
                .border(0.75.dp, glass.border, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(tr(R.string.new_entry), style = MaterialTheme.typography.labelLarge, color = glass.textSecondary)
        }
        Button(
            onClick = onSave,
            enabled = result.items.isNotEmpty(),
            modifier = Modifier
                .weight(0.66f)
                .height(48.dp)
                .testTag("ai_result_save_button"),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = glass.mint,
                contentColor = glass.onAccent
            )
        ) {
            val saveLabel = if (result.items.size == 1) {
                tr(R.string.ai_save_items, 1)
            } else {
                tr(R.string.ai_save_items_plural, result.items.size)
            }
            Text(saveLabel, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun AssumptionChip(
    label: String,
    color: Color,
    container: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .heightIn(min = 38.dp)
            .springClickable(RoundedCornerShape(12.dp), onClick = onClick)
            .background(container)
            .border(0.75.dp, color.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .testTag(testTag)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = color)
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
        Text(label, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text("${grams}g", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
        Text("$percent %", style = MaterialTheme.typography.labelSmall, color = accent)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditableEstimatedItemCard(
    item: AiEstimatedItem,
    onUpdate: (AiEstimatedItem) -> Unit,
    onRemove: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val pShort = tr(R.string.macro_protein_short)
    val cShort = tr(R.string.macro_carbs_short)
    val fShort = tr(R.string.macro_fat_short)
    val source = item.resolvedSource
    val isTrusted = source == FoodSource.LABEL || source == FoodSource.LOCAL_DB

    var gramsField by remember(item.id, item.portionGrams) {
        mutableStateOf(item.portionGrams.roundToInt().toString())
    }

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
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary,
                    maxLines = 2
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MacroPillChip(
                        label = tr(source.labelRes),
                        color = if (isTrusted) glass.mint else glass.textSecondary,
                        containerColor = if (isTrusted) glass.mintContainer else glass.surfaceElevated
                    )
                    if (item.fromUserCorrection) {
                        MacroPillChip(
                            label = tr(R.string.source_correction_applied),
                            color = glass.protein,
                            containerColor = glass.proteinContainer
                        )
                    }
                    if (item.brand.isNotBlank()) {
                        Text(
                            text = item.brand,
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = "${item.totalKcal.roundToInt()} kcal",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
            IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = tr(R.string.delete),
                    tint = glass.textTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MacroPillChip("$pShort ${item.totalProtein.roundToInt()} g", glass.protein, glass.proteinContainer)
            MacroPillChip("$cShort ${item.totalCarbs.roundToInt()} g", glass.carbs, glass.carbsContainer)
            MacroPillChip("$fShort ${item.totalFat.roundToInt()} g", glass.fat, glass.fatContainer)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .springClickable(CircleShape) {
                        val next = (item.portionGrams - 10.0).coerceAtLeast(5.0)
                        onUpdate(item.copy(portionGrams = next))
                    }
                    .background(glass.lensFill),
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
                    .size(42.dp)
                    .springClickable(CircleShape) {
                        val next = (item.portionGrams + 10.0).coerceAtMost(2500.0)
                        onUpdate(item.copy(portionGrams = next))
                    }
                    .background(glass.lensFill),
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
