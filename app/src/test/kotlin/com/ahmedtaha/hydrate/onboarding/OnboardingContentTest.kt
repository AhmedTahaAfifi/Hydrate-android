package com.ahmedtaha.hydrate.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.settings.VolumeUnit
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp")
class OnboardingContentTest {
  @get:Rule val rule = createComposeRule()

  @Test
  fun goalStep_inFlOz_showsConvertedSuggestionAndConvertsTypedGoalToMl() {
    var recordedGoalMl: Int? = null
    rule.setContent {
      HydrateTheme(unit = VolumeUnit.FL_OZ) {
        OnboardingContent(
          state = OnboardingUiState(step = OnboardingStep.YOUR_GOAL),
          onWeightChange = {},
          onActivityLevelChange = {},
          onWakeTimeChange = {},
          onSleepTimeChange = {},
          onGoalChange = { recordedGoalMl = it },
          onNext = {},
          onSkip = {},
          onEnableReminders = {},
        )
      }
    }

    rule.onNodeWithText("90").assertIsDisplayed() // 2650 ml -> 90 fl oz
    rule.onNodeWithText("Goal (fl oz)").performTextReplacement("100")
    rule.onNodeWithText("Start").performClick()

    assertEquals(2957, recordedGoalMl)
  }
}
