package com.ahmedtaha.hydrate.settings

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.intake.RecordIntake
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp")
class SettingsContentTest {
  @get:Rule val rule = createComposeRule()

  @Test
  fun typingGoalAndTappingSave_callsOnGoalChange() {
    var savedGoal: Int? = null
    setSettings(onGoalChange = { savedGoal = it })

    rule.onNodeWithText("Save").assertIsNotEnabled()
    rule.onNodeWithText("Goal (ml)").performTextReplacement("3000")
    rule.onNodeWithText("Save").assertIsEnabled().performClick()

    assertEquals(3000, savedGoal)
  }

  @Test
  fun invalidGoal_disablesSave() {
    setSettings()

    rule.onNodeWithText("Goal (ml)").performTextReplacement("400")
    rule.onNodeWithText("Save").assertIsNotEnabled()

    rule.onNodeWithText("Goal (ml)").performTextReplacement("12000")
    rule.onNodeWithText("Save").assertIsNotEnabled()
  }

  @Test
  fun tappingRecalculateThenSave_callsOnGoalChangeWithSuggestedGoal() {
    var savedGoal: Int? = null
    // 70 kg, MODERATE -> suggestedGoalMl = 2650; current dailyGoalMl = 2500
    setSettings(
      state = SettingsUiState(dailyGoalMl = 2500),
      onGoalChange = { savedGoal = it },
    )

    rule.onNodeWithText("Recalculate from profile").performClick()
    rule.onNodeWithText("Save").assertIsEnabled().performClick()

    assertEquals(2650, savedGoal)
  }

  @Test
  fun tappingActivityLevel_callsOnActivityLevelChange() {
    var selected: ActivityLevel? = null
    setSettings(
      state = SettingsUiState(dailyGoalMl = 2500),
      onActivityLevelChange = { selected = it },
    )

    rule.onNodeWithText("Moderate").assertIsSelected()
    rule.onNodeWithText("High").performClick()
    assertEquals(ActivityLevel.HIGH, selected)

    rule.onNodeWithText("Low").performClick()
    assertEquals(ActivityLevel.LOW, selected)
  }

  @Test
  fun weightDoneAction_callsOnWeightChange() {
    var savedWeight: Int? = null
    setSettings(onWeightChange = { savedWeight = it })

    rule.onNodeWithText("Weight (kg)").performTextReplacement("82")
    rule.onNodeWithText("Weight (kg)").performImeAction()

    assertEquals(82, savedWeight)
  }

  @Test
  fun wakeTimeRow_confirmDialog_callsOnWakeTimeChange() {
    var wake: LocalTime? = null
    setSettings(onWakeTimeChange = { wake = it })

    rule.onNodeWithText("Wake time").performScrollTo().performClick()
    rule.onNodeWithText("OK").performClick()

    assertEquals(LocalTime.of(7, 0), wake)
  }

  @Test
  fun sleepTimeRow_cancelDialog_emitsNothing_confirmEmitsSleepTime() {
    var sleep: LocalTime? = null
    setSettings(onSleepTimeChange = { sleep = it })

    rule.onNodeWithText("Sleep time").performScrollTo().performClick()
    rule.onNodeWithText("Cancel").performClick()
    assertNull(sleep)

    rule.onNodeWithText("Sleep time").performScrollTo().performClick()
    rule.onNodeWithText("OK").performClick()
    assertEquals(LocalTime.of(23, 0), sleep)
  }

  @Test
  fun quickAmountDone_callsOnQuickAmountsChange_onlyWhenInIntakeRange() {
    var amounts: List<Int>? = null
    var calls = 0
    setSettings(onQuickAmountsChange = { amounts = it; calls++ })
    val tooBig = (RecordIntake.VALID_AMOUNT_ML.last + 1).toString()

    rule.onNodeWithText("Quick Amount 2 (ml)").performScrollTo().performTextReplacement(tooBig)
    rule.onNodeWithText("Quick Amount 2 (ml)").performImeAction()
    assertNull(amounts)

    rule.onNodeWithText("Quick Amount 2 (ml)").performTextReplacement("400")
    rule.onNodeWithText("Quick Amount 2 (ml)").performImeAction()
    assertEquals(listOf(250, 400, 750), amounts)
    assertEquals(1, calls) // Done + the focus loss it causes must not save twice
  }

  @Test
  fun intervalNotInChoices_stillShownSelected() {
    setSettings(state = SettingsUiState(dailyGoalMl = 2500, settings = Settings(reminderMode = ReminderMode.INTERVAL, intervalMinutes = 75)))

    rule.onNodeWithText("75 min").performScrollTo().assertIsSelected()
  }

  @Test
  fun reminderModeChip_callsOnReminderModeChange() {
    var mode: ReminderMode? = null
    setSettings(onReminderModeChange = { mode = it })

    rule.onNodeWithText("Interval").performScrollTo().performClick()

    assertEquals(ReminderMode.INTERVAL, mode)
  }

  @Test
  fun intervalChip_shownInIntervalMode_callsOnIntervalChange() {
    var interval: Int? = null
    setSettings(
      state = SettingsUiState(dailyGoalMl = 2500, settings = Settings(reminderMode = ReminderMode.INTERVAL)),
      onIntervalChange = { interval = it },
    )

    rule.onNodeWithText("60 min").performScrollTo().assertIsSelected()
    rule.onNodeWithText("90 min").performScrollTo().performClick()

    assertEquals(90, interval)
  }

  @Test
  fun intervalChips_hiddenInPacedMode() {
    setSettings()

    rule.onNodeWithText("60 min").assertDoesNotExist()
  }

  @Test
  fun remindersSwitch_callsOnRemindersEnabledChange() {
    var enabled: Boolean? = null
    setSettings(onRemindersEnabledChange = { enabled = it })

    rule.onNodeWithText("Reminders on").performScrollTo().performClick()

    assertEquals(false, enabled)
  }

  @Test
  fun dynamicColorSwitch_callsOnDynamicColorChange() {
    var dynamic: Boolean? = null
    setSettings(onDynamicColorChange = { dynamic = it })

    rule.onNodeWithText("Dynamic color").performScrollTo().performClick()

    assertEquals(true, dynamic)
  }

  private fun setSettings(
    state: SettingsUiState = SettingsUiState(dailyGoalMl = 2500),
    onGoalChange: (Int) -> Unit = {},
    onWeightChange: (Int) -> Unit = {},
    onActivityLevelChange: (ActivityLevel) -> Unit = {},
    onWakeTimeChange: (LocalTime) -> Unit = {},
    onSleepTimeChange: (LocalTime) -> Unit = {},
    onQuickAmountsChange: (List<Int>) -> Unit = {},
    onReminderModeChange: (ReminderMode) -> Unit = {},
    onIntervalChange: (Int) -> Unit = {},
    onRemindersEnabledChange: (Boolean) -> Unit = {},
    onDynamicColorChange: (Boolean) -> Unit = {},
  ) {
    rule.setContent {
      HydrateTheme {
        SettingsContent(
          state = state,
          onGoalChange = onGoalChange,
          onWeightChange = onWeightChange,
          onActivityLevelChange = onActivityLevelChange,
          onWakeTimeChange = onWakeTimeChange,
          onSleepTimeChange = onSleepTimeChange,
          onQuickAmountsChange = onQuickAmountsChange,
          onReminderModeChange = onReminderModeChange,
          onIntervalChange = onIntervalChange,
          onRemindersEnabledChange = onRemindersEnabledChange,
          onDynamicColorChange = onDynamicColorChange,
        )
      }
    }
  }
}
