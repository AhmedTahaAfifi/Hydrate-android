package com.ahmedtaha.hydrate.testing

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

internal fun SemanticsNodeInteraction.assertTouchHeightIsAtLeast(
  rule: ComposeTestRule,
  min: Dp,
): SemanticsNodeInteraction = apply {
  val actual = with(rule.density) { fetchSemanticsNode().touchBoundsInRoot.height.toDp() }
  assertTrue("Expected touch height >= $min, was $actual", actual >= min)
}

internal fun SemanticsNodeInteraction.assertTouchWidthIsAtLeast(
  rule: ComposeTestRule,
  min: Dp,
): SemanticsNodeInteraction = apply {
  val actual = with(rule.density) { fetchSemanticsNode().touchBoundsInRoot.width.toDp() }
  assertTrue("Expected touch width >= $min, was $actual", actual >= min)
}

internal fun SemanticsNodeInteraction.assertNoTextOverflow(): SemanticsNodeInteraction = apply {
  val node = fetchSemanticsNode()
  val action =
    node.config.getOrNull(SemanticsActions.GetTextLayoutResult)
      ?: error("No GetTextLayoutResult semantics action on node")
  val results = mutableListOf<TextLayoutResult>()
  assertTrue("GetTextLayoutResult returned false", action.action?.invoke(results) == true && results.isNotEmpty())
  // Not hasVisualOverflow/didOverflowWidth: wrap-content text reports those whenever it is narrower
  // than its paragraph width. Clipping means lines cut by maxLines, cut vertically, or wider than allowed.
  val clipped = results.filter { r ->
    val maxWidth = r.layoutInput.constraints.maxWidth
    r.multiParagraph.didExceedMaxLines ||
      r.didOverflowHeight ||
      (0 until r.lineCount).any { line -> r.getLineRight(line) - r.getLineLeft(line) > maxWidth + 0.5f }
  }
  assertFalse(
    "Text clipped: ${clipped.map { "'${it.layoutInput.text}' lines=${it.lineCount} maxW=${it.layoutInput.constraints.maxWidth} exceededMaxLines=${it.multiParagraph.didExceedMaxLines} h=${it.didOverflowHeight}" }}",
    clipped.isNotEmpty(),
  )
}
