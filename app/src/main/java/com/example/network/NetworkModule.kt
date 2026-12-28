package com.example.network

import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object NetworkModule {
    private const val SERP_API_BASE_URL = "https://serpapi.com/"

    val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    val okHttpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)

        if (BuildConfig.DEBUG) {
            val logger = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            builder.addInterceptor(logger)
        }
        builder.build()
    }

    val shoppingApiService: ShoppingApiService by lazy {
        Retrofit.Builder()
            .baseUrl(SERP_API_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ShoppingApiService::class.java)
    }

    /**
     * Reads optional SHOPPING_API_KEY injected via Secrets Gradle Plugin when configured in .env.
     */
    fun getConfiguredShoppingApiKey(): String = readOptionalBuildConfigField("SHOPPING_API_KEY")

    /**
     * Reads optional SHOPPING_PROXY_URL injected via Secrets Gradle Plugin when configured in .env.
     */
    fun getConfiguredShoppingProxyUrl(): String = readOptionalBuildConfigField("SHOPPING_PROXY_URL")

    private fun readOptionalBuildConfigField(fieldName: String): String {
        return try {
            val field = BuildConfig::class.java.getField(fieldName)
            val raw = (field.get(null) as? String).orEmpty().trim()
            if (raw.startsWith("YOUR_") || raw == "null") "" else raw
        } catch (_: NoSuchFieldException) {
            ""
        } catch (_: Exception) {
            ""
        }
    }
}
