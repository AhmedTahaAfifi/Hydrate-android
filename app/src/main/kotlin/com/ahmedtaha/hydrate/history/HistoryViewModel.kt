package com.ahmedtaha.hydrate.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmedtaha.hydrate.intake.IntakeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** History stats UI state; [isEmpty] is true when there is no completed Day Record before today. */
data class HistoryUiState(val stats: HistoryStats) {
  val isEmpty: Boolean
    get() = stats.sevenDayAverageMl == null
}

@HiltViewModel
class HistoryViewModel
@Inject
constructor(
  repo: IntakeRepository,
) : ViewModel() {
  // ponytail: queries every Day Record on change; fine up to ~10 years (~3,650 rows), bound the range or cache past stats beyond that.
  /** Null while loading. */
  @OptIn(ExperimentalCoroutinesApi::class)
  val uiState: StateFlow<HistoryUiState?> =
    repo
      .currentDayFlow()
      .flatMapLatest { today ->
        repo.observeDayProgress(today).map { days ->
          HistoryUiState(StreakCalculator.stats(today, days))
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
