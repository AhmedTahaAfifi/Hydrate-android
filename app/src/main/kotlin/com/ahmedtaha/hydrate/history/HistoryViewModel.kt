package com.ahmedtaha.hydrate.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmedtaha.hydrate.goal.DayRecordProgress
import com.ahmedtaha.hydrate.intake.IntakeEntity
import com.ahmedtaha.hydrate.intake.IntakeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** History screen UI state; [isEmpty] is true when there is no completed Day Record before [currentHydrationDay]. */
data class HistoryUiState(
  val stats: HistoryStats,
  val currentHydrationDay: LocalDate,
  val days: List<DayRecordProgress> = emptyList(),
  val selectedHydrationDay: LocalDate? = null,
  val selectedIntakes: List<IntakeEntity> = emptyList(),
) {
  val isEmpty: Boolean
    get() = stats.sevenDayAverageMl == null

  val byHydrationDay: Map<LocalDate, DayRecordProgress> by lazy {
    days.associateBy { LocalDate.ofEpochDay(it.hydrationDay) }
  }
}

@HiltViewModel
class HistoryViewModel
@Inject
constructor(
  repo: IntakeRepository,
) : ViewModel() {
  private val selectedHydrationDay = MutableStateFlow<LocalDate?>(null)

  // ponytail: queries every Day Record on change; fine up to ~10 years (~3,650 rows), bound the range or cache past stats beyond that.
  /** Null while loading. */
  @OptIn(ExperimentalCoroutinesApi::class)
  val uiState: StateFlow<HistoryUiState?> =
    repo
      .currentHydrationDayFlow()
      .flatMapLatest { currentHydrationDay ->
        val currentMonth = YearMonth.from(currentHydrationDay)
        selectedHydrationDay.update { current -> if (current != null && YearMonth.from(current) != currentMonth) null else current }
        combine(
          repo.observeDayProgress(currentHydrationDay),
          selectedHydrationDay.flatMapLatest { hydrationDay ->
            if (hydrationDay == null || YearMonth.from(hydrationDay) != currentMonth) flowOf(null to emptyList())
            else repo.observeIntakes(hydrationDay).map { intakes -> hydrationDay to intakes }
          },
        ) { days, (selected, intakes) ->
          val activeHydrationDay = selected?.takeIf { YearMonth.from(it) == currentMonth }
          HistoryUiState(
            stats = StreakCalculator.stats(currentHydrationDay, days),
            currentHydrationDay = currentHydrationDay,
            days = days,
            selectedHydrationDay = activeHydrationDay,
            selectedIntakes = if (activeHydrationDay == null) emptyList() else intakes,
          )
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  /** Selects [hydrationDay] for detail inspection, or clears selection when tapping the active Hydration Day again. */
  fun selectHydrationDay(hydrationDay: LocalDate) {
    selectedHydrationDay.update { current -> if (current == hydrationDay) null else hydrationDay }
  }
}
