package com.example.recognition

import android.graphics.Bitmap
import android.util.Log
import com.example.models.CurrencyOption
import com.example.models.NormalizedRect
import com.example.models.ObjectCategory
import com.example.models.ObjectIdentification
import com.example.models.ScanMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiVisionRecognizer"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class AiObjectValuation(
    val identification: ObjectIdentification,
    val estimatedPrice: Double,
    val lowestPrice: Double,
    val averagePrice: Double,
    val highestPrice: Double,
    val isCategoryEstimate: Boolean,
    val similarProducts: List<String>,
    val marketSummary: String,
    val boundingBox: NormalizedRect? = null
)

class GeminiVisionRecognizer {

    private val singleObjectSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "name" to Schema.string(description = "Clear, concise object name such as Wireless Headphones, Office Chair, Potted Plant, Ceramic Mug"),
                "category" to Schema.string(description = "One of: Electronics & Gadgets, Smartphones & Accessories, Furniture, Home Appliances, Clothing & Footwear, Watches & Jewelry, Kitchen Items, Tools & Equipment, Toys & Games, Vehicles & Accessories, Food & Groceries, Office Equipment, Sports Equipment, Household Objects, Decorative Items, Plants & Nature, Recognizable Object"),
                "brand" to Schema.string(description = "Visually confirmed brand name ONLY if clearly visible or unmistakable, otherwise null", nullable = true),
                "model" to Schema.string(description = "Visually confirmed specific model name ONLY if clearly identifiable, otherwise null", nullable = true),
                "approximateSize" to Schema.string(description = "Estimated physical size e.g. 'Compact (~15 cm)', 'Medium (~40 cm)', or 'Large furniture'", nullable = true),
                "condition" to Schema.string(description = "Visually assessed condition e.g. 'New / Mint', 'Good', 'Used / Worn', or 'Unknown'", nullable = true),
                "confidence" to Schema.double(description = "Identification confidence score between 0.0 and 1.0"),
                "isExactModelIdentified" to Schema.boolean(description = "True ONLY when exact brand and model are visually established; false for generic/category items"),
                "description" to Schema.string(description = "Short 1-2 sentence visual product description"),
                "lowestPrice" to Schema.double(description = "Indicative lowest market price in requested currency"),
                "averagePrice" to Schema.double(description = "Indicative typical/average market price in requested currency"),
                "highestPrice" to Schema.double(description = "Indicative highest market price in requested currency"),
                "similarProducts" to Schema.array(
                    items = Schema.string(),
                    description = "3 to 5 similar or comparable product names in the same market"
                ),
                "marketSummary" to Schema.string(description = "Brief note explaining how this indicative estimate was derived (exact model vs general category price range in target country)")
            ),
            optionalProperties = listOf("brand", "model", "approximateSize", "condition")
        )
    }

    private val multiObjectSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "objects" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "name" to Schema.string(description = "Concise recognizable object name"),
                            "category" to Schema.string(description = "Category name"),
                            "brand" to Schema.string(description = "Visually confirmed brand or null", nullable = true),
                            "model" to Schema.string(description = "Visually confirmed model or null", nullable = true),
                            "approximateSize" to Schema.string(description = "Approximate size", nullable = true),
                            "condition" to Schema.string(description = "Visual condition", nullable = true),
                            "confidence" to Schema.double(description = "Confidence 0.0 to 1.0"),
                            "isExactModelIdentified" to Schema.boolean(description = "True only if exact brand/model visually confirmed"),
                            "description" to Schema.string(description = "Short 1-sentence visual description"),
                            "box2d" to Schema.array(
                                items = Schema.integer(),
                                description = "Bounding box [ymin, xmin, ymax, xmax] normalized from 0 to 1000"
                            ),
                            "lowestPrice" to Schema.double(description = "Indicative lowest price in target currency"),
                            "averagePrice" to Schema.double(description = "Indicative typical market price in target currency"),
                            "highestPrice" to Schema.double(description = "Indicative highest price in target currency"),
                            "similarProducts" to Schema.array(
                                items = Schema.string(),
                                description = "2 to 4 comparable items"
                            ),
                            "marketSummary" to Schema.string(description = "Brief basis for this AI estimate")
                        ),
                        optionalProperties = listOf("brand", "model", "approximateSize", "condition")
                    ),
                    description = "Up to 8 distinct visible objects in the scene"
                )
            )
        )
    }

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            temperature = 0.2f
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primarySingleModel by lazy {
        buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, singleObjectSchema, 4096)
    }
    private val fallbackSingleModel by lazy {
        buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, singleObjectSchema, 4096)
    }

    private val primaryMultiModel by lazy {
        buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, multiObjectSchema, 8192)
    }
    private val fallbackMultiModel by lazy {
        buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, multiObjectSchema, 8192)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun streamJsonWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> String
    ): String {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary Gemini model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun identifyCroppedObject(
        cropBitmap: Bitmap,
        localHintLabel: String?,
        scanMode: ScanMode,
        currency: CurrencyOption
    ): AiObjectValuation {
        val scaledBitmap = scaleBitmapForVision(cropBitmap, maxDimension = 768)
        val promptText = buildString {
            append("You are SnapPrice, a computer vision product analyst. ")
            append("Identify the primary object shown in this cropped camera photograph. ")
            if (!localHintLabel.isNullOrBlank()) {
                append("On-device detector coarse hint: '$localHintLabel'. ")
            }
            append("Active scan focus: ${scanMode.label} (${scanMode.promptHint}). ")
            append("CRITICAL RULES: ")
            append("1. NEVER invent or hallucinate a brand or exact model if it is not clearly visible on the object. Set brand and model to null and isExactModelIdentified to false when uncertain. ")
            append("2. Estimate a realistic current retail market price range (lowestPrice, averagePrice, highestPrice) in ${currency.code} (${currency.countryName} market). ")
            append("3. If the exact model is unknown, give a realistic general category price range for ${currency.countryName} and state that clearly in marketSummary. ")
            append("4. Ensure lowestPrice <= averagePrice <= highestPrice and all prices are positive numbers.")
        }

        val input = content {
            image(scaledBitmap)
            text(promptText)
        }

        val jsonText = streamJsonWithFallback(primarySingleModel, fallbackSingleModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty identification response.")
        }
        return parseSingleValuation(JSONObject(jsonText), fallbackName = localHintLabel ?: "Object")
    }

    suspend fun analyzeFullFrameMultiObject(
        frameBitmap: Bitmap,
        scanMode: ScanMode,
        currency: CurrencyOption
    ): List<AiObjectValuation> {
        val scaledBitmap = scaleBitmapForVision(frameBitmap, maxDimension = 1024)
        val promptText = buildString {
            append("You are SnapPrice, an augmented-reality multi-object shopping scanner. ")
            append("Detect and identify up to 8 distinct, clearly visible objects in this image. ")
            append("Active scan mode: ${scanMode.label} — ${scanMode.promptHint} ")
            append("For each object, return its accurate bounding box as box2d = [ymin, xmin, ymax, xmax] scaled 0..1000, ")
            append("concise object name, category, visually confirmed brand/model (null if NOT visually clear — NEVER invent brands or models), ")
            append("approximate size, visual condition, confidence (0..1), and indicative market prices ")
            append("(lowestPrice, averagePrice, highestPrice) in ${currency.code} for the ${currency.countryName} market. ")
            append("Ensure lowestPrice <= averagePrice <= highestPrice and every bounding box tightly frames the visible object.")
        }

        val input = content {
            image(scaledBitmap)
            text(promptText)
        }

        val jsonText = streamJsonWithFallback(primaryMultiModel, fallbackMultiModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty scene analysis response.")
        }

        val root = JSONObject(jsonText)
        val arr = root.optJSONArray("objects") ?: return emptyList()
        val results = mutableListOf<AiObjectValuation>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val parsed = parseSingleValuation(obj, fallbackName = "Object ${i + 1}")
            results.add(parsed)
        }
        return results
    }

    suspend fun estimateManualSearchValuation(
        query: String,
        currency: CurrencyOption
    ): AiObjectValuation {
        val promptText = buildString {
            append("You are SnapPrice, a product valuation assistant. ")
            append("The user searched manually for: \"$query\". ")
            append("Provide structured identification (name, category, brand/model ONLY if specified in the query, approximateSize, condition='New / Retail') ")
            append("and an indicative current retail price range (lowestPrice, averagePrice, highestPrice) in ${currency.code} ")
            append("for the ${currency.countryName} market. ")
            append("If the query is generic (no exact model), set isExactModelIdentified=false and provide a general category price range. ")
            append("Ensure lowestPrice <= averagePrice <= highestPrice.")
        }

        val jsonText = streamJsonWithFallback(primarySingleModel, fallbackSingleModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(promptText).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty valuation response.")
        }
        return parseSingleValuation(JSONObject(jsonText), fallbackName = query)
    }

    private fun parseSingleValuation(json: JSONObject, fallbackName: String): AiObjectValuation {
        val name = json.optString("name").ifBlank { fallbackName }
        val category = ObjectCategory.fromString(json.optString("category"))
        val brand = json.optString("brand").takeIf { it.isNotBlank() && !it.equals("null", true) }
        val model = json.optString("model").takeIf { it.isNotBlank() && !it.equals("null", true) }
        val approxSize = json.optString("approximateSize").takeIf { it.isNotBlank() && !it.equals("null", true) }
        val condition = json.optString("condition").takeIf { it.isNotBlank() && !it.equals("null", true) }
        val confidence = json.optDouble("confidence", 0.72).toFloat().coerceIn(0.1f, 0.99f)
        val exactModel = json.optBoolean("isExactModelIdentified", false) && (brand != null || model != null)
        val description = json.optString("description").ifBlank { "Detected ${category.displayName.lowercase()} item." }

        val rawLow = json.optDouble("lowestPrice", 0.0).coerceAtLeast(0.0)
        val rawAvg = json.optDouble("averagePrice", rawLow).coerceAtLeast(0.0)
        val rawHigh = json.optDouble("highestPrice", rawAvg).coerceAtLeast(0.0)
        val sorted = listOf(rawLow, rawAvg, rawHigh).sorted()
        val low = sorted[0]
        val avg = if (sorted[1] > 0.0) sorted[1] else sorted[2]
        val high = sorted[2].coerceAtLeast(avg)

        val similarArray = json.optJSONArray("similarProducts")
        val similar = buildList {
            if (similarArray != null) {
                for (i in 0 until similarArray.length()) {
                    val item = similarArray.optString(i).trim()
                    if (item.isNotBlank()) add(item)
                }
            }
        }

        val summary = json.optString("marketSummary").ifBlank {
            if (exactModel) "Indicative AI market estimate for $name."
            else "General category AI estimate — exact model not visually confirmed."
        }

        val boxArr = json.optJSONArray("box2d")
        val box = if (boxArr != null && boxArr.length() == 4) {
            val ymin = (boxArr.optInt(0, 150) / 1000f).coerceIn(0.02f, 0.95f)
            val xmin = (boxArr.optInt(1, 150) / 1000f).coerceIn(0.02f, 0.95f)
            val ymax = (boxArr.optInt(2, 850) / 1000f).coerceIn((ymin + 0.05f).coerceAtMost(0.98f), 0.98f)
            val xmax = (boxArr.optInt(3, 850) / 1000f).coerceIn((xmin + 0.05f).coerceAtMost(0.98f), 0.98f)
            NormalizedRect(left = xmin, top = ymin, right = xmax, bottom = ymax)
        } else {
            null
        }

        return AiObjectValuation(
            identification = ObjectIdentification(
                name = name,
                category = category,
                brand = brand,
                model = model,
                approximateSize = approxSize,
                condition = condition,
                confidence = confidence,
                description = description,
                isExactModelIdentified = exactModel
            ),
            estimatedPrice = avg,
            lowestPrice = low,
            averagePrice = avg,
            highestPrice = high,
            isCategoryEstimate = !exactModel,
            similarProducts = similar,
            marketSummary = summary,
            boundingBox = box
        )
    }

    private fun scaleBitmapForVision(source: Bitmap, maxDimension: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDimension && height <= maxDimension) return source
        val scale = maxDimension.toFloat() / maxOf(width, height).toFloat()
        val newWidth = (width * scale).toInt().coerceAtLeast(1)
        val newHeight = (height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newWidth, newHeight, true)
    }
}
