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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.repository.NutritionRepository
import com.example.domain.LabelNutritionDraft
import com.example.domain.LabelNutritionNormalizer
import com.example.domain.PortionCalculator
import com.example.ui.components.AnimatedIntText
import com.example.ui.components.LiquidGlassSheet
import com.example.ui.components.LocalReducedMotion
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
    initialBarcode: String?,
    initialPersonalDraft: LabelNutritionDraft?,
    selectedMeal: MealType,
    selectedDate: String = NutritionRepository.todayIso(),
    aiSettings: AiSettingsState,
    aiState: AiEstimationState,
    aiDraft: AiDraftState,
    hasActiveApiKey: Boolean,
    isOnline: Boolean,
    isSaving: Boolean = false,
    onSelectMeal: (MealType) -> Unit,
    onSaveDraft: (text: String, photoUri: String?, isLabelScan: Boolean, targetDate: String) -> Unit,
    onClearDraft: () -> Unit,
    onStartEstimation: (userText: String, photoUri: Uri?, isLabelScan: Boolean, labelBarcode: String?, targetDate: String) -> Unit,
    onUpdateItem: (AiEstimatedItem) -> Unit,
    onAddCustomItem: (name: String, portionGrams: Double, kcalPer100g: Double, proteinPer100g: Double, carbsPer100g: Double, fatPer100g: Double) -> Unit,
    onApplyAssumption: (AssumptionChipKind) -> Unit,
    onRemoveItem: (String) -> Unit,
    onSaveItems: (MealType, updateSavedTemplates: Boolean, targetDate: String, onSaved: () -> Unit) -> Unit,
    onOpenManualEntry: () -> Unit,
    onConfirmPersonalProduct: (LabelNutritionDraft, MealType?, Double?, String, () -> Unit) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val context = LocalContext.current
    val reducedMotion = LocalReducedMotion.current

    var noteText by remember { mutableStateOf("") }
    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var isLabelScan by remember { mutableStateOf(false) }
    var manualLabelMode by remember { mutableStateOf(false) }
    var restoredFromDraft by remember { mutableStateOf(false) }
    var draftTargetDate by remember(selectedDate) { mutableStateOf(selectedDate) }
    var cameraDenied by remember { mutableStateOf(false) }
    var voiceUnavailable by remember { mutableStateOf(false) }
    var showDiscardResultDialog by remember { mutableStateOf(false) }

    val isLocalLoopbackCustom = aiSettings.selectedProvider == com.example.data.model.AiProvider.CUSTOM &&
        aiSettings.customBaseUrl.trim().lowercase().let {
            it.startsWith("http://127.0.0.1") || it.startsWith("http://localhost") || it.startsWith("http://10.0.2.2")
        }
    val providerReachable = isOnline || isLocalLoopbackCustom
    val providerHasCredentials = hasActiveApiKey || !aiSettings.selectedProvider.requiresApiKey
    val canUseAiLabelScan = providerReachable && providerHasCredentials

    // Restore persisted draft (preserving its original targetDate across restarts & midnight!)
    // or open directly in manual label editor when offline / without AI key.
    LaunchedEffect(visible, photoMode, initialLabelMode, initialBarcode, initialPersonalDraft, canUseAiLabelScan) {
        if (visible) {
            cameraDenied = false
            voiceUnavailable = false
            if (initialLabelMode) {
                isLabelScan = true
                manualLabelMode = !canUseAiLabelScan || initialPersonalDraft != null
                if (!manualLabelMode && aiDraft.hasContent && initialBarcode == null) {
                    noteText = aiDraft.text
                    selectedPhotoUri = aiDraft.photoUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                    draftTargetDate = aiDraft.targetDate?.takeIf { it.isNotBlank() } ?: selectedDate
                    restoredFromDraft = true
                } else {
                    noteText = ""
                    selectedPhotoUri = null
                    draftTargetDate = selectedDate
                    restoredFromDraft = false
                }
            } else if (aiDraft.hasContent) {
                noteText = aiDraft.text
                selectedPhotoUri = if (photoMode) aiDraft.photoUri?.let { runCatching { Uri.parse(it) }.getOrNull() } else null
                isLabelScan = photoMode && aiDraft.isLabelScan
                manualLabelMode = false
                draftTargetDate = aiDraft.targetDate?.takeIf { it.isNotBlank() } ?: selectedDate
                restoredFromDraft = true
            } else {
                noteText = ""
                selectedPhotoUri = null
                isLabelScan = false
                manualLabelMode = false
                draftTargetDate = selectedDate
                restoredFromDraft = false
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedPhotoUri = uri
            onSaveDraft(noteText, uri.toString(), isLabelScan, draftTargetDate)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            selectedPhotoUri = pendingCameraUri
            onSaveDraft(noteText, pendingCameraUri?.toString(), isLabelScan, draftTargetDate)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraDenied = false
            val uri = createTempPhotoUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            cameraDenied = true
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
                onSaveDraft(updated, selectedPhotoUri?.toString(), isLabelScan, draftTargetDate)
            }
        }
    }

    val sheetTitle = when {
        photoMode && isLabelScan && manualLabelMode -> tr(R.string.label_manual_product_title)
        photoMode && isLabelScan -> tr(R.string.ai_sheet_title_label)
        photoMode -> tr(R.string.ai_sheet_title_photo)
        else -> tr(R.string.ai_sheet_title_write)
    }

    val sheetSubtitle = when {
        aiState is AiEstimationState.Success -> tr(R.string.ai_finished_in, aiState.result.durationSeconds)
        photoMode && isLabelScan && !initialBarcode.isNullOrBlank() -> tr(R.string.label_barcode_subtitle, initialBarcode)
        photoMode && isLabelScan && manualLabelMode -> tr(R.string.label_manual_product_subtitle)
        else -> "${aiSettings.selectedProvider.displayName} · ${aiSettings.currentModelId()}"
    }

    val hasUnsavedAiResult = aiState is AiEstimationState.Success && aiState.result.labelDraft == null && aiState.result.items.isNotEmpty()

    if (showDiscardResultDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardResultDialog = false },
            title = { Text(tr(R.string.review_discard_title)) },
            text = { Text(tr(R.string.review_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardResultDialog = false
                        onReset()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("ai_discard_confirm")
                ) {
                    Text(tr(R.string.review_discard_confirm), color = glass.warning)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDiscardResultDialog = false },
                    modifier = Modifier.testTag("ai_discard_keep")
                ) {
                    Text(tr(R.string.review_continue_editing), color = glass.mint)
                }
            }
        )
    }

    LiquidGlassSheet(
        visible = visible,
        title = sheetTitle,
        subtitle = sheetSubtitle,
        onDismiss = {
            if (hasUnsavedAiResult) {
                showDiscardResultDialog = true
            } else {
                if (aiState !is AiEstimationState.Success && !manualLabelMode && (noteText.isNotBlank() || selectedPhotoUri != null)) {
                    onSaveDraft(noteText, selectedPhotoUri?.toString(), photoMode && isLabelScan, draftTargetDate)
                }
                onReset()
                onDismiss()
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val activeLabelDraftFromScan = (aiState as? AiEstimationState.Success)?.result?.labelDraft
            if (photoMode && isLabelScan && (manualLabelMode || activeLabelDraftFromScan != null)) {
                val editorDraft = activeLabelDraftFromScan?.let { scanned ->
                    if (scanned.barcode.isNullOrBlank() && !initialBarcode.isNullOrBlank()) {
                        scanned.copy(barcode = LabelNutritionNormalizer.normalizeBarcode(initialBarcode))
                    } else scanned
                } ?: initialPersonalDraft ?: LabelNutritionDraft(
                    barcode = LabelNutritionNormalizer.normalizeBarcode(initialBarcode)
                )
                PersonalProductLabelEditor(
                    initialDraft = editorDraft,
                    selectedMeal = selectedMeal,
                    showSwitchToScanButton = canUseAiLabelScan && activeLabelDraftFromScan == null,
                    onSelectMeal = onSelectMeal,
                    onSwitchToScan = { manualLabelMode = false },
                    onConfirmSave = { confirmedDraft, logMeal, portion ->
                        onConfirmPersonalProduct(confirmedDraft, logMeal, portion, draftTargetDate) {
                            onDismiss()
                        }
                    },
                    onCancel = {
                        onReset()
                        onDismiss()
                    }
                )
            } else when (aiState) {
                is AiEstimationState.Idle, is AiEstimationState.Error -> {
                    if (!providerReachable) {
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

                    if (!providerHasCredentials) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(glass.carbsContainer)
                                .border(0.75.dp, glass.carbs.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = tr(R.string.ai_no_key_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.carbs
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .springClickable(RoundedCornerShape(12.dp)) {
                                        onReset()
                                        onOpenManualEntry()
                                    }
                                    .background(glass.surfaceElevated)
                                    .border(0.75.dp, glass.carbs.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .testTag("ai_open_manual_no_key")
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tr(R.string.ai_open_manual_without_key),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.carbs
                                )
                            }
                        }
                    }

                    // Draft restored & original targetDate indicator (never silently re-dates across midnight)
                    if (restoredFromDraft && (noteText.isNotBlank() || selectedPhotoUri != null)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(glass.proteinContainer)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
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
                                            draftTargetDate = selectedDate
                                            onClearDraft()
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (draftTargetDate != NutritionRepository.todayIso()) {
                                Text(
                                    text = tr(R.string.ai_draft_for_date_fmt, fmt.formatDate(draftTargetDate)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.textSecondary
                                )
                            }
                        }
                    }

                    // Honest pre-send disclosure for Photo, Label, AND Text/Voice before anything leaves the device
                    if (!(photoMode && isLabelScan)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(glass.subtleFill)
                                .border(0.75.dp, glass.border, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (photoMode) {
                                    tr(R.string.ai_presend_disclosure_photo, aiSettings.selectedProvider.displayName)
                                } else {
                                    tr(R.string.ai_presend_disclosure_text, aiSettings.selectedProvider.displayName)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.textSecondary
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
                                    onSaveDraft(noteText, selectedPhotoUri?.toString(), false, draftTargetDate)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            ModePill(
                                label = tr(R.string.ai_mode_label),
                                badge = tr(R.string.most_accurate_badge),
                                selected = isLabelScan,
                                onClick = {
                                    isLabelScan = true
                                    onSaveDraft(noteText, selectedPhotoUri?.toString(), true, draftTargetDate)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (isLabelScan) {
                            // Honest privacy disclosure: AI label scan sends the chosen photo to the selected provider
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(glass.subtleFill)
                                    .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = tr(R.string.ai_label_provider_disclosure, aiSettings.selectedProvider.displayName),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary
                                )
                                if (!initialBarcode.isNullOrBlank()) {
                                    MacroPillChip(
                                        label = tr(R.string.label_barcode_subtitle, initialBarcode),
                                        color = glass.mint,
                                        containerColor = glass.mintContainer
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .springClickable(RoundedCornerShape(12.dp)) {
                                            manualLabelMode = true
                                        }
                                        .background(glass.mintContainer)
                                        .border(0.75.dp, glass.mint.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                        .testTag("label_switch_to_manual_btn")
                                        .padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tr(R.string.label_enter_manually_instead),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.mint
                                    )
                                }
                            }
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
                        if (cameraDenied) {
                            Text(
                                text = tr(R.string.ai_camera_denied_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.warning
                            )
                        }
                    }

                    // Input box + Voice Input button
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = {
                                noteText = it
                                onSaveDraft(it, selectedPhotoUri?.toString(), photoMode && isLabelScan, draftTargetDate)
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
                                .height(48.dp)
                                .springClickable(RoundedCornerShape(14.dp)) {
                                    val launched = runCatching {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, fmt.language.speechTag)
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, voicePromptText)
                                        }
                                        speechLauncher.launch(intent)
                                    }
                                    voiceUnavailable = launched.isFailure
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

                        if (voiceUnavailable) {
                            Text(
                                text = tr(R.string.ai_voice_unavailable_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.warning
                            )
                        }
                    }

                    val canStart = providerReachable && if (photoMode) {
                        if (isLabelScan) selectedPhotoUri != null
                        else selectedPhotoUri != null || noteText.isNotBlank()
                    } else {
                        noteText.isNotBlank()
                    }

                    if (aiState is AiEstimationState.Error) {
                        val plainErr = aiState.errorKind?.let { tr(it.messageRes) } ?: aiState.message
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(glass.warningContainer)
                                .border(0.75.dp, glass.warning.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = plainErr,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.warning
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (canStart) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .springClickable(RoundedCornerShape(12.dp)) {
                                                onStartEstimation(
                                                    noteText,
                                                    selectedPhotoUri,
                                                    photoMode && isLabelScan,
                                                    if (photoMode && isLabelScan) initialBarcode else null,
                                                    draftTargetDate
                                                )
                                            }
                                            .background(glass.surfaceElevated)
                                            .border(0.75.dp, glass.warning.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                            .testTag("ai_error_retry_btn"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(tr(R.string.retry), style = MaterialTheme.typography.labelMedium, color = glass.warning)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .springClickable(RoundedCornerShape(12.dp)) {
                                            onReset()
                                            onOpenManualEntry()
                                        }
                                        .background(glass.surfaceElevated)
                                        .border(0.75.dp, glass.border, RoundedCornerShape(12.dp))
                                        .testTag("ai_error_manual_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(tr(R.string.mode_manual), style = MaterialTheme.typography.labelMedium, color = glass.textPrimary)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onStartEstimation(
                                noteText,
                                selectedPhotoUri,
                                photoMode && isLabelScan,
                                if (photoMode && isLabelScan) initialBarcode else null,
                                draftTargetDate
                            )
                        },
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
                        animationSpec = if (reducedMotion) androidx.compose.animation.core.snap() else spring(dampingRatio = 0.85f, stiffness = 220f),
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
                        targetDate = draftTargetDate,
                        isSaving = isSaving,
                        onSelectMeal = onSelectMeal,
                        onUpdateItem = onUpdateItem,
                        onAddCustomItem = onAddCustomItem,
                        onApplyAssumption = onApplyAssumption,
                        onRemoveItem = onRemoveItem,
                        onSave = { updateTemplates ->
                            onSaveItems(selectedMeal, updateTemplates, draftTargetDate) {
                                onDismiss()
                            }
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
    targetDate: String,
    isSaving: Boolean,
    onSelectMeal: (MealType) -> Unit,
    onUpdateItem: (AiEstimatedItem) -> Unit,
    onAddCustomItem: (name: String, portionGrams: Double, kcalPer100g: Double, proteinPer100g: Double, carbsPer100g: Double, fatPer100g: Double) -> Unit,
    onApplyAssumption: (AssumptionChipKind) -> Unit,
    onRemoveItem: (String) -> Unit,
    onSave: (updateSavedTemplates: Boolean) -> Unit,
    onRetry: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    var showMicros by remember { mutableStateOf(false) }
    // One-time meal edits by default; updating saved templates requires explicit opt-in
    var updateSavedTemplates by remember { mutableStateOf(false) }
    var showAddIngredient by remember { mutableStateOf(false) }
    var newIngName by remember { mutableStateOf("") }
    var newIngGrams by remember { mutableStateOf("100") }
    var newIngKcal100 by remember { mutableStateOf("") }
    var newIngProtein100 by remember { mutableStateOf("") }
    var newIngCarbs100 by remember { mutableStateOf("") }
    var newIngFat100 by remember { mutableStateOf("") }

    val totalP = result.totalProtein
    val totalC = result.totalCarbs
    val totalF = result.totalFat
    val macroKcalSum = (totalP * 4.0 + totalC * 4.0 + totalF * 9.0).coerceAtLeast(1.0)
    val pPct = ((totalP * 4.0 / macroKcalSum) * 100.0).roundToInt()
    val cPct = ((totalC * 4.0 / macroKcalSum) * 100.0).roundToInt()
    val fPct = ((totalF * 9.0 / macroKcalSum) * 100.0).roundToInt()

    val reusedCount = result.items.count { it.reusedSavedCorrection }
    val editedCount = result.items.count { it.editedInSession }
    val localOrLabelCount = result.items.count { !it.reusedSavedCorrection && !it.editedInSession && (it.fromLabelScan || it.matchedLocalDb) }
    val freshAiCount = result.items.count { it.resolvedSource == FoodSource.AI }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(glass.mintContainer)
            .border(0.75.dp, glass.mint.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = glass.mint, modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tr(R.string.ai_finished_in, result.durationSeconds),
                style = MaterialTheme.typography.labelLarge,
                color = glass.mint
            )
            if (targetDate != NutritionRepository.todayIso()) {
                Text(
                    text = tr(R.string.ai_draft_for_date_fmt, fmt.formatDate(targetDate)),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary
                )
            }
        }
        MacroPillChip(
            label = tr(R.string.ai_estimate_badge),
            color = glass.textPrimary,
            containerColor = glass.surfaceElevated
        )
        Text(
            text = result.providerUsed.displayName,
            style = MaterialTheme.typography.labelSmall,
            color = glass.textSecondary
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

        // Sources & origin summary right beside the totals
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (reusedCount > 0) {
                MacroPillChip(
                    label = tr(R.string.ai_source_summary_reused, reusedCount),
                    color = glass.protein,
                    containerColor = glass.proteinContainer
                )
            }
            if (freshAiCount > 0) {
                MacroPillChip(
                    label = tr(R.string.ai_source_summary_new_ai, freshAiCount),
                    color = glass.textSecondary,
                    containerColor = glass.surfaceElevated
                )
            }
            if (localOrLabelCount > 0) {
                MacroPillChip(
                    label = tr(R.string.ai_source_summary_verified, localOrLabelCount),
                    color = glass.mint,
                    containerColor = glass.mintContainer
                )
            }
            if (editedCount > 0) {
                MacroPillChip(
                    label = tr(R.string.ai_source_summary_edited, editedCount),
                    color = glass.carbs,
                    containerColor = glass.carbsContainer
                )
            }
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
        } else {
            Text(
                text = tr(R.string.ai_assumptions_none),
                style = MaterialTheme.typography.bodySmall,
                color = glass.textTertiary
            )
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

    // Add an extra ingredient before saving (updates totals live)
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
                .heightIn(min = 48.dp)
                .springClickable(RoundedCornerShape(16.dp)) { showAddIngredient = !showAddIngredient }
                .testTag("ai_add_ingredient_toggle")
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = glass.mint, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = tr(R.string.ai_add_ingredient_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.mint
                )
            }
            Icon(
                imageVector = if (showAddIngredient) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = glass.textSecondary
            )
        }
        AnimatedVisibility(visible = showAddIngredient) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(color = glass.divider)
                OutlinedTextField(
                    value = newIngName,
                    onValueChange = { newIngName = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_add_ingredient_name"),
                    label = { Text(tr(R.string.manual_name_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = glass.mint,
                        unfocusedBorderColor = glass.border
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newIngGrams,
                        onValueChange = { newIngGrams = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5) },
                        modifier = Modifier.weight(1f),
                        label = { Text(tr(R.string.edit_entry_grams)) },
                        suffix = { Text("g", color = glass.textTertiary) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = glass.mint, unfocusedBorderColor = glass.border)
                    )
                    OutlinedTextField(
                        value = newIngKcal100,
                        onValueChange = { newIngKcal100 = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5) },
                        modifier = Modifier.weight(1f),
                        label = { Text("kcal / 100g") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = glass.mint, unfocusedBorderColor = glass.border)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = newIngProtein100,
                        onValueChange = { newIngProtein100 = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5) },
                        modifier = Modifier.weight(1f),
                        label = { Text("${tr(R.string.macro_protein_short)}/100g") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = glass.mint, unfocusedBorderColor = glass.border)
                    )
                    OutlinedTextField(
                        value = newIngCarbs100,
                        onValueChange = { newIngCarbs100 = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5) },
                        modifier = Modifier.weight(1f),
                        label = { Text("${tr(R.string.macro_carbs_short)}/100g") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = glass.mint, unfocusedBorderColor = glass.border)
                    )
                    OutlinedTextField(
                        value = newIngFat100,
                        onValueChange = { newIngFat100 = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5) },
                        modifier = Modifier.weight(1f),
                        label = { Text("${tr(R.string.macro_fat_short)}/100g") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = glass.mint, unfocusedBorderColor = glass.border)
                    )
                }
                val canAddIng = newIngName.trim().isNotBlank() &&
                    (newIngGrams.replace(",", ".").toDoubleOrNull() ?: 0.0) > 0.0 &&
                    (newIngKcal100.replace(",", ".").toDoubleOrNull() ?: -1.0) >= 0.0
                Button(
                    onClick = {
                        onAddCustomItem(
                            newIngName.trim(),
                            newIngGrams.replace(",", ".").toDoubleOrNull() ?: 100.0,
                            newIngKcal100.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            newIngProtein100.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            newIngCarbs100.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            newIngFat100.replace(",", ".").toDoubleOrNull() ?: 0.0
                        )
                        newIngName = ""
                        newIngGrams = "100"
                        newIngKcal100 = ""
                        newIngProtein100 = ""
                        newIngCarbs100 = ""
                        newIngFat100 = ""
                        showAddIngredient = false
                    },
                    enabled = canAddIng,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ai_add_ingredient_confirm"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = glass.mintContainer,
                        contentColor = glass.mint
                    )
                ) {
                    Text(tr(R.string.add), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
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

    // Opt-in toggle: by default edits apply ONLY to this meal and never overwrite saved templates
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(glass.subtleFill)
            .border(0.75.dp, glass.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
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
            checked = updateSavedTemplates,
            onCheckedChange = { updateSavedTemplates = it },
            modifier = Modifier.testTag("ai_update_template_switch"),
            colors = SwitchDefaults.colors(
                checkedThumbColor = glass.onAccent,
                checkedTrackColor = glass.mint
            )
        )
    }

    if (result.items.size > 1) {
        Text(
            text = tr(R.string.ai_recents_relog_note),
            style = MaterialTheme.typography.labelSmall,
            color = glass.textTertiary
        )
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
            onClick = { onSave(updateSavedTemplates) },
            enabled = result.items.isNotEmpty() && !isSaving,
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
            val saveLabel = if (isSaving) {
                tr(R.string.review_saving)
            } else if (result.items.size == 1) {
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
    var showDetailEditor by remember(item.id) { mutableStateOf(false) }
    var nameField by remember(item.id, item.name) { mutableStateOf(item.name) }
    var kcal100Field by remember(item.id, item.kcalPer100g) { mutableStateOf(item.kcalPer100g.roundToInt().toString()) }
    var p100Field by remember(item.id, item.proteinPer100g) { mutableStateOf(item.proteinPer100g.roundToInt().toString()) }
    var c100Field by remember(item.id, item.carbsPer100g) { mutableStateOf(item.carbsPer100g.roundToInt().toString()) }
    var f100Field by remember(item.id, item.fatPer100g) { mutableStateOf(item.fatPer100g.roundToInt().toString()) }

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
                    when {
                        item.reusedSavedCorrection -> {
                            MacroPillChip(
                                label = tr(R.string.source_reused_own_value),
                                color = glass.protein,
                                containerColor = glass.proteinContainer
                            )
                        }
                        item.editedInSession -> {
                            MacroPillChip(
                                label = tr(R.string.source_edited_for_meal),
                                color = glass.carbs,
                                containerColor = glass.carbsContainer
                            )
                        }
                        else -> {
                            MacroPillChip(
                                label = tr(source.labelRes),
                                color = if (isTrusted) glass.mint else glass.textSecondary,
                                containerColor = if (isTrusted) glass.mintContainer else glass.surfaceElevated
                            )
                        }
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
            IconButton(
                onClick = { showDetailEditor = !showDetailEditor },
                modifier = Modifier
                    .size(44.dp)
                    .testTag("ai_item_edit_details_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = tr(R.string.edit),
                    tint = if (showDetailEditor) glass.mint else glass.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onRemove, modifier = Modifier.size(44.dp)) {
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
                    .size(48.dp)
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
                    val filtered = txt.filter { it.isDigit() || it == '.' || it == ',' }.take(6)
                    gramsField = filtered
                    PortionCalculator.parseDecimal(filtered)?.takeIf { it > 0.0 }?.let { g ->
                        onUpdate(item.copy(portionGrams = g))
                    }
                },
                modifier = Modifier.width(104.dp),
                suffix = { Text("g", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary) },
                singleLine = true,
                textStyle = MaterialTheme.typography.labelLarge.copy(color = glass.textPrimary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = glass.mint,
                    unfocusedBorderColor = glass.border
                )
            )

            Box(
                modifier = Modifier
                    .size(48.dp)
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

        AnimatedVisibility(visible = showDetailEditor) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(color = glass.divider)
                OutlinedTextField(
                    value = nameField,
                    onValueChange = { txt ->
                        nameField = txt
                        if (txt.trim().isNotBlank()) {
                            onUpdate(item.copy(name = txt.trim()))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr(R.string.edit_entry_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = glass.mint, unfocusedBorderColor = glass.border)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = kcal100Field,
                        onValueChange = { txt ->
                            val clean = txt.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5)
                            kcal100Field = clean
                            clean.replace(",", ".").toDoubleOrNull()?.takeIf { it >= 0.0 }?.let { v ->
                                onUpdate(item.copy(kcalPer100g = v))
                            }
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text("kcal/100g", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = glass.mint, unfocusedBorderColor = glass.border)
                    )
                    OutlinedTextField(
                        value = p100Field,
                        onValueChange = { txt ->
                            val clean = txt.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5)
                            p100Field = clean
                            clean.replace(",", ".").toDoubleOrNull()?.takeIf { it >= 0.0 }?.let { v ->
                                onUpdate(item.copy(proteinPer100g = v))
                            }
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text("$pShort/100g", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = glass.mint, unfocusedBorderColor = glass.border)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = c100Field,
                        onValueChange = { txt ->
                            val clean = txt.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5)
                            c100Field = clean
                            clean.replace(",", ".").toDoubleOrNull()?.takeIf { it >= 0.0 }?.let { v ->
                                onUpdate(item.copy(carbsPer100g = v))
                            }
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text("$cShort/100g", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = glass.mint, unfocusedBorderColor = glass.border)
                    )
                    OutlinedTextField(
                        value = f100Field,
                        onValueChange = { txt ->
                            val clean = txt.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5)
                            f100Field = clean
                            clean.replace(",", ".").toDoubleOrNull()?.takeIf { it >= 0.0 }?.let { v ->
                                onUpdate(item.copy(fatPer100g = v))
                            }
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text("$fShort/100g", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = glass.mint, unfocusedBorderColor = glass.border)
                    )
                }
            }
        }
    }
}

private fun createTempPhotoUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
    val file = File(dir, "meal_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
