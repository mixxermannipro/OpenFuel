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
import com.example.data.model.AiProtocol
import com.example.data.model.AiProvider
import com.example.data.model.AiServiceException
import com.example.data.model.MealSuggestion
import com.example.data.model.MicroNutrients
import com.example.domain.EnergyUnit
import com.example.domain.LabelNutritionDraft
import com.example.domain.LabelNutritionNormalizer
import com.example.domain.NutritionBasis
import com.example.domain.SaltUnit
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

    suspend fun fetchFreeTierModels(
        provider: AiProvider,
        apiKey: String,
        customBaseUrl: String = ""
    ): Result<List<AiModelInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (provider.requiresApiKey && apiKey.isBlank()) {
                    throw AiServiceException(AiErrorKind.MISSING_KEY)
                }
                val baseUrl = resolveBaseUrl(provider, customBaseUrl)
                try {
                    when (provider.protocol) {
                        AiProtocol.GOOGLE_GEMINI -> fetchGoogleFreeModels(apiKey)
                        AiProtocol.ANTHROPIC_MESSAGES -> fetchAnthropicModels(apiKey, baseUrl)
                        AiProtocol.OPENAI_COMPATIBLE -> fetchOpenAiCompatibleModels(provider, apiKey, baseUrl)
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

    internal fun resolveBaseUrl(provider: AiProvider, customBaseUrl: String): String {
        val raw = if (provider == AiProvider.CUSTOM) customBaseUrl.trim() else provider.baseUrl
        val normalized = raw.trimEnd('/')
        if (normalized.isBlank() || (!normalized.startsWith("https://") && !normalized.startsWith("http://"))) {
            throw AiServiceException(AiErrorKind.NETWORK, "Invalid endpoint URL")
        }
        return normalized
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

    private fun fetchAnthropicModels(apiKey: String, baseUrl: String): List<AiModelInfo> {
        val req = Request.Builder()
            .url("$baseUrl/models")
            .header("x-api-key", apiKey)
            .header("anthropic-version", ANTHROPIC_VERSION)
            .get()
            .build()

        httpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throw mapHttpError(res.code)
            }
            val body = res.body?.string().orEmpty()
            val root = runCatching { JSONObject(body) }.getOrNull()
            val arr = root?.optJSONArray("data") ?: JSONArray()
            val result = mutableListOf<AiModelInfo>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                if (id.isBlank()) continue
                val display = obj.optString("display_name", id).ifBlank { id }
                result.add(AiModelInfo(id = id, displayName = display, supportsVision = true))
            }
            if (result.isEmpty()) {
                return listOf(
                    AiModelInfo("claude-3-5-haiku-latest", "Claude 3.5 Haiku", true),
                    AiModelInfo("claude-3-7-sonnet-latest", "Claude 3.7 Sonnet", true),
                    AiModelInfo("claude-sonnet-4-20250514", "Claude Sonnet 4", true)
                )
            }
            return result.sortedWith(
                compareByDescending<AiModelInfo> { it.id.contains("haiku") }
                    .thenByDescending { it.id.contains("sonnet") }
                    .thenBy { it.id }
            )
        }
    }

    private fun fetchOpenAiCompatibleModels(
        provider: AiProvider,
        apiKey: String,
        baseUrl: String
    ): List<AiModelInfo> {
        val reqBuilder = Request.Builder()
            .url("$baseUrl/models")
            .get()
        if (apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer $apiKey")
        }
        if (provider == AiProvider.OPENROUTER) {
            reqBuilder.header("HTTP-Referer", OPENROUTER_REFERER)
            reqBuilder.header("X-Title", OPENROUTER_TITLE)
        }

        httpClient.newCall(reqBuilder.build()).execute().use { res ->
            if (!res.isSuccessful) {
                throw mapHttpError(res.code)
            }
            val body = res.body?.string().orEmpty().trim()
            val arr: JSONArray = when {
                body.startsWith("[") -> runCatching { JSONArray(body) }.getOrElse { JSONArray() }
                else -> runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: JSONArray()
            }

            val result = mutableListOf<AiModelInfo>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                if (id.isBlank()) continue
                if (!obj.optBoolean("active", true)) continue

                val lower = id.lowercase()
                val isNonChat = lower.contains("whisper") ||
                    lower.contains("tts") ||
                    lower.contains("embedding") ||
                    lower.contains("embed") ||
                    lower.contains("moderation") ||
                    lower.contains("dall-e") ||
                    lower.contains("sora") ||
                    lower.contains("realtime") ||
                    lower.contains("transcribe") ||
                    lower.contains("guard") ||
                    lower.contains("playai") ||
                    lower.contains("orpheus") ||
                    lower.contains("safeguard") ||
                    lower.contains("rerank") ||
                    lower.contains("flux") ||
                    lower.contains("stable-diffusion")
                if (isNonChat) continue

                if (provider == AiProvider.OPENAI) {
                    val isChatFamily = lower.startsWith("gpt-4") ||
                        lower.startsWith("gpt-5") ||
                        lower.startsWith("o1") ||
                        lower.startsWith("o3") ||
                        lower.startsWith("o4") ||
                        lower.startsWith("chatgpt")
                    if (!isChatFamily || lower.contains("audio") || lower.contains("search")) continue
                }

                val vision = detectVisionSupport(provider, id, obj)
                val rawName = obj.optString("name", "").trim()
                val displayName = when {
                    rawName.isNotBlank() -> rawName
                    else -> id.substringAfterLast("/")
                }
                result.add(AiModelInfo(id = id, displayName = displayName, supportsVision = vision))
            }

            if (result.isEmpty()) {
                return listOf(
                    AiModelInfo(
                        id = provider.defaultFallbackModel,
                        displayName = provider.defaultFallbackModel,
                        supportsVision = true
                    )
                )
            }

            return when (provider) {
                AiProvider.OPENROUTER -> result.sortedWith(
                    compareByDescending<AiModelInfo> { it.id.endsWith(":free") && it.supportsVision }
                        .thenByDescending { it.id.contains("gemini-2.5-flash") || it.id.contains("gpt-4o-mini") || it.id.contains("claude-3.5-haiku") }
                        .thenByDescending { it.id.endsWith(":free") }
                        .thenByDescending { it.supportsVision }
                        .thenBy { it.id }
                ).take(40)

                AiProvider.OPENAI -> result.sortedWith(
                    compareByDescending<AiModelInfo> { it.id == "gpt-4o-mini" }
                        .thenByDescending { it.id.contains("gpt-4.1-mini") }
                        .thenByDescending { it.id.contains("gpt-4o") }
                        .thenByDescending { it.supportsVision }
                        .thenBy { it.id }
                )

                AiProvider.GROQ -> result.sortedWith(
                    compareByDescending<AiModelInfo> { it.id.contains("llama-3.3-70b") }
                        .thenByDescending { it.supportsVision }
                        .thenByDescending { it.id.contains("llama-4") }
                        .thenBy { it.id }
                )

                AiProvider.MISTRAL -> result.sortedWith(
                    compareByDescending<AiModelInfo> { it.id.contains("pixtral") }
                        .thenByDescending { it.id.contains("mistral-small") }
                        .thenByDescending { it.supportsVision }
                        .thenBy { it.id }
                )

                else -> result.sortedWith(
                    compareByDescending<AiModelInfo> { it.id == provider.defaultFallbackModel }
                        .thenByDescending { it.supportsVision }
                        .thenBy { it.id }
                ).take(40)
            }
        }
    }

    private fun detectVisionSupport(provider: AiProvider, id: String, obj: JSONObject): Boolean {
        val arch = obj.optJSONObject("architecture")
        val modalities = arch?.optJSONArray("input_modalities")
        if (modalities != null) {
            for (m in 0 until modalities.length()) {
                if (modalities.optString(m).equals("image", ignoreCase = true)) return true
            }
            return false
        }
        val lower = id.lowercase()
        return when (provider) {
            AiProvider.OPENAI -> lower.contains("gpt-4o") || lower.contains("gpt-4.1") || lower.contains("gpt-5") || lower.contains("vision") || lower.startsWith("o4")
            AiProvider.MISTRAL -> lower.contains("pixtral") || lower.contains("mistral-small-3") || lower.contains("mistral-medium-3")
            AiProvider.XAI -> lower.contains("vision") || lower.contains("grok-2") || lower.contains("grok-3") || lower.contains("grok-4")
            else -> lower.contains("vision") ||
                lower.contains("scout") ||
                lower.contains("maverick") ||
                lower.contains("vl") ||
                lower.contains("pixtral") ||
                lower.contains("gemini") ||
                lower.contains("gpt-4o") ||
                lower.contains("claude") ||
                lower.contains("llava") ||
                lower.contains("minicpm")
        }
    }

    suspend fun estimateMeal(
        provider: AiProvider,
        modelId: String,
        apiKey: String,
        userText: String,
        photoUri: Uri?,
        isLabelScan: Boolean = false,
        labelBarcode: String? = null,
        customBaseUrl: String = "",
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
            val barcodeHint = LabelNutritionNormalizer.normalizeBarcode(labelBarcode)
                ?.let { " Barcode: $it." }.orEmpty()
            if (trimmedText.isNotBlank()) "Lies die Nährwerttabelle exakt vom Etikett-Foto ab (inkl. Bezugsbasis 100 g / 100 ml / Portion und Einheiten).$barcodeHint Zusatzinfo: $trimmedText. Nur JSON."
            else "Lies die Nährwerttabelle exakt vom Etikett-Foto ab (inkl. Bezugsbasis 100 g / 100 ml / Portion und Einheiten).$barcodeHint Nur JSON."
        } else {
            buildUserPrompt(trimmedText, hasImage = jpegBase64 != null)
        }

        val rawJsonResponse = executeWithRetry(
            provider = provider,
            modelId = modelId,
            apiKey = apiKey,
            customBaseUrl = customBaseUrl,
            systemPrompt = systemPrompt,
            promptText = promptText,
            jpegBase64 = jpegBase64,
            onPhase = onPhase
        )

        onPhase("3/3 · Verify…", 0.88f)

        val parsedLabelDraft = if (isLabelScan) {
            parseLabelDraftFromJson(rawJsonResponse, labelBarcode)
        } else null

        val (items, assumptions) = parseAndEnrichItems(
            rawResponse = rawJsonResponse,
            isLabelScan = isLabelScan,
            correctionLookup = correctionLookup
        )
        if (items.isEmpty() && parsedLabelDraft == null) {
            throw AiServiceException(AiErrorKind.EMPTY_RESPONSE)
        }

        val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.1)
        AiEstimationResult(
            items = items,
            durationSeconds = elapsedSec,
            providerUsed = provider,
            modelUsed = modelId,
            assumptions = if (isLabelScan) emptyList() else assumptions,
            labelDraft = parsedLabelDraft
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
        languageCode: String = "de",
        customBaseUrl: String = ""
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
            customBaseUrl = customBaseUrl,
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
        customBaseUrl: String,
        systemPrompt: String,
        promptText: String,
        jpegBase64: String?,
        onPhase: (String, Float) -> Unit
    ): String {
        val baseUrl = resolveBaseUrl(provider, customBaseUrl)
        val retryDelaysMs = longArrayOf(1800L, 3500L, 5500L)
        var lastError: Exception? = null
        for (attempt in 0..retryDelaysMs.size) {
            try {
                if (attempt == 0) {
                    onPhase("2/3 · ${provider.displayName}…", 0.55f)
                } else {
                    onPhase("Retry ${attempt}/${retryDelaysMs.size} · ${provider.displayName}…", 0.62f)
                }
                return when (provider.protocol) {
                    AiProtocol.GOOGLE_GEMINI -> callGoogleGemini(apiKey, modelId, systemPrompt, promptText, jpegBase64)
                    AiProtocol.ANTHROPIC_MESSAGES -> callAnthropicMessages(baseUrl, apiKey, modelId, systemPrompt, promptText, jpegBase64)
                    AiProtocol.OPENAI_COMPATIBLE -> callOpenAiCompatibleChat(provider, baseUrl, apiKey, modelId, systemPrompt, promptText, jpegBase64)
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
                fromUserCorrection = true,
                reusedSavedCorrection = true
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

    private fun callAnthropicMessages(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        promptText: String,
        jpegBase64: String?
    ): String {
        val contentArr = JSONArray().apply {
            if (jpegBase64 != null) {
                put(
                    JSONObject()
                        .put("type", "image")
                        .put(
                            "source",
                            JSONObject()
                                .put("type", "base64")
                                .put("media_type", "image/jpeg")
                                .put("data", jpegBase64)
                        )
                )
            }
            put(JSONObject().put("type", "text").put("text", promptText))
        }

        val payload = JSONObject().apply {
            put("model", modelId)
            put("max_tokens", 1800)
            put("temperature", 0.1)
            put("system", systemPrompt)
            put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", contentArr)))
        }

        val req = Request.Builder()
            .url("$baseUrl/messages")
            .header("x-api-key", apiKey)
            .header("anthropic-version", ANTHROPIC_VERSION)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (res.code in RETRYABLE_CODES) throw RetryableAiException(res.code, "HTTP ${res.code}")
            if (!res.isSuccessful) throw mapHttpError(res.code)
            val root = runCatching { JSONObject(body) }.getOrElse { throw AiServiceException(AiErrorKind.EMPTY_RESPONSE) }
            val blocks = root.optJSONArray("content") ?: throw AiServiceException(AiErrorKind.EMPTY_RESPONSE)
            val text = buildString {
                for (i in 0 until blocks.length()) {
                    val b = blocks.optJSONObject(i) ?: continue
                    if (b.optString("type") == "text") {
                        append(b.optString("text", ""))
                    }
                }
            }
            if (text.isBlank()) throw AiServiceException(AiErrorKind.EMPTY_RESPONSE)
            return text
        }
    }

    private fun callOpenAiCompatibleChat(
        provider: AiProvider,
        baseUrl: String,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        promptText: String,
        jpegBase64: String?,
        includeJsonFormat: Boolean = true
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
            if (includeJsonFormat && provider != AiProvider.CUSTOM) {
                put("response_format", JSONObject().put("type", "json_object"))
            }
        }

        val reqBuilder = Request.Builder()
            .url("$baseUrl/chat/completions")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
        if (apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer $apiKey")
        }
        if (provider == AiProvider.OPENROUTER) {
            reqBuilder.header("HTTP-Referer", OPENROUTER_REFERER)
            reqBuilder.header("X-Title", OPENROUTER_TITLE)
        }

        httpClient.newCall(reqBuilder.build()).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (res.code == 400 && includeJsonFormat && provider != AiProvider.CUSTOM) {
                return callOpenAiCompatibleChat(
                    provider = provider,
                    baseUrl = baseUrl,
                    apiKey = apiKey,
                    modelId = modelId,
                    systemPrompt = systemPrompt,
                    promptText = promptText,
                    jpegBase64 = jpegBase64,
                    includeJsonFormat = false
                )
            }
            if (res.code in RETRYABLE_CODES) throw RetryableAiException(res.code, "HTTP ${res.code}")
            if (!res.isSuccessful) throw mapHttpError(res.code)
            val root = runCatching { JSONObject(body) }.getOrElse { throw AiServiceException(AiErrorKind.EMPTY_RESPONSE) }
            val choices = root.optJSONArray("choices") ?: throw AiServiceException(AiErrorKind.EMPTY_RESPONSE)
            val messageObj = choices.optJSONObject(0)?.optJSONObject("message")
                ?: throw AiServiceException(AiErrorKind.EMPTY_RESPONSE)
            val rawContent = messageObj.opt("content")
            val text = when (rawContent) {
                is String -> rawContent
                is JSONArray -> buildString {
                    for (i in 0 until rawContent.length()) {
                        append(rawContent.optJSONObject(i)?.optString("text", "").orEmpty())
                    }
                }
                else -> ""
            }
            if (text.isBlank()) throw AiServiceException(AiErrorKind.EMPTY_RESPONSE)
            return text
        }
    }

    internal suspend fun parseAndEnrichItems(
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
                            fromUserCorrection = true,
                            reusedSavedCorrection = true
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
        private const val ANTHROPIC_VERSION = "2023-06-01"
        private const val OPENROUTER_REFERER = "https://github.com/openfuel"
        private const val OPENROUTER_TITLE = "OpenFuel"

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
Lies nur die tatsächlich lesbaren, gedruckten Werte vom Foto ab. Nichts schätzen, nichts erfinden.
Jeder nicht ablesbare oder fehlende Wert MUSS strikt null sein (niemals 0 erfinden).
Gib die erkannte Bezugsbasis exakt an: "PER_100G", "PER_100ML" oder "PER_SERVING".
Wenn eine Portionsgröße (z. B. 200 g oder 250 ml) ablesbar ist, gib serving_size und serving_unit ("g" oder "ml") an, sonst null.
Gib Energie als energy_kcal und/oder energy_kj an (wie auf dem Etikett gedruckt) und Salz als salt_g oder salt_mg.
ANTWORTE AUSSCHLIESSLICH mit gültigem JSON ohne Fließtext:
{"assumptions":[],"items":[{"name":"Produktname vom Etikett oder ''","brand":"Marke oder ''","basis":"PER_100G|PER_100ML|PER_SERVING","serving_size":number|null,"serving_unit":"g|ml","energy_kcal":number|null,"energy_kj":number|null,"protein":number|null,"carbs":number|null,"fat":number|null,"fiber":number|null,"sugar":number|null,"salt_g":number|null,"salt_mg":number|null,"micros_100g":{"vit_a_ug":number|null,"vit_c_mg":number|null,"vit_d_ug":number|null,"vit_e_mg":number|null,"vit_k_ug":number|null,"vit_b1_mg":number|null,"vit_b2_mg":number|null,"vit_b3_mg":number|null,"vit_b6_mg":number|null,"vit_b12_ug":number|null,"folat_ug":number|null,"calcium_mg":number|null,"eisen_mg":number|null,"magnesium_mg":number|null,"kalium_mg":number|null,"natrium_mg":number|null,"zink_mg":number|null,"phosphor_mg":number|null,"jod_ug":number|null,"selen_ug":number|null}}]}
        """.trimIndent()

        /**
         * Pure parser for AI label OCR JSON. Keeps unreadable/missing values strictly null
         * and preserves detected basis (100 g / 100 ml / serving) and units (kcal / kJ, g / mg).
         */
        fun parseLabelDraftFromJson(rawResponse: String, barcode: String? = null): LabelNutritionDraft? {
            val cleaned = rawResponse.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            val jsonText = if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
            val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
            val obj = root.optJSONArray("items")?.optJSONObject(0) ?: root

            fun JSONObject.optStrictDouble(vararg keys: String): Double? {
                for (key in keys) {
                    if (!has(key) || isNull(key)) continue
                    val rawVal = opt(key)
                    val parsed = when (rawVal) {
                        is Number -> rawVal.toDouble().takeIf { it.isFinite() && it >= 0.0 }
                        is String -> LabelNutritionNormalizer.parseOptionalDecimal(rawVal)
                        else -> null
                    }
                    if (parsed != null) return parsed
                }
                return null
            }

            val basis = NutritionBasis.fromKey(obj.optString("basis", "PER_100G"))
            val rawServingUnit = obj.optString("serving_unit", "").trim().lowercase()
            val servingUnit = when {
                rawServingUnit == "ml" || basis == NutritionBasis.PER_100ML -> "ml"
                else -> "g"
            }
            val servingSize = obj.optStrictDouble("serving_size", "portion_g")
                ?.takeIf { it > 0.0 }
                ?: if (basis == NutritionBasis.PER_SERVING) null else 100.0

            val kcal = obj.optStrictDouble("energy_kcal", "kcal_100g", "kcal")
            val kj = obj.optStrictDouble("energy_kj", "kj_100g", "kj")
            val (energyVal, energyUnit) = when {
                kcal != null -> kcal to EnergyUnit.KCAL
                kj != null -> kj to EnergyUnit.KJ
                else -> null to EnergyUnit.KCAL
            }

            val saltG = obj.optStrictDouble("salt_g", "salt_100g", "salt")
            val saltMg = obj.optStrictDouble("salt_mg")
            val (saltVal, saltUnit) = when {
                saltG != null -> saltG to SaltUnit.G
                saltMg != null -> saltMg to SaltUnit.MG
                else -> null to SaltUnit.G
            }

            val mObj = obj.optJSONObject("micros_100g") ?: obj.optJSONObject("micros")
            val micros = MicroNutrients(
                vitAUg = mObj?.optStrictDouble("vit_a_ug"),
                vitCMg = mObj?.optStrictDouble("vit_c_mg"),
                vitDUg = mObj?.optStrictDouble("vit_d_ug"),
                vitEMg = mObj?.optStrictDouble("vit_e_mg"),
                vitKUg = mObj?.optStrictDouble("vit_k_ug"),
                vitB1Mg = mObj?.optStrictDouble("vit_b1_mg"),
                vitB2Mg = mObj?.optStrictDouble("vit_b2_mg"),
                vitB3Mg = mObj?.optStrictDouble("vit_b3_mg"),
                vitB6Mg = mObj?.optStrictDouble("vit_b6_mg"),
                vitB12Ug = mObj?.optStrictDouble("vit_b12_ug"),
                folatUg = mObj?.optStrictDouble("folat_ug"),
                calciumMg = mObj?.optStrictDouble("calcium_mg"),
                eisenMg = mObj?.optStrictDouble("eisen_mg"),
                magnesiumMg = mObj?.optStrictDouble("magnesium_mg"),
                kaliumMg = mObj?.optStrictDouble("kalium_mg"),
                natriumMg = mObj?.optStrictDouble("natrium_mg"),
                zinkMg = mObj?.optStrictDouble("zink_mg"),
                phosphorMg = mObj?.optStrictDouble("phosphor_mg"),
                jodUg = mObj?.optStrictDouble("jod_ug"),
                selenUg = mObj?.optStrictDouble("selen_ug")
            )

            val rawName = obj.optString("name", "").trim()
            val cleanedName = if (rawName.equals("null", ignoreCase = true)) "" else rawName
            val rawBrand = obj.optString("brand", "").trim()
            val cleanedBrand = if (rawBrand.equals("null", ignoreCase = true)) "" else rawBrand

            return LabelNutritionDraft(
                barcode = LabelNutritionNormalizer.normalizeBarcode(barcode)
                    ?: LabelNutritionNormalizer.normalizeBarcode(obj.optString("barcode", "")),
                name = cleanedName,
                brand = cleanedBrand,
                basis = basis,
                servingSizeAmount = servingSize,
                servingUnit = servingUnit,
                energyValue = energyVal,
                energyUnit = energyUnit,
                protein = obj.optStrictDouble("protein", "protein_100g"),
                carbs = obj.optStrictDouble("carbs", "carbs_100g"),
                fat = obj.optStrictDouble("fat", "fat_100g"),
                fiber = obj.optStrictDouble("fiber", "fiber_100g"),
                sugar = obj.optStrictDouble("sugar", "sugar_100g"),
                saltValue = saltVal,
                saltUnit = saltUnit,
                microsPerBasis = micros
            )
        }
    }
}
