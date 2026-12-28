package com.example.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url

@JsonClass(generateAdapter = true)
data class SerpApiShoppingResponse(
    @param:Json(name = "shopping_results") val shoppingResults: List<SerpApiShoppingItem>? = null
)

@JsonClass(generateAdapter = true)
data class SerpApiShoppingItem(
    val title: String? = null,
    val source: String? = null,
    val link: String? = null,
    @param:Json(name = "product_link") val productLink: String? = null,
    val price: String? = null,
    @param:Json(name = "extracted_price") val extractedPrice: Double? = null,
    @param:Json(name = "second_hand_condition") val condition: String? = null
)

@JsonClass(generateAdapter = true)
data class ProxyPriceResponse(
    val currency: String? = null,
    val sourceLabel: String? = null,
    val listings: List<ProxyListingDto>? = null
)

@JsonClass(generateAdapter = true)
data class ProxyListingDto(
    val title: String? = null,
    val seller: String? = null,
    val price: Double? = null,
    val currency: String? = null,
    val url: String? = null,
    val condition: String? = null
)

interface ShoppingApiService {
    @GET("search.json")
    suspend fun searchSerpApiShopping(
        @Query("engine") engine: String = "google_shopping",
        @Query("q") query: String,
        @Query("gl") countryCode: String,
        @Query("hl") language: String = "en",
        @Query("google_domain") googleDomain: String,
        @Query("api_key") apiKey: String
    ): SerpApiShoppingResponse

    @GET
    suspend fun searchCustomProxy(
        @Url fullEndpointUrl: String,
        @Query("q") query: String,
        @Query("currency") currencyCode: String,
        @Query("country") countryCode: String
    ): ProxyPriceResponse
}
