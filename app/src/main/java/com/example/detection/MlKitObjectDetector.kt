package com.example.detection

import android.graphics.Bitmap
import android.graphics.Rect
import android.util.Log
import com.example.models.NormalizedRect
import com.example.models.ObjectCategory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.DetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.ObjectDetector
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "MlKitObjectDetector"

data class RawLocalDetection(
    val trackingId: Int,
    val boundingBox: NormalizedRect,
    val pixelBox: Rect,
    val coarseLabel: String?,
    val coarseCategory: ObjectCategory,
    val confidence: Float
)

class MlKitObjectDetector {

    private val streamDetector: ObjectDetector by lazy {
        val options = ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
        ObjectDetection.getClient(options)
    }

    private val singleImageDetector: ObjectDetector by lazy {
        val options = ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
        ObjectDetection.getClient(options)
    }

    suspend fun detectInStreamFrame(
        uprightBitmap: Bitmap
    ): List<RawLocalDetection> = runDetector(
        detector = streamDetector,
        bitmap = uprightBitmap
    )

    suspend fun detectInStaticImage(
        bitmap: Bitmap
    ): List<RawLocalDetection> = runDetector(
        detector = singleImageDetector,
        bitmap = bitmap
    )

    private suspend fun runDetector(
        detector: ObjectDetector,
        bitmap: Bitmap
    ): List<RawLocalDetection> {
        val width = bitmap.width.coerceAtLeast(1)
        val height = bitmap.height.coerceAtLeast(1)
        val inputImage = InputImage.fromBitmap(bitmap, 0)

        val objects: List<DetectedObject> = suspendCancellableCoroutine { cont ->
            detector.process(inputImage)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result)
                }
                .addOnFailureListener { error ->
                    Log.w(TAG, "ML Kit detection error", error)
                    if (cont.isActive) cont.resumeWithException(error)
                }
        }

        return objects.mapIndexedNotNull { idx, obj ->
            val rect = obj.boundingBox
            val normLeft = (rect.left.toFloat() / width).coerceIn(0f, 1f)
            val normTop = (rect.top.toFloat() / height).coerceIn(0f, 1f)
            val normRight = (rect.right.toFloat() / width).coerceIn(0f, 1f)
            val normBottom = (rect.bottom.toFloat() / height).coerceIn(0f, 1f)
            val normRect = NormalizedRect(normLeft, normTop, normRight, normBottom)

            // Ignore tiny noise detections (< 1.2% of frame area)
            if (normRect.area < 0.012f) return@mapIndexedNotNull null

            val topLabel = obj.labels.maxByOrNull { it.confidence }
            val coarseText = topLabel?.text?.takeIf { it.isNotBlank() }
            val category = mapMlKitLabelToCategory(coarseText)
            val trackingId = obj.trackingId ?: (1000 + idx)

            RawLocalDetection(
                trackingId = trackingId,
                boundingBox = normRect,
                pixelBox = rect,
                coarseLabel = coarseText,
                coarseCategory = category,
                confidence = topLabel?.confidence ?: 0.55f
            )
        }
    }

    private fun mapMlKitLabelToCategory(label: String?): ObjectCategory {
        return when (label?.lowercase()) {
            "fashion good" -> ObjectCategory.CLOTHING_FOOTWEAR
            "food" -> ObjectCategory.FOOD_GROCERIES
            "home good" -> ObjectCategory.HOUSEHOLD
            "plant" -> ObjectCategory.PLANTS
            "place" -> ObjectCategory.OTHER
            else -> ObjectCategory.OTHER
        }
    }

    fun close() {
        runCatching { streamDetector.close() }
        runCatching { singleImageDetector.close() }
    }
}
