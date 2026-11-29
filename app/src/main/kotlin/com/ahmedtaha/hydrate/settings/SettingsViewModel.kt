package com.ahmedtaha.hydrate.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmedtaha.hydrate.goal.EditDailyGoal
import com.ahmedtaha.hydrate.goal.GoalSuggester
import com.ahmedtaha.hydrate.intake.IntakeRepository
import com.ahmedtaha.hydrate.intake.RecordIntake
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * [dailyGoalMl] is the current Hydration Day's Day Record goal (DESIGN.md §2.1 Goal source). [settings] carries the same
 * value in its own `dailyGoalMl`, so the stored Daily Goal setting never reaches the UI.
 */
data class SettingsUiState(val dailyGoalMl: Int, val settings: Settings = Settings()) {
  val suggestedGoalMl: Int = GoalSuggester.suggest(settings.weightKg, settings.activityLevel)
}

@HiltViewModel
class SettingsViewModel
@Inject
constructor(
  private val repo: IntakeRepository,
  private val settings: SettingsRepository,
  private val editDailyGoal: EditDailyGoal,
) : ViewModel() {

  private val currentHydrationDay = repo.currentHydrationDayFlow()

  /** Null while loading. */
  @OptIn(ExperimentalCoroutinesApi::class)
  val uiState: StateFlow<SettingsUiState?> =
    combine(
      currentHydrationDay.flatMapLatest { hydrationDay -> repo.observe(hydrationDay).onStart { repo.ensureDayRecord(hydrationDay) } },
      settings.settings,
    ) { dayIntakes, stored ->
      SettingsUiState(dailyGoalMl = dayIntakes.goalMl, settings = stored.copy(dailyGoalMl = dayIntakes.goalMl))
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  // viewModelScope so writes survive leaving the tab mid-call.
  fun onGoalChange(goalMl: Int) {
    viewModelScope.launch { editDailyGoal(goalMl) }
  }

  fun onWeightChange(weightKg: Int) {
    require(weightKg in Settings.VALID_WEIGHT_KG) { "weight out of range: $weightKg" }
    write { setWeightKg(weightKg) }
  }

  fun onActivityLevelChange(level: ActivityLevel) = write { setActivityLevel(level) }

  // Stored Intakes keep their Hydration Day; only new Intakes resolve against the new wake time (ADR-0003).
  fun onWakeTimeChange(time: LocalTime) = write { setWakeTime(time) }

  fun onSleepTimeChange(time: LocalTime) = write { setSleepTime(time) }

  fun onQuickAmountsChange(amountsMl: List<Int>) {
    require(amountsMl.size == 3 && amountsMl.all { it in RecordIntake.VALID_AMOUNT_ML }) { "need 3 in-range Quick Amounts: $amountsMl" }
    write { setQuickAmountsMl(amountsMl) }
  }

  fun onReminderModeChange(mode: ReminderMode) = write { setReminderMode(mode) }

  fun onIntervalChange(minutes: Int) {
    require(minutes in VALID_INTERVAL_MIN) { "interval out of range: $minutes" }
    write { setIntervalMinutes(minutes) }
  }

  fun onRemindersEnabledChange(enabled: Boolean) = write { setRemindersEnabled(enabled) }

  fun onUnitChange(unit: VolumeUnit) = write { setUnit(unit) }

  fun onDynamicColorChange(enabled: Boolean) = write { setDynamicColor(enabled) }

  // Reminder reschedule follows every settings change (ReminderScheduler.followSettings).
  private fun write(block: suspend SettingsRepository.() -> Unit) {
    viewModelScope.launch { settings.block() }
  }

  companion object {
    val VALID_INTERVAL_MIN = 15..240
  }
}
