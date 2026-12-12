package com.example.health

import android.content.Context
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.MealType as HcMealType
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Mass
import com.example.data.local.FoodEntryEntity
import com.example.data.model.MealType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

enum class HealthConnectStatus {
    AVAILABLE,
    UPDATE_REQUIRED,
    NOT_SUPPORTED
}

data class HealthConnectSnapshot(
    val activeCalories: Int,
    val steps: Int,
    val latestWeightKg: Double?,
    val latestBodyFatPct: Double?
)

class HealthConnectManager(private val context: Context) {

    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getReadPermission(BodyFatRecord::class),
        HealthPermission.getWritePermission(NutritionRecord::class),
        HealthPermission.getWritePermission(WeightRecord::class)
    )

    fun getStatus(): HealthConnectStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return HealthConnectStatus.NOT_SUPPORTED
        return when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectStatus.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectStatus.UPDATE_REQUIRED
            else -> HealthConnectStatus.NOT_SUPPORTED
        }
    }

    private fun getClientOrNull(): HealthConnectClient? {
        if (getStatus() != HealthConnectStatus.AVAILABLE) return null
        return runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull()
    }

    suspend fun hasAllPermissions(): Boolean = withContext(Dispatchers.IO) {
        val client = getClientOrNull() ?: return@withContext false
        runCatching {
            val granted = client.permissionController.getGrantedPermissions()
            granted.containsAll(requiredPermissions)
        }.getOrDefault(false)
    }

    suspend fun readTodaySnapshot(): HealthConnectSnapshot? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return@withContext null
        val client = getClientOrNull() ?: return@withContext null
        runCatching {
            val zone = ZoneId.systemDefault()
            val startOfDay = LocalDate.now(zone).atStartOfDay(zone).toInstant()
            val now = Instant.now()
            val thirtyDaysAgo = LocalDate.now(zone).minusDays(30).atStartOfDay(zone).toInstant()

            val agg = client.aggregate(
                AggregateRequest(
                    metrics = setOf(
                        ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
                        StepsRecord.COUNT_TOTAL
                    ),
                    timeRangeFilter = TimeRangeFilter.between(startOfDay, now)
                )
            )
            val activeKcal = agg[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]
                ?.inKilocalories?.roundToInt() ?: 0
            val steps = agg[StepsRecord.COUNT_TOTAL]?.toInt() ?: 0

            val weights = client.readRecords(
                ReadRecordsRequest(
                    recordType = WeightRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(thirtyDaysAgo, now)
                )
            ).records
            val latestWeight = weights.maxByOrNull { it.time }?.weight?.inKilograms

            val bodyFats = client.readRecords(
                ReadRecordsRequest(
                    recordType = BodyFatRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(thirtyDaysAgo, now)
                )
            ).records
            val latestBodyFat = bodyFats.maxByOrNull { it.time }?.percentage?.value

            HealthConnectSnapshot(
                activeCalories = activeKcal.coerceAtLeast(0),
                steps = steps.coerceAtLeast(0),
                latestWeightKg = latestWeight,
                latestBodyFatPct = latestBodyFat
            )
        }.getOrNull()
    }

    suspend fun writeNutrition(entry: FoodEntryEntity): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return@withContext false
        val client = getClientOrNull() ?: return@withContext false
        runCatching {
            val end = Instant.ofEpochMilli(entry.createdAt)
            val start = end.minusSeconds(60)
            val zoneOffset = ZoneId.systemDefault().rules.getOffset(end)
            val meal = when (MealType.fromKey(entry.mealType)) {
                MealType.FRUEHSTUECK -> HcMealType.MEAL_TYPE_BREAKFAST
                MealType.MITTAGESSEN -> HcMealType.MEAL_TYPE_LUNCH
                MealType.ABENDESSEN -> HcMealType.MEAL_TYPE_DINNER
                MealType.SNACKS -> HcMealType.MEAL_TYPE_SNACK
            }
            val recordId = if (entry.id > 0L) "openfuel_food_${entry.id}" else "openfuel_food_${entry.date}_${entry.createdAt}"
            val record = NutritionRecord(
                startTime = start,
                startZoneOffset = zoneOffset,
                endTime = end,
                endZoneOffset = zoneOffset,
                name = entry.name,
                mealType = meal,
                energy = Energy.kilocalories(entry.calories.coerceAtLeast(0.0)),
                protein = Mass.grams(entry.protein.coerceAtLeast(0.0)),
                totalCarbohydrate = Mass.grams(entry.carbs.coerceAtLeast(0.0)),
                totalFat = Mass.grams(entry.fat.coerceAtLeast(0.0)),
                dietaryFiber = entry.fiber?.coerceAtLeast(0.0)?.let { Mass.grams(it) },
                sugar = entry.sugar?.coerceAtLeast(0.0)?.let { Mass.grams(it) },
                metadata = Metadata.manualEntry(clientRecordId = recordId)
            )
            client.insertRecords(listOf(record))
            true
        }.getOrDefault(false)
    }

    suspend fun writeWeight(date: String, weightKg: Double): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return@withContext false
        val client = getClientOrNull() ?: return@withContext false
        runCatching {
            val now = Instant.now()
            val zoneOffset = ZoneId.systemDefault().rules.getOffset(now)
            val record = WeightRecord(
                time = now,
                zoneOffset = zoneOffset,
                weight = Mass.kilograms(weightKg),
                metadata = Metadata.manualEntry(clientRecordId = "openfuel_weight_$date")
            )
            client.insertRecords(listOf(record))
            true
        }.getOrDefault(false)
    }
}
