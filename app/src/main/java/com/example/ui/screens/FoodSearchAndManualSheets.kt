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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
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
    onSelectMeal: (MealType) -> Unit,
    onChooseMode: (AddFoodMode) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassTokens.current

    LiquidGlassSheet(
        visible = visible,
        title = tr(R.string.add_food_title),
        subtitle = tr(R.string.add_food_subtitle),
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MealSelectorRow(selectedMeal = selectedMeal, onSelect = onSelectMeal)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AddActionTile(
                    icon = Icons.Rounded.QrCodeScanner,
                    title = tr(R.string.mode_search),
                    subtitle = tr(R.string.mode_search_sub),
                    accent = glass.carbs,
                    container = glass.carbsContainer,
                    testTag = "add_option_search",
                    onClick = { onChooseMode(AddFoodMode.SEARCH_BARCODE) },
                    modifier = Modifier.weight(1f)
                )
                AddActionTile(
                    icon = Icons.Rounded.Edit,
                    title = tr(R.string.mode_manual),
                    subtitle = tr(R.string.mode_manual_sub),
                    accent = glass.fat,
                    container = glass.fatContainer,
                    testTag = "add_option_manual",
                    onClick = { onChooseMode(AddFoodMode.MANUAL) },
                    modifier = Modifier.weight(1f)
                )
            }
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
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .springClickable(shape, onClick = onClick)
            .background(glass.subtleFill)
            .border(0.75.dp, glass.border, shape)
            .testTag(testTag)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(container),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(21.dp)
            )
        }
        Column {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, maxLines = 2)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary, maxLines = 2)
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
                    .height(44.dp)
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
fun SearchBarcodeSheet(
    visible: Boolean,
    selectedMeal: MealType,
    query: String,
    results: List<SearchProduct>,
    favorites: List<FavoriteFoodEntity>,
    recents: List<FavoriteFoodEntity>,
    localProductCount: Int,
    isSearching: Boolean,
    isOnline: Boolean,
    scannedProduct: SearchProduct?,
    lastBarcodeNotFound: String?,
    onSelectMeal: (MealType) -> Unit,
    onQueryChange: (String) -> Unit,
    onLookupBarcode: (String) -> Unit,
    onOpenCameraScanner: () -> Unit,
    onOpenLabelScanner: () -> Unit,
    onClearScanned: () -> Unit,
    onClearBarcodeNotFound: () -> Unit,
    onAddProduct: (SearchProduct, MealType, Double, Boolean) -> Unit,
    onAddFavorite: (FavoriteFoodEntity, MealType, Double) -> Unit,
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
    var gramsText by remember { mutableStateOf("100") }
    var saveAsFav by remember { mutableStateOf(false) }

    LaunchedEffect(scannedProduct) {
        if (scannedProduct != null) {
            pickedProduct = scannedProduct
            gramsText = scannedProduct.defaultGrams.roundToInt().toString()
            onClearScanned()
        }
    }

    LiquidGlassSheet(
        visible = visible,
        title = if (pickedProduct != null) pickedProduct!!.name else tr(R.string.mode_search),
        subtitle = if (pickedProduct != null) {
            "${pickedProduct!!.brand} · ${tr(pickedProduct!!.source.labelRes)}"
        } else {
            tr(R.string.search_empty_local_hint, localProductCount)
        },
        onDismiss = {
            pickedProduct = null
            onClearBarcodeNotFound()
            onDismiss()
        }
    ) {
        val chosen = pickedProduct
        if (chosen != null) {
            val grams = gramsText.replace(",", ".").toDoubleOrNull()?.coerceIn(1.0, 3000.0) ?: chosen.defaultGrams
            val factor = grams / 100.0
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MealSelectorRow(selectedMeal = selectedMeal, onSelect = onSelectMeal)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = gramsText,
                        onValueChange = { gramsText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(6) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("portion_grams_input"),
                        label = { Text(tr(R.string.portion_grams)) },
                        suffix = { Text("g", color = glass.textSecondary) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = glass.mint,
                            unfocusedBorderColor = glass.border
                        )
                    )
                    listOf(chosen.defaultGrams.roundToInt(), 100, 200).distinct().forEach { preset ->
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .springClickable(RoundedCornerShape(14.dp)) { gramsText = preset.toString() }
                                .background(glass.subtleFill)
                                .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${preset}g", style = MaterialTheme.typography.labelMedium, color = glass.textPrimary)
                        }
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${fmt.formatInt((chosen.kcalPer100g * factor).roundToInt())} kcal",
                            style = MaterialTheme.typography.headlineMedium,
                            color = glass.mint
                        )
                        MacroPillChip(
                            label = tr(chosen.source.labelRes),
                            color = if (chosen.source == FoodSource.LOCAL_DB) glass.mint else glass.textSecondary,
                            containerColor = if (chosen.source == FoodSource.LOCAL_DB) glass.mintContainer else glass.surfaceElevated
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MacroPillChip("$pShort ${(chosen.proteinPer100g * factor).roundToInt()} g", glass.protein, glass.proteinContainer)
                        MacroPillChip("$cShort ${(chosen.carbsPer100g * factor).roundToInt()} g", glass.carbs, glass.carbsContainer)
                        MacroPillChip("$fShort ${(chosen.fatPer100g * factor).roundToInt()} g", glass.fat, glass.fatContainer)
                    }
                    Text(
                        text = chosen.portionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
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
                            .weight(0.38f)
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
                            onAddProduct(chosen, selectedMeal, grams, saveAsFav)
                            pickedProduct = null
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(0.62f)
                            .height(48.dp)
                            .testTag("confirm_product_add"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.mint,
                            contentColor = glass.onAccent
                        )
                    ) {
                        Text(tr(R.string.add_to_meal, mealLabelLocalized(selectedMeal)), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!isOnline) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(glass.subtleFill)
                            .border(0.75.dp, glass.border, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = glass.textSecondary, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = tr(R.string.offline_banner),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary
                        )
                    }
                }

                // Prominent "Barcode not found -> Scan Nutrition Label (Most Accurate)" card
                if (lastBarcodeNotFound != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(glass.mintContainer)
                            .border(0.75.dp, glass.mint.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr(R.string.barcode_not_found_title, lastBarcodeNotFound),
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            MacroPillChip(tr(R.string.most_accurate_badge), glass.mint, glass.surfaceElevated)
                        }
                        Text(
                            text = tr(R.string.barcode_not_found_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        Button(
                            onClick = {
                                onClearBarcodeNotFound()
                                onOpenLabelScanner()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("barcode_not_found_scan_label"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = glass.mint,
                                contentColor = glass.onAccent
                            )
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(tr(R.string.scan_label_instead), style = MaterialTheme.typography.labelLarge)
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
                                        .heightIn(min = 40.dp)
                                        .springClickable(RoundedCornerShape(14.dp)) {
                                            onAddFavorite(item, selectedMeal, item.defaultGrams)
                                            onDismiss()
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

                // Direct Nutrition Label OCR shortcut ("Most accurate")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 42.dp)
                        .springClickable(RoundedCornerShape(14.dp), onClick = onOpenLabelScanner)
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
                        modifier = Modifier.fillMaxWidth().height(46.dp),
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
                                .height(40.dp)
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
                                        onClick = {
                                            pickedProduct = prod
                                            gramsText = prod.defaultGrams.roundToInt().toString()
                                        }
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
                                            onAddFavorite(fav, selectedMeal, fav.defaultGrams)
                                            onDismiss()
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
                                            onAddFavorite(rec, selectedMeal, rec.defaultGrams)
                                            onDismiss()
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
    val isTrusted = product.source == FoodSource.LOCAL_DB || product.source == FoodSource.LABEL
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
                text = "${product.brand} · ${product.portionLabel}",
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
                MacroPillChip("$pShort ${product.proteinPer100g.roundToInt()}g", glass.protein, glass.proteinContainer)
                MacroPillChip("$cShort ${product.carbsPer100g.roundToInt()}g", glass.carbs, glass.carbsContainer)
                MacroPillChip("$fShort ${product.fatPer100g.roundToInt()}g", glass.fat, glass.fatContainer)
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${product.kcalPer100g.roundToInt()}",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
            Text("kcal/100g", style = MaterialTheme.typography.labelSmall, color = glass.textTertiary)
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
    val fmt = LocalAppFormatting.current
    val factor = fav.defaultGrams / 100.0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .springClickable(RoundedCornerShape(16.dp), onClick = onQuickAdd)
            .background(glass.subtleFill)
            .border(0.75.dp, glass.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onToggleFav, modifier = Modifier.size(44.dp)) {
            Icon(
                imageVector = if (fav.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = tr(R.string.favorites),
                tint = if (fav.isFavorite) glass.carbs else glass.textTertiary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = fav.name,
                style = MaterialTheme.typography.titleSmall,
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${fmt.formatPortion(fav.defaultGrams)} · ${(fav.kcalPer100g * factor).roundToInt()} kcal",
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary
            )
        }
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
    onSelectMeal: (MealType) -> Unit,
    onQuickAdd: (meal: MealType, kcal: Double, proteinG: Double, label: String) -> Unit,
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
        saveFav: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val quickDefaultLabel = tr(R.string.quick_entry)
    var quickKcal by remember(visible) { mutableStateOf("") }
    var quickProtein by remember(visible) { mutableStateOf("") }

    var name by remember(visible) { mutableStateOf("") }
    var grams by remember(visible) { mutableStateOf("100") }
    var kcal by remember(visible) { mutableStateOf("") }
    var protein by remember(visible) { mutableStateOf("") }
    var carbs by remember(visible) { mutableStateOf("") }
    var fat by remember(visible) { mutableStateOf("") }
    var fiber by remember(visible) { mutableStateOf("") }
    var sugar by remember(visible) { mutableStateOf("") }
    var salt by remember(visible) { mutableStateOf("") }
    var saveFav by remember(visible) { mutableStateOf(false) }

    val canQuick = (quickKcal.replace(",", ".").toDoubleOrNull() ?: 0.0) > 0.0
    val canSave = name.isNotBlank() && (kcal.replace(",", ".").toDoubleOrNull() ?: -1.0) >= 0.0

    LiquidGlassSheet(
        visible = visible,
        title = tr(R.string.mode_manual),
        subtitle = tr(R.string.mode_manual_sub),
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MealSelectorRow(selectedMeal = selectedMeal, onSelect = onSelectMeal)

            // 1-Tap Quick Calorie Entry without AI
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
                            val k = quickKcal.replace(",", ".").toDoubleOrNull() ?: return@Button
                            val p = quickProtein.replace(",", ".").toDoubleOrNull() ?: 0.0
                            onQuickAdd(selectedMeal, k, p, quickDefaultLabel)
                            onDismiss()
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

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier
                    .fillMaxWidth()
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

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactNumInput(tr(R.string.manual_calories_label), kcal, { kcal = it }, "kcal", Modifier.weight(1f).testTag("manual_kcal_input"))
                CompactNumInput(tr(R.string.portion_grams), grams, { grams = it }, "g", Modifier.weight(1f))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactNumInput(tr(R.string.macro_protein), protein, { protein = it }, "g", Modifier.weight(1f))
                CompactNumInput(tr(R.string.macro_carbs_short), carbs, { carbs = it }, "g", Modifier.weight(1f))
                CompactNumInput(tr(R.string.macro_fat), fat, { fat = it }, "g", Modifier.weight(1f))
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
                    onSave(
                        selectedMeal,
                        name.trim(),
                        grams.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(1.0) ?: 100.0,
                        kcal.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        protein.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        carbs.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        fat.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        fiber.replace(",", ".").toDoubleOrNull(),
                        sugar.replace(",", ".").toDoubleOrNull(),
                        salt.replace(",", ".").toDoubleOrNull(),
                        saveFav
                    )
                    onDismiss()
                },
                enabled = canSave,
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
                Text(tr(R.string.save), style = MaterialTheme.typography.labelLarge)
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
        onValueChange = { onChange(it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(6)) },
        modifier = modifier,
        label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
