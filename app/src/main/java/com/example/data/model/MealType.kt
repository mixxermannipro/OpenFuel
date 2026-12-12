package com.example.data.model

import androidx.annotation.StringRes
import com.example.R

enum class MealType(
    val label: String,
    @StringRes val labelRes: Int
) {
    FRUEHSTUECK("Frühstück", R.string.meal_breakfast),
    MITTAGESSEN("Mittagessen", R.string.meal_lunch),
    ABENDESSEN("Abendessen", R.string.meal_dinner),
    SNACKS("Snacks", R.string.meal_snacks);

    companion object {
        fun fromKey(key: String): MealType =
            entries.firstOrNull { it.name == key } ?: SNACKS
    }
}
