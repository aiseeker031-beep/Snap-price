package com.example.detection

import android.graphics.Bitmap
import com.example.models.AnalysisPhase
import com.example.models.DetectedObjectUiModel
import com.example.models.NormalizedRect
import com.example.models.ObjectIdentification
import com.example.models.PriceResult
import kotlin.math.max
import kotlin.math.min

/**
 * Maintains stable object identities across camera frames, smooths bounding boxes,
 * deduplicates overlapping objects, and selects newly stabilized objects for Gemini analysis.
 */
class ObjectTracker(
    private val staleTimeoutMs: Long = 1_800L,
    private val stabilityThresholdMs: Long = 450L,
    private val iouMatchThreshold: Float = 0.48f,
    private val smoothingAlpha: Float = 0.42f
) {
    private data class TrackedRecord(
        val firstSeenMillis: Long,
        val uiModel: DetectedObjectUiModel,
        val aiRequested: Boolean = false
    )

    private val tracks = linkedMapOf<Int, TrackedRecord>()
    private var syntheticIdCounter = 50_000

    @Synchronized
    fun updateFromLocalDetections(
        rawDetections: List<RawLocalDetection>,
        uprightFrame: Bitmap,
        nowMillis: Long = System.currentTimeMillis()
    ): List<DetectedObjectUiModel> {
        val matchedTrackIds = mutableSetOf<Int>()

        for (raw in rawDetections) {
            val existingKey = findMatchingTrackKey(raw, matchedTrackIds)
            if (existingKey != null) {
                val existing = tracks.getValue(existingKey)
                val smoothedBox = smoothRect(existing.uiModel.boundingBox, raw.boundingBox)
                val updatedCrop = if (existing.uiModel.cropBitmap == null) {
                    cropSafe(uprightFrame, smoothedBox)
                } else {
                    existing.uiModel.cropBitmap
                }
                tracks[existingKey] = existing.copy(
                    uiModel = existing.uiModel.copy(
                        boundingBox = smoothedBox,
                        cropBitmap = updatedCrop,
                        lastSeenMillis = nowMillis
                    )
                )
                matchedTrackIds.add(existingKey)
            } else {
                val key = if (tracks.containsKey(raw.trackingId)) ++syntheticIdCounter else raw.trackingId
                val crop = cropSafe(uprightFrame, raw.boundingBox)
                val initialName = raw.coarseLabel?.takeIf { it.isNotBlank() } ?: "Scanning item"
                val newModel = DetectedObjectUiModel(
                    trackingId = key,
                    boundingBox = raw.boundingBox,
                    identification = ObjectIdentification(
                        name = initialName,
                        category = raw.coarseCategory,
                        confidence = raw.confidence,
                        description = "Detected on-device. Tap to analyze with Gemini AI."
                    ),
                    phase = AnalysisPhase.DETECTED_LOCAL,
                    cropBitmap = crop,
                    lastSeenMillis = nowMillis
                )
                tracks[key] = TrackedRecord(
                    firstSeenMillis = nowMillis,
                    uiModel = newModel,
                    aiRequested = false
                )
                matchedTrackIds.add(key)
            }
        }

        // Prune objects that left the frame and haven't been seen recently
        val iterator = tracks.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val age = nowMillis - entry.value.uiModel.lastSeenMillis
            if (age > staleTimeoutMs) {
                iterator.remove()
            }
        }

        return currentObjectsLocked()
    }

    @Synchronized
    fun pickNextCandidateForAi(nowMillis: Long = System.currentTimeMillis()): DetectedObjectUiModel? {
        val candidate = tracks.values
            .filter { !it.aiRequested && it.uiModel.phase == AnalysisPhase.DETECTED_LOCAL }
            .filter { (nowMillis - it.firstSeenMillis) >= stabilityThresholdMs }
            .maxByOrNull { it.uiModel.boundingBox.area }
            ?: return null

        tracks[candidate.uiModel.trackingId] = candidate.copy(
            aiRequested = true,
            uiModel = candidate.uiModel.copy(phase = AnalysisPhase.ANALYZING_AI)
        )
        return tracks[candidate.uiModel.trackingId]?.uiModel
    }

    @Synchronized
    fun markAnalyzing(trackingId: Int): List<DetectedObjectUiModel> {
        val existing = tracks[trackingId] ?: return currentObjectsLocked()
        tracks[trackingId] = existing.copy(
            aiRequested = true,
            uiModel = existing.uiModel.copy(phase = AnalysisPhase.ANALYZING_AI, errorMessage = null)
        )
        return currentObjectsLocked()
    }

    @Synchronized
    fun applyAiResult(
        trackingId: Int,
        identification: ObjectIdentification,
        priceResult: PriceResult,
        cropImagePath: String?,
        historyId: Long?
    ): List<DetectedObjectUiModel> {
        val existing = tracks[trackingId] ?: return currentObjectsLocked()
        tracks[trackingId] = existing.copy(
            aiRequested = true,
            uiModel = existing.uiModel.copy(
                identification = identification,
                priceResult = priceResult,
                phase = AnalysisPhase.PRICED,
                errorMessage = null,
                cropImagePath = cropImagePath ?: existing.uiModel.cropImagePath,
                historyId = historyId ?: existing.uiModel.historyId
            )
        )
        return currentObjectsLocked()
    }

    @Synchronized
    fun applyError(trackingId: Int, message: String): List<DetectedObjectUiModel> {
        val existing = tracks[trackingId] ?: return currentObjectsLocked()
        tracks[trackingId] = existing.copy(
            aiRequested = true,
            uiModel = existing.uiModel.copy(
                phase = AnalysisPhase.ERROR,
                errorMessage = message
            )
        )
        return currentObjectsLocked()
    }

    @Synchronized
    fun replaceWithFullFrameResults(items: List<DetectedObjectUiModel>): List<DetectedObjectUiModel> {
        tracks.clear()
        val now = System.currentTimeMillis()
        items.forEach { item ->
            tracks[item.trackingId] = TrackedRecord(
                firstSeenMillis = now,
                uiModel = item.copy(lastSeenMillis = now),
                aiRequested = true
            )
        }
        return currentObjectsLocked()
    }

    @Synchronized
    fun updateSavedFlag(objectId: String, saved: Boolean): List<DetectedObjectUiModel> {
        tracks.entries.forEach { (key, record) ->
            if (record.uiModel.id == objectId) {
                tracks[key] = record.copy(uiModel = record.uiModel.copy(isSaved = saved))
            }
        }
        return currentObjectsLocked()
    }

    @Synchronized
    fun clear(): List<DetectedObjectUiModel> {
        tracks.clear()
        return emptyList()
    }

    @Synchronized
    fun currentObjects(): List<DetectedObjectUiModel> = currentObjectsLocked()

    private fun currentObjectsLocked(): List<DetectedObjectUiModel> =
        tracks.values
            .map { it.uiModel }
            .sortedByDescending { it.boundingBox.area }

    private fun findMatchingTrackKey(
        raw: RawLocalDetection,
        alreadyMatched: Set<Int>
    ): Int? {
        if (tracks.containsKey(raw.trackingId) && raw.trackingId !in alreadyMatched) {
            return raw.trackingId
        }
        var bestKey: Int? = null
        var bestIou = iouMatchThreshold
        for ((key, record) in tracks) {
            if (key in alreadyMatched) continue
            val iou = computeIoU(record.uiModel.boundingBox, raw.boundingBox)
            if (iou > bestIou) {
                bestIou = iou
                bestKey = key
            }
        }
        return bestKey
    }

    private fun smoothRect(old: NormalizedRect, new: NormalizedRect): NormalizedRect {
        val a = smoothingAlpha
        return NormalizedRect(
            left = old.left * (1f - a) + new.left * a,
            top = old.top * (1f - a) + new.top * a,
            right = old.right * (1f - a) + new.right * a,
            bottom = old.bottom * (1f - a) + new.bottom * a
        )
    }

    private fun computeIoU(a: NormalizedRect, b: NormalizedRect): Float {
        val interLeft = max(a.left, b.left)
        val interTop = max(a.top, b.top)
        val interRight = min(a.right, b.right)
        val interBottom = min(a.bottom, b.bottom)
        val interW = (interRight - interLeft).coerceAtLeast(0f)
        val interH = (interBottom - interTop).coerceAtLeast(0f)
        val interArea = interW * interH
        val unionArea = a.area + b.area - interArea
        return if (unionArea <= 0f) 0f else interArea / unionArea
    }

    companion object {
        fun cropSafe(frame: Bitmap, box: NormalizedRect): Bitmap? {
            return try {
                val padX = box.width * 0.08f
                val padY = box.height * 0.08f
                val left = ((box.left - padX).coerceIn(0f, 0.96f) * frame.width).toInt()
                val top = ((box.top - padY).coerceIn(0f, 0.96f) * frame.height).toInt()
                val right = ((box.right + padX).coerceIn(0.04f, 1f) * frame.width).toInt()
                val bottom = ((box.bottom + padY).coerceIn(0.04f, 1f) * frame.height).toInt()
                val w = (right - left).coerceAtLeast(16).coerceAtMost(frame.width - left)
                val h = (bottom - top).coerceAtLeast(16).coerceAtMost(frame.height - top)
                if (w <= 0 || h <= 0) return null
                Bitmap.createBitmap(frame, left, top, w, h)
            } catch (_: Exception) {
                null
            }
        }
    }
}
