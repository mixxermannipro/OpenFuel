package com.example.data.local

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.domain.EnergyUnit
import com.example.domain.LabelNutritionNormalizer
import com.example.domain.NutritionBasis
import com.example.domain.SaltUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToLong

enum class BackupImportMode {
    MERGE,
    REPLACE
}

data class BackupImportPreview(
    val rawJson: String,
    val schemaVersion: Int,
    val exportedAt: Long,
    val hasProfile: Boolean,
    val totalEntries: Int,
    val newEntries: Int,
    val duplicateEntries: Int,
    val totalRecipes: Int,
    val newRecipes: Int,
    val totalPersonalProducts: Int,
    val newPersonalProducts: Int,
    val totalWeights: Int,
    val newWeights: Int,
    val totalActivities: Int,
    val newActivities: Int,
    val totalRestDays: Int
) {
    val totalItemsInFile: Int
        get() = totalEntries + totalRecipes + totalPersonalProducts + totalWeights + totalActivities + totalRestDays

    val totalNewItemsInMerge: Int
        get() = newEntries + newRecipes + newPersonalProducts + newWeights + newActivities
}

data class BackupImportResult(
    val addedEntries: Int,
    val skippedDuplicates: Int,
    val importedRecipes: Int,
    val importedPersonalProducts: Int,
    val importedWeights: Int,
    val importedActivities: Int,
    val mode: BackupImportMode
) {
    val totalImported: Int
        get() = addedEntries + importedRecipes + importedPersonalProducts + importedWeights + importedActivities
}

private data class ParsedBackupPayload(
    val schemaVersion: Int,
    val exportedAt: Long,
    val profile: UserProfileEntity?,
    val entries: List<FoodEntryEntity>,
    val weights: List<WeightLogEntity>,
    val activities: List<DailyActivityEntity>,
    val recipes: List<RecipeEntity>,
    val personalProducts: List<PersonalProductEntity>,
    val restDays: List<String>
)

