package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class RadarExtendedColors(
    val success: Color = SignalEmerald,
    val successContainer: Color = EmeraldContainer,
    val onSuccessContainer: Color = OnEmeraldContainer,
    val warning: Color = SafetyAmber,
    val warningContainer: Color = AmberContainer,
    val onWarningContainer: Color = OnAmberContainer,
    val lineDown: Color = HazardCrimson,
    val lineDownContainer: Color = CrimsonContainer,
    val onLineDownContainer: Color = OnCrimsonContainer,
    val whatsapp: Color = WhatsAppGreen,
    val telegram: Color = TelegramBlue,
    val borderSubtle: Color = BorderHairline,
    val borderStrong: Color = BorderStrong,
    val inkMuted: Color = InkMuted,
)

val LocalRadarColors = staticCompositionLocalOf { RadarExtendedColors() }

private val SpareRadarLightColorScheme = lightColorScheme(
    primary = SafetyAmber,
    onPrimary = Color.White,
    primaryContainer = AmberContainer,
    onPrimaryContainer = OnAmberContainer,
    secondary = SlateNavy,
    onSecondary = Color.White,
    secondaryContainer = SlateContainer,
    onSecondaryContainer = OnSlateContainer,
    tertiary = SignalEmerald,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = OnEmeraldContainer,
    error = HazardCrimson,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = OnCrimsonContainer,
    background = SurfaceCanvas,
    onBackground = InkPrimary,
    surface = SurfaceCard,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = SurfaceCard,
    surfaceContainerLow = SurfaceCanvas,
    surfaceContainer = SurfaceMuted,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerHighest = BorderStrong,
    outline = BorderStrong,
    outlineVariant = BorderHairline,
)

val SpareRadarShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun SpareRadarTheme(
    langCode: String = "en",
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalRadarColors provides RadarExtendedColors()) {
        MaterialTheme(
            colorScheme = SpareRadarLightColorScheme,
            typography = spareRadarTypography(langCode),
            shapes = SpareRadarShapes,
            content = content,
        )
    }
}

object RadarTheme {
    val colors: RadarExtendedColors
        @Composable get() = LocalRadarColors.current
}
