package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FoodEntryEntity::class,
        DailyActivityEntity::class,
        WeightLogEntity::class,
        UserProfileEntity::class,
        FavoriteFoodEntity::class,
        RecipeEntity::class,
        RestDayEntity::class,
        DailyWaterEntity::class,
        AiCorrectionEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun foodEntryDao(): FoodEntryDao
    abstract fun dailyActivityDao(): DailyActivityDao
    abstract fun weightLogDao(): WeightLogDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun favoriteFoodDao(): FavoriteFoodDao
    abstract fun recipeDao(): RecipeDao
    abstract fun restDayDao(): RestDayDao
    abstract fun dailyWaterDao(): DailyWaterDao
    abstract fun aiCorrectionDao(): AiCorrectionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE daily_activity ADD COLUMN manualOverride INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE daily_activity ADD COLUMN healthConnectActiveCalories INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE daily_activity ADD COLUMN steps INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE weight_logs ADD COLUMN bodyFatPercent REAL")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN onboardingCompleted INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN adaptiveEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recipes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        servings INTEGER NOT NULL,
                        ingredientsSummary TEXT NOT NULL,
                        totalGrams REAL NOT NULL,
                        totalCalories REAL NOT NULL,
                        totalProtein REAL NOT NULL,
                        totalCarbs REAL NOT NULL,
                        totalFat REAL NOT NULL,
                        totalFiber REAL,
                        totalSugar REAL,
                        totalSalt REAL,
                        microsJson TEXT,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS rest_days (
                        date TEXT NOT NULL PRIMARY KEY,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS daily_water (
                        date TEXT NOT NULL PRIMARY KEY,
                        amountMl INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS ai_corrections (
                        normalizedName TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        preferredGrams REAL NOT NULL,
                        kcalPer100g REAL NOT NULL,
                        proteinPer100g REAL NOT NULL,
                        carbsPer100g REAL NOT NULL,
                        fatPer100g REAL NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN birthDate TEXT")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "klarkal_local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
