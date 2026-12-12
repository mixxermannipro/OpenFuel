package com.example.data.local

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

class BackupManager(
    private val context: Context,
    private val db: AppDatabase
) {
    suspend fun exportJson(targetUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val profile = db.userProfileDao().getProfileOnce() ?: UserProfileEntity()
            val entries = db.foodEntryDao().getAllEntriesOnce()
            val weights = db.weightLogDao().getAllWeightsOnce()
            val activities = db.dailyActivityDao().getAllOnce()
            val recipes = db.recipeDao().getAllOnce()
            val restDays = db.restDayDao().getAllOnce()

            val root = JSONObject().apply {
                put("app", "OpenFuel")
                put("schemaVersion", 3)
                put("exportedAt", System.currentTimeMillis())
                put(
                    "profile",
                    JSONObject()
                        .put("age", profile.resolvedAge())
                        .put("birthDate", profile.birthDate)
                        .put("heightCm", profile.heightCm)
                        .put("weightKg", profile.weightKg)
                        .put("sex", profile.sex)
                        .put("activityFactor", profile.activityFactor)
                        .put("calorieDelta", profile.calorieDelta)
                        .put("adaptiveEnabled", profile.adaptiveEnabled)
                )
                put("foodEntries", JSONArray().apply {
                    entries.forEach { e ->
                        put(
                            JSONObject()
                                .put("date", e.date)
                                .put("mealType", e.mealType)
                                .put("name", e.name)
                                .put("brand", e.brand)
                                .put("barcode", e.barcode)
                                .put("portionGrams", e.portionGrams)
                                .put("calories", e.calories)
                                .put("protein", e.protein)
                                .put("carbs", e.carbs)
                                .put("fat", e.fat)
                                .put("fiber", e.fiber)
                                .put("sugar", e.sugar)
                                .put("salt", e.salt)
                                .put("microsJson", e.microsJson)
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
                                .put("bodyFatPercent", w.bodyFatPercent)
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
                                .put("totalFiber", r.totalFiber)
                                .put("totalSugar", r.totalSugar)
                                .put("totalSalt", r.totalSalt)
                                .put("microsJson", r.microsJson)
                        )
                    }
                })
                put("restDays", JSONArray().apply { restDays.forEach { put(it) } })
            }

            context.contentResolver.openOutputStream(targetUri)?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(root.toString(2))
            } ?: error("Datei konnte nicht geschrieben werden")

            entries.size + weights.size + recipes.size
        }
    }

    suspend fun exportCsv(targetUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val entries = db.foodEntryDao().getAllEntriesOnce()
            val sb = StringBuilder()
            sb.appendLine("date,meal,name,brand,grams,kcal,protein_g,carbs_g,fat_g,fiber_g,sugar_g,salt_g,source")
            entries.forEach { e ->
                fun esc(s: String) = "\"${s.replace("\"", "\"\"")}\""
                sb.appendLine(
                    listOf(
                        e.date,
                        e.mealType,
                        esc(e.name),
                        esc(e.brand),
                        String.format(Locale.US, "%.1f", e.portionGrams),
                        String.format(Locale.US, "%.1f", e.calories),
                        String.format(Locale.US, "%.1f", e.protein),
                        String.format(Locale.US, "%.1f", e.carbs),
                        String.format(Locale.US, "%.1f", e.fat),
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

    suspend fun importJson(sourceUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(sourceUri)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("Backup-Datei konnte nicht gelesen werden")
            val root = JSONObject(raw)
            var count = 0

            root.optJSONObject("profile")?.let { p ->
                val cur = db.userProfileDao().getProfileOnce() ?: UserProfileEntity()
                val importedBirth = p.optString("birthDate").takeIf { it.isNotBlank() && it != "null" } ?: cur.birthDate
                val importedAge = UserProfileEntity.calculateAgeFromIso(importedBirth) ?: p.optInt("age", cur.age)
                db.userProfileDao().upsert(
                    cur.copy(
                        age = importedAge,
                        birthDate = importedBirth,
                        heightCm = p.optInt("heightCm", cur.heightCm),
                        weightKg = p.optDouble("weightKg", cur.weightKg),
                        sex = p.optString("sex", cur.sex),
                        activityFactor = p.optDouble("activityFactor", cur.activityFactor),
                        calorieDelta = p.optInt("calorieDelta", cur.calorieDelta),
                        adaptiveEnabled = p.optBoolean("adaptiveEnabled", cur.adaptiveEnabled),
                        onboardingCompleted = true
                    )
                )
            }

            root.optJSONArray("foodEntries")?.let { arr ->
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            FoodEntryEntity(
                                date = o.optString("date"),
                                mealType = o.optString("mealType", "SNACKS"),
                                name = o.optString("name"),
                                brand = o.optString("brand", ""),
                                barcode = o.optString("barcode").ifBlank { null },
                                portionGrams = o.optDouble("portionGrams", 100.0),
                                calories = o.optDouble("calories", 0.0),
                                protein = o.optDouble("protein", 0.0),
                                carbs = o.optDouble("carbs", 0.0),
                                fat = o.optDouble("fat", 0.0),
                                fiber = if (o.isNull("fiber")) null else o.optDouble("fiber"),
                                sugar = if (o.isNull("sugar")) null else o.optDouble("sugar"),
                                salt = if (o.isNull("salt")) null else o.optDouble("salt"),
                                microsJson = o.optString("microsJson").ifBlank { null },
                                source = o.optString("source", "MANUAL"),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                    }
                }
                if (list.isNotEmpty()) {
                    db.foodEntryDao().insertAll(list)
                    count += list.size
                }
            }

            root.optJSONArray("weights")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val date = o.optString("date")
                    if (date.isNotBlank()) {
                        db.weightLogDao().upsert(
                            WeightLogEntity(
                                date = date,
                                weightKg = o.optDouble("weightKg", 80.0),
                                bodyFatPercent = if (o.isNull("bodyFatPercent")) null else o.optDouble("bodyFatPercent"),
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                        count++
                    }
                }
            }

            root.optJSONArray("recipes")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name")
                    if (name.isNotBlank()) {
                        db.recipeDao().upsert(
                            RecipeEntity(
                                name = name,
                                servings = o.optInt("servings", 1).coerceAtLeast(1),
                                ingredientsSummary = o.optString("ingredientsSummary", ""),
                                totalGrams = o.optDouble("totalGrams", 300.0),
                                totalCalories = o.optDouble("totalCalories", 0.0),
                                totalProtein = o.optDouble("totalProtein", 0.0),
                                totalCarbs = o.optDouble("totalCarbs", 0.0),
                                totalFat = o.optDouble("totalFat", 0.0),
                                totalFiber = if (o.isNull("totalFiber")) null else o.optDouble("totalFiber"),
                                totalSugar = if (o.isNull("totalSugar")) null else o.optDouble("totalSugar"),
                                totalSalt = if (o.isNull("totalSalt")) null else o.optDouble("totalSalt"),
                                microsJson = o.optString("microsJson").ifBlank { null }
                            )
                        )
                        count++
                    }
                }
            }

            root.optJSONArray("restDays")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val d = arr.optString(i)
                    if (d.isNotBlank()) db.restDayDao().upsert(RestDayEntity(date = d))
                }
            }

            count
        }
    }
}
