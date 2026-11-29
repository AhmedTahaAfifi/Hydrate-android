package com.ahmedtaha.hydrate.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

internal const val WCAG_AA_TEXT_RATIO = 4.5f
internal const val WCAG_AA_LARGE_RATIO = 3.0f

/** WCAG 2.1 contrast ratio between two opaque sRGB colours (1f..21f). */
internal fun contrastRatio(a: Color, b: Color): Float {
  val l1 = a.luminance()
  val l2 = b.luminance()
  return if (l1 >= l2) (l1 + 0.05f) / (l2 + 0.05f) else (l2 + 0.05f) / (l1 + 0.05f)
}

/**
 * Picks whichever of [first] and [second] has higher contrast against [background], falling back
 * to black or white when neither meets [WCAG_AA_TEXT_RATIO] (e.g. mid-gradient heat-map cells).
 */
internal fun higherContrast(background: Color, first: Color, second: Color): Color {
  val best = if (contrastRatio(background, first) >= contrastRatio(background, second)) first else second
  if (contrastRatio(background, best) >= WCAG_AA_TEXT_RATIO) return best
  return if (contrastRatio(background, Color.Black) >= contrastRatio(background, Color.White)) Color.Black else Color.White
}
