package com.example.ui.scanner

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.AnalysisPhase
import com.example.models.DetectedObjectUiModel
import com.example.models.PriceSourceType
import com.example.pricing.CurrencyFormatter
import com.example.ui.theme.AmberEstimate
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanVerified
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassOverlayDark
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MistGray
import com.example.ui.theme.PureWhite
import kotlin.math.roundToInt

@Composable
fun ArOverlayCanvas(
    detectedObjects: List<DetectedObjectUiModel>,
    selectedObjectId: String?,
    onObjectTap: (DetectedObjectUiModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "ar_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        // 1. Emerald AR corner-bracket bounding boxes drawn cleanly on Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            detectedObjects.forEach { obj ->
                val rect = obj.boundingBox
                val left = rect.left * size.width
                val top = rect.top * size.height
                val right = rect.right * size.width
                val bottom = rect.bottom * size.height
                val boxW = (right - left).coerceAtLeast(24f)
                val boxH = (bottom - top).coerceAtLeast(24f)
                val cornerLen = (minOf(boxW, boxH) * 0.22f).coerceIn(14.dp.toPx(), 34.dp.toPx())

                val isSelected = obj.id == selectedObjectId
                val strokeColor = when {
                    obj.phase == AnalysisPhase.ERROR -> CoralError.copy(alpha = 0.85f)
                    isSelected -> EmeraldGlow
                    obj.phase == AnalysisPhase.ANALYZING_AI -> EmeraldNeon.copy(alpha = pulseAlpha)
                    else -> EmeraldNeon.copy(alpha = 0.88f)
                }
                val strokeWidth = if (isSelected) 3.2.dp.toPx() else 2.2.dp.toPx()

                // Subtle emerald translucent fill when selected or analyzing
                if (isSelected || obj.phase == AnalysisPhase.ANALYZING_AI) {
                    drawRect(
                        color = EmeraldNeon.copy(alpha = if (isSelected) 0.10f else 0.05f),
                        topLeft = Offset(left, top),
                        size = androidx.compose.ui.geometry.Size(boxW, boxH)
                    )
                }

                // Top-left corner
                drawLine(strokeColor, Offset(left, top), Offset(left + cornerLen, top), strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, Offset(left, top), Offset(left, top + cornerLen), strokeWidth, StrokeCap.Round)
                // Top-right corner
                drawLine(strokeColor, Offset(right, top), Offset(right - cornerLen, top), strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, Offset(right, top), Offset(right, top + cornerLen), strokeWidth, StrokeCap.Round)
                // Bottom-left corner
                drawLine(strokeColor, Offset(left, bottom), Offset(left + cornerLen, bottom), strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, Offset(left, bottom), Offset(left, bottom - cornerLen), strokeWidth, StrokeCap.Round)
                // Bottom-right corner
                drawLine(strokeColor, Offset(right, bottom), Offset(right - cornerLen, bottom), strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, Offset(right, bottom), Offset(right, bottom - cornerLen), strokeWidth, StrokeCap.Round)
            }
        }

        // 2. Floating translucent glass price callout labels anchored to detected objects
        val tagEstWidthPx = with(density) { 156.dp.toPx() }
        val tagEstHeightPx = with(density) { 58.dp.toPx() }
        val topSafeMarginPx = with(density) { 108.dp.toPx() }
        val bottomSafeMarginPx = with(density) { 236.dp.toPx() }
        val horizontalMarginPx = with(density) { 12.dp.toPx() }

        detectedObjects.forEach { obj ->
            val centerX = obj.boundingBox.centerX * widthPx
            val anchorY = (obj.boundingBox.top * heightPx) - with(density) { 14.dp.toPx() }

            val clampedX = (centerX - tagEstWidthPx / 2f)
                .coerceIn(horizontalMarginPx, (widthPx - tagEstWidthPx - horizontalMarginPx).coerceAtLeast(horizontalMarginPx))
            val clampedY = anchorY
                .coerceIn(topSafeMarginPx, (heightPx - bottomSafeMarginPx - tagEstHeightPx).coerceAtLeast(topSafeMarginPx))

            FloatingArPriceTag(
                item = obj,
                isSelected = obj.id == selectedObjectId,
                onClick = { onObjectTap(obj) },
                modifier = Modifier
                    .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
                    .testTag("ar_tag_${obj.trackingId}")
            )
        }
    }
}

@Composable
private fun FloatingArPriceTag(
    item: DetectedObjectUiModel,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon = resolveObjectIcon(item.identification.name, item.identification.category)
    val confidencePct = (item.identification.confidence * 100).roundToInt().coerceIn(10, 99)

    val borderColor = when {
        isSelected -> EmeraldGlow
        item.phase == AnalysisPhase.ERROR -> CoralError.copy(alpha = 0.7f)
        item.priceResult?.sourceType == PriceSourceType.VERIFIED_LISTING -> CyanVerified.copy(alpha = 0.85f)
        item.phase == AnalysisPhase.PRICED -> EmeraldBorder
        else -> GlassBorder
    }

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .widthIn(min = 122.dp, max = 188.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = GlassOverlayDark,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(EmeraldNeon.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                if (item.phase == AnalysisPhase.ANALYZING_AI) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = EmeraldNeon,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = item.identification.category.displayName,
                        tint = EmeraldNeon,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f, fill = false)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.identification.name,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    ConfidenceDot(confidence = item.identification.confidence)
                }

                Spacer(modifier = Modifier.height(1.dp))

                when (item.phase) {
                    AnalysisPhase.PRICED -> {
                        val price = item.priceResult
                        if (price != null && price.estimatedPrice > 0.0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = CurrencyFormatter.format(price.estimatedPrice, price.currency),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = EmeraldNeon,
                                    maxLines = 1
                                )
                                val tagText = if (price.sourceType == PriceSourceType.VERIFIED_LISTING) "LIVE" else "EST"
                                val tagColor = if (price.sourceType == PriceSourceType.VERIFIED_LISTING) CyanVerified else AmberEstimate
                                Text(
                                    text = tagText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                    color = tagColor,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(tagColor.copy(alpha = 0.16f))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "Tap for details",
                                style = MaterialTheme.typography.bodySmall,
                                color = MistGray,
                                maxLines = 1
                            )
                        }
                    }

                    AnalysisPhase.ANALYZING_AI -> {
                        Text(
                            text = "Pricing…",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = EmeraldGlow,
                            maxLines = 1
                        )
                    }

                    AnalysisPhase.DETECTED_LOCAL -> {
                        Text(
                            text = "Tap to price • $confidencePct%",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MistGray,
                            maxLines = 1
                        )
                    }

                    AnalysisPhase.ERROR -> {
                        Text(
                            text = "Retry scan",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = CoralError,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfidenceDot(confidence: Float) {
    val dotColor: Color = when {
        confidence >= 0.78f -> EmeraldNeon
        confidence >= 0.55f -> AmberEstimate
        else -> MistGray
    }
    Box(
        modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(dotColor)
    )
}
