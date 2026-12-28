package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SnapPriceColorScheme = darkColorScheme(
    primary = EmeraldNeon,
    onPrimary = ObsidianBlack,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldGlow,
    secondary = EmeraldVibrant,
    onSecondary = ObsidianBlack,
    secondaryContainer = CharcoalElevated,
    onSecondaryContainer = PureWhite,
    tertiary = AmberEstimate,
    onTertiary = ObsidianBlack,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberEstimate,
    background = ObsidianBlack,
    onBackground = PureWhite,
    surface = DeepCharcoal,
    onSurface = PureWhite,
    surfaceVariant = CharcoalSurface,
    onSurfaceVariant = MistGray,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = DeepCharcoal,
    surfaceContainer = CharcoalSurface,
    surfaceContainerHigh = CharcoalElevated,
    outline = SlateMuted,
    outlineVariant = GlassBorder,
    error = CoralError,
    onError = ObsidianBlack,
    errorContainer = CoralContainer,
    onErrorContainer = CoralError
)

private val SnapPriceShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SnapPriceTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SnapPriceColorScheme,
        typography = Typography,
        shapes = SnapPriceShapes,
        content = content
    )
}
