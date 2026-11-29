package com.ahmedtaha.hydrate.onboarding

import androidx.lifecycle.SavedStateHandle
import com.ahmedtaha.hydrate.settings.ActivityLevel
import java.io.IOException
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
  @Before
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @After
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun answersAndStep_surviveProcessDeath() {
    val handle = SavedStateHandle()
    OnboardingViewModel(handle, finish = {}).apply {
      onWeightChange(85)
      onActivityLevelChange(ActivityLevel.HIGH)
      next()
      onWakeTimeChange(LocalTime.of(6, 30))
    }

    val restored = OnboardingViewModel(handle, finish = {}).uiState.value

    assertEquals(OnboardingStep.YOUR_DAY, restored.step)
    assertEquals(85, restored.answers.weightKg)
    assertEquals(ActivityLevel.HIGH, restored.answers.activityLevel)
    assertEquals(LocalTime.of(6, 30), restored.answers.wakeTime)
    assertEquals(null, restored.answers.goalMl)
  }

  @Test
  fun failedFinish_reEnablesTheActions() {
    val vm = OnboardingViewModel(SavedStateHandle(), finish = { throw IOException("disk full") })
    repeat(4) { vm.skip() }

    assertEquals(OnboardingStep.YOUR_GOAL, vm.uiState.value.step)
    assertFalse(vm.uiState.value.finishing)
  }
}
