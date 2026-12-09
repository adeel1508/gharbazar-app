package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme =
  lightColorScheme(
    primary = BrandNavy,
    onPrimary = OnBrandNavy,
    primaryContainer = BrandNavyContainer,
    onPrimaryContainer = OnBrandNavyContainer,
    secondary = AccentOrange,
    onSecondary = OnAccentOrange,
    secondaryContainer = AccentOrangeContainer,
    onSecondaryContainer = OnAccentOrangeContainer,
    tertiary = TrustGreen,
    onTertiary = OnTrustGreen,
    tertiaryContainer = TrustGreenContainer,
    onTertiaryContainer = OnTrustGreenContainer,
    background = OffWhiteBackground,
    onBackground = CharcoalOnBackground,
    surface = WhiteSurface,
    onSurface = CharcoalOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = GreyOnSurfaceVariant,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    outline = NavyOutline,
    outlineVariant = NavyOutlineVariant,
    error = ErrorRed,
    onError = OnErrorRed,
    errorContainer = ErrorContainerRed,
    onErrorContainer = OnErrorContainerRed,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = BrandNavyPrimaryDark,
    onPrimary = OnBrandNavyDark,
    primaryContainer = BrandNavyContainerDark,
    onPrimaryContainer = OnBrandNavyContainerDark,
    secondary = AccentOrangeDarkTheme,
    onSecondary = OnAccentOrangeDark,
    secondaryContainer = AccentOrangeContainerDark,
    onSecondaryContainer = OnAccentOrangeContainerDark,
    tertiary = TrustGreenDark,
    onTertiary = OnTrustGreenDark,
    tertiaryContainer = TrustGreenContainerDark,
    onTertiaryContainer = OnTrustGreenContainerDark,
    background = NavyBackgroundDark,
    onBackground = LightOnBackgroundDark,
    surface = NavySurfaceDark,
    onSurface = LightOnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    outline = NavyOutlineDark,
    outlineVariant = NavyOutlineVariantDark,
  )

val GharBazarShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun GharBazarTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = GharBazarTypography,
    shapes = GharBazarShapes,
    content = content,
  )
}
