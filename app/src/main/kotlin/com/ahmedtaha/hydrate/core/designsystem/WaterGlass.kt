package com.ahmedtaha.hydrate.core.designsystem

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** True when the user turned system animations off (DESIGN.md Motion spec #8). */
@Composable
fun rememberReducedMotion(): Boolean {
  val resolver = LocalContext.current.contentResolver
  return remember(resolver) {
    Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
  }
}

/**
 * The Today centrepiece: a tapered glass whose water level follows [progress] (0..1) with a
 * spring, topped by two looping waves. [pulse] (0..1) draws the coral Goal Reached ring.
 */
@Composable
fun WaterGlass(progress: Float, contentDescription: String, modifier: Modifier = Modifier, pulse: Float = 0f) {
  val reduceMotion = rememberReducedMotion()
  val level by
    animateFloatAsState(
      targetValue = progress.coerceIn(0f, 1f),
      animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow),
      label = "waterLevel",
    )
  val phase by
    rememberInfiniteTransition(label = "wave")
      .animateFloat(0f, 2f * PI.toFloat(), infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "wavePhase")
  val wavePhase = if (reduceMotion) 0f else phase

  val dark = isSystemInDarkTheme()
  val water = if (dark) waterDark else waterLight
  val waterBack = if (dark) waterBackDark else waterBackLight
  val glass = if (dark) glassDark else glassLight
  val outline = if (dark) glassOutlineDark else glassOutlineLight

  Canvas(modifier.size(180.dp, 250.dp).semantics { this.contentDescription = contentDescription }) {
    val w = size.width
    val h = size.height
    val shape =
      Path().apply {
        moveTo(0f, 0f)
        lineTo(w, 0f)
        lineTo(w * 0.86f, h)
        lineTo(w * 0.14f, h)
        close()
      }

    if (pulse > 0f) {
      scale(0.92f + 0.33f * pulse) {
        drawPath(shape, goalPulse.copy(alpha = 0.7f * (1f - pulse)), style = Stroke(4.dp.toPx(), join = StrokeJoin.Round))
      }
    }

    clipPath(shape) {
      drawRect(glass)
      if (level > 0f) {
        val surface = h * (1f - level)
        drawPath(wave(w, h, surface, 6.dp.toPx(), -wavePhase * 0.6f), waterBack)
        drawPath(wave(w, h, surface + 4.dp.toPx(), 4.dp.toPx(), wavePhase), water)
      }
    }
    drawPath(shape, outline, style = Stroke(3.dp.toPx(), join = StrokeJoin.Round))
  }
}

/** Filled region below a two-period sine surface at [surface] px from the top. */
private fun wave(w: Float, h: Float, surface: Float, amplitude: Float, phase: Float) =
  Path().apply {
    moveTo(0f, h)
    var x = 0f
    while (x <= w) {
      lineTo(x, surface + amplitude * sin(x / w * 4f * PI.toFloat() + phase))
      x += 4f
    }
    lineTo(w, h)
    close()
  }

@Preview(showBackground = true)
@Composable
private fun WaterGlassPreview() {
  HydrateTheme { WaterGlass(progress = 0.5f, contentDescription = "1,250 of 2,500 millilitres") }
}
