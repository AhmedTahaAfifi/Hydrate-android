package com.ahmedtaha.hydrate.history

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.goal.DayRecordProgress
import com.ahmedtaha.hydrate.intake.IntakeEntity
import com.ahmedtaha.hydrate.intake.IntakeSource
import com.ahmedtaha.hydrate.settings.VolumeUnit
import com.ahmedtaha.hydrate.testing.assertNoTextOverflow
import com.ahmedtaha.hydrate.testing.assertTouchHeightIsAtLeast
import com.ahmedtaha.hydrate.testing.assertTouchWidthIsAtLeast
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp")
class HistoryContentTest {
  @get:Rule val rule = createComposeRule()

  @Test
  fun filledState_displaysStreakAverageAndBestDay() {
    val bestDate = LocalDate.of(2026, 11, 26)
    rule.setContent {
      HydrateTheme {
        HistoryContent(
          HistoryUiState(
            HistoryStats(
              streak = 5,
              sevenDayAverageMl = 2350,
              bestDay = BestDay(bestDate, progressMl = 2900, goalMl = 2500),
            ),
            currentHydrationDay = LocalDate.of(2026, 11, 29),
          )
        )
      }
    }

    rule.onNodeWithText("Streak").assertIsDisplayed()
    rule.onNodeWithText("5 days").assertIsDisplayed()
    rule.onNodeWithText("7-day average").assertIsDisplayed()
    rule.onNodeWithText("2,350 ml").assertIsDisplayed()
    rule.onNodeWithText("Best day").assertIsDisplayed()
    rule.onNodeWithText("116%").assertIsDisplayed()
    rule.onNodeWithText("2,900 ml · ${bestDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT))}").assertIsDisplayed()
    rule.onNodeWithText("Your history starts today — come back tomorrow to see your Streak.").assertDoesNotExist()
  }

  @Test
  fun emptyState_displaysFriendlyMessageAndHidesStats() {
    rule.setContent {
      HydrateTheme {
        HistoryContent(
          HistoryUiState(
            HistoryStats(
              streak = 0,
              sevenDayAverageMl = null,
              bestDay = null,
            ),
            currentHydrationDay = LocalDate.of(2026, 11, 29),
          )
        )
      }
    }

    rule.onNodeWithText("Your history starts today — come back tomorrow to see your Streak.").assertIsDisplayed()
    rule.onNodeWithText("Streak").assertDoesNotExist()
    rule.onNodeWithText("7-day average").assertDoesNotExist()
    rule.onNodeWithText("Best day").assertDoesNotExist()
  }

  @Test
  fun tappingHeatMapCell_invokesOnSelectDay() {
    val today = LocalDate.of(2026, 11, 29)
    val targetDay = LocalDate.of(2026, 11, 26)
    val days = listOf(DayRecordProgress(targetDay.toEpochDay(), goalMl = 2500, progressMl = 2000))
    var selected: LocalDate? = null

    rule.setContent {
      HydrateTheme {
        HistoryContent(
          state = HistoryUiState(stats = StreakCalculator.stats(today, days), currentHydrationDay = today, days = days),
          onSelectHydrationDay = { selected = it },
        )
      }
    }

    val cellDescription =
      "${targetDay.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))}: 2,000 of 2,500 millilitres (80%)"
    rule.onNodeWithContentDescription(cellDescription).performScrollTo().performClick()

    assertEquals(targetDay, selected)
  }

