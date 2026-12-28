package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "price_cache")
data class PriceCacheEntity(
    @PrimaryKey val cacheKey: String,
    val estimatedPrice: Double,
    val lowestPrice: Double,
    val averagePrice: Double,
    val highestPrice: Double,
    val currency: String,
    val sourceType: String,
    val isCategoryEstimate: Boolean,
    val priceSourceLabel: String,
    val marketSummary: String,
    val listingsJson: String,
    val similarProductsJson: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