class BackupManager(
    private val context: Context,
    private val db: AppDatabase
) {
    suspend fun exportJson(targetUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val (json, count) = buildExportJson()
            context.contentResolver.openOutputStream(targetUri)?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(json)
            } ?: error("Datei konnte nicht geschrieben werden")
            count
        }
    }

    suspend fun exportJsonString(): String = withContext(Dispatchers.IO) {
        buildExportJson().first
    }

    private suspend fun buildExportJson(): Pair<String, Int> {
        val profile = db.userProfileDao().getProfileOnce()
        val entries = db.foodEntryDao().getAllEntriesOnce()
        val weights = db.weightLogDao().getAllWeightsOnce()
        val activities = db.dailyActivityDao().getAllOnce()
        val recipes = db.recipeDao().getAllOnce()
        val restDays = db.restDayDao().getAllOnce()
        val personalProducts = db.personalProductDao().getAllOnce()

        // Note: API keys are stored strictly in EncryptedSharedPreferences (SecureApiKeyVault)
        // and are NEVER exported in backups or CSV files.
        val root = JSONObject().apply {
            put("app", "OpenFuel")
            put("schemaVersion", 4)
            put("exportedAt", System.currentTimeMillis())
            if (profile != null) {
                put(
                    "profile",
                    JSONObject()
                        .put("age", profile.resolvedAge())
                        .put("birthDate", profile.birthDate ?: JSONObject.NULL)
                        .put("heightCm", profile.heightCm)
                        .put("weightKg", profile.weightKg)
                        .put("sex", profile.sex)
                        .put("activityFactor", profile.activityFactor)
                        .put("calorieDelta", profile.calorieDelta)
                        .put("goalEnabled", profile.goalEnabled)
                        .put("adaptiveEnabled", profile.adaptiveEnabled)
                )
            }
            put("foodEntries", JSONArray().apply {
                entries.forEach { e ->
                    put(
                        JSONObject()
                            .put("date", e.date)
                            .put("mealType", e.mealType)
                            .put("name", e.name)
                            .put("brand", e.brand)
                            .put("barcode", e.barcode ?: JSONObject.NULL)
                            .put("portionGrams", e.portionGrams)
                            .put("unitSymbol", e.unitSymbol)
                            .put("calories", e.calories)
                            .put("protein", if (e.proteinUnknown) JSONObject.NULL else e.protein)
                            .put("carbs", if (e.carbsUnknown) JSONObject.NULL else e.carbs)
                            .put("fat", if (e.fatUnknown) JSONObject.NULL else e.fat)
                            .put("proteinUnknown", e.proteinUnknown)
                            .put("carbsUnknown", e.carbsUnknown)
                            .put("fatUnknown", e.fatUnknown)
                            .put("fiber", e.fiber ?: JSONObject.NULL)
                            .put("sugar", e.sugar ?: JSONObject.NULL)
                            .put("salt", e.salt ?: JSONObject.NULL)
                            .put("microsJson", e.microsJson ?: JSONObject.NULL)
                            .put("source", e.source)
                            .put("createdAt", e.createdAt)
                    )
                }
            })
            put("weights", JSONArray().apply {
                weights.forEach { w ->
                    put(
                        JSONObject()
                            .put("date", w.date)
                            .put("weightKg", w.weightKg)
                            .put("bodyFatPercent", w.bodyFatPercent ?: JSONObject.NULL)
                            .put("updatedAt", w.updatedAt)
                    )
                }
            })
            put("activities", JSONArray().apply {
                activities.forEach { a ->
                    put(
                        JSONObject()
                            .put("date", a.date)
                            .put("activeCalories", a.activeCalories)
                            .put("manualOverride", a.manualOverride)
                            .put("healthConnectActiveCalories", a.healthConnectActiveCalories)
                            .put("steps", a.steps)
                    )
                }
            })
            put("recipes", JSONArray().apply {
                recipes.forEach { r ->
                    put(
                        JSONObject()
                            .put("name", r.name)
                            .put("servings", r.servings)
                            .put("ingredientsSummary", r.ingredientsSummary)
                            .put("totalGrams", r.totalGrams)
                            .put("totalCalories", r.totalCalories)
                            .put("totalProtein", r.totalProtein)
                            .put("totalCarbs", r.totalCarbs)
                            .put("totalFat", r.totalFat)
                            .put("totalFiber", r.totalFiber ?: JSONObject.NULL)
                            .put("totalSugar", r.totalSugar ?: JSONObject.NULL)
                            .put("totalSalt", r.totalSalt ?: JSONObject.NULL)
                            .put("microsJson", r.microsJson ?: JSONObject.NULL)
                    )
                }
            })
            put("personalProducts", JSONArray().apply {
                personalProducts.forEach { p ->
                    put(
                        JSONObject()
                            .put("barcode", p.barcode ?: JSONObject.NULL)
                            .put("name", p.name)
                            .put("brand", p.brand)
                            .put("nutritionBasis", p.nutritionBasis)
                            .put("servingSizeAmount", p.servingSizeAmount)
                            .put("servingUnit", p.servingUnit)
                            .put("preferredEnergyUnit", p.preferredEnergyUnit)
                            .put("preferredSaltUnit", p.preferredSaltUnit)
                            .put("kcalPer100", p.kcalPer100)
                            .put("proteinPer100", p.proteinPer100 ?: JSONObject.NULL)
                            .put("carbsPer100", p.carbsPer100 ?: JSONObject.NULL)
                            .put("fatPer100", p.fatPer100 ?: JSONObject.NULL)
                            .put("fiberPer100", p.fiberPer100 ?: JSONObject.NULL)
                            .put("sugarPer100", p.sugarPer100 ?: JSONObject.NULL)
                            .put("saltPer100", p.saltPer100 ?: JSONObject.NULL)
                            .put("microsJson", p.microsJson ?: JSONObject.NULL)
                            .put("createdAt", p.createdAt)
                            .put("updatedAt", p.updatedAt)
                    )
                }
            })
            put("restDays", JSONArray().apply { restDays.forEach { put(it) } })
        }

        val count = entries.size + weights.size + recipes.size + personalProducts.size + activities.size
        return root.toString(2) to count
    }

    suspend fun exportCsv(targetUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val entries = db.foodEntryDao().getAllEntriesOnce()
            val sb = StringBuilder()
            sb.appendLine("date,meal,name,brand,amount,unit,kcal,protein_g,carbs_g,fat_g,fiber_g,sugar_g,salt_g,source")
            entries.forEach { e ->
                fun esc(s: String) = "\"${s.replace("\"", "\"\"")}\""
                sb.appendLine(
                    listOf(
                        e.date,
                        e.mealType,
                        esc(e.name),
                        esc(e.brand),
                        String.format(Locale.US, "%.1f", e.portionGrams),
                        e.unitSymbol,
                        String.format(Locale.US, "%.1f", e.calories),
                        e.knownProtein?.let { String.format(Locale.US, "%.1f", it) }.orEmpty(),
                        e.knownCarbs?.let { String.format(Locale.US, "%.1f", it) }.orEmpty(),
                        e.knownFat?.let { String.format(Locale.US, "%.1f", it) }.orEmpty(),
                        e.fiber?.let { String.format(Locale.US, "%.1f", it) }.orEmpty(),
                        e.sugar?.let { String.format(Locale.US, "%.1f", it) }.orEmpty(),
                        e.salt?.let { String.format(Locale.US, "%.1f", it) }.orEmpty(),
                        e.source
                    ).joinToString(",")
                )
            }
            context.contentResolver.openOutputStream(targetUri)?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(sb.toString())
            } ?: error("CSV-Datei konnte nicht geschrieben werden")
            entries.size
        }
    }

    /**
     * Reads, validates, and previews a JSON backup file WITHOUT modifying any local data.
     */
    suspend fun inspectJson(sourceUri: Uri): Result<BackupImportPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(sourceUri)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("Backup-Datei konnte nicht gelesen werden")
            inspectJsonString(raw).getOrThrow()
        }
    }

    suspend fun inspectJsonString(raw: String): Result<BackupImportPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = parseAndValidatePayload(raw)

            val existingEntries = db.foodEntryDao().getAllEntriesOnce().mapTo(HashSet()) { entryFingerprint(it) }
            val existingRecipes = db.recipeDao().getAllOnce().mapTo(HashSet()) { recipeFingerprint(it) }
            val existingProducts = db.personalProductDao().getAllOnce()
            val existingBarcodes = existingProducts.mapNotNull { it.barcode }.toHashSet()
            val existingProductNames = existingProducts.mapTo(HashSet()) { productNameKey(it.name, it.brand) }
            val existingWeightDates = db.weightLogDao().getAllWeightsOnce().mapTo(HashSet()) { it.date }
            val existingActivityDates = db.dailyActivityDao().getAllOnce().mapTo(HashSet()) { it.date }

            val seenEntryKeys = HashSet(existingEntries)
            var newEntries = 0
            var dupEntries = 0
            payload.entries.forEach { e ->
                if (seenEntryKeys.add(entryFingerprint(e))) newEntries++ else dupEntries++
            }

            val seenRecipeKeys = HashSet(existingRecipes)
            var newRecipes = 0
            payload.recipes.forEach { r ->
                if (seenRecipeKeys.add(recipeFingerprint(r))) newRecipes++
            }

            var newProducts = 0
            payload.personalProducts.forEach { p ->
                val exists = (p.barcode != null && p.barcode in existingBarcodes) ||
                    productNameKey(p.name, p.brand) in existingProductNames
                if (!exists) newProducts++
            }

            val newWeights = payload.weights.count { it.date !in existingWeightDates }
            val newActivities = payload.activities.count { it.date !in existingActivityDates }

            BackupImportPreview(
                rawJson = raw,
                schemaVersion = payload.schemaVersion,
                exportedAt = payload.exportedAt,
                hasProfile = payload.profile != null,
                totalEntries = payload.entries.size,
                newEntries = newEntries,
                duplicateEntries = dupEntries,
                totalRecipes = payload.recipes.size,
                newRecipes = newRecipes,
                totalPersonalProducts = payload.personalProducts.size,
                newPersonalProducts = newProducts,
                totalWeights = payload.weights.size,
                newWeights = newWeights,
                totalActivities = payload.activities.size,
                newActivities = newActivities,
                totalRestDays = payload.restDays.size
            )
        }
    }

    /**
     * Applies a validated JSON backup atomically inside a Room transaction.
     * - [BackupImportMode.MERGE]: adds only missing records, creating 0 duplicates on repeat imports.
     * - [BackupImportMode.REPLACE]: clears local tables first ONLY when explicitly chosen by the user.
     */
    suspend fun applyImport(raw: String, mode: BackupImportMode): Result<BackupImportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = parseAndValidatePayload(raw)

            db.withTransaction {
                if (mode == BackupImportMode.REPLACE) {
                    clearAllTablesInternal()
                }

                // Profile
                payload.profile?.let { importedProfile ->
                    val existing = db.userProfileDao().getProfileOnce()
                    if (mode == BackupImportMode.REPLACE || existing == null) {
                        db.userProfileDao().upsert(importedProfile)
                    }
                }

                // Food entries (deduplicated by deterministic fingerprint)
                val existingEntryFingerprints = db.foodEntryDao().getAllEntriesOnce()
                    .mapTo(HashSet()) { entryFingerprint(it) }
                val entriesToInsert = mutableListOf<FoodEntryEntity>()
                var skippedDups = 0
                payload.entries.forEach { entry ->
                    val fp = entryFingerprint(entry)
                    if (existingEntryFingerprints.add(fp)) {
                        entriesToInsert.add(entry)
                    } else {
                        skippedDups++
                    }
                }
                if (entriesToInsert.isNotEmpty()) {
                    db.foodEntryDao().insertAll(entriesToInsert)
                }

                // Weights (primary key = date)
                val existingWeights = db.weightLogDao().getAllWeightsOnce().associateBy { it.date }
                var importedWeights = 0
                payload.weights.forEach { w ->
                    if (mode == BackupImportMode.REPLACE || w.date !in existingWeights) {
                        db.weightLogDao().upsert(w)
                        importedWeights++
                    }
                }

                // Activities (primary key = date)
                val existingActivities = db.dailyActivityDao().getAllOnce().associateBy { it.date }
                var importedActivities = 0
                payload.activities.forEach { a ->
                    if (mode == BackupImportMode.REPLACE || a.date !in existingActivities) {
                        db.dailyActivityDao().upsert(a)
                        importedActivities++
                    }
                }

                // Recipes (deduplicated by deterministic fingerprint)
                val existingRecipeFingerprints = db.recipeDao().getAllOnce()
                    .mapTo(HashSet()) { recipeFingerprint(it) }
                var importedRecipes = 0
                payload.recipes.forEach { r ->
                    if (existingRecipeFingerprints.add(recipeFingerprint(r))) {
                        db.recipeDao().upsert(r)
                        importedRecipes++
                    }
                }

                // Personal products (barcode or name+brand deduplication)
                var importedPersonalProducts = 0
                payload.personalProducts.forEach { p ->
                    val existing = if (p.barcode != null) {
                        db.personalProductDao().findByBarcode(p.barcode)
                    } else {
                        db.personalProductDao().findByNameAndBrand(p.name, p.brand)
                    }
                    if (mode == BackupImportMode.REPLACE || existing == null) {
                        db.personalProductDao().upsert(
                            p.copy(id = existing?.id ?: 0, createdAt = existing?.createdAt ?: p.createdAt)
                        )
                        importedPersonalProducts++
                    }
                }

                // Rest days (primary key = date)
                payload.restDays.forEach { d ->
                    db.restDayDao().upsert(RestDayEntity(date = d))
                }

                BackupImportResult(
                    addedEntries = entriesToInsert.size,
                    skippedDuplicates = skippedDups,
                    importedRecipes = importedRecipes,
                    importedPersonalProducts = importedPersonalProducts,
                    importedWeights = importedWeights,
                    importedActivities = importedActivities,
                    mode = mode
                )
            }
        }
    }

    suspend fun importJson(sourceUri: Uri, mode: BackupImportMode = BackupImportMode.MERGE): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(sourceUri)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("Backup-Datei konnte nicht gelesen werden")
            applyImport(raw, mode).getOrThrow().totalImported
        }
    }

    suspend fun importJsonString(raw: String, mode: BackupImportMode = BackupImportMode.MERGE): Int = withContext(Dispatchers.IO) {
        applyImport(raw, mode).getOrThrow().totalImported
    }

    /**
     * Permanently deletes all local Room data on this device.
     * Does NOT touch separate exported backup files, external AI providers, or Health Connect.
     */
    suspend fun deleteAllLocalData() = withContext(Dispatchers.IO) {
        db.withTransaction {
            clearAllTablesInternal()
        }
    }

    private suspend fun clearAllTablesInternal() {
        db.foodEntryDao().deleteAll()
        db.dailyActivityDao().deleteAll()
        db.weightLogDao().deleteAll()
        db.userProfileDao().deleteAll()
        db.favoriteFoodDao().deleteAll()
        db.recipeDao().deleteAll()
        db.restDayDao().deleteAll()
        db.dailyWaterDao().deleteAll()
        db.aiCorrectionDao().deleteAll()
        db.personalProductDao().deleteAll()
    }

    private fun parseAndValidatePayload(raw: String): ParsedBackupPayload {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || !trimmed.startsWith("{")) {
            throw IllegalArgumentException("Ungültige JSON-Backup-Datei")
        }
        val root = JSONObject(trimmed)

        val appName = root.optString("app", "")
        val hasKnownSection = root.has("foodEntries") || root.has("profile") ||
            root.has("weights") || root.has("recipes") || root.has("personalProducts") ||
            root.has("activities") || root.has("restDays")
        if (!hasKnownSection) {
            throw IllegalArgumentException("Keine gültigen OpenFuel-Sicherungsdaten gefunden")
        }
        if (appName.isNotBlank() && !appName.equals("OpenFuel", ignoreCase = true) && !appName.equals("KlarKal", ignoreCase = true)) {
            throw IllegalArgumentException("Unbekanntes Backup-Format: $appName")
        }

        // Strict structural type checks: if a known array field exists with wrong type, reject completely
        listOf("foodEntries", "weights", "activities", "recipes", "personalProducts", "restDays").forEach { key ->
            if (root.has(key) && !root.isNull(key) && root.optJSONArray(key) == null) {
                throw IllegalArgumentException("Defekter Abschnitt '$key' in der Backup-Datei")
            }
        }
        if (root.has("profile") && !root.isNull("profile") && root.optJSONObject("profile") == null) {
            throw IllegalArgumentException("Defekter Abschnitt 'profile' in der Backup-Datei")
        }

        val schemaVersion = root.optInt("schemaVersion", 1)
        val exportedAt = root.optLong("exportedAt", 0L)

        val profile = root.optJSONObject("profile")?.let { p ->
            val importedBirth = p.optString("birthDate").takeIf { it.isNotBlank() && it != "null" }
            val importedAge = UserProfileEntity.calculateAgeFromIso(importedBirth) ?: p.optInt("age", 30)
            val goalEnabled = if (p.has("goalEnabled")) p.optBoolean("goalEnabled", true) else true
            UserProfileEntity(
                age = importedAge.coerceIn(14, 105),
                birthDate = importedBirth,
                heightCm = p.optInt("heightCm", 178).coerceIn(100, 250),
                weightKg = p.optDouble("weightKg", 80.0).takeIf { it.isFinite() && it > 20.0 } ?: 80.0,
                sex = if (p.optString("sex", "MALE") == "FEMALE") "FEMALE" else "MALE",
                activityFactor = p.optDouble("activityFactor", 1.25).takeIf { it.isFinite() && it in 1.0..2.5 } ?: 1.25,
                calorieDelta = p.optInt("calorieDelta", -500).coerceIn(-1000, 800),
                onboardingCompleted = true,
                goalEnabled = goalEnabled,
                adaptiveEnabled = p.optBoolean("adaptiveEnabled", false)
            )
        }

        val entries = buildList {
            val arr = root.optJSONArray("foodEntries") ?: return@buildList
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i)
                    ?: throw IllegalArgumentException("Defekter Eintrag an Position $i")
                val date = o.optString("date").trim()
                val name = o.optString("name").trim()
                if (!ISO_DATE_REGEX.matches(date) || name.isEmpty()) {
                    throw IllegalArgumentException("Ungültiger Tagebucheintrag an Position $i")
                }
                val portion = o.optNullableBackupDouble("portionGrams")
                    ?.takeIf { it > 0.0 } ?: 100.0
                val calories = o.optNullableBackupDouble("calories")
                    ?.takeIf { it >= 0.0 } ?: throw IllegalArgumentException("Ungültige Kalorien an Position $i")
                val unitSymbol = if (o.optString("unitSymbol", "g").equals("ml", ignoreCase = true)) "ml" else "g"
                val proteinRaw = o.optNullableBackupDouble("protein")
                val carbsRaw = o.optNullableBackupDouble("carbs")
                val fatRaw = o.optNullableBackupDouble("fat")
                val proteinUnknown = o.optBoolean("proteinUnknown", proteinRaw == null)
                val carbsUnknown = o.optBoolean("carbsUnknown", carbsRaw == null)
                val fatUnknown = o.optBoolean("fatUnknown", fatRaw == null)
                add(
                    FoodEntryEntity(
                        date = date,
                        mealType = o.optString("mealType", "SNACKS"),
                        name = name,
                        brand = o.optString("brand", ""),
                        barcode = o.optString("barcode").takeIf { it.isNotBlank() && it != "null" },
                        portionGrams = portion,
                        unitSymbol = unitSymbol,
                        calories = calories,
                        protein = (proteinRaw ?: 0.0).coerceAtLeast(0.0),
                        carbs = (carbsRaw ?: 0.0).coerceAtLeast(0.0),
                        fat = (fatRaw ?: 0.0).coerceAtLeast(0.0),
                        proteinUnknown = proteinUnknown,
                        carbsUnknown = carbsUnknown,
                        fatUnknown = fatUnknown,
                        fiber = o.optNullableBackupDouble("fiber"),
                        sugar = o.optNullableBackupDouble("sugar"),
                        salt = o.optNullableBackupDouble("salt"),
                        microsJson = o.optString("microsJson").takeIf { it.isNotBlank() && it != "null" },
                        source = o.optString("source", "MANUAL"),
                        createdAt = o.optLong("createdAt", 0L)
                    )
                )
            }
        }

        val weights = buildList {
            val arr = root.optJSONArray("weights") ?: return@buildList
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val date = o.optString("date").trim()
                val kg = o.optNullableBackupDouble("weightKg") ?: continue
                if (ISO_DATE_REGEX.matches(date) && kg in 20.0..400.0) {
                    add(
                        WeightLogEntity(
                            date = date,
                            weightKg = kg,
                            bodyFatPercent = o.optNullableBackupDouble("bodyFatPercent"),
                            updatedAt = o.optLong("updatedAt", 0L)
                        )
                    )
                }
            }
        }

        val activities = buildList {
            val arr = root.optJSONArray("activities") ?: return@buildList
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val date = o.optString("date").trim()
                if (ISO_DATE_REGEX.matches(date)) {
                    add(
                        DailyActivityEntity(
                            date = date,
                            activeCalories = o.optInt("activeCalories", 0).coerceAtLeast(0),
                            manualOverride = o.optBoolean("manualOverride", false),
                            healthConnectActiveCalories = o.optInt("healthConnectActiveCalories", 0).coerceAtLeast(0),
                            steps = o.optInt("steps", 0).coerceAtLeast(0)
                        )
                    )
                }
            }
        }

        val recipes = buildList {
            val arr = root.optJSONArray("recipes") ?: return@buildList
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name").trim()
                if (name.isBlank()) continue
                add(
                    RecipeEntity(
                        name = name,
                        servings = o.optInt("servings", 1).coerceAtLeast(1),
                        ingredientsSummary = o.optString("ingredientsSummary", ""),
                        totalGrams = o.optNullableBackupDouble("totalGrams")?.takeIf { it > 0.0 } ?: 300.0,
                        totalCalories = (o.optNullableBackupDouble("totalCalories") ?: 0.0).coerceAtLeast(0.0),
                        totalProtein = (o.optNullableBackupDouble("totalProtein") ?: 0.0).coerceAtLeast(0.0),
                        totalCarbs = (o.optNullableBackupDouble("totalCarbs") ?: 0.0).coerceAtLeast(0.0),
                        totalFat = (o.optNullableBackupDouble("totalFat") ?: 0.0).coerceAtLeast(0.0),
                        totalFiber = o.optNullableBackupDouble("totalFiber"),
                        totalSugar = o.optNullableBackupDouble("totalSugar"),
                        totalSalt = o.optNullableBackupDouble("totalSalt"),
                        microsJson = o.optString("microsJson").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }

        val personalProducts = buildList {
            val arr = root.optJSONArray("personalProducts") ?: return@buildList
            val now = System.currentTimeMillis()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name").trim()
                val kcal = o.optNullableBackupDouble("kcalPer100") ?: continue
                if (name.isBlank() || kcal < 0.0) continue
                val barcode = LabelNutritionNormalizer.normalizeBarcode(
                    o.optString("barcode").takeIf { it.isNotBlank() && it != "null" }
                )
                val basis = NutritionBasis.fromKey(o.optString("nutritionBasis", "PER_100G"))
                val servingSize = o.optNullableBackupDouble("servingSizeAmount")?.takeIf { it > 0.0 } ?: 100.0
                val servingUnit = if (o.optString("servingUnit", "g").equals("ml", ignoreCase = true)) "ml" else "g"
                add(
                    PersonalProductEntity(
                        barcode = barcode,
                        name = name,
                        brand = o.optString("brand", "").trim(),
                        nutritionBasis = basis.storageKey,
                        servingSizeAmount = servingSize,
                        servingUnit = servingUnit,
                        preferredEnergyUnit = EnergyUnit.fromKey(o.optString("preferredEnergyUnit", "KCAL")).storageKey,
                        preferredSaltUnit = SaltUnit.fromKey(o.optString("preferredSaltUnit", "G")).storageKey,
                        kcalPer100 = kcal,
                        proteinPer100 = o.optNullableBackupDouble("proteinPer100"),
                        carbsPer100 = o.optNullableBackupDouble("carbsPer100"),
                        fatPer100 = o.optNullableBackupDouble("fatPer100"),
                        fiberPer100 = o.optNullableBackupDouble("fiberPer100"),
                        sugarPer100 = o.optNullableBackupDouble("sugarPer100"),
                        saltPer100 = o.optNullableBackupDouble("saltPer100"),
                        microsJson = o.optString("microsJson").takeIf { it.isNotBlank() && it != "null" },
                        createdAt = o.optLong("createdAt", now),
                        updatedAt = o.optLong("updatedAt", now)
                    )
                )
            }
        }

        val restDays = buildList {
            val arr = root.optJSONArray("restDays") ?: return@buildList
            for (i in 0 until arr.length()) {
                val d = arr.optString(i).trim()
                if (ISO_DATE_REGEX.matches(d)) add(d)
            }
        }

        return ParsedBackupPayload(
            schemaVersion = schemaVersion,
            exportedAt = exportedAt,
            profile = profile,
            entries = entries,
            weights = weights,
            activities = activities,
            recipes = recipes,
            personalProducts = personalProducts,
            restDays = restDays
        )
    }

    private fun entryFingerprint(e: FoodEntryEntity): String {
        fun r1(v: Double) = (v * 10.0).roundToLong()
        return listOf(
            e.date,
            e.mealType,
            e.name.trim().lowercase(Locale.ROOT),
            e.brand.trim().lowercase(Locale.ROOT),
            e.barcode.orEmpty(),
            r1(e.portionGrams),
            e.unitSymbol,
            r1(e.calories),
            if (e.proteinUnknown) "U" else r1(e.protein).toString(),
            if (e.carbsUnknown) "U" else r1(e.carbs).toString(),
            if (e.fatUnknown) "U" else r1(e.fat).toString(),
            e.source,
            e.createdAt
        ).joinToString("|")
    }

    private fun recipeFingerprint(r: RecipeEntity): String {
        fun r1(v: Double) = (v * 10.0).roundToLong()
        return listOf(
            r.name.trim().lowercase(Locale.ROOT),
            r.servings,
            r1(r.totalGrams),
            r1(r.totalCalories)
        ).joinToString("|")
    }

    private fun productNameKey(name: String, brand: String): String =
        "${name.trim().lowercase(Locale.ROOT)}|${brand.trim().lowercase(Locale.ROOT)}"

    private fun JSONObject.optNullableBackupDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val v = optDouble(key, Double.NaN)
        return if (v.isNaN() || !v.isFinite()) null else v
    }

    companion object {
        private val ISO_DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")
    }
}
