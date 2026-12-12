package com.example.data.model

enum class MealType(val label: String) {
    FRUEHSTUECK("Frühstück"),
    MITTAGESSEN("Mittagessen"),
    ABENDESSEN("Abendessen"),
    SNACKS("Snacks");

    companion object {
        fun fromKey(key: String): MealType =
            entries.firstOrNull { it.name == key } ?: SNACKS
    }
}
