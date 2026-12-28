package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.AccentPreset
import com.example.data.ThemeMode

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/**
 * Distinct tonal palette assigned per lobby slot (3PM Ocean, 6PM Amber, 9PM Iris, etc.)
 * so lobbies, today's schedule, and calendar summaries immediately stand out from each other.
 */
data class LobbyAccentPalette(
    val key: String,
    val label: String,
    val primary: Color,
    val container: Color,
    val border: Color,
    val badgeBg: Color
)

val LobbyFrameColorKeys = listOf("OCEAN", "AMBER", "IRIS", "EMERALD", "CRIMSON", "ROSE")
val LobbyAccentChoices = LobbyFrameColorKeys

fun resolveLobbyAccentKey(lobbyAccentKey: String, timeLabel: String): String {
    if (lobbyAccentKey.isNotBlank() && lobbyAccentKey != "AUTO") return lobbyAccentKey
    val t = timeLabel.uppercase()
    return when {
        t.contains("3:") || t.contains("2:") || t.contains("1:") || t.contains("4:") || t.contains("AM") -> "OCEAN"
        t.contains("9:") || t.contains("10:") || t.contains("11:") || t.contains("NIGHT") -> "IRIS"
        else -> "AMBER"
    }
}

@Composable
fun lobbyAccentPalette(
    lobbyAccentKey: String,
    timeLabel: String
): LobbyAccentPalette {
    val isDark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.4f }
    val key = resolveLobbyAccentKey(lobbyAccentKey, timeLabel)
    return when (key) {
        "OCEAN" -> LobbyAccentPalette(
            key = "OCEAN", label = "Ocean",
            primary = if (isDark) Color(0xFF4FC3F7) else Color(0xFF0277BD),
            container = if (isDark) Color(0xFF0D2535) else Color(0xFFE3F2FD),
            border = if (isDark) Color(0xFF1F4E6B) else Color(0xFF90CAF9),
            badgeBg = if (isDark) Color(0xFF133952) else Color(0xFFBBDEFB)
        )
        "IRIS" -> LobbyAccentPalette(
            key = "IRIS", label = "Iris",
            primary = if (isDark) Color(0xFFB39DDB) else Color(0xFF5E35B1),
            container = if (isDark) Color(0xFF211834) else Color(0xFFEDE7F6),
            border = if (isDark) Color(0xFF493675) else Color(0xFFB39DDB),
            badgeBg = if (isDark) Color(0xFF332454) else Color(0xFFD1C4E9)
        )
        "EMERALD" -> LobbyAccentPalette(
            key = "EMERALD", label = "Emerald",
            primary = if (isDark) Color(0xFF69F0AE) else Color(0xFF00796B),
            container = if (isDark) Color(0xFF0C2621) else Color(0xFFE0F2F1),
            border = if (isDark) Color(0xFF1B5247) else Color(0xFF80CBC4),
            badgeBg = if (isDark) Color(0xFF123D34) else Color(0xFFB2DFDB)
        )
        "CRIMSON" -> LobbyAccentPalette(
            key = "CRIMSON", label = "Crimson",
            primary = if (isDark) Color(0xFFFF8A80) else Color(0xFFC62828),
            container = if (isDark) Color(0xFF2D1416) else Color(0xFFFFEBEE),
            border = if (isDark) Color(0xFF63282D) else Color(0xFFEF9A9A),
            badgeBg = if (isDark) Color(0xFF471C20) else Color(0xFFFFCDD2)
        )
        "ROSE" -> LobbyAccentPalette(
            key = "ROSE", label = "Rose",
            primary = if (isDark) Color(0xFFF48FB1) else Color(0xFFAD1457),
            container = if (isDark) Color(0xFF2B1420) else Color(0xFFFCE4EC),
            border = if (isDark) Color(0xFF5C2642) else Color(0xFFF48FB1),
            badgeBg = if (isDark) Color(0xFF421C30) else Color(0xFFF8BBD0)
        )
        else -> LobbyAccentPalette(
            key = "AMBER", label = "Amber",
            primary = if (isDark) Color(0xFFFFB74D) else Color(0xFFD84315),
            container = if (isDark) Color(0xFF2B1D12) else Color(0xFFFFF3E0),
            border = if (isDark) Color(0xFF5F3E20) else Color(0xFFFFCC80),
            badgeBg = if (isDark) Color(0xFF432B17) else Color(0xFFFFE0B2)
        )
    }
}

private fun buildLightScheme(accent: AccentPreset, warmSand: Boolean): ColorScheme {
    val primary = if (accent == AccentPreset.DYNAMIC_MONET) FfOrangePrimary else Color(accent.primaryHex)
    val secondary = if (accent == AccentPreset.DYNAMIC_MONET) FfTealSecondary else Color(accent.secondaryHex)
    val bg = if (warmSand) Color(0xFFF5EFE6) else Color(0xFFFBF9F7)
    val lowest = if (warmSand) Color(0xFFFCF8F2) else Color(0xFFFFFFFF)
    val low = if (warmSand) Color(0xFFEDE4D7) else Color(0xFFF4F1EE)
    val mid = if (warmSand) Color(0xFFE5DAC9) else Color(0xFFECE8E4)
    val high = if (warmSand) Color(0xFFDDD0BC) else Color(0xFFE5E0DB)
    val highest = if (warmSand) Color(0xFFD5C6B0) else Color(0xFFDDD7D2)
    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = lerp(lowest, primary, if (warmSand) 0.18f else 0.14f),
        onPrimaryContainer = lerp(Color(0xFF1D1B19), primary, 0.72f),
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = lerp(lowest, secondary, if (warmSand) 0.18f else 0.14f),
        onSecondaryContainer = lerp(Color(0xFF1D1B19), secondary, 0.72f),
        tertiary = FfGoldTertiary,
        onTertiary = Color.White,
        tertiaryContainer = FfGoldContainer,
        onTertiaryContainer = Color(0xFF3E2200),
        background = bg,
        onBackground = Color(0xFF1D1B19),
        surface = bg,
        onSurface = Color(0xFF1D1B19),
        surfaceVariant = high,
        onSurfaceVariant = Color(0xFF594F48),
        surfaceContainerLowest = lowest,
        surfaceContainerLow = low,
        surfaceContainer = mid,
        surfaceContainerHigh = high,
        surfaceContainerHighest = highest,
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
    themeMode: ThemeMode = ThemeMode.LIGHT,
    accentPreset: AccentPreset = AccentPreset.DYNAMIC_MONET,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT, ThemeMode.WARM_PAPER -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val useAmoled = themeMode == ThemeMode.AMOLED
    val warmSand = themeMode == ThemeMode.WARM_PAPER
    val context = LocalContext.current

    val colorScheme = when {
        accentPreset == AccentPreset.DYNAMIC_MONET && !warmSand && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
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
        else -> buildLightScheme(accentPreset, warmSand)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes
    ) {
        CompositionLocalProvider(LocalContentColor provides colorScheme.onBackground) {
            content()
        }
    }
}
