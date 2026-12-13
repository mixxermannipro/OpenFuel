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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.FavoriteFoodEntity
import com.example.data.model.FoodSource
import com.example.data.model.MealType
import com.example.data.model.SearchProduct
import com.example.data.repository.BarcodeLookupOutcome
import com.example.data.repository.NutritionRepository
import com.example.data.repository.RemoteSearchStatus
import com.example.domain.EntryBasis
import com.example.domain.EntryUnit
import com.example.domain.PortionCalculationRequest
import com.example.domain.PortionCalculationResult
import com.example.domain.PortionCalculator
import com.example.domain.PortionValidationError
import com.example.ui.components.LiquidGlassSheet
import com.example.ui.components.MacroPillChip
import com.example.ui.components.springClickable
import com.example.ui.i18n.LocalAppFormatting
import com.example.ui.i18n.tr
import com.example.ui.theme.LocalGlassTokens
import kotlin.math.roundToInt

enum class AddFoodMode {
    MENU, PHOTO, WRITE, SEARCH_BARCODE, MANUAL
}

@Composable
fun AddFoodChooserSheet(
    visible: Boolean,
    selectedMeal: MealType,
    favorites: List<FavoriteFoodEntity> = emptyList(),
    recents: List<FavoriteFoodEntity> = emptyList(),
    isSaving: Boolean = false,
    onSelectMeal: (MealType) -> Unit,
    onQuickLogFavorite: (FavoriteFoodEntity, MealType, () -> Unit) -> Unit = { _, _, _ -> },
    onReviewFavorite: (FavoriteFoodEntity) -> Unit = {},
    onOpenBarcodeDirect: () -> Unit = {},
    onChooseMode: (AddFoodMode) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val quickItems = remember(favorites, recents) {
        (favorites + recents).distinctBy { it.id }.take(6)
    }

    LiquidGlassSheet(
        visible = visible,
        title = tr(R.string.add_food_title),
        subtitle = tr(R.string.add_food_subtitle),
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MealSelectorRow(selectedMeal = selectedMeal, onSelect = onSelectMeal)

            // 1. Recents & Favorites FIRST (0 AI calls, <= 2 taps to repeat same portion)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr(R.string.quick_log_recents_favs),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary
                )
                if (quickItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.subtleFill)
                            .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = tr(R.string.recents_empty_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        quickItems.forEach { item ->
                            val factor = item.defaultGrams / 100.0
                            val kcal = PortionCalculator.displayKcal(item.kcalPer100g * factor)
                            val source = FoodSource.fromKey(item.source)
                            val isTrusted = source == FoodSource.PERSONAL || source == FoodSource.LOCAL_DB || source == FoodSource.LABEL
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .springClickable(RoundedCornerShape(16.dp)) {
                                        onReviewFavorite(item)
                                    }
                                    .background(glass.subtleFill)
                                    .border(0.75.dp, glass.border, RoundedCornerShape(16.dp))
                                    .testTag("quick_recent_item_${item.id}")
                                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (item.isFavorite) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = tr(R.string.favorites),
                                        tint = glass.carbs,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = glass.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${formatEditableDouble(item.defaultGrams)} ${item.unitSymbol} · ${fmt.formatInt(kcal)} kcal",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glass.textSecondary
                                        )
                                        MacroPillChip(
                                            label = tr(source.labelRes),
                                            color = if (isTrusted) glass.mint else glass.textSecondary,
                                            containerColor = if (isTrusted) glass.mintContainer else glass.surfaceElevated
                                        )
                                    }
                                }
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .springClickable(CircleShape) {
                                            if (!isSaving) {
                                                onQuickLogFavorite(item, selectedMeal) {
                                                    onDismiss()
                                                }
                                            }
                                        }
                                        .background(if (isSaving) glass.surfaceElevated else glass.mintContainer)
                                        .border(0.75.dp, glass.mint.copy(alpha = 0.4f), CircleShape)
                                        .testTag("quick_log_plus_${item.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = tr(R.string.quick_log_same_portion),
                                        tint = if (isSaving) glass.textTertiary else glass.mint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = glass.divider)

            // 2. Explicit entry modes — ZERO camera or network start until user taps
            Text(
                text = tr(R.string.quick_log_ways),
                style = MaterialTheme.typography.labelMedium,
                color = glass.textSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AddActionTile(
                    icon = Icons.Rounded.Search,
                    title = tr(R.string.search_tab),
                    subtitle = tr(R.string.mode_search_sub),
                    accent = glass.carbs,
                    container = glass.carbsContainer,
                    testTag = "add_option_search",
                    onClick = { onChooseMode(AddFoodMode.SEARCH_BARCODE) },
                    modifier = Modifier.weight(1f)
                )
                AddActionTile(
                    icon = Icons.Rounded.QrCodeScanner,
                    title = tr(R.string.quick_log_barcode),
                    subtitle = tr(R.string.scan_barcode),
                    accent = glass.mint,
                    container = glass.mintContainer,
                    testTag = "add_option_barcode",
                    onClick = onOpenBarcodeDirect,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AddActionTile(
                    icon = Icons.Rounded.CameraAlt,
                    title = tr(R.string.mode_photo),
                    subtitle = tr(R.string.mode_photo_sub),
                    accent = glass.mint,
                    container = glass.mintContainer,
                    testTag = "add_option_photo",
                    onClick = { onChooseMode(AddFoodMode.PHOTO) },
                    modifier = Modifier.weight(1f)
                )
                AddActionTile(
                    icon = Icons.Rounded.EditNote,
                    title = tr(R.string.mode_write),
                    subtitle = tr(R.string.mode_write_sub),
                    accent = glass.protein,
                    container = glass.proteinContainer,
                    testTag = "add_option_write",
                    onClick = { onChooseMode(AddFoodMode.WRITE) },
                    modifier = Modifier.weight(1f)
                )
            }

            AddActionTile(
                icon = Icons.Rounded.Edit,
                title = tr(R.string.mode_manual),
                subtitle = tr(R.string.mode_manual_sub),
                accent = glass.fat,
                container = glass.fatContainer,
                testTag = "add_option_manual",
                onClick = { onChooseMode(AddFoodMode.MANUAL) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AddActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    container: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .heightIn(min = 56.dp)
            .springClickable(shape, onClick = onClick)
            .background(glass.subtleFill)
            .border(0.75.dp, glass.border, shape)
            .testTag(testTag)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(container),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MealSelectorRow(
    selectedMeal: MealType,
    onSelect: (MealType) -> Unit
) {
    val glass = LocalGlassTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        MealType.entries.forEach { meal ->
            val sel = meal == selectedMeal
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .springClickable(RoundedCornerShape(12.dp)) { onSelect(meal) }
                    .background(if (sel) glass.mintContainer else glass.subtleFill)
                    .border(
                        0.75.dp,
                        if (sel) glass.mint.copy(alpha = 0.45f) else glass.border,
                        RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = mealLabelLocalized(meal),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (sel) glass.mint else glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ReviewDateSelectorRow(
    selectedDate: String,
    onChangeDate: (String) -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val todayIso = NutritionRepository.todayIso()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(glass.subtleFill)
            .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(
            onClick = { onChangeDate(NutritionRepository.offsetDate(selectedDate, -1)) },
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = tr(R.string.prev_day),
                tint = glass.textPrimary
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (selectedDate == todayIso) tr(R.string.today) else fmt.formatDate(selectedDate),
                style = MaterialTheme.typography.titleSmall,
                color = glass.textPrimary
            )
            if (selectedDate != todayIso) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .springClickable(RoundedCornerShape(10.dp)) { onChangeDate(todayIso) }
                        .background(glass.mintContainer)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(tr(R.string.today), style = MaterialTheme.typography.labelSmall, color = glass.mint)
                }
            }
        }
        IconButton(
            onClick = {
                val next = NutritionRepository.offsetDate(selectedDate, 1)
                if (next <= todayIso) onChangeDate(next)
            },
            enabled = selectedDate < todayIso,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = tr(R.string.next_day),
                tint = if (selectedDate < todayIso) glass.textPrimary else glass.textTertiary
            )
        }
    }
}

@Composable
fun SearchBarcodeSheet(
    visible: Boolean,
    selectedMeal: MealType,
    selectedDate: String = NutritionRepository.todayIso(),
    query: String,
    results: List<SearchProduct>,
    favorites: List<FavoriteFoodEntity>,
    recents: List<FavoriteFoodEntity>,
    localProductCount: Int,
    isSearching: Boolean,
    isOnline: Boolean,
    isSaving: Boolean = false,
    searchRemoteStatus: RemoteSearchStatus = RemoteSearchStatus.IDLE,
    barcodeOutcome: BarcodeLookupOutcome? = null,
    scannedProduct: SearchProduct?,
    initialPickedProduct: SearchProduct? = null,
    lastBarcodeNotFound: String?,
    onSelectMeal: (MealType) -> Unit,
    onQueryChange: (String) -> Unit,
    onLookupBarcode: (String) -> Unit,
    onOpenCameraScanner: () -> Unit,
    onOpenLabelScanner: (barcode: String?) -> Unit,
    onClearScanned: () -> Unit,
    onClearInitialPickedProduct: () -> Unit = {},
    onClearBarcodeNotFound: () -> Unit,
    onAddProduct: (SearchProduct, MealType, Double, Boolean, String, () -> Unit) -> Unit,
    onAddFavorite: (FavoriteFoodEntity, MealType, Double, String, () -> Unit) -> Unit,
    onToggleFavorite: (FavoriteFoodEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val pShort = tr(R.string.macro_protein_short)
    val cShort = tr(R.string.macro_carbs_short)
    val fShort = tr(R.string.macro_fat_short)

    var activeTab by remember { mutableIntStateOf(0) }
    var pickedProduct by remember { mutableStateOf<SearchProduct?>(null) }
    var amountText by remember { mutableStateOf("100") }
    var selectedUnit by remember { mutableStateOf(EntryUnit.GRAMS) }
    var gramsPerPieceText by remember { mutableStateOf("") }
    var targetDate by remember(visible, selectedDate) { mutableStateOf(selectedDate) }
    var saveAsFav by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    fun openProductInReview(prod: SearchProduct) {
        pickedProduct = prod
        amountText = formatEditableDouble(prod.defaultGrams)
        selectedUnit = EntryUnit.fromBaseSymbol(prod.unitSymbol)
        gramsPerPieceText = prod.gramsPerPiece?.let { formatEditableDouble(it) } ?: ""
        targetDate = selectedDate
        saveAsFav = false
    }

    LaunchedEffect(scannedProduct) {
        if (scannedProduct != null) {
            openProductInReview(scannedProduct)
            onClearScanned()
        }
    }

    LaunchedEffect(visible, initialPickedProduct) {
        if (visible && initialPickedProduct != null) {
            openProductInReview(initialPickedProduct)
            onClearInitialPickedProduct()
        }
    }

    val isReviewDirty = pickedProduct != null && (
        amountText != formatEditableDouble(pickedProduct!!.defaultGrams) ||
            selectedUnit != EntryUnit.fromBaseSymbol(pickedProduct!!.unitSymbol) ||
            targetDate != selectedDate ||
            saveAsFav
        )

    fun attemptDismiss() {
        if (isReviewDirty) {
            showDiscardConfirm = true
        } else {
            pickedProduct = null
            onClearBarcodeNotFound()
            onDismiss()
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text(tr(R.string.review_discard_title)) },
            text = { Text(tr(R.string.review_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        pickedProduct = null
                        onClearBarcodeNotFound()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("discard_draft_confirm")
                ) {
                    Text(tr(R.string.review_discard_confirm), color = glass.warning)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDiscardConfirm = false },
                    modifier = Modifier.testTag("discard_draft_keep")
                ) {
                    Text(tr(R.string.review_continue_editing), color = glass.mint)
                }
            }
        )
    }

    LiquidGlassSheet(
        visible = visible,
        title = if (pickedProduct != null) pickedProduct!!.name else tr(R.string.mode_search),
        subtitle = if (pickedProduct != null) {
            listOfNotNull(
                pickedProduct!!.brand.takeIf { it.isNotBlank() },
                tr(pickedProduct!!.source.labelRes)
            ).joinToString(" · ")
        } else {
            tr(R.string.search_empty_local_hint, localProductCount)
        },
        onDismiss = { attemptDismiss() }
    ) {
        val chosen = pickedProduct
        if (chosen != null) {
            val baseUnit = chosen.unitSymbol
            val calcResult = PortionCalculator.calculate(
                PortionCalculationRequest(
                    name = chosen.name,
                    basis = EntryBasis.PER_100,
                    amount = PortionCalculator.parseDecimal(amountText),
                    unit = selectedUnit,
                    productBaseUnit = baseUnit,
                    amountPerPieceInBaseUnit = PortionCalculator.parseDecimal(gramsPerPieceText),
                    caloriesInput = chosen.kcalPer100g,
                    proteinInput = if (chosen.proteinUnknown) null else chosen.proteinPer100g,
                    carbsInput = if (chosen.carbsUnknown) null else chosen.carbsPer100g,
                    fatInput = if (chosen.fatUnknown) null else chosen.fatPer100g
                )
            )
            val validComputed = (calcResult as? PortionCalculationResult.Valid)?.computed
            val invalidErrors = (calcResult as? PortionCalculationResult.Invalid)?.errors.orEmpty()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MealSelectorRow(selectedMeal = selectedMeal, onSelect = onSelectMeal)
                ReviewDateSelectorRow(selectedDate = targetDate, onChangeDate = { targetDate = it })

                // Unit switcher: strict g vs ml separation + piece requires explicit conversion
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        EntryUnit.GRAMS to tr(R.string.review_unit_g),
                        EntryUnit.MILLILITERS to tr(R.string.review_unit_ml),
                        EntryUnit.PIECE to tr(R.string.review_unit_piece)
                    ).forEach { (unitOption, label) ->
                        val active = selectedUnit == unitOption
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .springClickable(RoundedCornerShape(12.dp)) {
                                    selectedUnit = unitOption
                                    if (unitOption == EntryUnit.PIECE && amountText == formatEditableDouble(chosen.defaultGrams)) {
                                        amountText = "1"
                                    }
                                }
                                .background(if (active) glass.mintContainer else glass.subtleFill)
                                .border(
                                    0.75.dp,
                                    if (active) glass.mint.copy(alpha = 0.45f) else glass.border,
                                    RoundedCornerShape(12.dp)
                                )
                                .testTag("review_unit_${unitOption.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) glass.mint else glass.textSecondary
                            )
                        }
                    }
                }

                if (selectedUnit == EntryUnit.PIECE) {
                    OutlinedTextField(
                        value = gramsPerPieceText,
                        onValueChange = { gramsPerPieceText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(6) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("review_piece_conversion_input"),
                        label = { Text(tr(R.string.review_piece_weight_label)) },
                        suffix = { Text(baseUnit, color = glass.textSecondary) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = glass.mint,
                            unfocusedBorderColor = glass.border
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(6) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("portion_grams_input"),
                        label = { Text(tr(R.string.portion_grams)) },
                        suffix = { Text(selectedUnit.symbol, color = glass.textSecondary) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = glass.mint,
                            unfocusedBorderColor = glass.border
                        )
                    )
                    if (selectedUnit != EntryUnit.PIECE) {
                        listOf(chosen.defaultGrams.roundToInt(), 100, 200).distinct().forEach { preset ->
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .springClickable(RoundedCornerShape(14.dp)) { amountText = preset.toString() }
                                    .background(glass.subtleFill)
                                    .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${preset}${baseUnit}", style = MaterialTheme.typography.labelMedium, color = glass.textPrimary)
                            }
                        }
                    }
                }

                if (invalidErrors.isNotEmpty()) {
                    val errText = when {
                        PortionValidationError.UNIT_MISMATCH_G_ML in invalidErrors -> tr(R.string.review_unit_mismatch_error)
                        PortionValidationError.MISSING_PIECE_CONVERSION in invalidErrors -> tr(R.string.review_piece_weight_required)
                        else -> tr(R.string.label_err_negative)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(glass.warningContainer)
                            .border(0.75.dp, glass.warning.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        Text(errText, style = MaterialTheme.typography.bodySmall, color = glass.warning)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(glass.subtleFill)
                        .border(0.75.dp, glass.border, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isTrustedSource = chosen.source == FoodSource.PERSONAL || chosen.source == FoodSource.LOCAL_DB || chosen.source == FoodSource.LABEL
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = tr(R.string.review_basis_portion),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.textTertiary
                            )
                            Text(
                                text = validComputed?.let { "${fmt.formatInt(PortionCalculator.displayKcal(it.portionCalories))} kcal" } ?: "– kcal",
                                style = MaterialTheme.typography.headlineMedium,
                                color = glass.mint
                            )
                        }
                        MacroPillChip(
                            label = tr(chosen.source.labelRes),
                            color = if (isTrustedSource) glass.mint else glass.textSecondary,
                            containerColor = if (isTrustedSource) glass.mintContainer else glass.surfaceElevated
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MacroPillChip(
                            "$pShort ${PortionCalculator.displayMacroGrams(validComputed?.portionProtein)}",
                            glass.protein,
                            glass.proteinContainer
                        )
                        MacroPillChip(
                            "$cShort ${PortionCalculator.displayMacroGrams(validComputed?.portionCarbs)}",
                            glass.carbs,
                            glass.carbsContainer
                        )
                        MacroPillChip(
                            "$fShort ${PortionCalculator.displayMacroGrams(validComputed?.portionFat)}",
                            glass.fat,
                            glass.fatContainer
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${tr(R.string.review_basis_per_100)}: ${chosen.kcalPer100g.roundToInt()} kcal / 100 $baseUnit",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary
                        )
                        if (chosen.source == FoodSource.PERSONAL && !chosen.barcode.isNullOrBlank()) {
                            Text(
                                text = tr(R.string.edit),
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.mint,
                                modifier = Modifier
                                    .springClickable(RoundedCornerShape(8.dp)) {
                                        val code = chosen.barcode
                                        pickedProduct = null
                                        onOpenLabelScanner(code)
                                    }
                                    .testTag("edit_personal_product_btn")
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = saveAsFav,
                        onCheckedChange = { saveAsFav = it },
                        colors = CheckboxDefaults.colors(checkedColor = glass.mint)
                    )
                    Text(tr(R.string.save_as_favorite), style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.36f)
                            .height(48.dp)
                            .springClickable(RoundedCornerShape(16.dp)) { pickedProduct = null }
                            .background(glass.subtleFill)
                            .border(0.75.dp, glass.border, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(tr(R.string.back), style = MaterialTheme.typography.labelLarge, color = glass.textSecondary)
                    }
                    Button(
                        onClick = {
                            val computed = validComputed ?: return@Button
                            onAddProduct(
                                chosen.copy(
                                    unitSymbol = computed.baseUnitSymbol,
                                    gramsPerPiece = computed.gramsPerPieceUsed ?: chosen.gramsPerPiece
                                ),
                                selectedMeal,
                                computed.resolvedBaseAmount,
                                saveAsFav,
                                targetDate
                            ) {
                                pickedProduct = null
                                onDismiss()
                            }
                        },
                        enabled = validComputed != null && !isSaving,
                        modifier = Modifier
                            .weight(0.64f)
                            .height(48.dp)
                            .testTag("confirm_product_add"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.mint,
                            contentColor = glass.onAccent
                        )
                    ) {
                        Text(
                            text = if (isSaving) tr(R.string.review_saving) else tr(R.string.add_to_meal, mealLabelLocalized(selectedMeal)),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Honest network & offline transparency strip (never claim external lookups are offline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(glass.subtleFill)
                        .border(0.75.dp, glass.border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isOnline) {
                        Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = glass.textSecondary, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = if (isOnline) tr(R.string.barcode_external_lookup_notice) else tr(R.string.offline_banner),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }

                // Distinct Barcode Outcome Banner: Offline vs Network Error vs Not Found
                val outcome = barcodeOutcome
                if (outcome is BarcodeLookupOutcome.Offline || outcome is BarcodeLookupOutcome.NetworkError || outcome is BarcodeLookupOutcome.NotFound || lastBarcodeNotFound != null) {
                    val code = when (outcome) {
                        is BarcodeLookupOutcome.Offline -> outcome.barcode
                        is BarcodeLookupOutcome.NetworkError -> outcome.barcode
                        is BarcodeLookupOutcome.NotFound -> outcome.barcode
                        else -> lastBarcodeNotFound.orEmpty()
                    }
                    val isOfflineOutcome = outcome is BarcodeLookupOutcome.Offline
                    val isErrorOutcome = outcome is BarcodeLookupOutcome.NetworkError
                    val cardBg = if (isErrorOutcome || isOfflineOutcome) glass.warningContainer else glass.mintContainer
                    val cardAccent = if (isErrorOutcome || isOfflineOutcome) glass.warning else glass.mint
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(0.75.dp, cardAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    isOfflineOutcome -> tr(R.string.barcode_offline_title, code)
                                    isErrorOutcome -> tr(R.string.barcode_error_title, code)
                                    else -> tr(R.string.barcode_not_found_title, code)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (!isOfflineOutcome && !isErrorOutcome) {
                                MacroPillChip(tr(R.string.most_accurate_badge), glass.mint, glass.surfaceElevated)
                            }
                        }
                        Text(
                            text = when {
                                isOfflineOutcome -> tr(R.string.barcode_offline_sub)
                                isErrorOutcome -> tr(R.string.barcode_error_sub)
                                isOnline -> tr(R.string.barcode_not_found_sub_online)
                                else -> tr(R.string.barcode_not_found_sub_offline)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isErrorOutcome) {
                                Box(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .springClickable(RoundedCornerShape(14.dp)) { onLookupBarcode(code) }
                                        .background(glass.surfaceElevated)
                                        .border(0.75.dp, glass.warning.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                        .testTag("barcode_retry_lookup")
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = glass.warning, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(tr(R.string.retry), style = MaterialTheme.typography.labelMedium, color = glass.warning)
                                    }
                                }
                            }
                            Button(
                                onClick = {
                                    onClearBarcodeNotFound()
                                    onOpenLabelScanner(code)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("barcode_not_found_scan_label"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = glass.mint,
                                    contentColor = glass.onAccent
                                )
                            ) {
                                Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isOnline && !isOfflineOutcome) tr(R.string.scan_label_or_manual) else tr(R.string.create_personal_product_manual),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Favorites & Recents directly at the TOP for 1-tap logging
                val topQuickList = remember(favorites, recents) {
                    (favorites + recents).distinctBy { it.id }.take(8)
                }
                if (topQuickList.isNotEmpty() && query.isBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = "${tr(R.string.favorites)} & ${tr(R.string.recents)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(topQuickList, key = { "quick_${it.id}" }) { item ->
                                val k = (item.kcalPer100g * item.defaultGrams / 100.0).roundToInt()
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .springClickable(RoundedCornerShape(14.dp)) {
                                            if (!isSaving) {
                                                onAddFavorite(item, selectedMeal, item.defaultGrams, targetDate) {
                                                    onDismiss()
                                                }
                                            }
                                        }
                                        .background(if (item.isFavorite) glass.mintContainer else glass.subtleFill)
                                        .border(
                                            0.75.dp,
                                            if (item.isFavorite) glass.mint.copy(alpha = 0.35f) else glass.border,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (item.isFavorite) {
                                        Icon(Icons.Rounded.Star, contentDescription = null, tint = glass.mint, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = "${item.name} · $k kcal",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.isFavorite) glass.mint else glass.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Search bar + Barcode scanner button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_search_input"),
                        placeholder = { Text(tr(R.string.search_placeholder), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = glass.textSecondary)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                val digits = query.trim()
                                if (digits.length >= 8 && digits.all { it.isDigit() }) {
                                    onLookupBarcode(digits)
                                }
                            }
                        ),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = glass.mint,
                            unfocusedBorderColor = glass.border,
                            cursorColor = glass.mint
                        )
                    )
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .springClickable(RoundedCornerShape(16.dp), onClick = onOpenCameraScanner)
                            .background(glass.carbsContainer)
                            .border(0.75.dp, glass.carbs.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            .testTag("open_camera_scanner"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = tr(R.string.scan_barcode),
                            tint = glass.carbs,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Distinct remote search status (Offline vs Network error)
                if (activeTab == 0 && query.trim().length >= 2 && (searchRemoteStatus == RemoteSearchStatus.OFFLINE || searchRemoteStatus == RemoteSearchStatus.NETWORK_ERROR)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(glass.warningContainer)
                            .border(0.75.dp, glass.warning.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = glass.warning, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (searchRemoteStatus == RemoteSearchStatus.OFFLINE) {
                                tr(R.string.search_remote_offline)
                            } else {
                                tr(R.string.search_remote_error)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.warning
                        )
                    }
                }

                // Direct Nutrition Label OCR shortcut ("Most accurate")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .springClickable(RoundedCornerShape(14.dp)) { onOpenLabelScanner(null) }
                        .background(glass.subtleFill)
                        .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                        .testTag("search_open_label_scanner")
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.DocumentScanner, contentDescription = null, tint = glass.mint, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = tr(R.string.scan_label_instead),
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    MacroPillChip(tr(R.string.most_accurate_badge), glass.mint, glass.mintContainer)
                }

                if (query.trim().length >= 8 && query.trim().all { it.isDigit() }) {
                    Button(
                        onClick = { onLookupBarcode(query.trim()) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.carbsContainer,
                            contentColor = glass.carbs
                        )
                    ) {
                        Text("${tr(R.string.scan_barcode)}: ${query.trim()}")
                    }
                }

                // Sub-tabs: Search | Favorites | Recents
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        tr(R.string.search_tab),
                        "${tr(R.string.favorites)} (${favorites.size})",
                        tr(R.string.recents)
                    ).forEachIndexed { idx, lbl ->
                        val sel = activeTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .springClickable(RoundedCornerShape(12.dp)) { activeTab = idx }
                                .background(if (sel) glass.lensFill else glass.subtleFill)
                                .border(0.75.dp, if (sel) glass.topHighlight else glass.border, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sel) glass.textPrimary else glass.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (isSearching && activeTab == 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = glass.mint)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 290.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (activeTab) {
                        0 -> {
                            if (results.isEmpty() && !isSearching) {
                                item { EmptyListHint(tr(R.string.search_no_results)) }
                            } else {
                                items(results, key = { it.id }) { prod ->
                                    ProductResultRow(
                                        product = prod,
                                        onClick = { openProductInReview(prod) }
                                    )
                                }
                            }
                        }

                        1 -> {
                            if (favorites.isEmpty()) {
                                item { EmptyListHint(tr(R.string.favorites_empty_hint)) }
                            } else {
                                items(favorites, key = { it.id }) { fav ->
                                    FavoriteItemRow(
                                        fav = fav,
                                        onToggleFav = { onToggleFavorite(fav) },
                                        onQuickAdd = {
                                            if (!isSaving) {
                                                onAddFavorite(fav, selectedMeal, fav.defaultGrams, targetDate) {
                                                    onDismiss()
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        2 -> {
                            if (recents.isEmpty()) {
                                item { EmptyListHint(tr(R.string.recents_empty_hint)) }
                            } else {
                                items(recents, key = { it.id }) { rec ->
                                    FavoriteItemRow(
                                        fav = rec,
                                        onToggleFav = { onToggleFavorite(rec) },
                                        onQuickAdd = {
                                            if (!isSaving) {
                                                onAddFavorite(rec, selectedMeal, rec.defaultGrams, targetDate) {
                                                    onDismiss()
                                                }
                                            }
                                        }
                                    )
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
private fun ProductResultRow(
    product: SearchProduct,
    onClick: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val pShort = tr(R.string.macro_protein_short)
    val cShort = tr(R.string.macro_carbs_short)
    val fShort = tr(R.string.macro_fat_short)
    val isTrusted = product.source == FoodSource.PERSONAL || product.source == FoodSource.LOCAL_DB || product.source == FoodSource.LABEL
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .springClickable(RoundedCornerShape(16.dp), onClick = onClick)
            .background(glass.subtleFill)
            .border(0.75.dp, glass.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleSmall,
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (product.brand.isNotBlank()) "${product.brand} · ${product.portionLabel}" else product.portionLabel,
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                MacroPillChip(
                    label = tr(product.source.labelRes),
                    color = if (isTrusted) glass.mint else glass.textSecondary,
                    containerColor = if (isTrusted) glass.mintContainer else glass.surfaceElevated
                )
                MacroPillChip(
                    "$pShort ${if (product.proteinUnknown) "–" else "${product.proteinPer100g.roundToInt()}g"}",
                    glass.protein,
                    glass.proteinContainer
                )
                MacroPillChip(
                    "$cShort ${if (product.carbsUnknown) "–" else "${product.carbsPer100g.roundToInt()}g"}",
                    glass.carbs,
                    glass.carbsContainer
                )
                MacroPillChip(
                    "$fShort ${if (product.fatUnknown) "–" else "${product.fatPer100g.roundToInt()}g"}",
                    glass.fat,
                    glass.fatContainer
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${product.kcalPer100g.roundToInt()}",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
            Text("kcal/100${product.unitSymbol}", style = MaterialTheme.typography.labelSmall, color = glass.textTertiary)
        }
    }
}

@Composable
private fun FavoriteItemRow(
    fav: FavoriteFoodEntity,
    onToggleFav: () -> Unit,
    onQuickAdd: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val factor = fav.defaultGrams / 100.0
    val source = FoodSource.fromKey(fav.source)
    val isTrusted = source == FoodSource.PERSONAL || source == FoodSource.LOCAL_DB || source == FoodSource.LABEL
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .springClickable(RoundedCornerShape(16.dp), onClick = onQuickAdd)
            .background(glass.subtleFill)
            .border(0.75.dp, glass.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onToggleFav, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = if (fav.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = tr(R.string.favorites),
                tint = if (fav.isFavorite) glass.carbs else glass.textTertiary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = fav.name,
                style = MaterialTheme.typography.titleSmall,
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${formatEditableDouble(fav.defaultGrams)} ${fav.unitSymbol} · ${(fav.kcalPer100g * factor).roundToInt()} kcal",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary
                )
                MacroPillChip(
                    label = tr(source.labelRes),
                    color = if (isTrusted) glass.mint else glass.textSecondary,
                    containerColor = if (isTrusted) glass.mintContainer else glass.surfaceElevated
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(tr(R.string.add), style = MaterialTheme.typography.labelMedium, color = glass.mint)
    }
}

@Composable
private fun EmptyListHint(text: String) {
    val glass = LocalGlassTokens.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
    }
}

@Composable
fun ManualEntrySheet(
    visible: Boolean,
    selectedMeal: MealType,
    selectedDate: String = NutritionRepository.todayIso(),
    isSaving: Boolean = false,
    onSelectMeal: (MealType) -> Unit,
    onQuickAdd: (meal: MealType, kcal: Double, proteinG: Double?, label: String, date: String, onSaved: () -> Unit) -> Unit,
    onSave: (
        meal: MealType,
        name: String,
        grams: Double,
        kcal: Double,
        protein: Double,
        carbs: Double,
        fat: Double,
        fiber: Double?,
        sugar: Double?,
        salt: Double?,
        saveFav: Boolean,
        brand: String,
        unitSymbol: String,
        gramsPerPiece: Double?,
        proteinUnknown: Boolean,
        carbsUnknown: Boolean,
        fatUnknown: Boolean,
        date: String,
        onSaved: () -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val pShort = tr(R.string.macro_protein_short)
    val cShort = tr(R.string.macro_carbs_short)
    val fShort = tr(R.string.macro_fat_short)
    val quickDefaultLabel = tr(R.string.quick_entry)

    var quickKcal by remember(visible) { mutableStateOf("") }
    var quickProtein by remember(visible) { mutableStateOf("") }

    var name by remember(visible) { mutableStateOf("") }
    var brand by remember(visible) { mutableStateOf("") }
    var targetDate by remember(visible, selectedDate) { mutableStateOf(selectedDate) }
    var basis by remember(visible) { mutableStateOf(EntryBasis.FOR_PORTION) }
    var unit by remember(visible) { mutableStateOf(EntryUnit.GRAMS) }
    var amount by remember(visible) { mutableStateOf("100") }
    var gramsPerPiece by remember(visible) { mutableStateOf("") }
    var kcal by remember(visible) { mutableStateOf("") }
    var protein by remember(visible) { mutableStateOf("") }
    var carbs by remember(visible) { mutableStateOf("") }
    var fat by remember(visible) { mutableStateOf("") }
    var fiber by remember(visible) { mutableStateOf("") }
    var sugar by remember(visible) { mutableStateOf("") }
    var salt by remember(visible) { mutableStateOf("") }
    var saveFav by remember(visible) { mutableStateOf(false) }
    var showDiscardConfirm by remember(visible) { mutableStateOf(false) }

    val quickKcalVal = PortionCalculator.parseDecimal(quickKcal)?.takeIf { it > 0.0 }
    val canQuick = quickKcalVal != null && !isSaving

    val calcResult = PortionCalculator.calculate(
        PortionCalculationRequest(
            name = name,
            basis = basis,
            amount = PortionCalculator.parseDecimal(amount),
            unit = unit,
            productBaseUnit = null,
            amountPerPieceInBaseUnit = PortionCalculator.parseDecimal(gramsPerPiece),
            caloriesInput = PortionCalculator.parseDecimal(kcal),
            proteinInput = PortionCalculator.parseDecimal(protein),
            carbsInput = PortionCalculator.parseDecimal(carbs),
            fatInput = PortionCalculator.parseDecimal(fat),
            fiberInput = PortionCalculator.parseDecimal(fiber),
            sugarInput = PortionCalculator.parseDecimal(sugar),
            saltInput = PortionCalculator.parseDecimal(salt)
        )
    )
    val validComputed = (calcResult as? PortionCalculationResult.Valid)?.computed
    val invalidErrors = (calcResult as? PortionCalculationResult.Invalid)?.errors.orEmpty()

    val isDirty = quickKcal.isNotBlank() || name.isNotBlank() || kcal.isNotBlank() ||
        protein.isNotBlank() || carbs.isNotBlank() || fat.isNotBlank()

    fun attemptDismiss() {
        if (isDirty) showDiscardConfirm = true else onDismiss()
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text(tr(R.string.review_discard_title)) },
            text = { Text(tr(R.string.review_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onDismiss()
                    },
                    modifier = Modifier.testTag("manual_discard_confirm")
                ) {
                    Text(tr(R.string.review_discard_confirm), color = glass.warning)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDiscardConfirm = false },
                    modifier = Modifier.testTag("manual_discard_keep")
                ) {
                    Text(tr(R.string.review_continue_editing), color = glass.mint)
                }
            }
        )
    }

    LiquidGlassSheet(
        visible = visible,
        title = tr(R.string.mode_manual),
        subtitle = tr(R.string.mode_manual_sub),
        onDismiss = { attemptDismiss() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MealSelectorRow(selectedMeal = selectedMeal, onSelect = onSelectMeal)
            ReviewDateSelectorRow(selectedDate = targetDate, onChangeDate = { targetDate = it })

            // 1-Tap Quick Calorie Entry without AI (blank protein stays unknown/null)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(glass.mintContainer)
                    .border(0.75.dp, glass.mint.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = glass.mint, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Column {
                        Text(tr(R.string.quick_entry), style = MaterialTheme.typography.titleSmall, color = glass.mint)
                        Text(tr(R.string.quick_entry_sub), style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactNumInput("kcal", quickKcal, { quickKcal = it }, "kcal", Modifier.weight(1f).testTag("quick_kcal_input"))
                    CompactNumInput(tr(R.string.macro_protein), quickProtein, { quickProtein = it }, "g", Modifier.weight(1f))
                    Button(
                        onClick = {
                            val k = quickKcalVal ?: return@Button
                            val p = PortionCalculator.parseDecimal(quickProtein)?.takeIf { it >= 0.0 }
                            onQuickAdd(selectedMeal, k, p, quickDefaultLabel, targetDate) {
                                onDismiss()
                            }
                        },
                        enabled = canQuick,
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("quick_add_submit"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.mint,
                            contentColor = glass.onAccent
                        )
                    ) {
                        Text("+", style = MaterialTheme.typography.titleLarge)
                    }
                }
            }

            HorizontalDivider(color = glass.divider)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("manual_name_input"),
                    label = { Text(tr(R.string.manual_name_label)) },
                    placeholder = { Text(tr(R.string.manual_name_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = glass.mint,
                        unfocusedBorderColor = glass.border
                    )
                )
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("manual_brand_input"),
                    label = { Text(tr(R.string.label_brand_optional), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = glass.mint,
                        unfocusedBorderColor = glass.border
                    )
                )
            }

            // Explicit basis toggle: "Pro 100 g/ml" vs "Für meine Portion"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    EntryBasis.FOR_PORTION to tr(R.string.review_basis_portion),
                    EntryBasis.PER_100 to tr(R.string.review_basis_per_100)
                ).forEach { (bOption, label) ->
                    val active = basis == bOption
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .springClickable(RoundedCornerShape(12.dp)) { basis = bOption }
                            .background(if (active) glass.mintContainer else glass.subtleFill)
                            .border(0.75.dp, if (active) glass.mint.copy(alpha = 0.45f) else glass.border, RoundedCornerShape(12.dp))
                            .testTag("manual_basis_${bOption.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) glass.mint else glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Unit selector: g | ml | Stück
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    EntryUnit.GRAMS to tr(R.string.review_unit_g),
                    EntryUnit.MILLILITERS to tr(R.string.review_unit_ml),
                    EntryUnit.PIECE to tr(R.string.review_unit_piece)
                ).forEach { (uOption, label) ->
                    val active = unit == uOption
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .springClickable(RoundedCornerShape(12.dp)) {
                                unit = uOption
                                if (uOption == EntryUnit.PIECE && amount == "100") amount = "1"
                            }
                            .background(if (active) glass.mintContainer else glass.subtleFill)
                            .border(0.75.dp, if (active) glass.mint.copy(alpha = 0.45f) else glass.border, RoundedCornerShape(12.dp))
                            .testTag("manual_unit_${uOption.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) glass.mint else glass.textSecondary)
                    }
                }
            }

            if (unit == EntryUnit.PIECE) {
                OutlinedTextField(
                    value = gramsPerPiece,
                    onValueChange = { gramsPerPiece = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(6) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_piece_weight_input"),
                    label = { Text(tr(R.string.review_piece_weight_label)) },
                    suffix = { Text("g", color = glass.textSecondary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = glass.mint,
                        unfocusedBorderColor = glass.border
                    )
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactNumInput(
                    label = if (basis == EntryBasis.PER_100) "kcal / 100" else tr(R.string.manual_calories_label),
                    value = kcal,
                    onChange = { kcal = it },
                    suffix = "kcal",
                    modifier = Modifier.weight(1f).testTag("manual_kcal_input")
                )
                CompactNumInput(
                    label = tr(R.string.portion_grams),
                    value = amount,
                    onChange = { amount = it },
                    suffix = unit.symbol,
                    modifier = Modifier.weight(1f).testTag("manual_amount_input")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactNumInput(tr(R.string.macro_protein), protein, { protein = it }, "g", Modifier.weight(1f).testTag("manual_protein_input"))
                CompactNumInput(tr(R.string.macro_carbs_short), carbs, { carbs = it }, "g", Modifier.weight(1f).testTag("manual_carbs_input"))
                CompactNumInput(tr(R.string.macro_fat), fat, { fat = it }, "g", Modifier.weight(1f).testTag("manual_fat_input"))
            }

            Text(
                text = tr(R.string.review_unknown_hint),
                style = MaterialTheme.typography.labelSmall,
                color = glass.textTertiary
            )

            // Live portion preview when PER_100 basis is active and valid
            if (basis == EntryBasis.PER_100 && validComputed != null) {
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
                    Text(
                        text = "${tr(R.string.review_basis_portion)}: ${fmt.formatInt(PortionCalculator.displayKcal(validComputed.portionCalories))} kcal",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.mint
                    )
                    Text(
                        text = "$pShort ${PortionCalculator.displayMacroGrams(validComputed.portionProtein)} · $cShort ${PortionCalculator.displayMacroGrams(validComputed.portionCarbs)} · $fShort ${PortionCalculator.displayMacroGrams(validComputed.portionFat)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }
            }

            if (PortionValidationError.MISSING_PIECE_CONVERSION in invalidErrors) {
                Text(
                    text = tr(R.string.review_piece_weight_required),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.warning
                )
            }

            HorizontalDivider(color = glass.divider)

            Text(tr(R.string.optional), style = MaterialTheme.typography.labelSmall, color = glass.textTertiary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactNumInput(tr(R.string.fiber), fiber, { fiber = it }, "g", Modifier.weight(1f))
                CompactNumInput(tr(R.string.sugar), sugar, { sugar = it }, "g", Modifier.weight(1f))
                CompactNumInput(tr(R.string.salt), salt, { salt = it }, "g", Modifier.weight(1f))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = saveFav,
                    onCheckedChange = { saveFav = it },
                    colors = CheckboxDefaults.colors(checkedColor = glass.mint)
                )
                Text(tr(R.string.save_as_favorite), style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
            }

            Button(
                onClick = {
                    val computed = validComputed ?: return@Button
                    onSave(
                        selectedMeal,
                        computed.name,
                        computed.resolvedBaseAmount,
                        computed.portionCalories,
                        computed.portionProtein ?: 0.0,
                        computed.portionCarbs ?: 0.0,
                        computed.portionFat ?: 0.0,
                        computed.portionFiber,
                        computed.portionSugar,
                        computed.portionSalt,
                        saveFav,
                        brand.trim(),
                        computed.baseUnitSymbol,
                        computed.gramsPerPieceUsed,
                        computed.portionProtein == null,
                        computed.portionCarbs == null,
                        computed.portionFat == null,
                        targetDate
                    ) {
                        onDismiss()
                    }
                },
                enabled = validComputed != null && !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("manual_save_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = glass.mint,
                    contentColor = glass.onAccent
                )
            ) {
                Text(
                    text = if (isSaving) tr(R.string.review_saving) else tr(R.string.save),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun CompactNumInput(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    suffix: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(7)) },
        modifier = modifier,
        label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        placeholder = { Text("–", color = glass.textTertiary) },
        suffix = { Text(suffix, style = MaterialTheme.typography.labelSmall, color = glass.textTertiary) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = glass.mint,
            unfocusedBorderColor = glass.border
        )
    )
}
