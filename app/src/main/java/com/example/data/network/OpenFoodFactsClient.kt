package com.example.data.network

import com.example.data.model.FoodSource
import com.example.data.model.MicroNutrients
import com.example.data.model.SearchProduct
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface OffBarcodeResult {
    data class Found(val product: SearchProduct) : OffBarcodeResult
    data object NotFound : OffBarcodeResult
    data class NetworkError(val message: String? = null) : OffBarcodeResult
}

sealed interface OffSearchResult {
    data class Success(val products: List<SearchProduct>) : OffSearchResult
    data class NetworkError(val message: String? = null) : OffSearchResult
}

open class OpenFoodFactsClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) {
    open suspend fun lookupBarcodeResult(barcode: String): OffBarcodeResult = withContext(Dispatchers.IO) {
        val clean = barcode.trim().filter { it.isDigit() }
        if (clean.isEmpty()) return@withContext OffBarcodeResult.NotFound

        val url = "https://de.openfoodfacts.org/api/v2/product/$clean.json"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (response.code == 404) return@withContext OffBarcodeResult.NotFound
                if (!response.isSuccessful) {
                    return@withContext OffBarcodeResult.NetworkError("HTTP ${response.code}")
                }
                val body = response.body?.string() ?: return@withContext OffBarcodeResult.NotFound
                val root = JSONObject(body)
                if (root.optInt("status", 0) != 1) return@withContext OffBarcodeResult.NotFound
                val productObj = root.optJSONObject("product") ?: return@withContext OffBarcodeResult.NotFound
                val parsed = parseProduct(productObj, clean)
                if (parsed != null) OffBarcodeResult.Found(parsed) else OffBarcodeResult.NotFound
            }
        } catch (e: Exception) {
            OffBarcodeResult.NetworkError(e.message)
        }
    }

    open suspend fun lookupBarcode(barcode: String): SearchProduct? =
        when (val result = lookupBarcodeResult(barcode)) {
            is OffBarcodeResult.Found -> result.product
            else -> null
        }

    open suspend fun searchGermanResult(query: String, limit: Int = 18): OffSearchResult = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext OffSearchResult.Success(emptyList())

        val url = "https://de.openfoodfacts.org/cgi/search.pl".toHttpUrl()
            .newBuilder()
            .addQueryParameter("search_terms", trimmed)
            .addQueryParameter("search_simple", "1")
            .addQueryParameter("action", "process")
            .addQueryParameter("json", "1")
            .addQueryParameter("page_size", limit.toString())
            .addQueryParameter("lc", "de")
            .addQueryParameter("cc", "de")
            .addQueryParameter(
                "fields",
                "code,product_name,product_name_de,brands,serving_quantity,nutriments"
            )
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext OffSearchResult.NetworkError("HTTP ${response.code}")
                }
                val body = response.body?.string() ?: return@withContext OffSearchResult.Success(emptyList())
                val root = JSONObject(body)
                val products = root.optJSONArray("products") ?: return@withContext OffSearchResult.Success(emptyList())
                val parsed = buildList {
                    for (i in 0 until products.length()) {
                        val obj = products.optJSONObject(i) ?: continue
                        parseProduct(obj, obj.optString("code", ""))?.let { add(it) }
                    }
                }
                OffSearchResult.Success(parsed)
            }
        } catch (e: Exception) {
            OffSearchResult.NetworkError(e.message)
        }
    }

    open suspend fun searchGerman(query: String, limit: Int = 18): List<SearchProduct> =
        when (val result = searchGermanResult(query, limit)) {
            is OffSearchResult.Success -> result.products
            is OffSearchResult.NetworkError -> emptyList()
        }

    private fun parseProduct(obj: JSONObject, fallbackBarcode: String): SearchProduct? {
        val name = obj.optString("product_name_de").ifBlank { obj.optString("product_name") }.trim()
        if (name.isBlank()) return null

        val nutriments = obj.optJSONObject("nutriments") ?: return null
        val kcal = nutriments.optDoubleOrNull("energy-kcal_100g")
            ?: nutriments.optDoubleOrNull("energy-kcal")
            ?: nutriments.optDoubleOrNull("energy_100g")?.div(4.184)
            ?: return null

        val protein = nutriments.optDoubleOrNull("proteins_100g") ?: 0.0
        val carbs = nutriments.optDoubleOrNull("carbohydrates_100g") ?: 0.0
        val fat = nutriments.optDoubleOrNull("fat_100g") ?: 0.0
        val fiber = nutriments.optDoubleOrNull("fiber_100g")
        val sugar = nutriments.optDoubleOrNull("sugars_100g")
        val salt = nutriments.optDoubleOrNull("salt_100g")

        val micros = MicroNutrients(
            vitAUg = nutriments.optMicroUg("vitamin-a_100g"),
            vitCMg = nutriments.optMicroMg("vitamin-c_100g"),
            vitDUg = nutriments.optMicroUg("vitamin-d_100g"),
            vitEMg = nutriments.optMicroMg("vitamin-e_100g"),
            vitKUg = nutriments.optMicroUg("vitamin-k_100g"),
            vitB1Mg = nutriments.optMicroMg("vitamin-b1_100g"),
            vitB2Mg = nutriments.optMicroMg("vitamin-b2_100g"),
            vitB3Mg = nutriments.optMicroMg("vitamin-pp_100g"),
            vitB6Mg = nutriments.optMicroMg("vitamin-b6_100g"),
            vitB12Ug = nutriments.optMicroUg("vitamin-b12_100g"),
            folatUg = nutriments.optMicroUg("vitamin-b9_100g"),
            calciumMg = nutriments.optMicroMg("calcium_100g"),
            eisenMg = nutriments.optMicroMg("iron_100g"),
            magnesiumMg = nutriments.optMicroMg("magnesium_100g"),
            kaliumMg = nutriments.optMicroMg("potassium_100g"),
            natriumMg = nutriments.optMicroMg("sodium_100g"),
            zinkMg = nutriments.optMicroMg("zinc_100g"),
            phosphorMg = nutriments.optMicroMg("phosphorus_100g"),
            jodUg = nutriments.optMicroUg("iodine_100g"),
            selenUg = nutriments.optMicroUg("selenium_100g")
        )

        val servingGrams = obj.optDouble("serving_quantity", Double.NaN)
            .takeIf { !it.isNaN() && it in 5.0..1500.0 } ?: 100.0
        val brand = obj.optString("brands", "").split(",").firstOrNull()?.trim().orEmpty()
        val code = obj.optString("code", fallbackBarcode).ifBlank { null }

        return SearchProduct(
            id = code ?: "off_${name}_${brand}",
            barcode = code,
            name = name,
            brand = brand.ifBlank { "Open Food Facts" },
            defaultGrams = servingGrams,
            portionLabel = if (servingGrams != 100.0) "1 Portion (${servingGrams.toInt()} g)" else "100 g",
            kcalPer100g = kcal,
            proteinPer100g = protein,
            carbsPer100g = carbs,
            fatPer100g = fat,
            fiberPer100g = fiber,
            sugarPer100g = sugar,
            saltPer100g = salt,
            microsPer100g = micros,
            source = FoodSource.OPEN_FOOD_FACTS
        )
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val v = optDouble(key, Double.NaN)
        return if (v.isNaN() || v < 0.0) null else v
    }

    // Open Food Facts stores standard nutrient _100g values in grams (g). Convert to mg (* 1000) or ug (* 1_000_000).
    private fun JSONObject.optMicroMg(key: String): Double? =
        optDoubleOrNull(key)?.let { if (it <= 10.0) it * 1000.0 else it }

    private fun JSONObject.optMicroUg(key: String): Double? =
        optDoubleOrNull(key)?.let { if (it <= 0.1) it * 1_000_000.0 else it }

    companion object {
        private const val USER_AGENT = "KlarKal-Android/1.0 (OpenSource Local Nutrition Tracker)"
    }
}
