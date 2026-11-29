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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [dailyGoalMl] is today's Day Record goal (DESIGN.md §2.1); everything else is the stored [settings]. */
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

  private val day = flow {
      while (true) {
        emit(repo.currentDay())
        delay(60_000)
      }
    }
    .distinctUntilChanged()

  /** Null while loading. */
  @OptIn(ExperimentalCoroutinesApi::class)
  val uiState: StateFlow<SettingsUiState?> =
    combine(
      day.flatMapLatest { d -> repo.observe(d).onStart { repo.ensureDayRecord(d) } },
      settings.settings,
    ) { today, s ->
      SettingsUiState(dailyGoalMl = today.goalMl, settings = s)
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  // viewModelScope so writes survive leaving the tab mid-call.
  fun onGoalChange(goalMl: Int) {
    viewModelScope.launch { editDailyGoal(goalMl) }
  }

  fun onWeightChange(weightKg: Int) = write { setWeightKg(weightKg) }

  fun onActivityLevelChange(level: ActivityLevel) = write { setActivityLevel(level) }

  // Stored Intakes keep their Hydration Day; only new Intakes resolve against the new wake time (ADR-0003).
  fun onWakeTimeChange(time: LocalTime) = write { setWakeTime(time) }

  fun onSleepTimeChange(time: LocalTime) = write { setSleepTime(time) }

  fun onQuickAmountsChange(amountsMl: List<Int>) {
    require(amountsMl.all { it in RecordIntake.VALID_AMOUNT_ML }) { "quick amount out of range: $amountsMl" }
    write { setQuickAmountsMl(amountsMl) }
  }

  fun onReminderModeChange(mode: ReminderMode) = write { setReminderMode(mode) }

  fun onIntervalChange(minutes: Int) = write { setIntervalMinutes(minutes) }

  fun onRemindersEnabledChange(enabled: Boolean) = write { setRemindersEnabled(enabled) }

  fun onDynamicColorChange(enabled: Boolean) = write { setDynamicColor(enabled) }

  // Reminder reschedule follows every settings change (ReminderScheduler.followSettings).
  private fun write(block: suspend SettingsRepository.() -> Unit) {
    viewModelScope.launch { settings.block() }
  }
}
