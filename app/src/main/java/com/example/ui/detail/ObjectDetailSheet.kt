package com.example.ui.detail

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.models.AnalysisPhase
import com.example.models.CurrencyOption
import com.example.models.DetectedObjectUiModel
import com.example.models.PriceResult
import com.example.models.PriceSourceType
import com.example.models.ProductListing
import com.example.pricing.CurrencyFormatter
import com.example.ui.scanner.resolveObjectIcon
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberEstimate
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanVerified
import com.example.ui.theme.DeepCharcoal
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MistGray
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ObjectDetailSheet(
    item: DetectedObjectUiModel,
    currency: CurrencyOption,
    onDismiss: () -> Unit,
    onToggleSave: () -> Unit,
    onRefreshPrice: () -> Unit,
    onSearchSimilar: (String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bitmapImage = remember(item.cropBitmap) { item.cropBitmap?.asImageBitmap() }
    val idInfo = item.identification
    val price = item.priceResult

    val searchQuery = remember(idInfo) {
        listOfNotNull(idInfo.brand, idInfo.model, idInfo.name)
            .distinctBy { it.lowercase() }
            .joinToString(" ")
            .ifBlank { idInfo.name }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DeepCharcoal,
        contentColor = PureWhite,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .size(width = 42.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(GlassBorder)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header row: Cropped photo + Title + Close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(ObsidianBlack),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        bitmapImage != null -> {
                            Image(
                                bitmap = bitmapImage,
                                contentDescription = idInfo.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                        !item.cropImagePath.isNullOrBlank() && File(item.cropImagePath).exists() -> {
                            AsyncImage(
                                model = File(item.cropImagePath),
                                contentDescription = idInfo.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = resolveObjectIcon(idInfo.name, idInfo.category),
                                contentDescription = idInfo.name,
                                tint = EmeraldNeon,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = idInfo.category.displayName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldNeon,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = idInfo.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = PureWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val brandModelText = listOfNotNull(idInfo.brand, idInfo.model)
                        .joinToString(" • ")
                        .ifBlank { "Brand/model not visually confirmed" }
                    Text(
                        text = brandModelText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("detail_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close details",
                        tint = MistGray
                    )
                }
            }

            // Loading or Error banner inside sheet
            if (item.phase == AnalysisPhase.ANALYZING_AI) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EmeraldContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, EmeraldNeon.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = EmeraldNeon,
                            strokeWidth = 2.5.dp
                        )
                        Column {
                            Text(
                                text = "Analyzing object & market pricing…",
                                style = MaterialTheme.typography.titleSmall,
                                color = PureWhite
                            )
                            Text(
                                text = "Identifying visual details with Gemini AI and checking ${currency.countryName} prices.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MistGray
                            )
                        }
                    }
                }
            } else if (!item.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CoralContainer,
                    border = BorderStroke(1.dp, CoralError.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = CoralError,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = item.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Market Price Breakdown Card
            if (price != null) {
                MarketValueCard(price = price)
            }

            // Visual description & identification specs
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CharcoalSurface,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (idInfo.description.isNotBlank()) {
                        Text(
                            text = idInfo.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite
                        )
                    }

                    HorizontalDivider(color = GlassBorder)

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SpecChip(
                            label = stringResource(R.string.label_confidence),
                            value = "${(idInfo.confidence * 100).roundToInt()}%"
                        )
                        idInfo.condition?.let {
                            SpecChip(label = stringResource(R.string.label_condition), value = it)
                        }
                        idInfo.approximateSize?.let {
                            SpecChip(label = stringResource(R.string.label_approx_size), value = it)
                        }
                        if (price != null) {
                            SpecChip(
                                label = stringResource(R.string.label_price_source),
                                value = price.priceSourceLabel
                            )
                        }
                    }

                    if (price != null) {
                        Text(
                            text = "${stringResource(R.string.label_last_updated)}: ${CurrencyFormatter.formatTimestamp(price.lastUpdatedMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MistGray
                        )
                    }
                }
            }

            // Seller & Retailer Comparison Listings
            if (price != null && price.listings.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.label_price_comparison),
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    price.listings.forEachIndexed { idx, listing ->
                        RetailerListingCard(
                            listing = listing,
                            onOpenUrl = { openUrlInBrowser(context, listing.productUrl) },
                            modifier = Modifier.testTag("retailer_listing_$idx")
                        )
                    }
                }
            }

            // Similar products chips
            if (price != null && price.similarProducts.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.label_similar_products),
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    price.similarProducts.forEach { similar ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CharcoalElevated,
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSearchSimilar(similar) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = EmeraldNeon,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = similar,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PureWhite
                                )
                            }
                        }
                    }
                }
            }

            // Primary Action Buttons Row: Save, Share, Refresh, Search Online
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onToggleSave,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (item.isSaved) EmeraldNeon else GlassBorder
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (item.isSaved) EmeraldContainer else CharcoalSurface,
                        contentColor = if (item.isSaved) EmeraldGlow else PureWhite
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_save_button")
                ) {
                    Icon(
                        imageVector = if (item.isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (item.isSaved) {
                            stringResource(R.string.action_saved_item)
                        } else {
                            stringResource(R.string.action_save_item)
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                OutlinedButton(
                    onClick = { shareObjectResult(context, item) },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GlassBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CharcoalSurface,
                        contentColor = PureWhite
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_share),
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                OutlinedButton(
                    onClick = onRefreshPrice,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GlassBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CharcoalSurface,
                        contentColor = PureWhite
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("detail_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_refresh_price),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val url = CurrencyFormatter.buildGoogleShoppingUrl(searchQuery, currency)
                    openUrlInBrowser(context, url)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldNeon,
                    contentColor = ObsidianBlack
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("detail_search_online_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${stringResource(R.string.action_search_online)} (${currency.countryName})",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun MarketValueCard(price: PriceResult) {
    val isVerified = price.sourceType == PriceSourceType.VERIFIED_LISTING
    val badgeBg = if (isVerified) EmeraldContainer else AmberContainer
    val badgeColor = if (isVerified) CyanVerified else AmberEstimate

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CharcoalSurface,
        border = BorderStroke(1.dp, if (isVerified) CyanVerified.copy(alpha = 0.5f) else EmeraldNeon.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Source distinction badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isVerified) Icons.Rounded.Verified else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = badgeColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isVerified) {
                                stringResource(R.string.badge_verified_listing)
                            } else {
                                stringResource(R.string.badge_ai_estimate)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor
                        )
                    }
                }

                if (price.isCategoryEstimate) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = CharcoalElevated
                    ) {
                        Text(
                            text = stringResource(R.string.badge_category_estimate),
                            style = MaterialTheme.typography.labelSmall,
                            color = MistGray,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Hero Average / Estimated Price
            Column {
                Text(
                    text = if (isVerified) "Typical Market Price" else "Estimated Market Value",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray
                )
                Text(
                    text = CurrencyFormatter.format(price.estimatedPrice, price.currency),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = EmeraldNeon
                )
            }

            // Visual price range bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(EmeraldGlow, EmeraldNeon, AmberEstimate)
                        )
                    )
            )

            // Lowest | Average | Highest breakdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PriceStatColumn(
                    label = stringResource(R.string.label_lowest),
                    amount = CurrencyFormatter.format(price.lowestPrice, price.currency),
                    accent = PureWhite,
                    alignment = Alignment.Start
                )
                PriceStatColumn(
                    label = stringResource(R.string.label_average),
                    amount = CurrencyFormatter.format(price.averagePrice, price.currency),
                    accent = EmeraldNeon,
                    alignment = Alignment.CenterHorizontally
                )
                PriceStatColumn(
                    label = stringResource(R.string.label_highest),
                    amount = CurrencyFormatter.format(price.highestPrice, price.currency),
                    accent = PureWhite,
                    alignment = Alignment.End
                )
            }

            // Market summary / honesty disclaimer
            Text(
                text = if (isVerified) {
                    price.marketSummary
                } else {
                    "${price.marketSummary} ${stringResource(R.string.price_estimate_disclaimer)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MistGray
            )
        }
    }
}

