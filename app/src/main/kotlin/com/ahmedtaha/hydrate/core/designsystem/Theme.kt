package com.ahmedtaha.hydrate.core.designsystem

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.ahmedtaha.hydrate.settings.VolumeUnit

internal val LightColorScheme =
  lightColorScheme(
    primary = primaryLight,
    onPrimary = onPrimaryLight,
    primaryContainer = primaryContainerLight,
    onPrimaryContainer = onPrimaryContainerLight,
    secondary = secondaryLight,
    onSecondary = onSecondaryLight,
    secondaryContainer = secondaryContainerLight,
    onSecondaryContainer = onSecondaryContainerLight,
    tertiary = tertiaryLight,
    onTertiary = onTertiaryLight,
    tertiaryContainer = tertiaryContainerLight,
    onTertiaryContainer = onTertiaryContainerLight,
    background = backgroundLight,
    onBackground = onBackgroundLight,
    surface = surfaceLight,
    onSurface = onSurfaceLight,
    surfaceVariant = surfaceVariantLight,
    onSurfaceVariant = onSurfaceVariantLight,
    outlineVariant = outlineVariantLight,
    inversePrimary = inversePrimaryLight,
    surfaceContainerLowest = surfaceContainerLowestLight,
    surfaceContainerLow = surfaceContainerLowLight,
    surfaceContainer = surfaceContainerLight,
    surfaceContainerHigh = surfaceContainerHighLight,
    surfaceContainerHighest = surfaceContainerHighestLight,
  )

internal val DarkColorScheme =
  darkColorScheme(
    primary = primaryDark,
    onPrimary = onPrimaryDark,
    primaryContainer = primaryContainerDark,
    onPrimaryContainer = onPrimaryContainerDark,
    secondary = secondaryDark,
    onSecondary = onSecondaryDark,
    secondaryContainer = secondaryContainerDark,
    onSecondaryContainer = onSecondaryContainerDark,
    tertiary = tertiaryDark,
    onTertiary = onTertiaryDark,
    tertiaryContainer = tertiaryContainerDark,
    onTertiaryContainer = onTertiaryContainerDark,
    background = backgroundDark,
    onBackground = onBackgroundDark,
    surface = surfaceDark,
    onSurface = onSurfaceDark,
    surfaceVariant = surfaceVariantDark,
    onSurfaceVariant = onSurfaceVariantDark,
    outlineVariant = outlineVariantDark,
    inversePrimary = inversePrimaryDark,
    surfaceContainerLowest = surfaceContainerLowestDark,
    surfaceContainerLow = surfaceContainerLowDark,
    surfaceContainer = surfaceContainerDark,
    surfaceContainerHigh = surfaceContainerHighDark,
    surfaceContainerHighest = surfaceContainerHighestDark,
  )

@Immutable
data class GlassColors(
  val water: Color,
  val waterBack: Color,
  val glass: Color,
  val outline: Color,
  val pulse: Color,
)

internal val LightGlassColors =
  GlassColors(
    water = waterLight,
    waterBack = waterBackLight,
    glass = glassLight,
    outline = glassOutlineLight,
    pulse = goalPulse,
  )

internal val DarkGlassColors =
  GlassColors(
    water = waterDark,
    waterBack = waterBackDark,
    glass = glassDark,
    outline = glassOutlineDark,
    pulse = goalPulse,
  )

val LocalGlassColors = staticCompositionLocalOf { LightGlassColors }

@Composable
fun HydrateTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Opt-in setting (DESIGN.md §4.8), read from DataStore by MainActivity; ignored below API 31.
  dynamicColor: Boolean = false,
  unit: VolumeUnit = VolumeUnit.ML,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      // Dynamic colour (Material You) is system-provided, so contrast guarantees apply to LightColorScheme/DarkColorScheme only.
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }
  val isArabic = LocalConfiguration.current.locales[0].language == "ar"
  val glassColors = if (darkTheme) DarkGlassColors else LightGlassColors

  CompositionLocalProvider(
    LocalGlassColors provides glassColors,
    LocalVolumeUnit provides unit,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      shapes = HydrateShapes,
      typography = if (isArabic) ArabicTypography else LatinTypography,
      content = content,
    )
  }
}
