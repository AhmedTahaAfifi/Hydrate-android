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

/** History screen UI state; [isEmpty] is true when there is no completed Day Record before today. */
data class HistoryUiState(
  val stats: HistoryStats,
  val today: LocalDate,
  val days: List<DayRecordProgress> = emptyList(),
  val selectedDay: LocalDate? = null,
  val selectedIntakes: List<IntakeEntity> = emptyList(),
) {
  val isEmpty: Boolean
    get() = stats.sevenDayAverageMl == null

  val byDay: Map<LocalDate, DayRecordProgress> by lazy {
    days.associateBy { LocalDate.ofEpochDay(it.hydrationDay) }
  }
}

@HiltViewModel
class HistoryViewModel
@Inject
constructor(
  repo: IntakeRepository,
) : ViewModel() {
  private val selectedDay = MutableStateFlow<LocalDate?>(null)

  // ponytail: queries every Day Record on change; fine up to ~10 years (~3,650 rows), bound the range or cache past stats beyond that.
  /** Null while loading. */
  @OptIn(ExperimentalCoroutinesApi::class)
  val uiState: StateFlow<HistoryUiState?> =
    repo
      .currentDayFlow()
      .flatMapLatest { today ->
        val currentMonth = YearMonth.from(today)
        selectedDay.update { current -> if (current != null && YearMonth.from(current) != currentMonth) null else current }
        combine(
          repo.observeDayProgress(today),
          selectedDay.flatMapLatest { day ->
            if (day == null || YearMonth.from(day) != currentMonth) flowOf(null to emptyList())
            else repo.observeIntakes(day).map { intakes -> day to intakes }
          },
        ) { days, (selected, intakes) ->
          val activeDay = selected?.takeIf { YearMonth.from(it) == currentMonth }
          HistoryUiState(
            stats = StreakCalculator.stats(today, days),
            today = today,
            days = days,
            selectedDay = activeDay,
            selectedIntakes = if (activeDay == null) emptyList() else intakes,
          )
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  /** Selects [day] for detail inspection, or clears selection when tapping the active day again. */
  fun selectDay(day: LocalDate) {
    selectedDay.update { current -> if (current == day) null else day }
  }
}
