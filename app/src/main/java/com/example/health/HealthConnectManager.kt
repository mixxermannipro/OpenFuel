package com.example.health

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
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

/**
 * API-24-safe facade for optional Health Connect integration.
 *
 * All direct references to `androidx.health.connect.client` (which targets minSdk 26) and
 * `java.time.*` are isolated inside [Api26HealthConnectImpl] so Android 7.0 / 7.1 (API 24–25)
 * devices never trigger NoClassDefFoundError or VerifyError at startup or in Profile.
 */
class HealthConnectManager(private val context: Context) {

    val requiredPermissions: Set<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Api26HealthConnectImpl.requiredPermissions
        } else {
            emptySet()
        }

    val readPermissions: Set<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Api26HealthConnectImpl.readPermissions
        } else {
            emptySet()
        }

    val writePermissions: Set<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Api26HealthConnectImpl.writePermissions
        } else {
            emptySet()
        }

    fun getStatus(): HealthConnectStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return HealthConnectStatus.NOT_SUPPORTED
        return runCatching { Api26HealthConnectImpl.getStatus(context) }
            .getOrDefault(HealthConnectStatus.NOT_SUPPORTED)
    }

    suspend fun getGrantedPermissions(): Set<String> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return@withContext emptySet()
        Api26HealthConnectImpl.getGrantedPermissions(context)
    }

    suspend fun hasAllPermissions(): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return@withContext false
        Api26HealthConnectImpl.hasAllPermissions(context)
    }

    suspend fun readTodaySnapshot(): HealthConnectSnapshot? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return@withContext null
        Api26HealthConnectImpl.readTodaySnapshot(context)
    }

    suspend fun writeNutrition(entry: FoodEntryEntity): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return@withContext false
        Api26HealthConnectImpl.writeNutrition(context, entry)
    }

    suspend fun writeWeight(date: String, weightKg: Double): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return@withContext false
        Api26HealthConnectImpl.writeWeight(context, date, weightKg)
    }
}

@RequiresApi(Build.VERSION_CODES.O)
private object Api26HealthConnectImpl {

    val readPermissions: Set<String> by lazy {
        setOf(
            HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
            HealthPermission.getReadPermission(StepsRecord::class),
            HealthPermission.getReadPermission(WeightRecord::class),
            HealthPermission.getReadPermission(BodyFatRecord::class)
        )
    }

    val writePermissions: Set<String> by lazy {
        setOf(
            HealthPermission.getWritePermission(NutritionRecord::class),
            HealthPermission.getWritePermission(WeightRecord::class)
        )
    }

    val requiredPermissions: Set<String> by lazy {
        readPermissions + writePermissions
    }

    fun getStatus(context: Context): HealthConnectStatus = when (HealthConnectClient.getSdkStatus(context)) {
        HealthConnectClient.SDK_AVAILABLE -> HealthConnectStatus.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectStatus.UPDATE_REQUIRED
        else -> HealthConnectStatus.NOT_SUPPORTED
    }

    private fun getClientOrNull(context: Context): HealthConnectClient? {
        if (getStatus(context) != HealthConnectStatus.AVAILABLE) return null
        return runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull()
    }

    suspend fun getGrantedPermissions(context: Context): Set<String> {
        val client = getClientOrNull(context) ?: return emptySet()
        return runCatching {
            client.permissionController.getGrantedPermissions()
        }.getOrDefault(emptySet())
    }

    suspend fun hasAllPermissions(context: Context): Boolean {
        val granted = getGrantedPermissions(context)
        return granted.isNotEmpty() && granted.containsAll(requiredPermissions)
    }

    suspend fun readTodaySnapshot(context: Context): HealthConnectSnapshot? {
        val client = getClientOrNull(context) ?: return null
        return runCatching {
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

    suspend fun writeNutrition(context: Context, entry: FoodEntryEntity): Boolean {
        val client = getClientOrNull(context) ?: return false
        return runCatching {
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

    suspend fun writeWeight(context: Context, date: String, weightKg: Double): Boolean {
        val client = getClientOrNull(context) ?: return false
        return runCatching {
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
