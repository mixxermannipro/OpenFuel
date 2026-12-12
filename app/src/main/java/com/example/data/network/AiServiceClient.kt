package com.example.data.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.data.local.AiCorrectionEntity
import com.example.data.local.LocalProductCatalog
import com.example.data.model.AiErrorKind
import com.example.data.model.AiEstimatedItem
import com.example.data.model.AiEstimationResult
import com.example.data.model.AiModelInfo
import com.example.data.model.AiProvider
import com.example.data.model.AiServiceException
import com.example.data.model.MealSuggestion
import com.example.data.model.MicroNutrients
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID
import java.util.concurrent.TimeUnit

class AiServiceClient(
    private val context: Context,
    private val localCatalog: LocalProductCatalog,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) {

    suspend fun fetchFreeTierModels(provider: AiProvider, apiKey: String): Result<List<AiModelInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (apiKey.isBlank()) throw AiServiceException(AiErrorKind.MISSING_KEY)
                try {
                    when (provider) {
                        AiProvider.GOOGLE -> fetchGoogleFreeModels(apiKey)
                        AiProvider.GROQ -> fetchGroqFreeModels(apiKey)
                    }
                } catch (e: AiServiceException) {
                    throw e
                } catch (e: UnknownHostException) {
                    throw AiServiceException(AiErrorKind.NETWORK, e.message.orEmpty())
                } catch (e: SocketTimeoutException) {
                    throw AiServiceException(AiErrorKind.NETWORK, e.message.orEmpty())
                } catch (e: IOException) {
                    throw AiServiceException(AiErrorKind.NETWORK, e.message.orEmpty())
                }
            }
        }

    private fun fetchGoogleFreeModels(apiKey: String): List<AiModelInfo> {
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey")
            .get()
            .build()

        httpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throw mapHttpError(res.code)
            }
            val body = res.body?.string().orEmpty()
            val root = JSONObject(body)
            val arr = root.optJSONArray("models") ?: JSONArray()

            val result = mutableListOf<AiModelInfo>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("name", "").removePrefix("models/")
                val lower = id.lowercase()

                val methods = obj.optJSONArray("supportedGenerationMethods")
                var supportsGenerate = false
                if (methods != null) {
                    for (m in 0 until methods.length()) {
                        if (methods.optString(m) == "generateContent") {
                            supportsGenerate = true
                            break
                        }
                    }
                }
                if (!supportsGenerate) continue

                val isFreeFamily = (lower.contains("gemini") && lower.contains("flash")) ||
                    lower.startsWith("gemma")
                val isExcluded = lower.contains("tts") ||
                    lower.contains("audio") ||
                    lower.contains("image") ||
                    lower.contains("embedding") ||
                    lower.contains("robotics") ||
                    lower.contains("computer-use") ||
                    lower.contains("thinking") ||
                    lower.contains("pro") ||
                    lower.contains("ultra")

                if (isFreeFamily && !isExcluded) {
                    val display = obj.optString("displayName", id).ifBlank { id }
                    val vision = !lower.startsWith("gemma") || lower.contains("3")
                    result.add(AiModelInfo(id = id, displayName = display, supportsVision = vision))
                }
            }

            return result.sortedWith(
                compareByDescending<AiModelInfo> { it.id.contains("2.5-flash") && !it.id.contains("lite") }
                    .thenByDescending { it.id.contains("2.5-flash-lite") }
                    .thenByDescending { it.id.contains("2.0-flash") }
                    .thenByDescending { it.id.startsWith("gemini") }
                    .thenBy { it.id }
            )
        }
    }

    private fun fetchGroqFreeModels(apiKey: String): List<AiModelInfo> {
        val req = Request.Builder()
            .url("https://api.groq.com/openai/v1/models")
            .header("Authorization", "Bearer $apiKey")
            .get()
            .build()

        httpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throw mapHttpError(res.code)
            }
            val body = res.body?.string().orEmpty()
            val root = JSONObject(body)
            val arr = root.optJSONArray("data") ?: JSONArray()

            val result = mutableListOf<AiModelInfo>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                if (id.isBlank()) continue
                if (!obj.optBoolean("active", true)) continue

                val lower = id.lowercase()
                val isNonChat = lower.contains("whisper") ||
                    lower.contains("tts") ||
                    lower.contains("guard") ||
                    lower.contains("playai") ||
                    lower.contains("orpheus") ||
                    lower.contains("prompt-guard") ||
                    lower.contains("safeguard") ||
                    lower.contains("distil-whisper")
                if (isNonChat) continue

                val vision = lower.contains("vision") || lower.contains("scout") || lower.contains("maverick")
                result.add(AiModelInfo(id = id, displayName = id.substringAfterLast("/"), supportsVision = vision))
            }

            return result.sortedWith(
                compareByDescending<AiModelInfo> { it.id.contains("llama-3.3-70b") }
                    .thenByDescending { it.supportsVision }
                    .thenByDescending { it.id.contains("llama-4") }
                    .thenBy { it.id }
            )
        }
    }

    suspend fun estimateMeal(
        provider: AiProvider,
        modelId: String,
        apiKey: String,
        userText: String,
        photoUri: Uri?,
        isLabelScan: Boolean = false,
        correctionLookup: suspend (String) -> AiCorrectionEntity? = { null },
        onPhase: (String, Float) -> Unit
    ): AiEstimationResult = withContext(Dispatchers.IO) {
        val startNs = System.nanoTime()
        val trimmedText = userText.trim()

        if (!isLabelScan && photoUri == null && trimmedText.isNotBlank()) {
            onPhase("1/3 · Local DB…", 0.16f)
            val localExact = tryDirectLocalMatch(trimmedText, correctionLookup)
            if (localExact != null) {
                val elapsed = (System.nanoTime() - startNs) / 1_000_000_000.0
                return@withContext AiEstimationResult(
                    items = listOf(localExact),
                    durationSeconds = elapsed.coerceAtLeast(0.1),
                    providerUsed = provider,
                    modelUsed = "Local DB",
                    assumptions = emptyList()
                )
            }
        }

        val jpegBase64: String? = if (photoUri != null) {
            onPhase("1/3 · Image…", 0.25f)
            encodeResizedJpegBase64(photoUri, maxSide = if (isLabelScan) 1400 else 1024)
        } else null

        val systemPrompt = if (isLabelScan) LABEL_SCAN_SYSTEM_PROMPT else SYSTEM_PROMPT
        val promptText = if (isLabelScan) {
            if (trimmedText.isNotBlank()) "Lies die Nährwerttabelle je 100 g exakt vom Foto ab. Zusatzinfo: $trimmedText. Nur JSON."
            else "Lies die Nährwerttabelle je 100 g exakt vom Etikett-Foto ab. Nur JSON."
        } else {
            buildUserPrompt(trimmedText, hasImage = jpegBase64 != null)
        }

        val rawJsonResponse = executeWithRetry(
            provider = provider,
            modelId = modelId,
            apiKey = apiKey,
            systemPrompt = systemPrompt,
            promptText = promptText,
            jpegBase64 = jpegBase64,
            onPhase = onPhase
        )

        onPhase("3/3 · Verify…", 0.88f)

        val (items, assumptions) = parseAndEnrichItems(
            rawResponse = rawJsonResponse,
            isLabelScan = isLabelScan,
            correctionLookup = correctionLookup
        )
        if (items.isEmpty()) {
            throw AiServiceException(AiErrorKind.EMPTY_RESPONSE)
        }

        val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.1)
        AiEstimationResult(
            items = items,
            durationSeconds = elapsedSec,
            providerUsed = provider,
            modelUsed = modelId,
            assumptions = if (isLabelScan) emptyList() else assumptions
        )
    }

    suspend fun suggestMealsForRemainingMacros(
        provider: AiProvider,
        modelId: String,
        apiKey: String,
        remainingKcal: Int,
        remainingProteinG: Int,
        remainingCarbsG: Int,
        remainingFatG: Int,
        languageCode: String = "de"
    ): List<MealSuggestion> = withContext(Dispatchers.IO) {
        val langHint = when (languageCode) {
            "en" -> "Answer in English."
            "es" -> "Responde en español."
            "fr" -> "Réponds en français."
            "it" -> "Rispondi in italiano."
            "tr" -> "Türkçe yanıt ver."
            else -> "Antworte auf Deutsch."
        }
        val prompt = """
Remaining budget today: ${remainingKcal.coerceAtLeast(0)} kcal, Protein ${remainingProteinG.coerceAtLeast(0)} g, Carbs ${remainingCarbsG.coerceAtLeast(0)} g, Fat ${remainingFatG.coerceAtLeast(0)} g.
Give exactly 3 practical everyday meal or snack ideas that fit the remaining budget well. $langHint
JSON only, no prose:
{"suggestions":[{"title":"string","description":"string (max 90 chars)","portion_g":number,"kcal":number,"protein_g":number,"carbs_g":number,"fat_g":number}]}
        """.trimIndent()

        val raw = executeWithRetry(
            provider = provider,
            modelId = modelId,
            apiKey = apiKey,
            systemPrompt = "You are a calm nutrition planner. Output strictly valid JSON.",
            promptText = prompt,
            jpegBase64 = null,
            onPhase = { _, _ -> }
        )
        val root = runCatching { JSONObject(extractJsonObject(raw)) }
            .getOrElse { throw AiServiceException(AiErrorKind.EMPTY_RESPONSE) }
        val arr = root.optJSONArray("suggestions") ?: JSONArray()
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("title").trim()
                if (title.isBlank()) continue
                add(
                    MealSuggestion(
                        title = title,
                        description = o.optString("description").trim(),
                        portionGrams = o.optDouble("portion_g", 250.0).coerceAtLeast(20.0),
                        kcal = o.optInt("kcal", 0).coerceAtLeast(0),
                        proteinG = o.optInt("protein_g", 0).coerceAtLeast(0),
                        carbsG = o.optInt("carbs_g", 0).coerceAtLeast(0),
                        fatG = o.optInt("fat_g", 0).coerceAtLeast(0)
                    )
                )
            }
        }
    }

    private suspend fun executeWithRetry(
        provider: AiProvider,
        modelId: String,
        apiKey: String,
        systemPrompt: String,
        promptText: String,
        jpegBase64: String?,
        onPhase: (String, Float) -> Unit
    ): String {
        val retryDelaysMs = longArrayOf(1800L, 3500L, 5500L)
        var lastError: Exception? = null
        for (attempt in 0..retryDelaysMs.size) {
            try {
                if (attempt == 0) {
                    onPhase("2/3 · ${provider.displayName}…", 0.55f)
                } else {
                    onPhase("Retry ${attempt}/${retryDelaysMs.size} · ${provider.displayName}…", 0.62f)
                }
                return when (provider) {
                    AiProvider.GOOGLE -> callGoogleGemini(apiKey, modelId, systemPrompt, promptText, jpegBase64)
                    AiProvider.GROQ -> callGroqChat(apiKey, modelId, systemPrompt, promptText, jpegBase64)
                }
            } catch (e: RetryableAiException) {
                lastError = e
                if (attempt < retryDelaysMs.size) {
                    val waitSec = retryDelaysMs[attempt] / 1000.0
                    onPhase("HTTP ${e.code} · ${"%.1f".format(waitSec)} s…", 0.48f)
                    delay(retryDelaysMs[attempt])
                } else {
                    val kind = if (e.code == 429) AiErrorKind.RATE_LIMIT else AiErrorKind.OVERLOADED
                    throw AiServiceException(kind)
                }
            } catch (e: AiServiceException) {
                throw e
            } catch (e: UnknownHostException) {
                throw AiServiceException(AiErrorKind.NETWORK, e.message.orEmpty())
            } catch (e: SocketTimeoutException) {
                throw AiServiceException(AiErrorKind.NETWORK, e.message.orEmpty())
            } catch (e: IOException) {
                throw AiServiceException(AiErrorKind.NETWORK, e.message.orEmpty())
            }
        }
        throw (lastError ?: AiServiceException(AiErrorKind.EMPTY_RESPONSE))
    }

    private suspend fun tryDirectLocalMatch(
        input: String,
        correctionLookup: suspend (String) -> AiCorrectionEntity?
    ): AiEstimatedItem? {
        val lower = input.lowercase()
        if (lower.contains(",") || lower.contains(" und ") || lower.contains(" and ") || lower.contains(" + ") || lower.contains(" mit ")) {
            return null
        }
        val qtyRegex = Regex("^(\\d+(?:[.,]\\d+)?)\\s*(g|ml|x|stück|pcs)?\\s+(.+)$", RegexOption.IGNORE_CASE)
        val match = qtyRegex.find(input)
        val queryName: String
        val explicitGrams: Double?
        val countMultiplier: Double

        if (match != null) {
            val number = match.groupValues[1].replace(",", ".").toDoubleOrNull() ?: 1.0
            val unit = match.groupValues[2].lowercase()
            queryName = match.groupValues[3].trim()
            if (unit == "g" || unit == "ml") {
                explicitGrams = number
                countMultiplier = 1.0
            } else {
                explicitGrams = null
                countMultiplier = number
            }
        } else {
            queryName = input
            explicitGrams = null
            countMultiplier = 1.0
        }

        // Check user's remembered correction first
        val learned = correctionLookup(queryName)
        if (learned != null) {
            val grams = explicitGrams ?: (learned.preferredGrams * countMultiplier)
            return AiEstimatedItem(
                id = UUID.randomUUID().toString(),
                name = learned.displayName,
                brand = "",
                portionGrams = grams,
                kcalPer100g = learned.kcalPer100g,
                proteinPer100g = learned.proteinPer100g,
                carbsPer100g = learned.carbsPer100g,
                fatPer100g = learned.fatPer100g,
                fiberPer100g = null,
                sugarPer100g = null,
                saltPer100g = null,
                microsPer100g = MicroNutrients.EMPTY,
                matchedLocalDb = false,
                fromUserCorrection = true
            )
        }

        val local = localCatalog.matchForAiItem(queryName, null) ?: return null
        val grams = explicitGrams ?: (local.defaultGrams * countMultiplier)
        return AiEstimatedItem(
            id = UUID.randomUUID().toString(),
            name = local.name,
            brand = "${local.brand} · ${local.market}",
            portionGrams = grams,
            kcalPer100g = local.kcal,
            proteinPer100g = local.protein,
            carbsPer100g = local.carbs,
            fatPer100g = local.fat,
            fiberPer100g = local.fiber,
            sugarPer100g = local.sugar,
            saltPer100g = local.salt,
            microsPer100g = local.micros,
            matchedLocalDb = true
        )
    }

    private fun callGoogleGemini(
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        promptText: String,
        jpegBase64: String?
    ): String {
        val parts = JSONArray()
        parts.put(JSONObject().put("text", promptText))
        if (jpegBase64 != null) {
            parts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().put("mime_type", "image/jpeg").put("data", jpegBase64)
                )
            )
        }

        val isGemma = modelId.lowercase().startsWith("gemma")
        val payload = JSONObject().apply {
            if (isGemma) {
                val combined = JSONArray().apply {
                    put(JSONObject().put("text", "$systemPrompt\n\n$promptText"))
                    if (jpegBase64 != null) {
                        put(
                            JSONObject().put(
                                "inline_data",
                                JSONObject().put("mime_type", "image/jpeg").put("data", jpegBase64)
                            )
                        )
                    }
                }
                put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", combined)))
                put("generationConfig", JSONObject().put("temperature", 0.1).put("maxOutputTokens", 1800))
            } else {
                put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
                put(
                    "generationConfig",
                    JSONObject()
                        .put("temperature", 0.1)
                        .put("responseMimeType", "application/json")
                        .put("maxOutputTokens", 1800)
                )
            }
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$apiKey"
        val req = Request.Builder().url(url).post(payload.toString().toRequestBody(JSON_MEDIA_TYPE)).build()

        httpClient.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (res.code in RETRYABLE_CODES) throw RetryableAiException(res.code, "HTTP ${res.code}")
            if (!res.isSuccessful) throw mapHttpError(res.code)
            val root = runCatching { JSONObject(body) }.getOrElse { throw AiServiceException(AiErrorKind.EMPTY_RESPONSE) }
            val candidates = root.optJSONArray("candidates") ?: throw AiServiceException(AiErrorKind.EMPTY_RESPONSE)
            val resParts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                ?: throw AiServiceException(AiErrorKind.EMPTY_RESPONSE)
            val text = buildString {
                for (i in 0 until resParts.length()) {
                    append(resParts.optJSONObject(i)?.optString("text", "").orEmpty())
                }
            }
            if (text.isBlank()) throw AiServiceException(AiErrorKind.EMPTY_RESPONSE)
            return text
        }
    }

    private fun callGroqChat(
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        promptText: String,
        jpegBase64: String?
    ): String {
        val messages = JSONArray()
        messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        if (jpegBase64 != null) {
            val contentArr = JSONArray().apply {
                put(JSONObject().put("type", "text").put("text", promptText))
                put(
                    JSONObject()
                        .put("type", "image_url")
                        .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$jpegBase64"))
                )
            }
            messages.put(JSONObject().put("role", "user").put("content", contentArr))
        } else {
            messages.put(JSONObject().put("role", "user").put("content", promptText))
        }

        val payload = JSONObject().apply {
            put("model", modelId)
            put("messages", messages)
            put("temperature", 0.1)
            put("max_tokens", 1800)
            put("response_format", JSONObject().put("type", "json_object"))
        }

        val req = Request.Builder()
            .url("https://api.groq.com/openai/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (res.code in RETRYABLE_CODES) throw RetryableAiException(res.code, "HTTP ${res.code}")
            if (!res.isSuccessful) throw mapHttpError(res.code)
            val root = runCatching { JSONObject(body) }.getOrElse { throw AiServiceException(AiErrorKind.EMPTY_RESPONSE) }
            val choices = root.optJSONArray("choices") ?: throw AiServiceException(AiErrorKind.EMPTY_RESPONSE)
            val text = choices.optJSONObject(0)?.optJSONObject("message")?.optString("content", "").orEmpty()
            if (text.isBlank()) throw AiServiceException(AiErrorKind.EMPTY_RESPONSE)
            return text
        }
    }

    private suspend fun parseAndEnrichItems(
        rawResponse: String,
        isLabelScan: Boolean,
        correctionLookup: suspend (String) -> AiCorrectionEntity?
    ): Pair<List<AiEstimatedItem>, List<String>> {
        val root = runCatching { JSONObject(extractJsonObject(rawResponse)) }
            .getOrElse { throw AiServiceException(AiErrorKind.EMPTY_RESPONSE) }
        val arr = root.optJSONArray("items") ?: JSONArray()
        val assumptionsArr = root.optJSONArray("assumptions")
        val assumptions = buildList {
            if (assumptionsArr != null) {
                for (i in 0 until assumptionsArr.length()) {
                    val s = assumptionsArr.optString(i).trim()
                    if (s.isNotBlank()) add(s)
                }
            }
        }

        val result = mutableListOf<AiEstimatedItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name", "").trim().ifBlank { if (isLabelScan) "Produkt" else "" }
            if (name.isBlank()) continue
            val brand = obj.optString("brand", "").trim()
            val portionG = obj.optDouble("portion_g", 100.0).takeIf { !it.isNaN() && it > 0.0 } ?: 100.0

            val mObj = obj.optJSONObject("micros_100g") ?: obj.optJSONObject("micros")
            val micros = MicroNutrients(
                vitAUg = mObj?.optNullableDouble("vit_a_ug"),
                vitCMg = mObj?.optNullableDouble("vit_c_mg"),
                vitDUg = mObj?.optNullableDouble("vit_d_ug"),
                vitEMg = mObj?.optNullableDouble("vit_e_mg"),
                vitKUg = mObj?.optNullableDouble("vit_k_ug"),
                vitB1Mg = mObj?.optNullableDouble("vit_b1_mg"),
                vitB2Mg = mObj?.optNullableDouble("vit_b2_mg"),
                vitB3Mg = mObj?.optNullableDouble("vit_b3_mg"),
                vitB6Mg = mObj?.optNullableDouble("vit_b6_mg"),
                vitB12Ug = mObj?.optNullableDouble("vit_b12_ug"),
                folatUg = mObj?.optNullableDouble("folat_ug"),
                calciumMg = mObj?.optNullableDouble("calcium_mg"),
                eisenMg = mObj?.optNullableDouble("eisen_mg"),
                magnesiumMg = mObj?.optNullableDouble("magnesium_mg"),
                kaliumMg = mObj?.optNullableDouble("kalium_mg"),
                natriumMg = mObj?.optNullableDouble("natrium_mg"),
                zinkMg = mObj?.optNullableDouble("zink_mg"),
                phosphorMg = mObj?.optNullableDouble("phosphor_mg"),
                jodUg = mObj?.optNullableDouble("jod_ug"),
                selenUg = mObj?.optNullableDouble("selen_ug")
            )

            // 1. Apply saved user correction if available (for meal estimates)
            if (!isLabelScan) {
                val learned = correctionLookup(name)
                if (learned != null) {
                    result.add(
                        AiEstimatedItem(
                            id = UUID.randomUUID().toString(),
                            name = learned.displayName,
                            brand = brand,
                            portionGrams = portionG,
                            kcalPer100g = learned.kcalPer100g,
                            proteinPer100g = learned.proteinPer100g,
                            carbsPer100g = learned.carbsPer100g,
                            fatPer100g = learned.fatPer100g,
                            fiberPer100g = obj.optNullableDouble("fiber_100g"),
                            sugarPer100g = obj.optNullableDouble("sugar_100g"),
                            saltPer100g = obj.optNullableDouble("salt_100g"),
                            microsPer100g = micros,
                            matchedLocalDb = false,
                            fromLabelScan = false,
                            fromUserCorrection = true
                        )
                    )
                    continue
                }

                // 2. Cross-check verified local German product DB
                val localMatch = localCatalog.matchForAiItem(name, brand.ifBlank { null })
                if (localMatch != null) {
                    result.add(
                        AiEstimatedItem(
                            id = UUID.randomUUID().toString(),
                            name = localMatch.name,
                            brand = "${localMatch.brand} · ${localMatch.market}",
                            portionGrams = portionG,
                            kcalPer100g = localMatch.kcal,
                            proteinPer100g = localMatch.protein,
                            carbsPer100g = localMatch.carbs,
                            fatPer100g = localMatch.fat,
                            fiberPer100g = localMatch.fiber,
                            sugarPer100g = localMatch.sugar,
                            saltPer100g = localMatch.salt,
                            microsPer100g = localMatch.micros,
                            matchedLocalDb = true
                        )
                    )
                    continue
                }
            }

            result.add(
                AiEstimatedItem(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    brand = brand,
                    portionGrams = portionG,
                    kcalPer100g = obj.optDouble("kcal_100g", 0.0).coerceAtLeast(0.0),
                    proteinPer100g = obj.optDouble("protein_100g", 0.0).coerceAtLeast(0.0),
                    carbsPer100g = obj.optDouble("carbs_100g", 0.0).coerceAtLeast(0.0),
                    fatPer100g = obj.optDouble("fat_100g", 0.0).coerceAtLeast(0.0),
                    fiberPer100g = obj.optNullableDouble("fiber_100g"),
                    sugarPer100g = obj.optNullableDouble("sugar_100g"),
                    saltPer100g = obj.optNullableDouble("salt_100g"),
                    microsPer100g = micros,
                    matchedLocalDb = false,
                    fromLabelScan = isLabelScan
                )
            )
        }
        return result to assumptions
    }

    private fun mapHttpError(code: Int): AiServiceException = when (code) {
        400, 401, 403 -> AiServiceException(AiErrorKind.INVALID_KEY, "HTTP $code")
        429 -> AiServiceException(AiErrorKind.RATE_LIMIT, "HTTP 429")
        in 500..599 -> AiServiceException(AiErrorKind.OVERLOADED, "HTTP $code")
        else -> AiServiceException(AiErrorKind.NETWORK, "HTTP $code")
    }

    private fun encodeResizedJpegBase64(uri: Uri, maxSide: Int): String? {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        val original = stream.use { BitmapFactory.decodeStream(it) } ?: return null
        val scale = minOf(maxSide.toFloat() / original.width, maxSide.toFloat() / original.height, 1f)
        val bitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                original,
                (original.width * scale).toInt().coerceAtLeast(1),
                (original.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else original
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, baos)
        if (bitmap !== original) bitmap.recycle()
        original.recycle()
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    }

    private fun buildUserPrompt(userText: String, hasImage: Boolean): String = when {
        hasImage && userText.isNotBlank() -> "Analysiere das Foto mit Hinweis: \"$userText\". Antworte nur als JSON."
        hasImage -> "Analysiere alle sichtbaren Lebensmittel auf dem Foto. Antworte nur als JSON."
        else -> "Schätze Nährwerte für: \"$userText\". Antworte nur als JSON."
    }

    private fun extractJsonObject(raw: String): String {
        val cleaned = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        return if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
    }

    private fun JSONObject.optNullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val v = optDouble(key, Double.NaN)
        return if (v.isNaN() || v < 0.0) null else v
    }

    private class RetryableAiException(val code: Int, msg: String) : IOException(msg)

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val RETRYABLE_CODES = setOf(429, 500, 502, 503, 504)

        val SYSTEM_PROMPT = """
Du bist eine präzise, ehrliche Nährwert-Engine für den deutschen und bayerischen Markt.
ANTWORTE AUSSCHLIESSLICH mit gültigem JSON im vorgegebenen Schema. KEIN Fließtext, KEINE Erklärungen, KEIN Markdown.
Alle Nährwerte streng je 100 g angeben, plus geschätztes Portionsgewicht in Gramm (portion_g).
Bayerische & deutsche Standardportionen verwenden wenn keine Menge genannt ist:
- Breze/Laugenbreze: 85 g
- Weißwurst (1 Stück): 60 g
- Leberkäs-Semmel: 180 g
- Kaisersemmel/Brötchen: 55 g
- Halbe Bier: 500 g, Maß Bier: 1000 g
Bei Markenprodukten (Edeka, Aldi Süd, Lidl, Netto, Norma, deutsche Marken) nur echte Etikett- oder Standard-Datenbankwerte nutzen.
Versteckte Kalorien wie Bratöl, Butter oder Soßen ehrlich im Feld "assumptions" (Array kurzer Strings) nennen, falls angenommen.
Unbekannte Werte strikt als null ausgeben, NIEMALS Werte erfinden.
Exaktes JSON-Schema:
{"assumptions":["kurze Annahme zu Öl/Soße/Portion"],"items":[{"name":"string","brand":"string","portion_g":number,"kcal_100g":number,"protein_100g":number,"carbs_100g":number,"fat_100g":number,"fiber_100g":number|null,"sugar_100g":number|null,"salt_100g":number|null,"micros_100g":{"vit_a_ug":number|null,"vit_c_mg":number|null,"vit_d_ug":number|null,"vit_e_mg":number|null,"vit_k_ug":number|null,"vit_b1_mg":number|null,"vit_b2_mg":number|null,"vit_b3_mg":number|null,"vit_b6_mg":number|null,"vit_b12_ug":number|null,"folat_ug":number|null,"calcium_mg":number|null,"eisen_mg":number|null,"magnesium_mg":number|null,"kalium_mg":number|null,"natrium_mg":number|null,"zink_mg":number|null,"phosphor_mg":number|null,"jod_ug":number|null,"selen_ug":number|null}}]}
        """.trimIndent()

        val LABEL_SCAN_SYSTEM_PROMPT = """
Du bist ein präziser OCR-Scanner für Nährwert-Etiketten (Nährwerttabellen auf Verpackungen).
Lies die gedruckten Werte JE 100 g (oder 100 ml) EXAKT vom Foto ab. Nichts schätzen, nichts erfinden.
Alle nicht auf dem Etikett aufgedruckten Werte MÜSSEN strikt null sein.
Wenn eine Portionsgröße (z. B. 1 Becher = 200 g) aufgedruckt ist, gib sie als portion_g an, sonst 100.
ANTWORTE AUSSCHLIESSLICH mit gültigem JSON im selben Schema ohne Fließtext:
{"assumptions":[],"items":[{"name":"Produktname vom Etikett oder 'Produkt'","brand":"Marke oder ''","portion_g":number,"kcal_100g":number,"protein_100g":number,"carbs_100g":number,"fat_100g":number,"fiber_100g":number|null,"sugar_100g":number|null,"salt_100g":number|null,"micros_100g":{"vit_a_ug":number|null,"vit_c_mg":number|null,"vit_d_ug":number|null,"vit_e_mg":number|null,"vit_k_ug":number|null,"vit_b1_mg":number|null,"vit_b2_mg":number|null,"vit_b3_mg":number|null,"vit_b6_mg":number|null,"vit_b12_ug":number|null,"folat_ug":number|null,"calcium_mg":number|null,"eisen_mg":number|null,"magnesium_mg":number|null,"kalium_mg":number|null,"natrium_mg":number|null,"zink_mg":number|null,"phosphor_mg":number|null,"jod_ug":number|null,"selen_ug":number|null}}]}
        """.trimIndent()
    }
}
