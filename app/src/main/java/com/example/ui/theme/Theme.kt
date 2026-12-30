package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val MojoDarkColorScheme = darkColorScheme(
    primary = ModrinthGreen,
    onPrimary = OnModrinthGreen,
    primaryContainer = ModrinthGreenDim,
    onPrimaryContainer = ModrinthGreenBright,
    secondary = DiamondCyan,
    onSecondary = OnDiamondCyan,
    secondaryContainer = DiamondCyanDim,
    onSecondaryContainer = DiamondCyan,
    tertiary = AmberGold,
    onTertiary = OnAmberGold,
    tertiaryContainer = AmberGoldDim,
    onTertiaryContainer = AmberGold,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ObsidianVoid,
    onSurface = TextPrimary,
    surfaceVariant = IronShale,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = BasaltSlate,
    surfaceContainer = BasaltSlate,
    surfaceContainerHigh = IronShale,
    surfaceContainerHighest = DeepGraphite,
    outline = SlateBorderStrong,
    outlineVariant = SlateBorder,
    error = CoralError,
    onError = Color(0xFF2B0A0A),
    errorContainer = CoralErrorDim,
    onErrorContainer = CoralError,
)

private val MojoShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Immutable
data class MojoExtendedColors(
    val borderSubtle: Color = SlateBorder,
    val borderStrong: Color = SlateBorderStrong,
    val textTertiary: Color = TextTertiary,
    val modpackAccent: Color = VioletMod,
    val modpackContainer: Color = VioletModDim,
    val shaderAccent: Color = DiamondCyan,
    val shaderContainer: Color = DiamondCyanDim,
    val updateAccent: Color = AmberGold,
    val updateContainer: Color = AmberGoldDim,
    val successSoft: Color = ModrinthGreenDim,
)

val LocalMojoColors = staticCompositionLocalOf { MojoExtendedColors() }

@Composable
fun MojoDropTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMojoColors provides MojoExtendedColors()) {
        MaterialTheme(
            colorScheme = MojoDarkColorScheme,
            typography = MojoTypography,
            shapes = MojoShapes,
            content = content,
        )
    }
}

object MojoThemeExtras {
    val colors: MojoExtendedColors
        @Composable get() = LocalMojoColors.current
}
