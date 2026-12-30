package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Immutable
data class StatusPalette(
    val homeFg: Color = StatusHomeFg,
    val homeBg: Color = StatusHomeBg,
    val wireGuardFg: Color = StatusWireGuardFg,
    val wireGuardBg: Color = StatusWireGuardBg,
    val externalVpnFg: Color = StatusExternalVpnFg,
    val externalVpnBg: Color = StatusExternalVpnBg,
    val connectingFg: Color = StatusConnectingFg,
    val connectingBg: Color = StatusConnectingBg,
    val offlineFg: Color = StatusOfflineFg,
    val offlineBg: Color = StatusOfflineBg,
    val idleFg: Color = StatusIdleFg,
    val idleBg: Color = StatusIdleBg
)

val LocalStatusPalette = staticCompositionLocalOf { StatusPalette() }

private val HomeGateLightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = TealOnPrimary,
    primaryContainer = TealPrimaryContainer,
    onPrimaryContainer = TealOnPrimaryContainer,
    secondary = SlateSecondary,
    onSecondary = SlateOnSecondary,
    secondaryContainer = SlateSecondaryContainer,
    onSecondaryContainer = SlateOnSecondaryContainer,
    tertiary = IndigoTertiary,
    onTertiary = IndigoOnTertiary,
    tertiaryContainer = IndigoTertiaryContainer,
    onTertiaryContainer = IndigoOnTertiaryContainer,
    background = SurfaceCanvas,
    onBackground = InkPrimary,
    surface = SurfaceCanvas,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = SurfaceCard,
    surfaceContainerLow = SurfaceContainerLow,
    surfaceContainer = SurfaceContainer,
    surfaceContainerHigh = SurfaceContainerHigh,
    outline = OutlineSubtle,
    outlineVariant = OutlineHairline,
    error = ErrorRed,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer
)

private val HomeGateShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HomeGateTheme(
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicLightColorScheme(LocalContext.current)
    } else {
        HomeGateLightColorScheme
    }

    CompositionLocalProvider(LocalStatusPalette provides StatusPalette()) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HomeGateTypography,
            shapes = HomeGateShapes,
            content = content
        )
    }
}
