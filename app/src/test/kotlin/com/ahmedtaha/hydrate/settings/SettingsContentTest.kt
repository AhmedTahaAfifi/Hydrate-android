package com.ahmedtaha.hydrate.settings

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import org.junit.Assert.assertEquals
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
      state = SettingsUiState(dailyGoalMl = 2500, weightKg = 70, activityLevel = ActivityLevel.MODERATE),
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
      state = SettingsUiState(dailyGoalMl = 2500, weightKg = 70, activityLevel = ActivityLevel.MODERATE),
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

  private fun setSettings(
    state: SettingsUiState = SettingsUiState(dailyGoalMl = 2500, weightKg = 70, activityLevel = ActivityLevel.MODERATE),
    onGoalChange: (Int) -> Unit = {},
    onWeightChange: (Int) -> Unit = {},
    onActivityLevelChange: (ActivityLevel) -> Unit = {},
  ) {
    rule.setContent {
      HydrateTheme {
        SettingsContent(
          state = state,
          onGoalChange = onGoalChange,
          onWeightChange = onWeightChange,
          onActivityLevelChange = onActivityLevelChange,
        )
      }
    }
  }
}
