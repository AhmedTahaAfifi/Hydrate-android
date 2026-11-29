package com.ahmedtaha.hydrate.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmedtaha.hydrate.settings.ActivityLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OnboardingStep {
  YOU,
  YOUR_DAY,
  REMINDERS,
  YOUR_GOAL,
}

data class OnboardingUiState(
  val step: OnboardingStep = OnboardingStep.YOU,
  val answers: OnboardingAnswers = OnboardingAnswers(),
  /** Finish is writing; the gate swaps to Today once onboarded lands. */
  val finishing: Boolean = false,
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(private val completeOnboarding: CompleteOnboarding) : ViewModel() {
  private val state = MutableStateFlow(OnboardingUiState())
  val uiState: StateFlow<OnboardingUiState> = state.asStateFlow()

  fun onWeightChange(kg: Int) = answer { copy(weightKg = kg) }

  fun onActivityLevelChange(level: ActivityLevel) = answer { copy(activityLevel = level) }

  fun onWakeTimeChange(time: LocalTime) = answer { copy(wakeTime = time) }

  fun onSleepTimeChange(time: LocalTime) = answer { copy(sleepTime = time) }

  fun onGoalChange(goalMl: Int) = answer { copy(goalMl = goalMl) }

  fun next() = advance()

  /** Skip puts this step's answers back to their defaults, then moves on (issue #10). */
  fun skip() {
    val d = OnboardingAnswers()
    answer {
      when (state.value.step) {
        OnboardingStep.YOU -> copy(weightKg = d.weightKg, activityLevel = d.activityLevel)
        OnboardingStep.YOUR_DAY -> copy(wakeTime = d.wakeTime, sleepTime = d.sleepTime)
        OnboardingStep.REMINDERS -> this
        OnboardingStep.YOUR_GOAL -> copy(goalMl = null)
      }
    }
    advance()
  }

  /** Returns false on the first step, so Back can leave the app as usual. */
  fun back(): Boolean {
    val step = state.value.step
    if (step == OnboardingStep.entries.first() || state.value.finishing) return false
    state.update { it.copy(step = OnboardingStep.entries[step.ordinal - 1]) }
    return true
  }

  private fun advance() {
    val current = state.value
    if (current.finishing) return
    if (current.step == OnboardingStep.entries.last()) {
      state.update { it.copy(finishing = true) }
      // viewModelScope so the write survives the gate removing this screen.
      viewModelScope.launch { completeOnboarding(current.answers) }
    } else {
      state.update { it.copy(step = OnboardingStep.entries[current.step.ordinal + 1]) }
    }
  }

  private fun answer(change: OnboardingAnswers.() -> OnboardingAnswers) {
    state.update { it.copy(answers = it.answers.change()) }
  }
}
