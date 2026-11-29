package com.ahmedtaha.hydrate.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.ahmedtaha.hydrate.history.UNREACHED_BAR_ALPHA
import com.ahmedtaha.hydrate.history.heatMapFillColor
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JUnit WCAG AA contrast checks for Hydrate's light and dark schemes, WaterGlass, and charts.
 * Dynamic colour (Material You) and GlanceTheme widget defaults are system-provided and out of scope.
 */
class ColorContrastTest {
  @Test
  fun lightScheme_meetsWcagAa() {
    assertSchemeContrast("Light", LightColorScheme, LightGlassColors)
  }

  @Test
  fun darkScheme_meetsWcagAa() {
    assertSchemeContrast("Dark", DarkColorScheme, DarkGlassColors)
  }

  private fun assertSchemeContrast(name: String, scheme: ColorScheme, glass: GlassColors) {
    assertMinRatio("$name primary / onPrimary", scheme.onPrimary, scheme.primary, WCAG_AA_TEXT_RATIO)
    assertMinRatio("$name primary on surface", scheme.primary, scheme.surface, WCAG_AA_TEXT_RATIO)
    assertMinRatio("$name primaryContainer / onPrimaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer, WCAG_AA_TEXT_RATIO)
    assertMinRatio("$name secondary / onSecondary", scheme.onSecondary, scheme.secondary, WCAG_AA_TEXT_RATIO)
    assertMinRatio("$name secondaryContainer / onSecondaryContainer", scheme.onSecondaryContainer, scheme.secondaryContainer, WCAG_AA_TEXT_RATIO)
    assertMinRatio("$name tertiary / onTertiary", scheme.onTertiary, scheme.tertiary, WCAG_AA_TEXT_RATIO)
    assertMinRatio("$name tertiary on surface (Goal reached)", scheme.tertiary, scheme.surface, WCAG_AA_TEXT_RATIO)
    assertMinRatio("$name tertiaryContainer / onTertiaryContainer", scheme.onTertiaryContainer, scheme.tertiaryContainer, WCAG_AA_TEXT_RATIO)
    assertMinRatio("$name onBackground on background", scheme.onBackground, scheme.background, WCAG_AA_TEXT_RATIO)
    assertMinRatio("$name onSurface on surface", scheme.onSurface, scheme.surface, WCAG_AA_TEXT_RATIO)
    assertMinRatio("$name onSurfaceVariant on surface", scheme.onSurfaceVariant, scheme.surface, WCAG_AA_TEXT_RATIO)
    assertMinRatio("$name onSurfaceVariant on surfaceContainerLow", scheme.onSurfaceVariant, scheme.surfaceContainerLow, WCAG_AA_TEXT_RATIO)
    assertMinRatio("$name onSurfaceVariant on surfaceContainer", scheme.onSurfaceVariant, scheme.surfaceContainer, WCAG_AA_TEXT_RATIO)
    assertMinRatio("$name error on surface", scheme.error, scheme.surface, WCAG_AA_TEXT_RATIO)
    assertMinRatio("$name error / onError", scheme.onError, scheme.error, WCAG_AA_TEXT_RATIO)
    assertMinRatio("$name errorContainer / onErrorContainer", scheme.onErrorContainer, scheme.errorContainer, WCAG_AA_TEXT_RATIO)

    // Widget colours come from GlanceTheme defaults (system-provided like dynamic colour, out of scope).
    // WeekBarChart current Hydration Day bold label and unreached bar.
    assertMinRatio("$name week chart current day label on surfaceContainerLow", scheme.primary, scheme.surfaceContainerLow, WCAG_AA_TEXT_RATIO)
    val unreachedBar = scheme.primary.copy(alpha = UNREACHED_BAR_ALPHA).compositeOver(scheme.surfaceContainerLow)
    assertMinRatio("$name unreachedBar on surfaceContainerLow", unreachedBar, scheme.surfaceContainerLow, WCAG_AA_LARGE_RATIO)

    // WaterGlass UI components (>= 3.0:1).
    assertMinRatio("$name glass outline on surface", glass.outline, scheme.surface, WCAG_AA_LARGE_RATIO)
    assertMinRatio("$name glass outline on glass", glass.outline, glass.glass, WCAG_AA_LARGE_RATIO)
    assertMinRatio("$name water on glass", glass.water, glass.glass, WCAG_AA_LARGE_RATIO)
    assertMinRatio("$name goal pulse on surface", glass.pulse, scheme.surface, WCAG_AA_LARGE_RATIO)

    // Heat-map day number text across full 0..1 intensity interpolation (>= 4.5:1).
    for (step in 0..100) {
      val fill = heatMapFillColor(scheme.surfaceContainerHigh, scheme.primary, step / 100f)
      val text = higherContrast(fill, scheme.onSurface, scheme.onPrimary)
      assertMinRatio("$name heatmap step=$step", text, fill, WCAG_AA_TEXT_RATIO)
    }
  }

  private fun assertMinRatio(label: String, fg: Color, bg: Color, minRatio: Float) {
    val actual = contrastRatio(fg, bg)
    assertTrue("$label contrast ${"%.2f".format(actual)}:1 < ${"%.1f".format(minRatio)}:1", actual >= minRatio)
  }
}
