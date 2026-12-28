package com.example.pricing

import android.util.Log
import com.example.database.PriceCacheDao
import com.example.database.PriceCacheEntity
import com.example.models.CurrencyOption
import com.example.models.ObjectIdentification
import com.example.models.PriceResult
import com.example.models.PriceSourceType
import com.example.models.ProductListing
import com.example.network.NetworkModule
import com.example.network.ShoppingApiService
import com.example.recognition.AiObjectValuation
import com.example.recognition.GeminiVisionRecognizer
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private const val TAG = "PriceDiscoveryEngine"
private const val CACHE_TTL_MS = 6L * 60L * 60L * 1000L // 6 hours

class PriceDiscoveryEngine(
    private val priceCacheDao: PriceCacheDao,
    private val shoppingApiService: ShoppingApiService,
    private val geminiRecognizer: GeminiVisionRecognizer
) {
    fun buildQueryKey(identification: ObjectIdentification): String {
        val parts = listOfNotNull(
            identification.brand?.takeIf { it.isNotBlank() },
            identification.model?.takeIf { it.isNotBlank() },
            identification.name.takeIf { it.isNotBlank() }
        ).distinctBy { it.lowercase(Locale.US) }
        return parts.joinToString(" ").ifBlank { identification.name }
    }

    fun buildCacheKey(query: String, currency: CurrencyOption): String =
        "${query.trim().lowercase(Locale.US)}|${currency.code}"

    suspend fun getCachedPriceIfFresh(
        query: String,
        currency: CurrencyOption
    ): PriceResult? {
        val cached = priceCacheDao.getCachedPrice(buildCacheKey(query, currency)) ?: return null
        val age = System.currentTimeMillis() - cached.updatedAtMillis
        if (age > CACHE_TTL_MS) return null
        return cached.toPriceResult()
    }

    /**
     * Resolves price using:
     * 1. Fresh Room cache (unless forceRefresh = true)
     * 2. Live Shopping Proxy or SerpApi Shopping Search (if configured) -> VERIFIED_LISTING
     * 3. Transparently labeled AI-Generated Estimate + live regional store links -> AI_ESTIMATE
     */
    suspend fun discoverPrice(
        valuation: AiObjectValuation,
        currency: CurrencyOption,
        customProxyUrl: String,
        forceRefresh: Boolean = false
    ): PriceResult {
        val query = buildQueryKey(valuation.identification)
        val cacheKey = buildCacheKey(query, currency)

        if (!forceRefresh) {
            val cached = getCachedPriceIfFresh(query, currency)
            if (cached != null) return cached
        }

        // Try live verified shopping search provider first if configured
        val liveListings = fetchLiveListingsIfConfigured(
            query = query,
            currency = currency,
            customProxyUrl = customProxyUrl
        )

        val result = if (liveListings.isNotEmpty()) {
            val validPrices = liveListings.mapNotNull { it.price }.filter { it > 0.0 }.sorted()
            val lowest = validPrices.firstOrNull() ?: valuation.lowestPrice
            val highest = validPrices.lastOrNull() ?: valuation.highestPrice
            val average = if (validPrices.isNotEmpty()) validPrices.average() else valuation.averagePrice

            PriceResult(
                estimatedPrice = average,
                lowestPrice = lowest,
                averagePrice = average,
                highestPrice = highest,
                currency = currency.code,
                sourceType = PriceSourceType.VERIFIED_LISTING,
                isCategoryEstimate = valuation.isCategoryEstimate,
                priceSourceLabel = if (customProxyUrl.isNotBlank()) "Live Price Proxy" else "Google Shopping Live API",
                listings = liveListings,
                similarProducts = valuation.similarProducts,
                marketSummary = "Calculated from ${validPrices.size} live retail listings for \"$query\" in ${currency.countryName}.",
                lastUpdatedMillis = System.currentTimeMillis()
            )
        } else {
            val storeLinks = CurrencyFormatter.buildRetailerSearchLinks(query, currency)
            PriceResult(
                estimatedPrice = valuation.estimatedPrice,
                lowestPrice = valuation.lowestPrice,
                averagePrice = valuation.averagePrice,
                highestPrice = valuation.highestPrice,
                currency = currency.code,
                sourceType = PriceSourceType.AI_ESTIMATE,
                isCategoryEstimate = valuation.isCategoryEstimate,
                priceSourceLabel = if (valuation.isCategoryEstimate) {
                    "Gemini AI • Category Estimate"
                } else {
                    "Gemini AI • Market Estimate"
                },
                listings = storeLinks,
                similarProducts = valuation.similarProducts,
                marketSummary = valuation.marketSummary,
                lastUpdatedMillis = System.currentTimeMillis()
            )
        }

        priceCacheDao.upsert(result.toCacheEntity(cacheKey))
        return result
    }

    suspend fun searchManualProduct(
        query: String,
        currency: CurrencyOption,
        customProxyUrl: String
    ): Pair<ObjectIdentification, PriceResult> {
        val valuation = geminiRecognizer.estimateManualSearchValuation(query, currency)
        val priceResult = discoverPrice(
            valuation = valuation,
            currency = currency,
            customProxyUrl = customProxyUrl,
            forceRefresh = true
        )
        return valuation.identification to priceResult
    }

    private suspend fun fetchLiveListingsIfConfigured(
        query: String,
        currency: CurrencyOption,
        customProxyUrl: String
    ): List<ProductListing> {
        val effectiveProxyUrl = customProxyUrl.ifBlank { NetworkModule.getConfiguredShoppingProxyUrl() }
        if (effectiveProxyUrl.isNotBlank()) {
            try {
                val response = shoppingApiService.searchCustomProxy(
                    fullEndpointUrl = effectiveProxyUrl,
                    query = query,
                    currencyCode = currency.code,
                    countryCode = currency.countryCode
                )
                val mapped = response.listings.orEmpty().mapNotNull { dto ->
                    val title = dto.title?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val url = dto.url?.takeIf { it.isNotBlank() }
                        ?: CurrencyFormatter.buildGoogleShoppingUrl(query, currency)
                    ProductListing(
                        title = title,
                        seller = dto.seller?.ifBlank { "Online Retailer" } ?: "Online Retailer",
                        price = dto.price?.takeIf { it > 0.0 },
                        currency = dto.currency ?: currency.code,
                        productUrl = url,
                        isVerifiedLivePrice = dto.price != null && dto.price > 0.0,
                        conditionNote = dto.condition
                    )
                }.take(8)
                if (mapped.isNotEmpty()) return mapped
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Custom shopping proxy lookup failed, falling back cleanly", e)
            }
        }

        val serpApiKey = NetworkModule.getConfiguredShoppingApiKey()
        if (serpApiKey.isNotBlank()) {
            try {
                val response = shoppingApiService.searchSerpApiShopping(
                    query = query,
                    countryCode = currency.countryCode,
                    googleDomain = currency.googleDomain,
                    apiKey = serpApiKey
                )
                return response.shoppingResults.orEmpty().mapNotNull { item ->
                    val title = item.title?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val url = item.link ?: item.productLink
                        ?: CurrencyFormatter.buildGoogleShoppingUrl(query, currency)
                    ProductListing(
                        title = title,
                        seller = item.source?.ifBlank { "Retailer" } ?: "Retailer",
                        price = item.extractedPrice?.takeIf { it > 0.0 },
                        currency = currency.code,
                        productUrl = url,
                        isVerifiedLivePrice = item.extractedPrice != null && item.extractedPrice > 0.0,
                        conditionNote = item.condition
                    )
                }.take(8)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "SerpApi shopping lookup failed, falling back cleanly", e)
            }
        }

        return emptyList()
    }

    companion object {
        fun serializeListings(listings: List<ProductListing>): String {
            val arr = JSONArray()
            listings.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("title", item.title)
                        put("seller", item.seller)
                        if (item.price != null) put("price", item.price)
                        put("currency", item.currency)
                        put("productUrl", item.productUrl)
                        put("isVerifiedLivePrice", item.isVerifiedLivePrice)
                        if (item.conditionNote != null) put("conditionNote", item.conditionNote)
                    }
                )
            }
            return arr.toString()
        }

        fun deserializeListings(raw: String): List<ProductListing> {
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(
                            ProductListing(
                                title = obj.optString("title"),
                                seller = obj.optString("seller"),
                                price = if (obj.has("price")) obj.optDouble("price") else null,
                                currency = obj.optString("currency", "PKR"),
                                productUrl = obj.optString("productUrl"),
                                isVerifiedLivePrice = obj.optBoolean("isVerifiedLivePrice", false),
                                conditionNote = obj.optString("conditionNote").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun serializeStringList(items: List<String>): String = JSONArray(items).toString()

        fun deserializeStringList(raw: String): List<String> {
            return try {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

private fun PriceResult.toCacheEntity(cacheKey: String): PriceCacheEntity = PriceCacheEntity(
    cacheKey = cacheKey,
    estimatedPrice = estimatedPrice,
    lowestPrice = lowestPrice,
    averagePrice = averagePrice,
    highestPrice = highestPrice,
    currency = currency,
    sourceType = sourceType.name,
    isCategoryEstimate = isCategoryEstimate,
    priceSourceLabel = priceSourceLabel,
    marketSummary = marketSummary,
    listingsJson = PriceDiscoveryEngine.serializeListings(listings),
    similarProductsJson = PriceDiscoveryEngine.serializeStringList(similarProducts),
    updatedAtMillis = lastUpdatedMillis
)

private fun PriceCacheEntity.toPriceResult(): PriceResult = PriceResult(
    estimatedPrice = estimatedPrice,
    lowestPrice = lowestPrice,
    averagePrice = averagePrice,
    highestPrice = highestPrice,
    currency = currency,
    sourceType = runCatching { PriceSourceType.valueOf(sourceType) }.getOrDefault(PriceSourceType.AI_ESTIMATE),
    isCategoryEstimate = isCategoryEstimate,
    priceSourceLabel = priceSourceLabel,
    listings = PriceDiscoveryEngine.deserializeListings(listingsJson),
    similarProducts = PriceDiscoveryEngine.deserializeStringList(similarProductsJson),
    marketSummary = marketSummary,
    lastUpdatedMillis = updatedAtMillis
)
