package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "food_entries",
    indices = [Index(value = ["date"])]
)
data class FoodEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // YYYY-MM-DD
    val mealType: String, // MealType.name
    val name: String,
    val brand: String = "",
    val barcode: String? = null,
    val portionGrams: Double,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double? = null,
    val sugar: Double? = null,
    val salt: Double? = null,
    val microsJson: String? = null,
    val source: String = "MANUAL",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_activity")
data class DailyActivityEntity(
    @PrimaryKey val date: String, // YYYY-MM-DD
    val activeCalories: Int = 0,
    val manualOverride: Boolean = false,
    val healthConnectActiveCalories: Int = 0,
    val steps: Int = 0
)

@Entity(tableName = "weight_logs")
data class WeightLogEntity(
    @PrimaryKey val date: String, // YYYY-MM-DD
    val weightKg: Double,
    val bodyFatPercent: Double? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val age: Int = 30,
    val birthDate: String? = null, // YYYY-MM-DD; when set, age is computed automatically
    val heightCm: Int = 178,
    val weightKg: Double = 80.0,
    val sex: String = "MALE", // MALE or FEMALE
    val activityFactor: Double = 1.25, // Alltag ohne Aktivkalorien von der Sportuhr
    val calorieDelta: Int = -500, // -1000 .. +800 kcal
    val onboardingCompleted: Boolean = false,
    val adaptiveEnabled: Boolean = true
) {
    fun resolvedAge(): Int = calculateAgeFromIso(birthDate) ?: age.coerceIn(14, 100)

    companion object {
        fun calculateAgeFromIso(isoDate: String?): Int? {
            if (isoDate.isNullOrBlank()) return null
            val parts = isoDate.split("-")
            if (parts.size != 3) return null
            val year = parts[0].toIntOrNull() ?: return null
            val month = parts[1].toIntOrNull() ?: return null
            val day = parts[2].toIntOrNull() ?: return null
            if (year !in 1915..2025 || month !in 1..12 || day !in 1..31) return null

            val today = java.util.Calendar.getInstance()
            val curYear = today.get(java.util.Calendar.YEAR)
            val curMonth = today.get(java.util.Calendar.MONTH) + 1
            val curDay = today.get(java.util.Calendar.DAY_OF_MONTH)

            // Validate calendar day (e.g., reject Feb 30)
            val check = java.util.Calendar.getInstance().apply {
                isLenient = false
                set(year, month - 1, day)
            }
            if (runCatching { check.timeInMillis }.isFailure) return null

            var years = curYear - year
            if (curMonth < month || (curMonth == month && curDay < day)) {
                years -= 1
            }
            return years.takeIf { it in 14..105 }
        }
    }
}

@Entity(tableName = "favorite_foods")
data class FavoriteFoodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val brand: String = "",
    val barcode: String? = null,
    val defaultGrams: Double = 100.0,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fiberPer100g: Double? = null,
    val sugarPer100g: Double? = null,
    val saltPer100g: Double? = null,
    val microsJson: String? = null,
    val isFavorite: Boolean = false,
    val lastUsedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val servings: Int = 1,
    val ingredientsSummary: String = "",
    val totalGrams: Double = 300.0,
    val totalCalories: Double,
    val totalProtein: Double,
    val totalCarbs: Double,
    val totalFat: Double,
    val totalFiber: Double? = null,
    val totalSugar: Double? = null,
    val totalSalt: Double? = null,
    val microsJson: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "rest_days")
data class RestDayEntity(
    @PrimaryKey val date: String, // YYYY-MM-DD
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_water")
data class DailyWaterEntity(
    @PrimaryKey val date: String, // YYYY-MM-DD
    val amountMl: Int = 0
)

@Entity(tableName = "ai_corrections")
data class AiCorrectionEntity(
    @PrimaryKey val normalizedName: String,
    val displayName: String,
    val preferredGrams: Double,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val updatedAt: Long = System.currentTimeMillis()
)

