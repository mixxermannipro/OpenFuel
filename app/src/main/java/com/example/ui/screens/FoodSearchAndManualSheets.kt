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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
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
import com.example.data.local.FavoriteFoodEntity
import com.example.data.model.FoodSource
import com.example.data.model.MealType
import com.example.data.model.SearchProduct
import com.example.ui.components.LiquidGlassSheet
import com.example.ui.components.MacroPillChip
import com.example.ui.components.springClickable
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
        title = "Essen eintragen",
        subtitle = "Mahlzeit wählen und Eingabeart starten",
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
                    title = "Foto",
                    subtitle = "Mit optionalem Text",
                    accent = glass.mint,
                    container = glass.mintContainer,
                    testTag = "add_option_photo",
                    onClick = { onChooseMode(AddFoodMode.PHOTO) },
                    modifier = Modifier.weight(1f)
                )
                AddActionTile(
                    icon = Icons.Rounded.EditNote,
                    title = "Schreiben",
                    subtitle = "KI-Freitext",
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
                    title = "Barcode / Suche",
                    subtitle = "Supermarkt & OFF",
                    accent = glass.carbs,
                    container = glass.carbsContainer,
                    testTag = "add_option_search",
                    onClick = { onChooseMode(AddFoodMode.SEARCH_BARCODE) },
                    modifier = Modifier.weight(1f)
                )
                AddActionTile(
                    icon = Icons.Rounded.Edit,
                    title = "Manuell",
                    subtitle = "Kalorien & Makros",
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
            .background(Color.White.copy(alpha = 0.04f))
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
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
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
                    .height(40.dp)
                    .springClickable(RoundedCornerShape(12.dp)) { onSelect(meal) }
                    .background(if (sel) glass.mintContainer else Color.White.copy(alpha = 0.04f))
                    .border(
                        0.75.dp,
                        if (sel) glass.mint.copy(alpha = 0.45f) else glass.border,
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when (meal) {
                        MealType.FRUEHSTUECK -> "Frühst."
                        MealType.MITTAGESSEN -> "Mittag"
                        MealType.ABENDESSEN -> "Abend"
                        MealType.SNACKS -> "Snacks"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (sel) glass.mint else glass.textSecondary,
                    maxLines = 1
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
    isSearching: Boolean,
    scannedProduct: SearchProduct?,
    onSelectMeal: (MealType) -> Unit,
    onQueryChange: (String) -> Unit,
    onLookupBarcode: (String) -> Unit,
    onOpenCameraScanner: () -> Unit,
    onClearScanned: () -> Unit,
    onAddProduct: (SearchProduct, MealType, Double, Boolean) -> Unit,
    onAddFavorite: (FavoriteFoodEntity, MealType, Double) -> Unit,
    onToggleFavorite: (FavoriteFoodEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassTokens.current
    var activeTab by remember { mutableIntStateOf(0) } // 0 Suche, 1 Favoriten, 2 Zuletzt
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
        title = if (pickedProduct != null) pickedProduct!!.name else "Barcode & Suche",
        subtitle = if (pickedProduct != null) {
            "${pickedProduct!!.brand} · ${pickedProduct!!.source.badge}"
        } else {
            "Zuerst lokale Supermarkt-DB, dann Open Food Facts DE"
        },
        onDismiss = {
            pickedProduct = null
            onDismiss()
        }
    ) {
        val chosen = pickedProduct
        if (chosen != null) {
            // Portion Confirmation View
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
                        label = { Text("Menge") },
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
                                .background(Color.White.copy(alpha = 0.06f))
                                .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${preset}g", style = MaterialTheme.typography.labelMedium, color = glass.textPrimary)
                        }
                    }
                }

                // Live scaled nutrition summary
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(0.75.dp, glass.border, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${(chosen.kcalPer100g * factor).roundToInt()} kcal",
                        style = MaterialTheme.typography.headlineMedium,
                        color = glass.mint
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MacroPillChip(
                            "P ${(chosen.proteinPer100g * factor).roundToInt()} g",
                            glass.protein,
                            glass.proteinContainer
                        )
                        MacroPillChip(
                            "KH ${(chosen.carbsPer100g * factor).roundToInt()} g",
                            glass.carbs,
                            glass.carbsContainer
                        )
                        MacroPillChip(
                            "F ${(chosen.fatPer100g * factor).roundToInt()} g",
                            glass.fat,
                            glass.fatContainer
                        )
                    }
                    Text(
                        text = "Standardportion: ${chosen.portionLabel}",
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
                    Text("Als Favorit merken", style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.4f)
                            .height(48.dp)
                            .springClickable(RoundedCornerShape(16.dp)) { pickedProduct = null }
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(0.75.dp, glass.border, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Zurück", style = MaterialTheme.typography.labelLarge, color = glass.textSecondary)
                    }
                    Button(
                        onClick = {
                            onAddProduct(chosen, selectedMeal, grams, saveAsFav)
                            pickedProduct = null
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(0.6f)
                            .height(48.dp)
                            .testTag("confirm_product_add"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.mint,
                            contentColor = Color(0xFF06160B)
                        )
                    ) {
                        Text("Eintragen", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        placeholder = { Text("Produkt oder EAN-Barcode…", style = MaterialTheme.typography.bodyMedium) },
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
                            contentDescription = "Barcode scannen",
                            tint = glass.carbs,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Direct EAN lookup shortcut when user types digits
                if (query.trim().length >= 8 && query.trim().all { it.isDigit() }) {
                    Button(
                        onClick = { onLookupBarcode(query.trim()) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.carbsContainer,
                            contentColor = glass.carbs
                        )
                    ) {
                        Text("Barcode ${query.trim()} nachschlagen")
                    }
                }

                // Sub-tabs: Suche | Favoriten | Zuletzt
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Suche", "Favoriten (${favorites.size})", "Zuletzt").forEachIndexed { idx, lbl ->
                        val sel = activeTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .springClickable(RoundedCornerShape(12.dp)) { activeTab = idx }
                                .background(if (sel) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f))
                                .border(0.75.dp, if (sel) Color.White.copy(alpha = 0.28f) else glass.border, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sel) glass.textPrimary else glass.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (isSearching && activeTab == 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = glass.mint)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 330.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (activeTab) {
                        0 -> {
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

                        1 -> {
                            if (favorites.isEmpty()) {
                                item {
                                    EmptyListHint("Noch keine Favoriten gespeichert.")
                                }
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
                                item {
                                    EmptyListHint("Zuletzt verwendete Lebensmittel erscheinen hier automatisch.")
                                }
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
    val isLocal = product.source == FoodSource.LOCAL_DB
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .springClickable(RoundedCornerShape(16.dp), onClick = onClick)
            .background(Color.White.copy(alpha = 0.04f))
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
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MacroPillChip(
                    label = if (isLocal) "Supermarkt-DB" else "OFF DE",
                    color = if (isLocal) glass.mint else glass.textSecondary,
                    containerColor = if (isLocal) glass.mintContainer else Color.White.copy(alpha = 0.06f)
                )
                MacroPillChip("P ${product.proteinPer100g.roundToInt()}g", glass.protein, glass.proteinContainer)
                MacroPillChip("KH ${product.carbsPer100g.roundToInt()}g", glass.carbs, glass.carbsContainer)
                MacroPillChip("F ${product.fatPer100g.roundToInt()}g", glass.fat, glass.fatContainer)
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
    val factor = fav.defaultGrams / 100.0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .springClickable(RoundedCornerShape(16.dp), onClick = onQuickAdd)
            .background(Color.White.copy(alpha = 0.04f))
            .border(0.75.dp, glass.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onToggleFav, modifier = Modifier.size(38.dp)) {
            Icon(
                imageVector = if (fav.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = "Favorit umschalten",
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
                text = "${fav.defaultGrams.roundToInt()} g · ${(fav.kcalPer100g * factor).roundToInt()} kcal",
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary
            )
        }
        Text("Hinzufügen", style = MaterialTheme.typography.labelMedium, color = glass.mint)
    }
}

@Composable
private fun EmptyListHint(text: String) {
    val glass = LocalGlassTokens.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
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

    val canSave = name.isNotBlank() && (kcal.replace(",", ".").toDoubleOrNull() ?: -1.0) >= 0.0

    LiquidGlassSheet(
        visible = visible,
        title = "Manuell eintragen",
        subtitle = "Direkt mit Kalorien & Makronährstoffen",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MealSelectorRow(selectedMeal = selectedMeal, onSelect = onSelectMeal)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_name_input"),
                label = { Text("Bezeichnung") },
                placeholder = { Text("z. B. Whey Shake mit Milch") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = glass.mint,
                    unfocusedBorderColor = glass.border
                )
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactNumInput("Kalorien", kcal, { kcal = it }, "kcal", Modifier.weight(1f).testTag("manual_kcal_input"))
                CompactNumInput("Menge", grams, { grams = it }, "g", Modifier.weight(1f))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactNumInput("Protein", protein, { protein = it }, "g", Modifier.weight(1f))
                CompactNumInput("Kohlenhydr.", carbs, { carbs = it }, "g", Modifier.weight(1f))
                CompactNumInput("Fett", fat, { fat = it }, "g", Modifier.weight(1f))
            }

            HorizontalDivider(color = glass.divider)

            Text("Optional", style = MaterialTheme.typography.labelSmall, color = glass.textTertiary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactNumInput("Ballastst.", fiber, { fiber = it }, "g", Modifier.weight(1f))
                CompactNumInput("Zucker", sugar, { sugar = it }, "g", Modifier.weight(1f))
                CompactNumInput("Salz", salt, { salt = it }, "g", Modifier.weight(1f))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = saveFav,
                    onCheckedChange = { saveFav = it },
                    colors = CheckboxDefaults.colors(checkedColor = glass.mint)
                )
                Text("Als Favorit speichern", style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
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
                    contentColor = Color(0xFF06160B)
                )
            ) {
                Text("Speichern", style = MaterialTheme.typography.labelLarge)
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
        label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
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
