package com.example.models

import android.graphics.Bitmap
import java.util.UUID

enum class ScanMode(
    val id: String,
    val label: String,
    val promptHint: String,
    val allowedCategories: Set<ObjectCategory>
) {
    EVERYTHING(
        id = "everything",
        label = "Everything",
        promptHint = "Detect and identify all recognizable everyday items, electronics, furniture, appliances, plants, fashion, books, tools, kitchenware, and accessories.",
        allowedCategories = ObjectCategory.entries.toSet()
    ),
    ELECTRONICS(
        id = "electronics",
        label = "Electronics",
        promptHint = "Focus on electronics, smartphones, laptops, monitors, headphones, smartwatches, cameras, remotes, chargers, and appliances.",
        allowedCategories = setOf(
            ObjectCategory.ELECTRONICS,
            ObjectCategory.SMARTPHONES,
            ObjectCategory.HOME_APPLIANCES,
            ObjectCategory.OFFICE_EQUIPMENT,
            ObjectCategory.WATCHES_JEWELRY
        )
    ),
    FURNITURE(
        id = "furniture",
        label = "Furniture",
        promptHint = "Focus on furniture, chairs, desks, sofas, tables, lamps, shelving, rugs, decorative pieces, and household furnishings.",
        allowedCategories = setOf(
            ObjectCategory.FURNITURE,
            ObjectCategory.DECORATIVE,
            ObjectCategory.HOUSEHOLD,
            ObjectCategory.PLANTS
        )
    ),
    FASHION(
        id = "fashion",
        label = "Fashion",
        promptHint = "Focus on clothing, shoes, bags, sunglasses, watches, jewelry, and wearable accessories.",
        allowedCategories = setOf(
            ObjectCategory.CLOTHING_FOOTWEAR,
            ObjectCategory.WATCHES_JEWELRY
        )
    ),
    SHOPPING(
        id = "shopping",
        label = "Shopping",
        promptHint = "Focus on retail shelf goods, consumer packaged products, groceries, kitchen items, gadgets, toys, sports gear, and boxed merchandise.",
        allowedCategories = ObjectCategory.entries.toSet()
    );

    companion object {
        fun fromId(id: String?): ScanMode = entries.firstOrNull { it.id == id } ?: EVERYTHING
    }
}

enum class ObjectCategory(val displayName: String) {
    ELECTRONICS("Electronics & Gadgets"),
    SMARTPHONES("Smartphones & Accessories"),
    FURNITURE("Furniture"),
    HOME_APPLIANCES("Home Appliances"),
    CLOTHING_FOOTWEAR("Clothing & Footwear"),
    WATCHES_JEWELRY("Watches & Jewelry"),
    KITCHEN("Kitchen Items"),
    TOOLS("Tools & Equipment"),
    TOYS_GAMES("Toys & Games"),
    VEHICLES("Vehicles & Accessories"),
    FOOD_GROCERIES("Food & Groceries"),
    OFFICE_EQUIPMENT("Office Equipment"),
    SPORTS("Sports Equipment"),
    HOUSEHOLD("Household Objects"),
    DECORATIVE("Decorative Items"),
    PLANTS("Plants & Nature"),
    OTHER("Recognizable Object");

    companion object {
        fun fromString(raw: String?): ObjectCategory {
            val normalized = raw.orEmpty().trim().lowercase()
            return when {
                "phone" in normalized || "mobile" in normalized || "smartphone" in normalized -> SMARTPHONES
                "electronic" in normalized || "gadget" in normalized || "headphone" in normalized ||
                    "audio" in normalized || "computer" in normalized || "laptop" in normalized ||
                    "monitor" in normalized || "camera" in normalized || "remote" in normalized -> ELECTRONICS
                "furniture" in normalized || "chair" in normalized || "table" in normalized ||
                    "desk" in normalized || "sofa" in normalized -> FURNITURE
                "appliance" in normalized || "lamp" in normalized || "fan" in normalized -> HOME_APPLIANCES
                "cloth" in normalized || "fashion" in normalized || "shoe" in normalized ||
                    "footwear" in normalized || "apparel" in normalized || "bag" in normalized -> CLOTHING_FOOTWEAR
                "watch" in normalized || "jewel" in normalized -> WATCHES_JEWELRY
                "kitchen" in normalized || "mug" in normalized || "cup" in normalized ||
                    "bottle" in normalized || "cookware" in normalized -> KITCHEN
                "tool" in normalized || "hardware" in normalized -> TOOLS
                "toy" in normalized || "game" in normalized -> TOYS_GAMES
                "vehicle" in normalized || "car" in normalized || "bike" in normalized -> VEHICLES
                "food" in normalized || "grocer" in normalized || "drink" in normalized -> FOOD_GROCERIES
                "office" in normalized || "book" in normalized || "stationery" in normalized -> OFFICE_EQUIPMENT
                "sport" in normalized || "fitness" in normalized -> SPORTS
                "decor" in normalized || "art" in normalized -> DECORATIVE
                "plant" in normalized || "flower" in normalized -> PLANTS
                "household" in normalized || "home" in normalized -> HOUSEHOLD
                else -> OTHER
            }
        }
    }
}