  @Test
  fun tappingHeatMapCell_togglesDayDetailWithIntakes() {
    val today = LocalDate.of(2026, 11, 29)
    val targetDay = LocalDate.of(2026, 11, 26)
    val days = listOf(DayRecordProgress(targetDay.toEpochDay(), goalMl = 2500, progressMl = 350))
    val intake =
      IntakeEntity(
        id = 1L,
        amountMl = 350,
        recordedAt = 1_795_680_000_000L,
        hydrationDay = targetDay.toEpochDay(),
        source = IntakeSource.APP,
      )
    val intakesByDay = mapOf(targetDay to listOf(intake))
    val dateHeader = targetDay.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
    val expectedTime =
      Instant.ofEpochMilli(intake.recordedAt)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    val cellDescription = "$dateHeader: 350 of 2,500 millilitres (14%)"

    rule.setContent {
      HydrateTheme {
        var selected by remember { mutableStateOf<LocalDate?>(null) }
        HistoryContent(
          state =
            HistoryUiState(
              stats = StreakCalculator.stats(today, days),
              currentHydrationDay = today,
              days = days,
              selectedHydrationDay = selected,
              selectedIntakes = selected?.let { intakesByDay[it].orEmpty() }.orEmpty(),
            ),
          onSelectHydrationDay = { day -> selected = if (selected == day) null else day },
        )
      }
    }

    rule.onNodeWithText(dateHeader).assertDoesNotExist()
    rule.onNodeWithText("350 ml").assertDoesNotExist()

    rule.onNodeWithContentDescription(cellDescription).performScrollTo().performClick()

    rule.onNodeWithText(dateHeader).performScrollTo().assertIsDisplayed()
    rule.onNodeWithText("350 ml").performScrollTo().assertIsDisplayed()
    rule.onNodeWithText(expectedTime).performScrollTo().assertIsDisplayed()

    rule.onNodeWithContentDescription(cellDescription).performScrollTo().performClick()

    rule.onNodeWithText(dateHeader).assertDoesNotExist()
    rule.onNodeWithText("350 ml").assertDoesNotExist()
  }

