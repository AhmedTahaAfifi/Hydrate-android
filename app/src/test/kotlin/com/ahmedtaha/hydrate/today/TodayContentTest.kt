package com.ahmedtaha.hydrate.today

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.intake.DayIntakes
import com.ahmedtaha.hydrate.intake.IntakeEntity
import com.ahmedtaha.hydrate.intake.IntakeSource
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
    rule.onNodeWithText("+250").performClick()

    assertEquals(250, addedAmount)
  }
}