enum class CurrencyOption(
    val code: String,
    val symbol: String,
    val countryName: String,
    val countryCode: String,
    val googleDomain: String
) {
    PKR("PKR", "PKR", "Pakistan", "pk", "google.com.pk"),
    USD("USD", "$", "United States", "us", "google.com"),
    EUR("EUR", "€", "European Union", "de", "google.de"),
    GBP("GBP", "£", "United Kingdom", "uk", "google.co.uk"),
    INR("INR", "₹", "India", "in", "google.co.in"),
    AED("AED", "AED", "United Arab Emirates", "ae", "google.ae"),
    SAR("SAR", "SAR", "Saudi Arabia", "sa", "google.com.sa"),
    CAD("CAD", "CA$", "Canada", "ca", "google.ca"),
    AUD("AUD", "A$", "Australia", "au", "google.com.au");

    companion object {
        fun fromCode(code: String?): CurrencyOption =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PKR
    }
}

enum class PriceSourceType {
    VERIFIED_LISTING,
    AI_ESTIMATE
}

data class ProductListing(
    val title: String,
    val seller: String,
    val price: Double?,
    val currency: String,
    val productUrl: String,
    val isVerifiedLivePrice: Boolean,
    val conditionNote: String? = null
)

data class PriceResult(
    val estimatedPrice: Double,
    val lowestPrice: Double,
    val averagePrice: Double,
    val highestPrice: Double,
    val currency: String,
    val sourceType: PriceSourceType,
    val isCategoryEstimate: Boolean,
    val priceSourceLabel: String,
    val listings: List<ProductListing>,
    val similarProducts: List<String>,
    val marketSummary: String,
    val lastUpdatedMillis: Long = System.currentTimeMillis()
)

data class ObjectIdentification(
    val name: String,
    val category: ObjectCategory,
    val brand: String? = null,
    val model: String? = null,
    val approximateSize: String? = null,
    val condition: String? = null,
    val confidence: Float = 0.7f,
    val description: String = "",
    val isExactModelIdentified: Boolean = false
)

/**
 * Normalized bounding box in preview coordinates (0f..1f).
 */
data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    val area: Float get() = width * height
}

enum class AnalysisPhase {
    DETECTED_LOCAL,
    ANALYZING_AI,
    PRICED,
    ERROR
}

data class DetectedObjectUiModel(
    val id: String = UUID.randomUUID().toString(),
    val trackingId: Int,
    val boundingBox: NormalizedRect,
    val identification: ObjectIdentification,
    val priceResult: PriceResult? = null,
    val phase: AnalysisPhase = AnalysisPhase.DETECTED_LOCAL,
    val errorMessage: String? = null,
    val cropBitmap: Bitmap? = null,
    val cropImagePath: String? = null,
    val isSaved: Boolean = false,
    val historyId: Long? = null,
    val lastSeenMillis: Long = System.currentTimeMillis()
)

data class AppSettings(
    val currency: CurrencyOption = CurrencyOption.PKR,
    val scanMode: ScanMode = ScanMode.EVERYTHING,
    val autoAiIdentification: Boolean = true,
    val shoppingProxyUrl: String = ""
)

sealed interface ScannerBannerState {
    data object Idle : ScannerBannerState
    data class Scanning(val count: Int) : ScannerBannerState
    data object AnalyzingAi : ScannerBannerState
    data object Paused : ScannerBannerState
    data class Error(val message: String) : ScannerBannerState
}
