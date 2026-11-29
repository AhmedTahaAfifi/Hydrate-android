package com.ahmedtaha.hydrate.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmedtaha.hydrate.goal.EditDailyGoal
import com.ahmedtaha.hydrate.goal.GoalSuggester
import com.ahmedtaha.hydrate.intake.IntakeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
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

data class SettingsUiState(
  val dailyGoalMl: Int,
  val weightKg: Int,
  val activityLevel: ActivityLevel,
) {
  val suggestedGoalMl: Int = GoalSuggester.suggest(weightKg, activityLevel)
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
      SettingsUiState(
        dailyGoalMl = today.goalMl,
        weightKg = s.weightKg,
        activityLevel = s.activityLevel,
      )
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  // viewModelScope so writes survive leaving the tab mid-call.
  fun onGoalChange(goalMl: Int) {
    viewModelScope.launch { editDailyGoal(goalMl) }
  }

  fun onWeightChange(weightKg: Int) {
    viewModelScope.launch { settings.setWeightKg(weightKg) }
  }

  fun onActivityLevelChange(level: ActivityLevel) {
    viewModelScope.launch { settings.setActivityLevel(level) }
  }
}