@Composable
private fun PriceStatColumn(
    label: String,
    amount: String,
    accent: Color,
    alignment: Alignment.Horizontal
) {
    Column(horizontalAlignment = alignment) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MistGray
        )
        Text(
            text = amount,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 13.sp
            ),
            color = accent
        )
    }
}

@Composable
private fun SpecChip(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianBlack.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$label:",
                style = MaterialTheme.typography.bodySmall,
                color = MistGray
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = PureWhite
            )
        }
    }
}

@Composable
private fun RetailerListingCard(
    listing: ProductListing,
    onOpenUrl: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenUrl),
        shape = RoundedCornerShape(14.dp),
        color = CharcoalSurface,
        border = BorderStroke(
            1.dp,
            if (listing.isVerifiedLivePrice) CyanVerified.copy(alpha = 0.4f) else GlassBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(EmeraldContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Storefront,
                    contentDescription = listing.seller,
                    tint = if (listing.isVerifiedLivePrice) CyanVerified else EmeraldNeon,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = listing.seller,
                    style = MaterialTheme.typography.titleSmall,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listing.conditionNote ?: listing.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                if (listing.price != null && listing.isVerifiedLivePrice) {
                    Text(
                        text = CurrencyFormatter.format(listing.price, listing.currency),
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                        color = EmeraldNeon
                    )
                    Text(
                        text = "Live listing",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanVerified
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Check live",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldNeon
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open retailer",
                            tint = EmeraldNeon,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun openUrlInBrowser(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    }
}

private fun shareObjectResult(context: Context, item: DetectedObjectUiModel) {
    val id = item.identification
    val price = item.priceResult
    val shareText = buildString {
        appendLine("SnapPrice Scan Result")
        appendLine("Item: ${id.name}")
        val brandModel = listOfNotNull(id.brand, id.model).joinToString(" ")
        if (brandModel.isNotBlank()) appendLine("Brand/Model: $brandModel")
        appendLine("Category: ${id.category.displayName}")
        if (price != null) {
            val label = if (price.sourceType == PriceSourceType.VERIFIED_LISTING) {
                "Verified Market Range"
            } else {
                "AI-Generated Estimate (not a verified live listing)"
            }
            appendLine("Price Source: $label")
            appendLine("Estimated: ${CurrencyFormatter.format(price.estimatedPrice, price.currency)}")
            appendLine(
                "Range: ${CurrencyFormatter.format(price.lowestPrice, price.currency)} – " +
                    CurrencyFormatter.format(price.highestPrice, price.currency)
            )
        }
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "SnapPrice: ${id.name}")
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, "Share SnapPrice Result"))
}
