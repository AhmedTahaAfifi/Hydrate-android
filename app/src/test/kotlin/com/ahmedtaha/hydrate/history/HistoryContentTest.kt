package com.ahmedtaha.hydrate.history

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.goal.DayRecordProgress
import com.ahmedtaha.hydrate.intake.IntakeEntity
import com.ahmedtaha.hydrate.intake.IntakeSource
import com.ahmedtaha.hydrate.settings.VolumeUnit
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
            today = LocalDate.of(2026, 11, 29),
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
            today = LocalDate.of(2026, 11, 29),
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
          state = HistoryUiState(stats = StreakCalculator.stats(today, days), today = today, days = days),
          onSelectDay = { selected = it },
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
              today = today,
              days = days,
              selectedDay = selected,
              selectedIntakes = selected?.let { intakesByDay[it].orEmpty() }.orEmpty(),
            ),
          onSelectDay = { day -> selected = if (selected == day) null else day },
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
            today = today,
            days = days,
            selectedDay = selectedDay,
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
            today = today,
            days = days,
            selectedDay = selectedDay,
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
            today = today,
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
            today = today,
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
              today = today,
              days = days,
              selectedDay = selected,
            ),
          onSelectDay = { day -> selected = if (selected == day) null else day },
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
            today = today,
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
}
