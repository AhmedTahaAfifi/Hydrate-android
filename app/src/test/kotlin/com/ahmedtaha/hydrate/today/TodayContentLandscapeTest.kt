package com.ahmedtaha.hydrate.today

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.intake.DayIntakes
import com.ahmedtaha.hydrate.intake.IntakeEntity
import com.ahmedtaha.hydrate.intake.IntakeSource
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Landscape phone (Pixel-class, minus system bars): the glass alone filled the first screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w891dp-h411dp-land")
class TodayContentLandscapeTest {
  @get:Rule val rule = createComposeRule()

  @Test
  fun landscape_showsProgressChipsAndIntakes_withoutScrolling() {
    setLandscape(showRemindersOffBanner = false)

    rule.onNodeWithText("350 / 2,500 ml").assertIsDisplayed()
    rule.onNodeWithText("+250").assertIsDisplayed()
    rule.onNodeWithText("350 ml").assertIsDisplayed()
  }

  @Test
  fun landscape_remindersOffBanner_showsAlongsideChips() {
    setLandscape(showRemindersOffBanner = true)

    rule.onNodeWithText("Reminders off").assertIsDisplayed()
    rule.onNodeWithText("+250").assertIsDisplayed()
  }

  private fun setLandscape(showRemindersOffBanner: Boolean) {
    val day = LocalDate.of(2026, 11, 28)
    val intake = IntakeEntity(id = 1L, amountMl = 350, recordedAt = 1_795_850_000_000L, hydrationDay = day.toEpochDay(), source = IntakeSource.APP)
    rule.setContent {
      HydrateTheme {
        TodayContent(
          state = TodayUiState(DayIntakes(day, 2500, listOf(intake)), listOf(250, 500, 750)),
          celebration = 0,
          onAdd = {},
          onDelete = {},
          showRemindersOffBanner = showRemindersOffBanner,
        )
      }
    }
  }
}
