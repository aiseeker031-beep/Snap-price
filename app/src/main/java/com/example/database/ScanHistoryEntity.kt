package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scan_history")
data class ScanHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val objectName: String,
    val category: String,
    val brand: String?,
    val model: String?,
    val approximateSize: String?,
    val condition: String?,
    val confidence: Float,
    val description: String,
    val isExactModelIdentified: Boolean,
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
    val cropImagePath: String?,
    val isSaved: Boolean = false,
    val scannedAtMillis: Long = System.currentTimeMillis()
)
