package com.example.data.local

import android.content.Context
import com.example.data.model.LocalProduct
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Normalizer

open class LocalProductCatalog(
    private val context: Context?,
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build(),
    preloadedProducts: List<LocalProduct>? = null
) {
    @Volatile
    private var cachedProducts: List<LocalProduct>? = preloadedProducts

    open suspend fun getAll(): List<LocalProduct> {
        cachedProducts?.let { return it }
        val ctx = context ?: return emptyList()
        return withContext(Dispatchers.IO) {
            cachedProducts ?: run {
                val json = ctx.assets.open("german_products.json")
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                val listType = Types.newParameterizedType(List::class.java, LocalProduct::class.java)
                val adapter = moshi.adapter<List<LocalProduct>>(listType)
                val parsed = adapter.fromJson(json).orEmpty()
                cachedProducts = parsed
                parsed
            }
        }
    }

    open suspend fun findByBarcode(barcode: String): LocalProduct? {
        val cleaned = barcode.trim().filter { it.isDigit() }
        if (cleaned.isEmpty()) return null
        return getAll().firstOrNull { it.barcode == cleaned }
    }

    open suspend fun search(query: String, limit: Int = 25): List<LocalProduct> {
        val q = normalize(query)
        if (q.isBlank()) return getAll().take(limit)
        val tokens = q.split(" ").filter { it.isNotBlank() }
        return getAll()
            .mapNotNull { product ->
                val haystack = normalize("${product.name} ${product.brand} ${product.market} ${product.barcode.orEmpty()}")
                val score = when {
                    product.barcode == query.trim() -> 1000
                    normalize(product.name) == q -> 500
                    normalize(product.name).startsWith(q) -> 300
                    tokens.all { haystack.contains(it) } -> 150 + tokens.size * 20
                    else -> {
                        val matches = tokens.count { haystack.contains(it) }
                        if (matches > 0 && matches >= (tokens.size + 1) / 2) matches * 30 else 0
                    }
                }
                if (score > 0) product to score else null
            }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    /**
     * Exact/high-confidence match for AI results so known German supermarket/bakery
     * items always use verified label nutrition values instead of AI estimates.
     */
    suspend fun matchForAiItem(name: String, brand: String?): LocalProduct? {
        val normName = normalize(name)
        val normBrand = normalize(brand.orEmpty())
        val all = getAll()

        // 1. Exact name + brand/market match
        all.firstOrNull { p ->
            val pName = normalize(p.name)
            val pBrand = normalize("${p.brand} ${p.market}")
            (pName == normName || pName.contains(normName) || normName.contains(pName)) &&
                normBrand.isNotBlank() && pBrand.contains(normBrand)
        }?.let { return it }

        // 2. Exact canonical bakery/standard food match (e.g., "laugenbreze", "weisswurst", "leberkas-semmel")
        val canonicalKeys = listOf(
            "breze" to "Laugenbreze (bayerisch)",
            "brezel" to "Laugenbreze (bayerisch)",
            "butterbreze" to "Butterbreze",
            "weisswurst" to "Münchner Weißwurst",
            "leberkas-semmel" to "Leberkäs-Semmel",
            "leberkassemmel" to "Leberkäs-Semmel",
            "leberkase" to "Leberkäs-Semmel",
            "kaisersemmel" to "Kaisersemmel / Weizenbrötchen",
            "obatzda" to "Obatzda (Bayerischer Käseaufstrich)",
            "magerquark" to "Magerquark 0,2 % Fett",
            "harzer" to "Harzer Käse (Handkäse)"
        )
        for ((key, targetName) in canonicalKeys) {
            if (normName.contains(key)) {
                if (key == "breze" && normName.contains("butter")) continue
                all.firstOrNull { it.name == targetName }?.let { return it }
            }
        }
        return null
    }

    private fun normalize(input: String): String {
        val lower = input.lowercase()
            .replace("ä", "a")
            .replace("ö", "o")
            .replace("ü", "u")
            .replace("ß", "ss")
        return Normalizer.normalize(lower, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9\\s-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
