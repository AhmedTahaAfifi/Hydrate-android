package com.ahmedtaha.hydrate.history

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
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
            )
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
            )
          )
        )
      }
    }

    rule.onNodeWithText("Your history starts today — come back tomorrow to see your Streak.").assertIsDisplayed()
    rule.onNodeWithText("Streak").assertDoesNotExist()
    rule.onNodeWithText("7-day average").assertDoesNotExist()
    rule.onNodeWithText("Best day").assertDoesNotExist()
  }
}
