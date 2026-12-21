package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = DeepNavy,
    onPrimary = CreamBackground,
    primaryContainer = DeepNavyContainer,
    onPrimaryContainer = DeepNavy,
    secondary = SaddleLeather,
    onSecondary = Color.White,
    secondaryContainer = LeatherContainer,
    onSecondaryContainer = SaddleLeather,
    tertiary = PastelSage,
    onTertiary = Color.White,
    tertiaryContainer = PastelSageContainer,
    onTertiaryContainer = Color(0xFF1E3A24),
    background = CreamBackground,
    onBackground = InkCharcoal,
    surface = CreamBackground,
    onSurface = InkCharcoal,
    surfaceVariant = ParchmentSurface,
    onSurfaceVariant = WarmMutedText,
    surfaceContainerLow = ParchmentSurface,
    surfaceContainer = ParchmentSurface,
    surfaceContainerHigh = ParchmentSurfaceHigh,
    outline = WarmOutline,
    outlineVariant = Color(0xFFE5DAC8),
    error = ErrorTerracotta,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkGoldAccent,
    onPrimary = MidnightNavy,
    primaryContainer = DeepInkSurfaceHigh,
    onPrimaryContainer = DarkGoldAccent,
    secondary = DarkLeatherAccent,
    onSecondary = MidnightNavy,
    secondaryContainer = Color(0xFF3A281E),
    onSecondaryContainer = Color(0xFFF3DFCE),
    tertiary = DarkSageAccent,
    onTertiary = MidnightNavy,
    tertiaryContainer = Color(0xFF1F3826),
    onTertiaryContainer = Color(0xFFDCECE0),
    background = MidnightNavy,
    onBackground = SoftCreamText,
    surface = MidnightNavy,
    onSurface = SoftCreamText,
    surfaceVariant = DeepInkSurface,
    onSurfaceVariant = MutedCreamText,
    surfaceContainerLow = DeepInkSurface,
    surfaceContainer = DeepInkSurface,
    surfaceContainerHigh = DeepInkSurfaceHigh,
    outline = DarkOutline,
    outlineVariant = Color(0xFF263554),
    error = DarkError,
    onError = MidnightNavy
)

@Immutable
data class JournalExtendedColors(
    val gold: Color,
    val leather: Color,
    val sage: Color,
    val navy: Color,
    val spineDark: Color,
    val spineHighlight: Color,
    val isDark: Boolean
)

val LocalJournalColors = staticCompositionLocalOf {
    JournalExtendedColors(
        gold = AntiqueGold,
        leather = SaddleLeather,
        sage = PastelSage,
        navy = DeepNavy,
        spineDark = Color(0xFF5A3722),
        spineHighlight = Color(0xFF9F6E4C),
        isDark = false
    )
}

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KusGunluguTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) {
        JournalExtendedColors(
            gold = DarkGoldAccent,
            leather = DarkLeatherAccent,
            sage = DarkSageAccent,
            navy = DeepInkSurfaceHigh,
            spineDark = Color(0xFF2E1E14),
            spineHighlight = Color(0xFF6E4A32),
            isDark = true
        )
    } else {
        JournalExtendedColors(
            gold = AntiqueGold,
            leather = SaddleLeather,
            sage = PastelSage,
            navy = DeepNavy,
            spineDark = Color(0xFF5A3722),
            spineHighlight = Color(0xFF9F6E4C),
            isDark = false
        )
    }

    CompositionLocalProvider(LocalJournalColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
