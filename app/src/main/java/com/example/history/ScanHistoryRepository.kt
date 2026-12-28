package com.example.history

import android.graphics.Bitmap
import com.example.database.LocalCropStorage
import com.example.database.ScanHistoryDao
import com.example.database.ScanHistoryEntity
import com.example.models.AnalysisPhase
import com.example.models.DetectedObjectUiModel
import com.example.models.NormalizedRect
import com.example.models.ObjectCategory
import com.example.models.ObjectIdentification
import com.example.models.PriceResult
import com.example.models.PriceSourceType
import com.example.pricing.PriceDiscoveryEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ScanHistoryRepository(
    private val dao: ScanHistoryDao,
    private val cropStorage: LocalCropStorage
) {
    val allScans: Flow<List<DetectedObjectUiModel>> =
        dao.observeAllScans().map { list -> list.map { it.toUiModel() } }

    val savedScans: Flow<List<DetectedObjectUiModel>> =
        dao.observeSavedScans().map { list -> list.map { it.toUiModel() } }

    suspend fun recordScan(
        identification: ObjectIdentification,
        priceResult: PriceResult,
        cropBitmap: Bitmap?,
        existingCropPath: String? = null,
        isSaved: Boolean = false
    ): Pair<Long, String?> {
        val cropPath = existingCropPath ?: cropBitmap?.let { cropStorage.saveCrop(it) }
        val entity = ScanHistoryEntity(
            objectName = identification.name,
            category = identification.category.displayName,
            brand = identification.brand,
            model = identification.model,
            approximateSize = identification.approximateSize,
            condition = identification.condition,
            confidence = identification.confidence,
            description = identification.description,
            isExactModelIdentified = identification.isExactModelIdentified,
            estimatedPrice = priceResult.estimatedPrice,
            lowestPrice = priceResult.lowestPrice,
            averagePrice = priceResult.averagePrice,
            highestPrice = priceResult.highestPrice,
            currency = priceResult.currency,
            sourceType = priceResult.sourceType.name,
            isCategoryEstimate = priceResult.isCategoryEstimate,
            priceSourceLabel = priceResult.priceSourceLabel,
            marketSummary = priceResult.marketSummary,
            listingsJson = PriceDiscoveryEngine.serializeListings(priceResult.listings),
            similarProductsJson = PriceDiscoveryEngine.serializeStringList(priceResult.similarProducts),
            cropImagePath = cropPath,
            isSaved = isSaved,
            scannedAtMillis = priceResult.lastUpdatedMillis
        )
        val id = dao.insert(entity)
        return id to cropPath
    }

    suspend fun setSaved(historyId: Long, saved: Boolean) {
        dao.updateSavedState(historyId, saved)
    }

    suspend fun deleteScan(item: DetectedObjectUiModel) {
        val id = item.historyId ?: return
        dao.deleteById(id)
        cropStorage.deleteCrop(item.cropImagePath)
    }

    suspend fun clearUnsavedHistory() {
        dao.clearUnsavedHistory()
    }
}

private fun ScanHistoryEntity.toUiModel(): DetectedObjectUiModel {
    val identification = ObjectIdentification(
        name = objectName,
        category = ObjectCategory.fromString(category),
        brand = brand,
        model = model,
        approximateSize = approximateSize,
        condition = condition,
        confidence = confidence,
        description = description,
        isExactModelIdentified = isExactModelIdentified
    )
    val priceResult = PriceResult(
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
        lastUpdatedMillis = scannedAtMillis
    )
    return DetectedObjectUiModel(
        id = "history_$id",
        trackingId = id.toInt(),
        boundingBox = NormalizedRect(0.1f, 0.1f, 0.9f, 0.9f),
        identification = identification,
        priceResult = priceResult,
        phase = AnalysisPhase.PRICED,
        cropImagePath = cropImagePath,
        isSaved = isSaved,
        historyId = id,
        lastSeenMillis = scannedAtMillis
    )
}
