package com.ahmedtaha.hydrate.settings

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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.intake.RecordIntake
import com.ahmedtaha.hydrate.testing.assertNoTextOverflow
import com.ahmedtaha.hydrate.testing.assertTouchHeightIsAtLeast
import com.ahmedtaha.hydrate.testing.assertTouchWidthIsAtLeast
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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

  @Test
  fun unitChip_callsOnUnitChange() {
    var unit: VolumeUnit? = null
    setSettings(onUnitChange = { unit = it })

    rule.onNodeWithText("ml").performScrollTo().assertIsSelected()
    rule.onNodeWithText("fl oz").performScrollTo().performClick()

    assertEquals(VolumeUnit.FL_OZ, unit)
  }

  @Test
  fun flOzGoalAndQuickAmounts_convertInputToMl_andValidateConvertedRange() {
    var savedGoal: Int? = null
    var savedAmounts: List<Int>? = null
    setSettings(
      state = SettingsUiState(dailyGoalMl = 2500, settings = Settings(unit = VolumeUnit.FL_OZ)),
      onGoalChange = { savedGoal = it },
      onQuickAmountsChange = { savedAmounts = it },
    )

    rule.onNodeWithText("Save").assertIsNotEnabled()
    rule.onNodeWithText("Goal (fl oz)").performTextReplacement("339")
    rule.onNodeWithText("Enter 17–338 fl oz").performScrollTo()
    rule.onNodeWithText("Save").assertIsNotEnabled()

    rule.onNodeWithText("Goal (fl oz)").performScrollTo().performTextReplacement("90")
    rule.onNodeWithText("Save").assertIsEnabled().performClick()
    assertEquals(2662, savedGoal)

    // Only field 2 is edited (17 -> 16 fl oz = 473 ml); fields 1 & 3 keep exact stored 250 & 750 ml.
    rule.onNodeWithText("Quick Amount 2 (fl oz)").performScrollTo().performTextReplacement("16")
    rule.onNodeWithText("Quick Amount 2 (fl oz)").performImeAction()
    assertEquals(listOf(250, 473, 750), savedAmounts)
  }

  @Test
  fun uneditedFields_doNotDriftAcrossFlOzDisplayAndUnitToggle() {
    var goalChanges = 0
    var quickAmountChanges = 0
    var storedGoalMl = 2500
    var storedQuickAmountsMl = listOf(250, 500, 750)

    rule.setContent {
      var unit by remember { mutableStateOf(VolumeUnit.ML) }
      HydrateTheme(unit = unit) {
        SettingsContent(
          state = SettingsUiState(dailyGoalMl = storedGoalMl, settings = Settings(quickAmountsMl = storedQuickAmountsMl, unit = unit)),
          onGoalChange = { goalChanges++; storedGoalMl = it },
          onWeightChange = {},
          onActivityLevelChange = {},
          onWakeTimeChange = {},
          onSleepTimeChange = {},
          onQuickAmountsChange = { quickAmountChanges++; storedQuickAmountsMl = it },
          onReminderModeChange = {},
          onIntervalChange = {},
          onRemindersEnabledChange = {},
          onUnitChange = { unit = it },
          onDynamicColorChange = {},
        )
      }
    }

    // Toggle ML -> FL_OZ, focus & blur unedited fields, press Done on goal, then toggle back to ML.
    rule.onNodeWithText("fl oz").performScrollTo().performClick()
    rule.onNodeWithText("85").performScrollTo()
    rule.onNodeWithText("Save").assertIsNotEnabled()
    rule.onNodeWithText("Goal (fl oz)").performImeAction()
    rule.onNodeWithText("Quick Amount 1 (fl oz)").performScrollTo().performImeAction()
    rule.onNodeWithText("ml").performScrollTo().performClick()

    assertEquals(0, goalChanges)
    assertEquals(0, quickAmountChanges)
    assertEquals(2500, storedGoalMl)
    assertEquals(listOf(250, 500, 750), storedQuickAmountsMl)
    rule.onNodeWithText("2500").performScrollTo()
    rule.onNodeWithText("250").performScrollTo()
  }

  @Test
  fun recalculateInFlOz_savesExactSuggestedGoalWithoutRoundingDrift() {
    var savedGoal: Int? = null
    // 70 kg, MODERATE -> suggestedGoalMl = 2650 (90 fl oz); current dailyGoalMl = 2662 (also 90 fl oz).
    setSettings(
      state = SettingsUiState(dailyGoalMl = 2662, settings = Settings(unit = VolumeUnit.FL_OZ)),
      onGoalChange = { savedGoal = it },
    )

    rule.onNodeWithText("Save").assertIsNotEnabled()
    rule.onNodeWithText("Recalculate from profile").performClick()
    rule.onNodeWithText("Save").assertIsEnabled().performClick()

    assertEquals(2650, savedGoal)
  }

  @Test
  fun headings_exposeHeadingSemantics() {
    setSettings()

    rule.onNodeWithText("Settings").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    rule.onNodeWithText("Daily Goal").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    rule.onNodeWithText("Reminders").performScrollTo().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
  }

  @Test
  fun rtl_placesFirstActivityChipToRightOfSecond() {
    rule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        HydrateTheme {
          SettingsContent(
            state = SettingsUiState(dailyGoalMl = 2500),
            onGoalChange = {},
            onWeightChange = {},
            onActivityLevelChange = {},
            onWakeTimeChange = {},
            onSleepTimeChange = {},
            onQuickAmountsChange = {},
            onReminderModeChange = {},
            onIntervalChange = {},
            onRemindersEnabledChange = {},
            onUnitChange = {},
            onDynamicColorChange = {},
          )
        }
      }
    }

    val low = rule.onNodeWithText("Low").performScrollTo().fetchSemanticsNode().boundsInRoot
    val moderate = rule.onNodeWithText("Moderate").performScrollTo().fetchSemanticsNode().boundsInRoot
    org.junit.Assert.assertTrue("Expected Low ($low) to sit right of Moderate ($moderate) in RTL", low.left >= moderate.right)
  }

  @Test
  fun touchTargets_areAtLeast48dp() {
    setSettings()

    rule.onNodeWithText("Save").assertTouchHeightIsAtLeast(rule, 48.dp).assertTouchWidthIsAtLeast(rule, 48.dp)
    rule.onNodeWithText("Wake time").performScrollTo().assertTouchHeightIsAtLeast(rule, 48.dp).assertTouchWidthIsAtLeast(rule, 48.dp)
    rule.onNodeWithText("ml").performScrollTo().assertTouchHeightIsAtLeast(rule, 48.dp).assertTouchWidthIsAtLeast(rule, 48.dp)
    rule.onNodeWithText("Reminders on").performScrollTo().assertTouchHeightIsAtLeast(rule, 48.dp).assertTouchWidthIsAtLeast(rule, 48.dp)
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun fontScale200_lastSectionReachable_primaryAtEnd_andNoOverflow() {
    rule.setContent {
      val currentDensity = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(currentDensity.density, fontScale = 2f)) {
        HydrateTheme {
          SettingsContent(
            state = SettingsUiState(dailyGoalMl = 2500),
            onGoalChange = {},
            onWeightChange = {},
            onActivityLevelChange = {},
            onWakeTimeChange = {},
            onSleepTimeChange = {},
            onQuickAmountsChange = {},
            onReminderModeChange = {},
            onIntervalChange = {},
            onRemindersEnabledChange = {},
            onUnitChange = {},
            onDynamicColorChange = {},
          )
        }
      }
    }

    rule.onNodeWithText("Settings").assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("Daily Goal").performScrollTo().assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("Recalculate from profile").performScrollTo().assertIsDisplayed()
    rule.onNodeWithText("Recalculate from profile", useUnmergedTree = true).assertNoTextOverflow()
    val saveBounds = rule.onNodeWithText("Save").performScrollTo().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    rule.onNodeWithText("Save", useUnmergedTree = true).assertNoTextOverflow()
    // Card inner end in 390 dp phone = 390 - 24 (screen) - 16 (card) = 350 dp.
    val saveRightDp = with(rule.density) { saveBounds.right.toDp() }
    org.junit.Assert.assertTrue("Expected Save right ($saveRightDp) at end of wrapped row", saveRightDp >= 346.dp)

    for (section in listOf("Body Profile", "Awake Window", "Quick Amounts", "Units", "Reminders", "Appearance")) {
      rule.onNodeWithText(section).performScrollTo().assertIsDisplayed().assertNoTextOverflow()
    }
    rule.onNodeWithText("Dynamic color").performScrollTo().assertIsDisplayed().assertNoTextOverflow()
  }

  @Test
  @Config(qualifiers = "ar-rEG-w390dp-h844dp")
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun fontScale200_arabicRtl_lastSectionReachable_andNoOverflow() {
    rule.setContent {
      val currentDensity = LocalDensity.current
      CompositionLocalProvider(
        LocalDensity provides Density(currentDensity.density, fontScale = 2f),
        LocalLayoutDirection provides LayoutDirection.Rtl,
      ) {
        HydrateTheme {
          SettingsContent(
            state = SettingsUiState(dailyGoalMl = 2500),
            onGoalChange = {},
            onWeightChange = {},
            onActivityLevelChange = {},
            onWakeTimeChange = {},
            onSleepTimeChange = {},
            onQuickAmountsChange = {},
            onReminderModeChange = {},
            onIntervalChange = {},
            onRemindersEnabledChange = {},
            onUnitChange = {},
            onDynamicColorChange = {},
          )
        }
      }
    }

    rule.onNodeWithText("الإعدادات").assertIsDisplayed().assertNoTextOverflow()
    rule.onNodeWithText("إعادة الحساب من الملف الجسدي").performScrollTo().assertIsDisplayed()
    rule.onNodeWithText("إعادة الحساب من الملف الجسدي", useUnmergedTree = true).assertNoTextOverflow()
    rule.onNodeWithText("حفظ").performScrollTo().assertIsDisplayed()
    rule.onNodeWithText("حفظ", useUnmergedTree = true).assertNoTextOverflow()
    for (section in listOf("الهدف اليومي", "الملف الجسدي", "فترة الاستيقاظ", "الكميات السريعة", "الوحدات", "التذكيرات", "المظهر")) {
      rule.onNodeWithText(section).performScrollTo().assertIsDisplayed().assertNoTextOverflow()
    }
    rule.onNodeWithText("الألوان الديناميكية").performScrollTo().assertIsDisplayed().assertNoTextOverflow()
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
    onUnitChange: (VolumeUnit) -> Unit = {},
    onDynamicColorChange: (Boolean) -> Unit = {},
  ) {
    rule.setContent {
      HydrateTheme(unit = state.settings.unit) {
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
          onUnitChange = onUnitChange,
          onDynamicColorChange = onDynamicColorChange,
        )
      }
    }
  }
}
