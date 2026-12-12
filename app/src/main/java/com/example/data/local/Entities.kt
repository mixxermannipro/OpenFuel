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
    val activeCalories: Int = 0
)

@Entity(tableName = "weight_logs")
data class WeightLogEntity(
    @PrimaryKey val date: String, // YYYY-MM-DD
    val weightKg: Double,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val age: Int = 30,
    val heightCm: Int = 178,
    val weightKg: Double = 80.0,
    val sex: String = "MALE", // MALE or FEMALE
    val activityFactor: Double = 1.25, // Alltag ohne Aktivkalorien von der Sportuhr
    val calorieDelta: Int = -500 // -1000 .. +800 kcal
)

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
