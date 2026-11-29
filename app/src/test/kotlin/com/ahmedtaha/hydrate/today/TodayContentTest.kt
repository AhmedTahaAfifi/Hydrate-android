package com.ahmedtaha.hydrate.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.intake.DayIntakes
import com.ahmedtaha.hydrate.intake.IntakeEntity
import com.ahmedtaha.hydrate.intake.IntakeSource
import com.ahmedtaha.hydrate.settings.VolumeUnit
import com.ahmedtaha.hydrate.testing.assertNoTextOverflow
import com.ahmedtaha.hydrate.testing.assertTouchHeightIsAtLeast
import com.ahmedtaha.hydrate.testing.assertTouchWidthIsAtLeast
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp")
class TodayContentTest {
  @get:Rule val rule = createComposeRule()

  @Test
  fun quickAmountChipClick_invokesOnAdd_andIntakeRowsRender() {
    val day = LocalDate.of(2026, 11, 28)
    val intakes =
      listOf(
        IntakeEntity(id = 1L, amountMl = 350, recordedAt = 1_795_850_000_000L, hydrationDay = day.toEpochDay(), source = IntakeSource.APP),
        IntakeEntity(id = 2L, amountMl = 450, recordedAt = 1_795_853_600_000L, hydrationDay = day.toEpochDay(), source = IntakeSource.APP),
      )
    var addedAmount: Int? = null

    rule.setContent {
      HydrateTheme {
        TodayContent(
          state = TodayUiState(DayIntakes(day, 2500, intakes), listOf(250, 500, 750)),
          celebration = 0,
          onAdd = { addedAmount = it },
          onDelete = {},
        )
      }
    }

    rule.onNodeWithText("350 ml").assertIsDisplayed()
    rule.onNodeWithText("450 ml").assertIsDisplayed()
    rule.onNodeWithContentDescription("Add 250 millilitres").assertIsDisplayed()
    rule.onNodeWithText("+250").performClick()

    assertEquals(250, addedAmount)
  }

  @Test
  fun nextReminder_shownWhilePending() {
    setToday(progressMl = 500, nextReminderAt = Instant.parse("2026-11-28T10:30:00Z"))

    rule.onNodeWithText("Next reminder ~", substring = true).assertIsDisplayed()
  }

  @Test
  fun nextReminder_hiddenOnGoalReached() {
    setToday(progressMl = 2500, nextReminderAt = Instant.parse("2026-11-29T03:30:00Z"))

    rule.onNodeWithText("Next reminder ~", substring = true).assertDoesNotExist()
  }

  @Test
  fun remindersOffBanner_shownWhenAsked_dismissCallsBack() {
    var dismissed = false
    setToday(progressMl = 0, nextReminderAt = null, showRemindersOffBanner = true, onDismissBanner = { dismissed = true })

    rule.onNodeWithText("Reminders off").assertIsDisplayed()
    rule.onNodeWithText("Dismiss").performClick()

    assertEquals(true, dismissed)
  }

  @Test
  fun remindersOffBanner_hiddenByDefault() {
    setToday(progressMl = 0, nextReminderAt = null)

    rule.onNodeWithText("Reminders off").assertDoesNotExist()
  }

  @Test
  fun customAmount_inFlOz_convertsToMl_andRejectsOverRange() {
    val day = LocalDate.of(2026, 11, 28)
    var addedAmount: Int? = null
    rule.setContent {
      HydrateTheme(unit = VolumeUnit.FL_OZ) {
        TodayContent(
          state = TodayUiState(DayIntakes(day, 2500, emptyList()), listOf(250, 500, 750)),
          celebration = 0,
          onAdd = { addedAmount = it },
          onDelete = {},
        )
      }
    }

    rule.onNodeWithText("Custom").performClick()
    rule.onNodeWithText("Amount (fl oz)").performTextReplacement("170")
    rule.onNodeWithText("Enter 1–169 fl oz").assertIsDisplayed()
    rule.onNodeWithText("Add").assertIsNotEnabled()

    rule.onNodeWithText("Amount (fl oz)").performTextReplacement("8")
    rule.onNodeWithText("Add").assertIsEnabled().performClick()

    assertEquals(237, addedAmount)
  }

  @Test
  fun flOzDisplay_rendersProgressQuickAddsAndA11yInFlOz() {
    val day = LocalDate.of(2026, 11, 28)
    val intake = IntakeEntity(id = 1L, amountMl = 1250, recordedAt = 1_795_850_000_000L, hydrationDay = day.toEpochDay(), source = IntakeSource.APP)
    rule.setContent {
      HydrateTheme(unit = VolumeUnit.FL_OZ) {
        TodayContent(
          state = TodayUiState(DayIntakes(day, 2500, listOf(intake)), listOf(250, 500, 750)),
          celebration = 0,
          onAdd = {},
          onDelete = {},
        )
      }
    }

    rule.onNodeWithContentDescription("42 of 85 fluid ounces").assertIsDisplayed()
    rule.onNodeWithText("42 / 85 fl oz").assertIsDisplayed()
    rule.onNodeWithContentDescription("Add 8 fluid ounces").assertIsDisplayed()
    rule.onNodeWithText("+8").assertIsDisplayed()
    rule.onNodeWithText("42 fl oz").assertIsDisplayed()
  }

