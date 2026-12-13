package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class DailyCalorieSummaryRow(
    val date: String,
    val totalCalories: Double,
    val totalProtein: Double,
    val totalCarbs: Double,
    val totalFat: Double
)

@Dao
interface FoodEntryDao {
    @Query("SELECT * FROM food_entries WHERE date = :date ORDER BY createdAt ASC")
    fun observeEntriesForDate(date: String): Flow<List<FoodEntryEntity>>

    @Query("SELECT * FROM food_entries ORDER BY date DESC, createdAt ASC")
    suspend fun getAllEntriesOnce(): List<FoodEntryEntity>

    @Query("SELECT * FROM food_entries WHERE date = :date ORDER BY createdAt ASC")
    suspend fun getEntriesForDateOnce(date: String): List<FoodEntryEntity>

    @Query("SELECT * FROM food_entries WHERE date = :date AND mealType = :mealType ORDER BY createdAt ASC")
    suspend fun getEntriesForDateAndMeal(date: String, mealType: String): List<FoodEntryEntity>

    @Query(
        """
        SELECT date,
               SUM(calories) AS totalCalories,
               SUM(protein) AS totalProtein,
               SUM(carbs) AS totalCarbs,
               SUM(fat) AS totalFat
        FROM food_entries
        WHERE date >= :fromDate
        GROUP BY date
        ORDER BY date ASC
        """
    )
    fun observeDailySummariesSince(fromDate: String): Flow<List<DailyCalorieSummaryRow>>

    @Query("SELECT DISTINCT date FROM food_entries ORDER BY date DESC")
    fun observeLoggedDatesDesc(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: FoodEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<FoodEntryEntity>)

    @Update
    suspend fun update(entry: FoodEntryEntity)

    @Query("DELETE FROM food_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM food_entries")
    suspend fun deleteAll()
}

@Dao
interface DailyActivityDao {
    @Query("SELECT * FROM daily_activity WHERE date = :date")
    fun observeActivity(date: String): Flow<DailyActivityEntity?>

    @Query("SELECT * FROM daily_activity WHERE date = :date")
    suspend fun getActivityOnce(date: String): DailyActivityEntity?

    @Query("SELECT * FROM daily_activity ORDER BY date DESC")
    suspend fun getAllOnce(): List<DailyActivityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(activity: DailyActivityEntity)

    @Query("DELETE FROM daily_activity")
    suspend fun deleteAll()
}

@Dao
interface WeightLogDao {
    @Query("SELECT * FROM weight_logs ORDER BY date ASC")
    fun observeAllWeights(): Flow<List<WeightLogEntity>>

    @Query("SELECT * FROM weight_logs ORDER BY date ASC")
    suspend fun getAllWeightsOnce(): List<WeightLogEntity>

    @Query("SELECT * FROM weight_logs ORDER BY date DESC LIMIT 1")
    fun observeLatestWeight(): Flow<WeightLogEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(weightLog: WeightLogEntity)

    @Query("DELETE FROM weight_logs WHERE date = :date")
    suspend fun deleteByDate(date: String)

    @Query("DELETE FROM weight_logs")
    suspend fun deleteAll()
}

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)

    @Query("DELETE FROM user_profile")
    suspend fun deleteAll()
}

@Dao
interface FavoriteFoodDao {
    @Query("SELECT * FROM favorite_foods WHERE isFavorite = 1 ORDER BY lastUsedAt DESC")
    fun observeFavorites(): Flow<List<FavoriteFoodEntity>>

    @Query("SELECT * FROM favorite_foods ORDER BY lastUsedAt DESC LIMIT 30")
    fun observeRecents(): Flow<List<FavoriteFoodEntity>>

    @Query("SELECT * FROM favorite_foods ORDER BY lastUsedAt DESC")
    suspend fun getAllOnce(): List<FavoriteFoodEntity>

    @Query("SELECT * FROM favorite_foods WHERE name = :name AND brand = :brand LIMIT 1")
    suspend fun findByNameAndBrand(name: String, brand: String): FavoriteFoodEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(food: FavoriteFoodEntity): Long

    @Query("UPDATE favorite_foods SET isFavorite = :isFav WHERE id = :id")
    suspend fun setFavorite(id: Long, isFav: Boolean)

    @Query("DELETE FROM favorite_foods")
    suspend fun deleteAll()
}

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipes ORDER BY createdAt DESC")
    fun observeRecipes(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipes ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<RecipeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(recipe: RecipeEntity): Long

    @Query("DELETE FROM recipes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recipes")
    suspend fun deleteAll()
}

@Dao
interface RestDayDao {
    @Query("SELECT date FROM rest_days ORDER BY date DESC")
    fun observeRestDates(): Flow<List<String>>

    @Query("SELECT date FROM rest_days")
    suspend fun getAllOnce(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(restDay: RestDayEntity)

    @Query("DELETE FROM rest_days WHERE date = :date")
    suspend fun deleteByDate(date: String)

    @Query("DELETE FROM rest_days")
    suspend fun deleteAll()
}

@Dao
interface DailyWaterDao {
    @Query("SELECT * FROM daily_water WHERE date = :date")
    fun observeWater(date: String): Flow<DailyWaterEntity?>

    @Query("SELECT * FROM daily_water WHERE date = :date")
    suspend fun getWaterOnce(date: String): DailyWaterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(water: DailyWaterEntity)

    @Query("DELETE FROM daily_water")
    suspend fun deleteAll()
}

@Dao
interface AiCorrectionDao {
    @Query("SELECT * FROM ai_corrections ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<AiCorrectionEntity>

    @Query("SELECT * FROM ai_corrections WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun findByNormalizedName(normalizedName: String): AiCorrectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(correction: AiCorrectionEntity)

    @Query("DELETE FROM ai_corrections")
    suspend fun deleteAll()
}

@Dao
interface PersonalProductDao {
    @Query("SELECT * FROM personal_products ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<PersonalProductEntity>>

    @Query("SELECT * FROM personal_products ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<PersonalProductEntity>

    @Query("SELECT * FROM personal_products WHERE barcode = :barcode LIMIT 1")
    suspend fun findByBarcode(barcode: String): PersonalProductEntity?

    @Query("SELECT * FROM personal_products WHERE LOWER(name) = LOWER(:name) AND LOWER(brand) = LOWER(:brand) LIMIT 1")
    suspend fun findByNameAndBrand(name: String, brand: String): PersonalProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(product: PersonalProductEntity): Long

    @Query("DELETE FROM personal_products WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM personal_products")
    suspend fun deleteAll()
}
