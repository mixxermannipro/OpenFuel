package com.example.data.model

import androidx.annotation.StringRes
import com.example.R
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class LocalProduct(
    val barcode: String? = null,
    val name: String,
    val brand: String,
    val market: String,
    val portionName: String,
    val defaultGrams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double? = null,
    val sugar: Double? = null,
    val salt: Double? = null,
    val micros: MicroNutrients = MicroNutrients.EMPTY
) {
    fun toSearchProduct(): SearchProduct = SearchProduct(
        id = barcode ?: "${market}_${name}",
        barcode = barcode,
        name = name,
        brand = "$brand · $market",
        defaultGrams = defaultGrams,
        portionLabel = portionName,
        kcalPer100g = kcal,
        proteinPer100g = protein,
        carbsPer100g = carbs,
        fatPer100g = fat,
        fiberPer100g = fiber,
        sugarPer100g = sugar,
        saltPer100g = salt,
        microsPer100g = micros,
        source = FoodSource.LOCAL_DB
    )
}

enum class FoodSource(@StringRes val labelRes: Int) {
    PERSONAL(R.string.source_personal),
    LABEL(R.string.source_label),
    LOCAL_DB(R.string.source_local_db),
    OPEN_FOOD_FACTS(R.string.source_off),
    AI(R.string.source_ai),
    MANUAL(R.string.source_manual),
    RECIPE(R.string.source_recipe);

    companion object {
        fun fromKey(key: String?): FoodSource =
            entries.firstOrNull { it.name == key } ?: MANUAL
    }
}

data class SearchProduct(
    val id: String,
    val barcode: String?,
    val name: String,
    val brand: String,
    val defaultGrams: Double,
    val portionLabel: String,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fiberPer100g: Double?,
    val sugarPer100g: Double?,
    val saltPer100g: Double?,
    val microsPer100g: MicroNutrients,
    val source: FoodSource,
    val unitSymbol: String = "g",
    val gramsPerPiece: Double? = null,
    val proteinUnknown: Boolean = false,
    val carbsUnknown: Boolean = false,
    val fatUnknown: Boolean = false
)