  @Test
  fun waterGlass_announcesProgressInMl() {
    setToday(progressMl = 1250, nextReminderAt = null)

    rule.onNodeWithContentDescription("1,250 of 2,500 millilitres").assertIsDisplayed()
  }

  @Test
  fun headings_exposeHeadingSemantics() {
    setToday(progressMl = 500, nextReminderAt = null)

    rule.onNodeWithText("Today").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    rule.onNodeWithText("Today's intakes").performScrollTo().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
  }

  @Test
  fun rtl_placesFirstQuickAmountToRightOfSecond() {
    val day = LocalDate.of(2026, 11, 28)
    rule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        HydrateTheme {
          TodayContent(
            state = TodayUiState(DayIntakes(day, 2500, emptyList()), listOf(250, 500, 750)),
            celebration = 0,
            onAdd = {},
            onDelete = {},
          )
        }
      }
    }

    val firstBounds = rule.onNodeWithText("+250").fetchSemanticsNode().boundsInRoot
    val secondBounds = rule.onNodeWithText("+500").fetchSemanticsNode().boundsInRoot
    org.junit.Assert.assertTrue(
      "Expected +250 ($firstBounds) to sit right of +500 ($secondBounds) in RTL",
      firstBounds.left >= secondBounds.right,
    )
  }

  @Test
  fun touchTargets_areAtLeast48dp() {
    setToday(progressMl = 500, nextReminderAt = null, showRemindersOffBanner = true)

    rule.onNodeWithText("Dismiss").assertTouchHeightIsAtLeast(rule, 48.dp).assertTouchWidthIsAtLeast(rule, 48.dp)
    rule.onNodeWithText("+250").assertTouchHeightIsAtLeast(rule, 48.dp).assertTouchWidthIsAtLeast(rule, 48.dp)
    rule.onNodeWithText("Custom").assertTouchHeightIsAtLeast(rule, 48.dp).assertTouchWidthIsAtLeast(rule, 48.dp)
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun fontScale200_quickAmountsCustomAndProgressDoNotOverflow() {
    val day = LocalDate.of(2026, 11, 28)
    var added: Int? = null
    rule.setContent {
      val currentDensity = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(currentDensity.density, fontScale = 2f)) {
        HydrateTheme {
          TodayContent(
            state = TodayUiState(DayIntakes(day, 2500, emptyList()), listOf(250, 500, 750)),
            celebration = 0,
            onAdd = { added = it },
            onDelete = {},
          )
        }
      }
    }

    rule.onNodeWithText("0 / 2,500 ml").performScrollTo().assertIsDisplayed().assertNoTextOverflow()
    for (label in listOf("+250", "+500", "+750")) {
      rule.onNodeWithText(label, useUnmergedTree = true).performScrollTo().assertIsDisplayed().assertNoTextOverflow()
      rule.onNodeWithText(label).assertIsEnabled()
    }
    rule.onNodeWithText("+750").performClick()
    assertEquals(750, added)
    rule.onNodeWithText("Custom", useUnmergedTree = true).performScrollTo().assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("Custom").assertIsEnabled().performClick()
    rule.onNodeWithText("Add a custom amount").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "ar-rEG-w390dp-h844dp")
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun fontScale200_arabicRtl_quickAmountsCustomAndProgressDoNotOverflow() {
    val day = LocalDate.of(2026, 11, 28)
    rule.setContent {
      val currentDensity = LocalDensity.current
      CompositionLocalProvider(
        LocalDensity provides Density(currentDensity.density, fontScale = 2f),
        LocalLayoutDirection provides LayoutDirection.Rtl,
      ) {
        HydrateTheme {
          TodayContent(
            state = TodayUiState(DayIntakes(day, 2500, emptyList()), listOf(250, 500, 750)),
            celebration = 0,
            onAdd = {},
            onDelete = {},
          )
        }
      }
    }

    rule.onNodeWithText("٠ / ٢٬٥٠٠ مل").performScrollTo().assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithContentDescription("إضافة ٢٥٠ مليلتر").performScrollTo().assertIsDisplayed().assertIsEnabled()
    rule.onNodeWithText("\u200E+٢٥٠", useUnmergedTree = true).assertNoTextOverflow()
    rule.onNodeWithContentDescription("إضافة ٧٥٠ مليلتر").performScrollTo().assertIsDisplayed().assertIsEnabled()
    rule.onNodeWithText("\u200E+٧٥٠", useUnmergedTree = true).assertNoTextOverflow()
    rule.onNodeWithText("مخصص", useUnmergedTree = true).performScrollTo().assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("مخصص").assertIsEnabled()
  }

  private fun setToday(
    progressMl: Int,
    nextReminderAt: Instant?,
    showRemindersOffBanner: Boolean = false,
    onDismissBanner: () -> Unit = {},
  ) {
    val day = LocalDate.of(2026, 11, 28)
    val intake = IntakeEntity(id = 1L, amountMl = progressMl, recordedAt = 1_795_850_000_000L, hydrationDay = day.toEpochDay(), source = IntakeSource.APP)
    rule.setContent {
      HydrateTheme {
        TodayContent(
          state = TodayUiState(DayIntakes(day, 2500, listOf(intake)), listOf(250, 500, 750), nextReminderAt, showRemindersOffBanner),
          celebration = 0,
          onAdd = {},
          onDelete = {},
          onDismissRemindersBanner = onDismissBanner,
        )
      }
    }
  }
}
