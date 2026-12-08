package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val PlayVaultDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = DeepVaultMidnight,
    primaryContainer = Color(0xFF0E3A5C),
    onPrimaryContainer = ElectricCyanLight,
    secondary = EmeraldPulse,
    onSecondary = DeepVaultMidnight,
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = IridescentViolet,
    onTertiary = DeepVaultMidnight,
    background = DeepVaultMidnight,
    onBackground = SlateTextPrimary,
    surface = VaultSurfaceDark,
    onSurface = SlateTextPrimary,
    surfaceVariant = VaultSurfaceContainer,
    onSurfaceVariant = SlateTextSecondary,
    surfaceContainerLow = VaultSurfaceDark,
    surfaceContainer = VaultSurfaceContainer,
    surfaceContainerHigh = VaultSurfaceElevated,
    outline = SlateOutlineDark,
    error = CoralAlert,
    onError = DeepVaultMidnight
)

private val PlayVaultLightColorScheme = lightColorScheme(
    primary = ElectricCyanDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EEFF),
    onPrimaryContainer = Color(0xFF082F49),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFF6366F1),
    onTertiary = Color.White,
    background = LightVaultBackground,
    onBackground = LightTextPrimary,
    surface = LightVaultSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightVaultSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLow = LightVaultSurface,
    surfaceContainer = LightVaultSurfaceVariant,
    surfaceContainerHigh = Color(0xFFD3E4FF),
    outline = LightOutline,
    error = CoralAlertDark,
    onError = Color.White
)

val PlayVaultShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun PlayVaultTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> PlayVaultDarkColorScheme
        else -> PlayVaultLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PlayVaultTypography,
        shapes = PlayVaultShapes,
        content = content
    )
}
