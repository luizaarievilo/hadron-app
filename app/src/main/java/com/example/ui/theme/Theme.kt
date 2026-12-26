package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HadronLightColorScheme = lightColorScheme(
    primary = InkBlack,
    onPrimary = PureWhite,
    primaryContainer = ChalkContainer,
    onPrimaryContainer = InkBlack,
    secondary = GraphiteSecondary,
    onSecondary = PureWhite,
    secondaryContainer = FogContainer,
    onSecondaryContainer = InkBlack,
    tertiary = SlateMuted,
    onTertiary = PureWhite,
    background = PureWhite,
    onBackground = InkBlack,
    surface = PureWhite,
    onSurface = InkBlack,
    surfaceVariant = ChalkContainer,
    onSurfaceVariant = GraphiteSecondary,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = AlabasterSurface,
    surfaceContainer = ChalkContainer,
    surfaceContainerHigh = FogContainer,
    surfaceContainerHighest = HairlineLight,
    outline = HairlineLight,
    outlineVariant = ColorTokens.SubtleHairlineLight,
    error = ErrorLight,
    onError = PureWhite,
    errorContainer = ErrorContainerLight,
    onErrorContainer = InkBlack
)

private val HadronDarkColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = ObsidianVoid,
    primaryContainer = ObsidianElevated,
    onPrimaryContainer = PureWhite,
    secondary = ObsidianSubtle,
    onSecondary = ObsidianVoid,
    secondaryContainer = ObsidianHigh,
    onSecondaryContainer = PureWhite,
    tertiary = ObsidianMuted,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = PureWhite,
    surface = ObsidianSurface,
    onSurface = PureWhite,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = ObsidianSubtle,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianElevated,
    surfaceContainerHigh = ObsidianHigh,
    surfaceContainerHighest = ObsidianBorder,
    outline = ObsidianBorder,
    outlineVariant = ColorTokens.SubtleHairlineDark,
    error = ErrorDark,
    onError = ObsidianVoid,
    errorContainer = ErrorContainerDark,
    onErrorContainer = PureWhite
)

private object ColorTokens {
    val SubtleHairlineLight = androidx.compose.ui.graphics.Color(0xFFEEEEEE)
    val SubtleHairlineDark = androidx.compose.ui.graphics.Color(0xFF1A1A1A)
}

val HadronShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

enum class HadronThemeMode {
    LIGHT, DARK, SYSTEM
}

@Composable
fun HadronTheme(
    themeMode: HadronThemeMode = HadronThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        HadronThemeMode.LIGHT -> false
        HadronThemeMode.DARK -> true
        HadronThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) HadronDarkColorScheme else HadronLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = HadronTypography,
        shapes = HadronShapes,
        content = content
    )
}
