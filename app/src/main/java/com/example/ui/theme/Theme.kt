package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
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
import com.example.data.AccentPreset
import com.example.data.ThemeMode

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private fun buildLightScheme(accent: AccentPreset): ColorScheme {
    val primary = if (accent == AccentPreset.DYNAMIC_MONET) FfOrangePrimary else Color(accent.primaryHex)
    val secondary = if (accent == AccentPreset.DYNAMIC_MONET) FfTealSecondary else Color(accent.secondaryHex)
    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = primary.copy(alpha = 0.14f),
        onPrimaryContainer = primary.copy(alpha = 0.95f),
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = secondary.copy(alpha = 0.14f),
        onSecondaryContainer = secondary.copy(alpha = 0.95f),
        tertiary = FfGoldTertiary,
        onTertiary = Color.White,
        tertiaryContainer = FfGoldContainer,
        onTertiaryContainer = Color(0xFF3E2200),
        background = LightBg,
        onBackground = Color(0xFF1D1B19),
        surface = LightSurface,
        onSurface = Color(0xFF1D1B19),
        surfaceVariant = LightSurfaceContainerHigh,
        onSurfaceVariant = Color(0xFF594F48),
        surfaceContainerLowest = LightSurfaceContainerLowest,
        surfaceContainerLow = LightSurfaceContainerLow,
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = LightSurfaceContainerHigh,
        surfaceContainerHighest = LightSurfaceContainerHighest,
        outline = LightOutline,
        outlineVariant = LightOutlineVariant
    )
}

private fun buildDarkScheme(accent: AccentPreset, amoled: Boolean): ColorScheme {
    val primary = if (accent == AccentPreset.DYNAMIC_MONET) FfOrangeDarkPrimary else Color(accent.primaryHex).let {
        Color(
            red = (it.red * 0.55f + 0.45f).coerceAtMost(1f),
            green = (it.green * 0.55f + 0.45f).coerceAtMost(1f),
            blue = (it.blue * 0.55f + 0.45f).coerceAtMost(1f)
        )
    }
    val secondary = if (accent == AccentPreset.DYNAMIC_MONET) FfTealDarkSecondary else Color(accent.secondaryHex).let {
        Color(
            red = (it.red * 0.55f + 0.45f).coerceAtMost(1f),
            green = (it.green * 0.55f + 0.45f).coerceAtMost(1f),
            blue = (it.blue * 0.55f + 0.45f).coerceAtMost(1f)
        )
    }
    return darkColorScheme(
        primary = primary,
        onPrimary = Color(0xFF351000),
        primaryContainer = Color(accent.primaryHex).copy(alpha = 0.28f),
        onPrimaryContainer = Color(0xFFFFE6DC),
        secondary = secondary,
        onSecondary = Color(0xFF002D27),
        secondaryContainer = Color(accent.secondaryHex).copy(alpha = 0.25f),
        onSecondaryContainer = Color(0xFFC8F7F0),
        tertiary = FfGoldDarkTertiary,
        onTertiary = Color(0xFF3D2600),
        tertiaryContainer = Color(0xFF5A3900),
        onTertiaryContainer = Color(0xFFFFE2AA),
        background = if (amoled) AmoledBg else DarkBg,
        onBackground = Color(0xFFEDE4DC),
        surface = if (amoled) AmoledBg else DarkSurface,
        onSurface = Color(0xFFEDE4DC),
        surfaceVariant = if (amoled) AmoledContainerHigh else DarkSurfaceContainerHigh,
        onSurfaceVariant = Color(0xFFC7BBB0),
        surfaceContainerLowest = if (amoled) AmoledBg else DarkSurfaceContainerLowest,
        surfaceContainerLow = if (amoled) AmoledContainerLow else DarkSurfaceContainerLow,
        surfaceContainer = if (amoled) AmoledContainer else DarkSurfaceContainer,
        surfaceContainerHigh = if (amoled) AmoledContainerHigh else DarkSurfaceContainerHigh,
        surfaceContainerHighest = if (amoled) AmoledContainerHighest else DarkSurfaceContainerHighest,
        outline = DarkOutline,
        outlineVariant = DarkOutlineVariant
    )
}

@Composable
fun ScrimVaultTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentPreset: AccentPreset = AccentPreset.DYNAMIC_MONET,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val useAmoled = themeMode == ThemeMode.AMOLED
    val context = LocalContext.current

    val colorScheme = when {
        accentPreset == AccentPreset.DYNAMIC_MONET && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val base = if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (useAmoled) {
                base.copy(
                    background = AmoledBg,
                    surface = AmoledBg,
                    surfaceContainerLowest = AmoledBg,
                    surfaceContainerLow = AmoledContainerLow,
                    surfaceContainer = AmoledContainer,
                    surfaceContainerHigh = AmoledContainerHigh,
                    surfaceContainerHighest = AmoledContainerHighest
                )
            } else base
        }
        useDark -> buildDarkScheme(accentPreset, useAmoled)
        else -> buildLightScheme(accentPreset)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
