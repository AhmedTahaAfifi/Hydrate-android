package com.ahmedtaha.hydrate.onboarding

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmedtaha.hydrate.R
import com.ahmedtaha.hydrate.settings.ActivityLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class OnboardingStep(@param:StringRes val title: Int, @param:StringRes val body: Int, @param:StringRes val primary: Int) {
  YOU(R.string.onboarding_you_title, R.string.onboarding_you_body, R.string.onboarding_next),
  YOUR_DAY(R.string.onboarding_day_title, R.string.onboarding_day_body, R.string.onboarding_next),
  REMINDERS(R.string.onboarding_reminders_title, R.string.onboarding_reminders_body, R.string.onboarding_reminders_enable),
  YOUR_GOAL(R.string.onboarding_goal_title, R.string.onboarding_goal_body, R.string.onboarding_start),
}

data class OnboardingUiState(
  val step: OnboardingStep = OnboardingStep.YOU,
  val answers: OnboardingAnswers = OnboardingAnswers(),
  /** Finish is writing; the gate swaps to Today once onboarded lands. */
  val finishing: Boolean = false,
)

@HiltViewModel
class OnboardingViewModel
internal constructor(private val saved: SavedStateHandle, private val finish: suspend (OnboardingAnswers) -> Unit) :
  ViewModel() {
  @Inject constructor(saved: SavedStateHandle, completeOnboarding: CompleteOnboarding) : this(saved, completeOnboarding::invoke)

  // Step and answers live in SavedStateHandle, so process death doesn't drop what the user entered.
  private val state = MutableStateFlow(OnboardingUiState(step = restoreStep(), answers = restoreAnswers()))
  val uiState: StateFlow<OnboardingUiState> = state.asStateFlow()

  fun onWeightChange(kg: Int) = answer { copy(weightKg = kg) }

  fun onActivityLevelChange(level: ActivityLevel) = answer { copy(activityLevel = level) }

  fun onWakeTimeChange(time: LocalTime) = answer { copy(wakeTime = time) }

  fun onSleepTimeChange(time: LocalTime) = answer { copy(sleepTime = time) }

  fun onGoalChange(goalMl: Int) = answer { copy(goalMl = goalMl) }

  /** Moves to the next step; on the last step, finishes onboarding. */
  fun next() {
    val current = state.value
    if (current.finishing) return
    if (current.step == OnboardingStep.entries.last()) {
      set(current.copy(finishing = true))
      // viewModelScope so the write survives the gate removing this screen.
      viewModelScope.launch {
        try {
          finish(current.answers)
        } catch (e: IOException) {
          set(state.value.copy(finishing = false)) // the user can tap Start again
        }
      }
    } else {
      set(current.copy(step = OnboardingStep.entries[current.step.ordinal + 1]))
    }
  }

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
    next()
  }

  /** Back to the previous step; the screen only enables Back after the first one. */
  fun back() {
    val current = state.value
    if (current.step == OnboardingStep.entries.first() || current.finishing) return
    set(current.copy(step = OnboardingStep.entries[current.step.ordinal - 1]))
  }

  private fun answer(change: OnboardingAnswers.() -> OnboardingAnswers) = set(state.value.let { it.copy(answers = it.answers.change()) })

  private fun set(new: OnboardingUiState) {
    state.value = new
    val a = new.answers
    saved[STEP] = new.step.name
    saved[WEIGHT] = a.weightKg
    saved[ACTIVITY] = a.activityLevel.name
    saved[WAKE] = a.wakeTime.toSecondOfDay()
    saved[SLEEP] = a.sleepTime.toSecondOfDay()
    saved[GOAL] = a.goalMl
  }

  private fun restoreStep(): OnboardingStep =
    saved.get<String>(STEP)?.let { name -> OnboardingStep.entries.firstOrNull { it.name == name } } ?: OnboardingStep.YOU

  private fun restoreAnswers(): OnboardingAnswers {
    val d = OnboardingAnswers()
    return OnboardingAnswers(
      weightKg = saved[WEIGHT] ?: d.weightKg,
      activityLevel = saved.get<String>(ACTIVITY)?.let { name -> ActivityLevel.entries.firstOrNull { it.name == name } } ?: d.activityLevel,
      wakeTime = saved.get<Int>(WAKE)?.let { LocalTime.ofSecondOfDay(it.toLong()) } ?: d.wakeTime,
      sleepTime = saved.get<Int>(SLEEP)?.let { LocalTime.ofSecondOfDay(it.toLong()) } ?: d.sleepTime,
      goalMl = saved[GOAL],
    )
  }

  private companion object {
    const val STEP = "step"
    const val WEIGHT = "weightKg"
    const val ACTIVITY = "activityLevel"
    const val WAKE = "wakeSecondOfDay"
    const val SLEEP = "sleepSecondOfDay"
    const val GOAL = "goalMl"
  }
}
