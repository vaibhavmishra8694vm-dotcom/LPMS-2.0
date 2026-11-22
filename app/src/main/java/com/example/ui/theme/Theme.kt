package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.lpms.app.data.AccentStyle

private val LpmsLightColorScheme = lightColorScheme(
    primary = LightTextPrimary,
    onPrimary = LightSurface,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightTextPrimary,
    secondary = LightTextSecondary,
    onSecondary = LightSurface,
    secondaryContainer = LightTonalFill,
    onSecondaryContainer = LightTextPrimary,
    tertiary = LightTextSecondary,
    onTertiary = LightSurface,
    tertiaryContainer = LightTonalFill,
    onTertiaryContainer = LightTextPrimary,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightTonalFill,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightBackground,
    surfaceContainer = LightTonalFill,
    surfaceContainerHigh = LightPrimaryContainer,
    surfaceContainerHighest = LightOutline,
    outline = LightOutline,
    outlineVariant = LightOutline,
    error = LightError,
    onError = LightSurface,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightError,
)

private val LpmsDarkColorScheme = darkColorScheme(
    primary = DarkTextPrimary,
    onPrimary = DarkBackground,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkTextPrimary,
    secondary = DarkTextSecondary,
    onSecondary = DarkBackground,
    secondaryContainer = DarkTonalFill,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = DarkTextSecondary,
    onTertiary = DarkBackground,
    tertiaryContainer = DarkTonalFill,
    onTertiaryContainer = DarkTextPrimary,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkTonalFill,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkTonalFill,
    surfaceContainerHigh = DarkPrimaryContainer,
    surfaceContainerHighest = DarkOutline,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = DarkError,
    onError = DarkBackground,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkError,
)

object AppTheme {
    val moduleColors: LpmsModuleColors
        @Composable
        @ReadOnlyComposable
        get() = LocalModuleColors.current
}

@Composable
fun LpmsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentStyle: AccentStyle = AccentStyle.MULTICOLOUR,
    textScale: Float = 1.0f,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) LpmsDarkColorScheme else LpmsLightColorScheme
    val moduleColors = when {
        darkTheme && accentStyle == AccentStyle.MONOCHROME -> DarkMonochromeModuleColors
        darkTheme -> DarkModuleColors
        accentStyle == AccentStyle.MONOCHROME -> LightMonochromeModuleColors
        else -> LightModuleColors
    }

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale * textScale,
    )

    CompositionLocalProvider(
        LocalModuleColors provides moduleColors,
        LocalDensity provides scaledDensity,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LpmsTypography,
            shapes = LpmsShapes,
            content = content,
        )
    }
}
