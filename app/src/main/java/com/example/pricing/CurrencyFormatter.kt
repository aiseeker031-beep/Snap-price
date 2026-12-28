package com.example.pricing

import android.net.Uri
import com.example.models.CurrencyOption
import com.example.models.ProductListing
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object CurrencyFormatter {
    fun format(amount: Double, currencyCode: String): String {
        val option = CurrencyOption.fromCode(currencyCode)
        val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
            maximumFractionDigits = if (option == CurrencyOption.PKR || option == CurrencyOption.INR || amount >= 100.0) 0 else 2
            minimumFractionDigits = 0
        }
        val formattedNumber = if (option == CurrencyOption.PKR || option == CurrencyOption.INR || amount >= 100.0) {
            formatter.format(amount.roundToLong())
        } else {
            formatter.format(amount)
        }
        return when (option) {
            CurrencyOption.USD, CurrencyOption.EUR, CurrencyOption.GBP, CurrencyOption.INR ->
                "${option.symbol}$formattedNumber"
            else -> "${option.symbol} $formattedNumber"
        }
    }

    fun formatTimestamp(millis: Long): String {
        val sdf = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
        return sdf.format(Date(millis))
    }

    fun buildRetailerSearchLinks(
        query: String,
        currency: CurrencyOption
    ): List<ProductListing> {
        val encoded = Uri.encode(query.trim())
        return when (currency) {
            CurrencyOption.PKR -> listOf(
                ProductListing(
                    title = "Search \"$query\" on Daraz.pk",
                    seller = "Daraz Pakistan",
                    price = null,
                    currency = currency.code,
                    productUrl = "https://www.daraz.pk/catalog/?q=$encoded",
                    isVerifiedLivePrice = false,
                    conditionNote = "Check live store prices"
                ),
                ProductListing(
                    title = "Search \"$query\" on PriceOye",
                    seller = "PriceOye.pk",
                    price = null,
                    currency = currency.code,
                    productUrl = "https://priceoye.pk/search?q=$encoded",
                    isVerifiedLivePrice = false,
                    conditionNote = "Electronics & gadgets"
                ),
                ProductListing(
                    title = "Search \"$query\" on OLX Pakistan",
                    seller = "OLX.com.pk",
                    price = null,
                    currency = currency.code,
                    productUrl = "https://www.olx.com.pk/items/q-$encoded",
                    isVerifiedLivePrice = false,
                    conditionNote = "New & pre-owned local listings"
                ),
                ProductListing(
                    title = "Compare \"$query\" on Google Shopping",
                    seller = "Google Shopping",
                    price = null,
                    currency = currency.code,
                    productUrl = "https://www.google.com.pk/search?tbm=shop&q=$encoded",
                    isVerifiedLivePrice = false,
                    conditionNote = "Web-wide comparison"
                )
            )
            CurrencyOption.INR -> listOf(
                ProductListing(
                    title = "Search \"$query\" on Amazon India",
                    seller = "Amazon.in",
                    price = null,
                    currency = currency.code,
                    productUrl = "https://www.amazon.in/s?k=$encoded",
                    isVerifiedLivePrice = false,
                    conditionNote = "Check live store prices"
                ),
                ProductListing(
                    title = "Search \"$query\" on Flipkart",
                    seller = "Flipkart",
                    price = null,
                    currency = currency.code,
                    productUrl = "https://www.flipkart.com/search?q=$encoded",
                    isVerifiedLivePrice = false,
                    conditionNote = "Check live store prices"
                ),
                ProductListing(
                    title = "Compare \"$query\" on Google Shopping",
                    seller = "Google Shopping",
                    price = null,
                    currency = currency.code,
                    productUrl = "https://www.google.co.in/search?tbm=shop&q=$encoded",
                    isVerifiedLivePrice = false,
                    conditionNote = "Web-wide comparison"
                )
            )
            else -> listOf(
                ProductListing(
                    title = "Compare \"$query\" on Google Shopping",
                    seller = "Google Shopping",
                    price = null,
                    currency = currency.code,
                    productUrl = "https://www.${currency.googleDomain}/search?tbm=shop&q=$encoded",
                    isVerifiedLivePrice = false,
                    conditionNote = "Web-wide comparison"
                ),
                ProductListing(
                    title = "Search \"$query\" on Amazon",
                    seller = "Amazon",
                    price = null,
                    currency = currency.code,
                    productUrl = "https://www.amazon.com/s?k=$encoded",
                    isVerifiedLivePrice = false,
                    conditionNote = "Check live store prices"
                ),
                ProductListing(
                    title = "Search \"$query\" on eBay",
                    seller = "eBay",
                    price = null,
                    currency = currency.code,
                    productUrl = "https://www.ebay.com/sch/i.html?_nkw=$encoded",
                    isVerifiedLivePrice = false,
                    conditionNote = "New & used market prices"
                )
            )
        }
    }

    fun buildGoogleShoppingUrl(query: String, currency: CurrencyOption): String {
        val encoded = Uri.encode(query.trim())
        return "https://www.${currency.googleDomain}/search?tbm=shop&q=$encoded"
    }
}
