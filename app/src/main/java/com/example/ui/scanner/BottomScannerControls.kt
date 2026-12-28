package com.example.ui.scanner

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.models.AnalysisPhase
import com.example.models.DetectedObjectUiModel
import com.example.models.ScanMode
import com.example.pricing.CurrencyFormatter
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassOverlayDark
import com.example.ui.theme.GlassOverlaySubtle
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MistGray
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite

@Composable
fun BottomScannerControls(
    detectedObjects: List<DetectedObjectUiModel>,
    selectedObjectId: String?,
    activeScanMode: ScanMode,
    showScanModeBar: Boolean,
    isPaused: Boolean,
    isDeepScanning: Boolean,
    torchEnabled: Boolean,
    torchAvailable: Boolean,
    onObjectSelected: (DetectedObjectUiModel) -> Unit,
    onGalleryClick: () -> Unit,
    onTorchToggle: () -> Unit,
    onCentralScanClick: () -> Unit,
    onPauseResumeToggle: () -> Unit,
    onToggleScanModeBar: () -> Unit,
    onSelectScanMode: (ScanMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        ObsidianBlack.copy(alpha = 0.72f),
                        ObsidianBlack.copy(alpha = 0.94f)
                    )
                )
            )
            .navigationBarsPadding()
            .padding(top = 8.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Collapsible Scan Mode selector chips
        AnimatedVisibility(
            visible = showScanModeBar,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                items(ScanMode.entries, key = { it.id }) { mode ->
                    val selected = mode == activeScanMode
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectScanMode(mode) },
                        label = {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = GlassOverlayDark,
                            labelColor = MistGray,
                            selectedContainerColor = EmeraldContainer,
                            selectedLabelColor = EmeraldGlow
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = GlassBorder,
                            selectedBorderColor = EmeraldNeon
                        ),
                        modifier = Modifier.testTag("scan_mode_${mode.id}")
                    )
                }
            }
        }

        // Detected items counter + horizontal carousel dock
        if (detectedObjects.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(20.dp),
                color = GlassOverlayDark,
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${detectedObjects.size} detected • ${activeScanMode.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MistGray
                        )
                        Text(
                            text = "Tap item for market details",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldNeon.copy(alpha = 0.85f)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("detected_items_carousel")
                    ) {
                        items(detectedObjects, key = { it.id }) { item ->
                            DetectedCarouselCard(
                                item = item,
                                isSelected = item.id == selectedObjectId,
                                onClick = { onObjectSelected(item) }
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Main Action Row: Gallery | Flash | Central Emerald Shutter | Pause/Resume | Scan Mode
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left cluster: Gallery + Torch
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassActionButton(
                    icon = Icons.Rounded.PhotoLibrary,
                    label = stringResource(R.string.action_gallery),
                    isActive = false,
                    onClick = onGalleryClick,
                    testTagName = "gallery_button"
                )
                GlassActionButton(
                    icon = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                    label = stringResource(R.string.action_flash),
                    isActive = torchEnabled,
                    enabled = torchAvailable,
                    onClick = onTorchToggle,
                    testTagName = "torch_button"
                )
            }

            // Center glowing emerald AR scan button
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .shadow(
                        elevation = 16.dp,
                        shape = CircleShape,
                        ambientColor = EmeraldNeon,
                        spotColor = EmeraldNeon
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(EmeraldGlow, EmeraldNeon, Color(0xFF0A8F4F))
                        )
                    )
                    .border(3.dp, PureWhite.copy(alpha = 0.35f), CircleShape)
                    .clickable(enabled = !isDeepScanning, onClick = onCentralScanClick)
                    .testTag("central_scan_button"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(ObsidianBlack.copy(alpha = 0.85f))
                        .border(1.5.dp, EmeraldNeon, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isDeepScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            color = EmeraldNeon,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CenterFocusStrong,
                            contentDescription = stringResource(R.string.action_deep_scan),
                            tint = PureWhite,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            // Right cluster: Pause/Resume + Scan Mode
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassActionButton(
                    icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    label = if (isPaused) stringResource(R.string.action_resume) else stringResource(R.string.action_pause),
                    isActive = isPaused,
                    onClick = onPauseResumeToggle,
                    testTagName = "pause_resume_button"
                )
                GlassActionButton(
                    icon = Icons.Rounded.Tune,
                    label = stringResource(R.string.action_scan_mode),
                    isActive = showScanModeBar || activeScanMode != ScanMode.EVERYTHING,
                    onClick = onToggleScanModeBar,
                    testTagName = "scan_mode_toggle_button"
                )
            }
        }
    }
}

@Composable
private fun DetectedCarouselCard(
    item: DetectedObjectUiModel,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val imageBitmap = remember(item.cropBitmap) { item.cropBitmap?.asImageBitmap() }
    val fallbackIcon = resolveObjectIcon(item.identification.name, item.identification.category)

    Surface(
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("carousel_item_${item.trackingId}"),
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) EmeraldContainer.copy(alpha = 0.72f) else CharcoalElevated.copy(alpha = 0.78f),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) EmeraldNeon else GlassBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianBlack.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                if (imageBitmap != null) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = item.identification.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    Icon(
                        imageVector = fallbackIcon,
                        contentDescription = item.identification.name,
                        tint = EmeraldNeon,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = item.identification.name,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                ),
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(2.dp))

            val priceText = when {
                item.phase == AnalysisPhase.ANALYZING_AI -> "Analyzing…"
                item.priceResult != null && item.priceResult.estimatedPrice > 0.0 ->
                    CurrencyFormatter.format(item.priceResult.estimatedPrice, item.priceResult.currency)
                else -> "Tap to scan"
            }

            Text(
                text = priceText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                ),
                color = if (item.priceResult != null) EmeraldNeon else MistGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GlassActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isActive: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    testTagName: String
) {
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTagName),
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) EmeraldContainer else GlassOverlaySubtle,
        border = BorderStroke(1.dp, if (isActive) EmeraldBorder else GlassBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = when {
                    !enabled -> MistGray.copy(alpha = 0.35f)
                    isActive -> EmeraldNeon
                    else -> PureWhite
                },
                modifier = Modifier.size(21.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                color = when {
                    !enabled -> MistGray.copy(alpha = 0.35f)
                    isActive -> EmeraldGlow
                    else -> MistGray
                },
                maxLines = 1
            )
        }
    }
}