  @Test
  fun selectedDayWithIntakes_displaysDateHeaderAndIntakeRows() {
    val today = LocalDate.of(2026, 11, 29)
    val selectedDay = LocalDate.of(2026, 11, 26)
    val days = listOf(DayRecordProgress(selectedDay.toEpochDay(), goalMl = 2500, progressMl = 350))
    val intake =
      IntakeEntity(
        id = 1L,
        amountMl = 350,
        recordedAt = 1_795_680_000_000L,
        hydrationDay = selectedDay.toEpochDay(),
        source = IntakeSource.APP,
      )
    val expectedTime =
      Instant.ofEpochMilli(intake.recordedAt)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

    rule.setContent {
      HydrateTheme {
        HistoryContent(
          HistoryUiState(
            stats = StreakCalculator.stats(today, days),
            currentHydrationDay = today,
            days = days,
            selectedHydrationDay = selectedDay,
            selectedIntakes = listOf(intake),
          )
        )
      }
    }

    rule.onNodeWithText(selectedDay.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))).performScrollTo().assertIsDisplayed()
    rule.onNodeWithText("350 ml").performScrollTo().assertIsDisplayed()
    rule.onNodeWithText(expectedTime).performScrollTo().assertIsDisplayed()
  }

  @Test
  fun selectedDayWithoutIntakes_displaysEmptyDetailMessage() {
    val today = LocalDate.of(2026, 11, 29)
    val selectedDay = LocalDate.of(2026, 11, 26)
    val days = listOf(DayRecordProgress(selectedDay.toEpochDay(), goalMl = 2500, progressMl = 0))

    rule.setContent {
      HydrateTheme {
        HistoryContent(
          HistoryUiState(
            stats = StreakCalculator.stats(today, days),
            currentHydrationDay = today,
            days = days,
            selectedHydrationDay = selectedDay,
            selectedIntakes = emptyList(),
          )
        )
      }
    }

    rule.onNodeWithText("No Intakes this day").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun weekChart_contentDescriptionIncludesKnownDayProgress() {
    val today = LocalDate.of(2026, 11, 29)
    val days = listOf(DayRecordProgress(today.minusDays(1).toEpochDay(), goalMl = 2500, progressMl = 2000))

    rule.setContent {
      HydrateTheme {
        HistoryContent(
          HistoryUiState(
            stats = StreakCalculator.stats(today, days),
            currentHydrationDay = today,
            days = days,
          )
        )
      }
    }

    rule
      .onNode(
        hasClickAction().not() and
          hasContentDescription("2,000 of 2,500 millilitres", substring = true)
      )
      .performScrollTo()
      .assertIsDisplayed()
  }

  @Test
  fun futureHeatMapCell_isNotClickable() {
    val today = LocalDate.of(2026, 11, 28)
    val futureDay = LocalDate.of(2026, 11, 30)

    rule.setContent {
      HydrateTheme {
        HistoryContent(
          HistoryUiState(
            stats = HistoryStats(streak = 0, sevenDayAverageMl = null, bestDay = null),
            currentHydrationDay = today,
          )
        )
      }
    }

    val futureDescription = futureDay.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
    rule.onNodeWithContentDescription(futureDescription).performScrollTo().assert(hasClickAction().not())
  }

  @Test
  fun heatMapCell_singleNodeCarriesDescriptionClickAndSelectedState() {
    val today = LocalDate.of(2026, 11, 28)
    val targetDay = LocalDate.of(2026, 11, 26)
    val futureDay = LocalDate.of(2026, 11, 30)
    val days = listOf(DayRecordProgress(targetDay.toEpochDay(), goalMl = 2500, progressMl = 2000))
    val targetPrefix = targetDay.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
    val futureDate = futureDay.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))

    rule.setContent {
      HydrateTheme {
        var selected by remember { mutableStateOf<LocalDate?>(null) }
        HistoryContent(
          state =
            HistoryUiState(
              stats = StreakCalculator.stats(today, days),
              currentHydrationDay = today,
              days = days,
              selectedHydrationDay = selected,
            ),
          onSelectHydrationDay = { day -> selected = if (selected == day) null else day },
        )
      }
    }

    val targetNode = rule.onNodeWithContentDescription(targetPrefix, substring = true, useUnmergedTree = true)
    targetNode.performScrollTo().assertHasClickAction().assertIsNotSelected()
    rule.onNodeWithText("26").assertDoesNotExist()

    targetNode.performClick()
    targetNode.assertHasClickAction().assertIsSelected()

    rule.onNodeWithContentDescription(futureDate, substring = true).performScrollTo().assertHasNoClickAction()
  }

  @Test
  fun flOzUnit_displaysStatsAndSpokenChartDescriptionsInFluidOunces() {
    val today = LocalDate.of(2026, 11, 29)
    val bestDate = LocalDate.of(2026, 11, 26)
    val days = listOf(DayRecordProgress(bestDate.toEpochDay(), goalMl = 2500, progressMl = 2000))

    rule.setContent {
      HydrateTheme(unit = VolumeUnit.FL_OZ) {
        HistoryContent(
          HistoryUiState(
            stats =
              HistoryStats(
                streak = 3,
                sevenDayAverageMl = 2350,
                bestDay = BestDay(bestDate, progressMl = 2900, goalMl = 2500),
              ),
            currentHydrationDay = today,
            days = days,
          )
        )
      }
    }

    rule.onNodeWithText("79 fl oz").assertIsDisplayed()
    rule.onNodeWithText("98 fl oz · ${bestDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT))}").assertIsDisplayed()
    rule
      .onNode(hasClickAction().not() and hasContentDescription("68 of 85 fluid ounces", substring = true))
      .performScrollTo()
      .assertIsDisplayed()
    val cellDescription = "${bestDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))}: 68 of 85 fluid ounces (80%)"
    rule.onNodeWithContentDescription(cellDescription).performScrollTo().assertIsDisplayed()
  }

  @Test
  fun headings_exposeHeadingSemantics() {
    val today = LocalDate.of(2026, 11, 29)
    val selectedDay = LocalDate.of(2026, 11, 26)
    rule.setContent {
      HydrateTheme {
        HistoryContent(
          HistoryUiState(
            stats = HistoryStats(streak = 1, sevenDayAverageMl = 2000, bestDay = BestDay(selectedDay, 2000, 2500)),
            currentHydrationDay = today,
            selectedHydrationDay = selectedDay,
          )
        )
      }
    }

    rule.onNodeWithText("History").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    rule.onNodeWithText("Last 7 days").performScrollTo().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    rule
      .onNodeWithText(selectedDay.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)))
      .performScrollTo()
      .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
  }

  @Test
  fun rtl_placesFirstHeatMapColumnOnRight() {
    val today = LocalDate.of(2026, 11, 29)
    val day1 = LocalDate.of(2026, 11, 1) // Sunday
    val day2 = LocalDate.of(2026, 11, 2) // Monday (same week in US locale)
    rule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        HydrateTheme {
          HistoryContent(
            HistoryUiState(
              stats = HistoryStats(streak = 0, sevenDayAverageMl = null, bestDay = null),
              currentHydrationDay = today,
            )
          )
        }
      }
    }

    val d1 = rule.onNodeWithContentDescription(day1.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)), substring = true).performScrollTo().fetchSemanticsNode().boundsInRoot
    val d2 = rule.onNodeWithContentDescription(day2.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)), substring = true).performScrollTo().fetchSemanticsNode().boundsInRoot
    org.junit.Assert.assertTrue("Expected Nov 1 ($d1) to sit right of Nov 2 ($d2) in RTL", d1.left >= d2.right)
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  fun touchTargets_heatMapCellsAreAtLeast48dp() {
    val today = LocalDate.of(2026, 11, 29)
    val targetDay = LocalDate.of(2026, 11, 26)
    rule.setContent {
      HydrateTheme {
        HistoryContent(
          HistoryUiState(
            stats = HistoryStats(streak = 0, sevenDayAverageMl = null, bestDay = null),
            currentHydrationDay = today,
          )
        )
      }
    }

    rule
      .onNodeWithContentDescription(targetDay.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)), substring = true)
      .performScrollTo()
      .assertWidthIsAtLeast(48.dp)
      .assertHeightIsAtLeast(48.dp)
      .assertTouchWidthIsAtLeast(rule, 48.dp)
      .assertTouchHeightIsAtLeast(rule, 48.dp)
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun fontScale200_statCardsAndSelectedDetailDoNotOverflow() {
    val today = LocalDate.of(2026, 11, 29)
    val selectedDay = LocalDate.of(2026, 11, 26)
    val days =
      listOf(
        DayRecordProgress(today.minusDays(2).toEpochDay(), goalMl = 2500, progressMl = 2500),
        DayRecordProgress(today.minusDays(1).toEpochDay(), goalMl = 2500, progressMl = 2200),
        DayRecordProgress(today.toEpochDay(), goalMl = 2500, progressMl = 2900),
      )
    rule.setContent {
      val currentDensity = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(currentDensity.density, fontScale = 2f)) {
        HydrateTheme {
          HistoryContent(
            HistoryUiState(
              stats =
                HistoryStats(
                  streak = 5,
                  sevenDayAverageMl = 2350,
                  bestDay = BestDay(selectedDay, progressMl = 2900, goalMl = 2500),
                ),
              currentHydrationDay = today,
              days = days,
              selectedHydrationDay = selectedDay,
              selectedIntakes = emptyList(),
            )
          )
        }
      }
    }

    rule.onNodeWithText("History").assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("5 days").performScrollTo().assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("2,350 ml").performScrollTo().assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("116%").performScrollTo().assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("Last 7 days").performScrollTo().assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("No Intakes this day").performScrollTo().assertIsDisplayed().assertNoTextOverflow()
  }

  @Test
  @Config(qualifiers = "ar-rEG-w390dp-h844dp")
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun fontScale200_arabicRtl_statCardsDoNotOverflow() {
    val today = LocalDate.of(2026, 11, 29)
    val bestDate = LocalDate.of(2026, 11, 26)
    rule.setContent {
      val currentDensity = LocalDensity.current
      CompositionLocalProvider(
        LocalDensity provides Density(currentDensity.density, fontScale = 2f),
        LocalLayoutDirection provides LayoutDirection.Rtl,
      ) {
        HydrateTheme {
          HistoryContent(
            HistoryUiState(
              stats =
                HistoryStats(
                  streak = 5,
                  sevenDayAverageMl = 2350,
                  bestDay = BestDay(bestDate, progressMl = 2900, goalMl = 2500),
                ),
              currentHydrationDay = today,
            )
          )
        }
      }
    }

    rule.onNodeWithText("السجل").assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("٥ أيام").performScrollTo().assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("٢٬٣٥٠ مل").performScrollTo().assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("١١٦%").performScrollTo().assertIsDisplayed().assertNoTextOverflow()
  }
}
