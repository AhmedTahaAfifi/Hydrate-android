package com.ahmedtaha.hydrate.onboarding

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.settings.VolumeUnit
import com.ahmedtaha.hydrate.testing.assertNoTextOverflow
import com.ahmedtaha.hydrate.testing.assertTouchHeightIsAtLeast
import com.ahmedtaha.hydrate.testing.assertTouchWidthIsAtLeast
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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

  @Test
  fun headings_exposeHeadingSemantics() {
    rule.setContent {
      HydrateTheme {
        OnboardingContent(
          state = OnboardingUiState(step = OnboardingStep.YOU),
          onWeightChange = {},
          onActivityLevelChange = {},
          onWakeTimeChange = {},
          onSleepTimeChange = {},
          onGoalChange = {},
          onNext = {},
          onSkip = {},
          onEnableReminders = {},
        )
      }
    }

    rule.onNodeWithText("You").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
  }

  @Test
  fun rtl_placesSkipToRightOfPrimaryButton() {
    rule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        HydrateTheme {
          OnboardingContent(
            state = OnboardingUiState(step = OnboardingStep.YOU),
            onWeightChange = {},
            onActivityLevelChange = {},
            onWakeTimeChange = {},
            onSleepTimeChange = {},
            onGoalChange = {},
            onNext = {},
            onSkip = {},
            onEnableReminders = {},
          )
        }
      }
    }

    val skip = rule.onNodeWithText("Skip").fetchSemanticsNode().boundsInRoot
    val next = rule.onNodeWithText("Next").fetchSemanticsNode().boundsInRoot
    org.junit.Assert.assertTrue("Expected Skip ($skip) to sit right of Next ($next) in RTL", skip.left >= next.right)
  }

  @Test
  fun touchTargets_areAtLeast48dp() {
    rule.setContent {
      HydrateTheme {
        OnboardingContent(
          state = OnboardingUiState(step = OnboardingStep.YOU),
          onWeightChange = {},
          onActivityLevelChange = {},
          onWakeTimeChange = {},
          onSleepTimeChange = {},
          onGoalChange = {},
          onNext = {},
          onSkip = {},
          onEnableReminders = {},
        )
      }
    }

    rule.onNodeWithText("Skip").assertTouchHeightIsAtLeast(rule, 48.dp).assertTouchWidthIsAtLeast(rule, 48.dp)
    rule.onNodeWithText("Next").assertTouchHeightIsAtLeast(rule, 48.dp).assertTouchWidthIsAtLeast(rule, 48.dp)
    rule.onNodeWithText("Low").assertTouchHeightIsAtLeast(rule, 48.dp).assertTouchWidthIsAtLeast(rule, 48.dp)
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun fontScale200_remindersStepActionsAreAtEndAndDoNotOverflow() {
    rule.setContent {
      val currentDensity = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(currentDensity.density, fontScale = 2f)) {
        HydrateTheme {
          OnboardingContent(
            state = OnboardingUiState(step = OnboardingStep.REMINDERS),
            onWeightChange = {},
            onActivityLevelChange = {},
            onWakeTimeChange = {},
            onSleepTimeChange = {},
            onGoalChange = {},
            onNext = {},
            onSkip = {},
            onEnableReminders = {},
          )
        }
      }
    }

    rule.onNodeWithText("Reminders").assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("Skip").assertIsDisplayed().assertIsEnabled()
    rule.onNodeWithText("Skip", useUnmergedTree = true).assertNoTextOverflow()
    val primaryBounds = rule.onNodeWithText("Turn on reminders").assertIsDisplayed().assertIsEnabled().fetchSemanticsNode().boundsInRoot
    rule.onNodeWithText("Turn on reminders", useUnmergedTree = true).assertNoTextOverflow()
    // Content end in 390 dp phone = 390 - 24 = 366 dp.
    val primaryRightDp = with(rule.density) { primaryBounds.right.toDp() }
    org.junit.Assert.assertTrue("Expected Turn on reminders right ($primaryRightDp) at end of row", primaryRightDp >= 362.dp)
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun fontScale200_youAndDayStepsDoNotOverflow() {
    rule.setContent {
      val currentDensity = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(currentDensity.density, fontScale = 2f)) {
        HydrateTheme {
          OnboardingContent(
            state = OnboardingUiState(step = OnboardingStep.YOU),
            onWeightChange = {},
            onActivityLevelChange = {},
            onWakeTimeChange = {},
            onSleepTimeChange = {},
            onGoalChange = {},
            onNext = {},
            onSkip = {},
            onEnableReminders = {},
          )
        }
      }
    }

    rule.onNodeWithText("You").assertIsDisplayed().assertNoTextOverflow()
    for (chip in listOf("Low", "Moderate", "High")) {
      rule.onNodeWithText(chip, useUnmergedTree = true).performScrollTo().assertIsDisplayed().assertNoTextOverflow()
      rule.onNodeWithText(chip).assertIsEnabled()
    }
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun fontScale200_dayStepTimesDoNotOverflow() {
    rule.setContent {
      val currentDensity = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(currentDensity.density, fontScale = 2f)) {
        HydrateTheme {
          OnboardingContent(
            state = OnboardingUiState(step = OnboardingStep.YOUR_DAY),
            onWeightChange = {},
            onActivityLevelChange = {},
            onWakeTimeChange = {},
            onSleepTimeChange = {},
            onGoalChange = {},
            onNext = {},
            onSkip = {},
            onEnableReminders = {},
          )
        }
      }
    }

    rule.onNodeWithText("Your day").assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("Wake time", useUnmergedTree = true).performScrollTo().assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("Sleep time", useUnmergedTree = true).performScrollTo().assertIsDisplayed().assertNoTextOverflow()
  }

  @Test
  @Config(qualifiers = "ar-rEG-w390dp-h844dp")
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun fontScale200_arabicRtl_remindersStepDoesNotOverflow() {
    rule.setContent {
      val currentDensity = LocalDensity.current
      CompositionLocalProvider(
        LocalDensity provides Density(currentDensity.density, fontScale = 2f),
        LocalLayoutDirection provides LayoutDirection.Rtl,
      ) {
        HydrateTheme {
          OnboardingContent(
            state = OnboardingUiState(step = OnboardingStep.REMINDERS),
            onWeightChange = {},
            onActivityLevelChange = {},
            onWakeTimeChange = {},
            onSleepTimeChange = {},
            onGoalChange = {},
            onNext = {},
            onSkip = {},
            onEnableReminders = {},
          )
        }
      }
    }

    rule.onNodeWithText("التذكيرات").assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("تخطٍّ").assertIsDisplayed().assertIsEnabled()
    rule.onNodeWithText("تخطٍّ", useUnmergedTree = true).assertNoTextOverflow()
    rule.onNodeWithText("تفعيل التذكيرات").assertIsDisplayed().assertIsEnabled()
    rule.onNodeWithText("تفعيل التذكيرات", useUnmergedTree = true).assertNoTextOverflow()
  }
}
