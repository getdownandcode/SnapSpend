package com.getdownandcode.snapspend.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = GreenTealPrimaryLight,
    onPrimary = GreenTealOnPrimaryLight,
    primaryContainer = GreenTealPrimaryContainerLight,
    onPrimaryContainer = GreenTealOnPrimaryContainerLight,
    secondary = GreenTealSecondaryLight,
    onSecondary = GreenTealOnSecondaryLight,
    secondaryContainer = GreenTealSecondaryContainerLight,
    onSecondaryContainer = GreenTealOnSecondaryContainerLight,
    tertiary = GreenTealTertiaryLight,
    onTertiary = GreenTealOnTertiaryLight,
    tertiaryContainer = GreenTealTertiaryContainerLight,
    onTertiaryContainer = GreenTealOnTertiaryContainerLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    surfaceDim = SurfaceDimLight,
    surfaceBright = SurfaceBrightLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    inverseSurface = InverseSurfaceLight,
    inverseOnSurface = InverseOnSurfaceLight,
    inversePrimary = InversePrimaryLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = GreenTealPrimaryDark,
    onPrimary = GreenTealOnPrimaryDark,
    primaryContainer = GreenTealPrimaryContainerDark,
    onPrimaryContainer = GreenTealOnPrimaryContainerDark,
    secondary = GreenTealSecondaryDark,
    onSecondary = GreenTealOnSecondaryDark,
    secondaryContainer = GreenTealSecondaryContainerDark,
    onSecondaryContainer = GreenTealOnSecondaryContainerDark,
    tertiary = GreenTealTertiaryDark,
    onTertiary = GreenTealOnTertiaryDark,
    tertiaryContainer = GreenTealTertiaryContainerDark,
    onTertiaryContainer = GreenTealOnTertiaryContainerDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    surfaceDim = SurfaceDimDark,
    surfaceBright = SurfaceBrightDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    inverseSurface = InverseSurfaceDark,
    inverseOnSurface = InverseOnSurfaceDark,
    inversePrimary = InversePrimaryDark,
)

@Composable
fun SnapSpendTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SnapSpendTypography,
        content = content,
    )
}
