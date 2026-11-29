package com.ahmedtaha.hydrate.onboarding

import com.ahmedtaha.hydrate.core.designsystem.defaultVolumeUnit
import com.ahmedtaha.hydrate.goal.EditDailyGoal
import com.ahmedtaha.hydrate.goal.GoalSuggester
import com.ahmedtaha.hydrate.settings.ActivityLevel
import com.ahmedtaha.hydrate.settings.Settings
import com.ahmedtaha.hydrate.settings.SettingsRepository
import java.time.LocalTime
import java.util.Locale
import javax.inject.Inject

/** What onboarding collects (DESIGN.md §4.2); every field starts at the step's skip default. */
data class OnboardingAnswers(
  val weightKg: Int = Settings().weightKg,
  val activityLevel: ActivityLevel = Settings().activityLevel,
  val wakeTime: LocalTime = Settings().wakeTime,
  val sleepTime: LocalTime = Settings().sleepTime,
  /** Null until the user edits it, so the goal keeps following the Body Profile suggestion. */
  val goalMl: Int? = null,
) {
  val suggestedGoalMl: Int = GoalSuggester.suggest(weightKg, activityLevel)
  val resolvedGoalMl: Int = goalMl ?: suggestedGoalMl
}

class CompleteOnboarding
@Inject
constructor(private val settings: SettingsRepository, private val editDailyGoal: EditDailyGoal) {
  /**
   * Writes every answer, then onboarded = true last, so an interrupted finish shows onboarding again.
   * Wake time goes before the goal because it decides which Hydration Day the goal edit lands on,
   * and the goal goes through [EditDailyGoal] because a reschedule may already have snapshotted
   * the default goal into the current Hydration Day's Day Record.
   */
  suspend operator fun invoke(answers: OnboardingAnswers) {
    settings.setWeightKg(answers.weightKg)
    settings.setActivityLevel(answers.activityLevel)
    settings.setWakeTime(answers.wakeTime)
    settings.setSleepTime(answers.sleepTime)
    settings.setUnit(defaultVolumeUnit(Locale.getDefault()))
    editDailyGoal(answers.resolvedGoalMl)
    settings.setOnboarded(true)
  }
}
