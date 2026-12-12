package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.RecipeEntity
import com.example.data.model.MealType
import com.example.data.model.SearchProduct
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassSheet
import com.example.ui.components.MacroPillChip
import com.example.ui.components.StaggeredGlassAppear
import com.example.ui.components.springClickable
import com.example.ui.i18n.LocalAppFormatting
import com.example.ui.i18n.tr
import com.example.ui.theme.LocalGlassTokens
import kotlin.math.roundToInt

@Composable
fun RecipesScreen(
    recipes: List<RecipeEntity>,
    searchResults: List<SearchProduct>,
    searchQuery: String,
    listState: LazyListState,
    onSearchQueryChange: (String) -> Unit,
    onSaveRecipe: (RecipeEntity) -> Unit,
    onDeleteRecipe: (Long) -> Unit,
    onLogRecipe: (RecipeEntity, MealType) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val pShort = tr(R.string.macro_protein_short)
    val cShort = tr(R.string.macro_carbs_short)
    val fShort = tr(R.string.macro_fat_short)
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var selectedMeal by remember { mutableStateOf(MealType.MITTAGESSEN) }
    var showCreateSheet by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = navBottomPadding + 148.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "recipes_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr(R.string.recipes_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = glass.textPrimary
                        )
                        Text(
                            text = tr(R.string.recipes_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Row(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .springClickable(RoundedCornerShape(14.dp)) { showCreateSheet = true }
                            .background(glass.mintContainer)
                            .border(0.75.dp, glass.mint.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .testTag("create_recipe_button")
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = glass.mint, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr(R.string.new_recipe), style = MaterialTheme.typography.labelMedium, color = glass.mint)
                    }
                }
            }

            // Meal target selector for 1-tap recipe logging
            item(key = "recipe_meal_selector") {
                MealSelectorRow(selectedMeal = selectedMeal, onSelect = { selectedMeal = it })
            }

            if (recipes.isEmpty()) {
                item(key = "recipes_empty") {
                    StaggeredGlassAppear(index = 0) {
                        LiquidGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 24.dp,
                            contentPadding = PaddingValues(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(glass.mintContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = glass.mint, modifier = Modifier.size(22.dp))
                                }
                                Text(
                                    text = tr(R.string.recipes_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = { showCreateSheet = true },
                                    modifier = Modifier.heightIn(min = 44.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = glass.mint,
                                        contentColor = glass.onAccent
                                    )
                                ) {
                                    Text(tr(R.string.new_recipe), style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            } else {
                items(recipes, key = { it.id }) { recipe ->
                    val servings = recipe.servings.coerceAtLeast(1)
                    val perKcal = (recipe.totalCalories / servings).roundToInt()
                    val perP = (recipe.totalProtein / servings).roundToInt()
                    val perC = (recipe.totalCarbs / servings).roundToInt()
                    val perF = (recipe.totalFat / servings).roundToInt()
                    val perGrams = recipe.totalGrams / servings

                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recipe_card_${recipe.id}"),
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = recipe.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = glass.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${tr(R.string.recipe_servings_fmt, servings)} · ${fmt.formatPortion(perGrams)} (${tr(R.string.recipe_per_serving)})" +
                                            if (recipe.ingredientsSummary.isNotBlank()) " · ${recipe.ingredientsSummary}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${fmt.formatInt(perKcal)} kcal",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = glass.mint
                                )
                                IconButton(
                                    onClick = { onDeleteRecipe(recipe.id) },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = tr(R.string.delete),
                                        tint = glass.textTertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MacroPillChip("$pShort ${perP}g", glass.protein, glass.proteinContainer)
                                    MacroPillChip("$cShort ${perC}g", glass.carbs, glass.carbsContainer)
                                    MacroPillChip("$fShort ${perF}g", glass.fat, glass.fatContainer)
                                }
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 42.dp)
                                        .springClickable(RoundedCornerShape(12.dp)) {
                                            onLogRecipe(recipe, selectedMeal)
                                        }
                                        .background(glass.mintContainer)
                                        .border(0.75.dp, glass.mint.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                        .testTag("log_recipe_${recipe.id}")
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tr(R.string.log_serving),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.mint
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        CreateRecipeSheet(
            visible = showCreateSheet,
            searchQuery = searchQuery,
            searchResults = searchResults,
            onSearchQueryChange = onSearchQueryChange,
            onSave = { recipe ->
                onSaveRecipe(recipe)
                showCreateSheet = false
            },
            onDismiss = { showCreateSheet = false }
        )
    }
}

private data class DraftIngredient(
    val name: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double
)

@Composable
private fun CreateRecipeSheet(
    visible: Boolean,
    searchQuery: String,
    searchResults: List<SearchProduct>,
    onSearchQueryChange: (String) -> Unit,
    onSave: (RecipeEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val pShort = tr(R.string.macro_protein_short)
    val cShort = tr(R.string.macro_carbs_short)
    val fShort = tr(R.string.macro_fat_short)

    var name by remember(visible) { mutableStateOf("") }
    var servingsText by remember(visible) { mutableStateOf("2") }
    var ingredientGrams by remember(visible) { mutableStateOf("100") }
    val ingredients = remember(visible) { mutableStateListOf<DraftIngredient>() }

    var manualKcal by remember(visible) { mutableStateOf("") }
    var manualP by remember(visible) { mutableStateOf("") }
    var manualC by remember(visible) { mutableStateOf("") }
    var manualF by remember(visible) { mutableStateOf("") }

    val totalGrams = if (ingredients.isNotEmpty()) ingredients.sumOf { it.grams } else 300.0
    val totalKcal = if (ingredients.isNotEmpty()) ingredients.sumOf { it.kcal } else (manualKcal.replace(",", ".").toDoubleOrNull() ?: 0.0)
    val totalP = if (ingredients.isNotEmpty()) ingredients.sumOf { it.protein } else (manualP.replace(",", ".").toDoubleOrNull() ?: 0.0)
    val totalC = if (ingredients.isNotEmpty()) ingredients.sumOf { it.carbs } else (manualC.replace(",", ".").toDoubleOrNull() ?: 0.0)
    val totalF = if (ingredients.isNotEmpty()) ingredients.sumOf { it.fat } else (manualF.replace(",", ".").toDoubleOrNull() ?: 0.0)
    val servings = servingsText.toIntOrNull()?.coerceIn(1, 20) ?: 1

    LiquidGlassSheet(
        visible = visible,
        title = tr(R.string.recipe_builder_title),
        subtitle = tr(R.string.recipes_subtitle),
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier
                        .weight(1.7f)
                        .testTag("recipe_name_input"),
                    label = { Text(tr(R.string.recipe_name_label)) },
                    placeholder = { Text(tr(R.string.recipe_name_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = glass.mint,
                        unfocusedBorderColor = glass.border
                    )
                )
                OutlinedTextField(
                    value = servingsText,
                    onValueChange = { servingsText = it.filter { ch -> ch.isDigit() }.take(2) },
                    modifier = Modifier.weight(0.9f),
                    label = { Text(tr(R.string.recipe_servings_label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = glass.mint,
                        unfocusedBorderColor = glass.border
                    )
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier.weight(1.6f),
                    placeholder = { Text(tr(R.string.recipe_add_ingredient), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = glass.textSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = glass.mint,
                        unfocusedBorderColor = glass.border
                    )
                )
                OutlinedTextField(
                    value = ingredientGrams,
                    onValueChange = { ingredientGrams = it.filter { ch -> ch.isDigit() }.take(4) },
                    modifier = Modifier.weight(0.8f),
                    suffix = { Text("g", style = MaterialTheme.typography.labelSmall) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = glass.mint,
                        unfocusedBorderColor = glass.border
                    )
                )
            }

            if (searchQuery.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    searchResults.take(4).forEach { prod ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .springClickable(RoundedCornerShape(12.dp)) {
                                    val g = ingredientGrams.toDoubleOrNull()?.coerceAtLeast(1.0) ?: prod.defaultGrams
                                    val f = g / 100.0
                                    ingredients.add(
                                        DraftIngredient(
                                            name = prod.name,
                                            grams = g,
                                            kcal = prod.kcalPer100g * f,
                                            protein = prod.proteinPer100g * f,
                                            carbs = prod.carbsPer100g * f,
                                            fat = prod.fatPer100g * f
                                        )
                                    )
                                    onSearchQueryChange("")
                                }
                                .background(glass.subtleFill)
                                .border(0.75.dp, glass.border, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = prod.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text("+ ${ingredientGrams.ifBlank { "100" }}g", style = MaterialTheme.typography.labelSmall, color = glass.mint)
                        }
                    }
                }
            }

            if (ingredients.isNotEmpty()) {
                Text(
                    text = tr(R.string.recipe_ingredients_title, ingredients.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(glass.subtleFill)
                        .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ingredients.forEachIndexed { idx, ing ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${ing.name} (${ing.grams.roundToInt()} g)",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text("${ing.kcal.roundToInt()} kcal", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                            IconButton(onClick = { ingredients.removeAt(idx) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = tr(R.string.delete), tint = glass.textTertiary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            } else {
                HorizontalDivider(color = glass.divider)
                Text(tr(R.string.recipe_manual_totals), style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RecipeNumBox("kcal", manualKcal, { manualKcal = it }, Modifier.weight(1f))
                    RecipeNumBox("$pShort (g)", manualP, { manualP = it }, Modifier.weight(1f))
                    RecipeNumBox("$cShort (g)", manualC, { manualC = it }, Modifier.weight(1f))
                    RecipeNumBox("$fShort (g)", manualF, { manualF = it }, Modifier.weight(1f))
                }
            }

            // Live per-serving summary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.mintContainer)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${tr(R.string.recipe_per_serving)} (1/$servings)", style = MaterialTheme.typography.labelMedium, color = glass.mint)
                Text(
                    "${(totalKcal / servings).roundToInt()} kcal · $pShort ${(totalP / servings).roundToInt()}g · $cShort ${(totalC / servings).roundToInt()}g · $fShort ${(totalF / servings).roundToInt()}g",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textPrimary
                )
            }

            Button(
                onClick = {
                    val summary = ingredients.joinToString(", ") { it.name }.take(120)
                    onSave(
                        RecipeEntity(
                            name = name.trim(),
                            servings = servings,
                            ingredientsSummary = summary,
                            totalGrams = totalGrams,
                            totalCalories = totalKcal,
                            totalProtein = totalP,
                            totalCarbs = totalC,
                            totalFat = totalF
                        )
                    )
                },
                enabled = name.isNotBlank() && totalKcal > 0.0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_recipe_submit"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = glass.mint,
                    contentColor = glass.onAccent
                )
            ) {
                Text(tr(R.string.recipe_save), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun RecipeNumBox(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(5)) },
        modifier = modifier,
        label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = glass.mint,
            unfocusedBorderColor = glass.border
        )
    )
}
