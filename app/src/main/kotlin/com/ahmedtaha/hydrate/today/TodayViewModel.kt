package com.ahmedtaha.hydrate.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmedtaha.hydrate.goal.GoalReachedSignal
import com.ahmedtaha.hydrate.intake.DayIntakes
import com.ahmedtaha.hydrate.intake.IntakeEntity
import com.ahmedtaha.hydrate.intake.IntakeRepository
import com.ahmedtaha.hydrate.intake.IntakeSource
import com.ahmedtaha.hydrate.intake.RecordIntake
import com.ahmedtaha.hydrate.reminder.ReminderScheduler
import com.ahmedtaha.hydrate.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [nextReminderAt] is the instant handed to AlarmManager, null when none is pending. */
data class TodayUiState(val today: DayIntakes, val quickAmountsMl: List<Int>, val nextReminderAt: Instant? = null)

sealed interface TodayEvent {
  data class IntakeAdded(val intakeId: Long, val amountMl: Int) : TodayEvent

  data class IntakeRemoved(val intake: IntakeEntity) : TodayEvent

  data object GoalReached : TodayEvent
}

@HiltViewModel
class TodayViewModel
@Inject
constructor(
  private val repo: IntakeRepository,
  private val recordIntake: RecordIntake,
  private val scheduler: ReminderScheduler,
  settings: SettingsRepository,
  private val goalReachedSignal: GoalReachedSignal,
) : ViewModel() {

  // ponytail: re-checks the Hydration Day once a minute so the screen rolls over at wake time.
  private val day = flow {
      while (true) {
        emit(repo.currentDay())
        delay(60_000)
      }
    }
    .distinctUntilChanged()

  /** Null while loading. */
  @OptIn(ExperimentalCoroutinesApi::class)
  val uiState: StateFlow<TodayUiState?> =
    day
      .flatMapLatest { d -> repo.observe(d).onStart { repo.ensureDayRecord(d) } }
      .combine(settings.settings) { today, s -> TodayUiState(today, s.quickAmountsMl) }
      .combine(scheduler.nextReminderAt) { state, next -> state.copy(nextReminderAt = next) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  private val _events = Channel<TodayEvent>(Channel.BUFFERED)

  /**
   * A goal edit in Settings that reaches the goal waits in [GoalReachedSignal] until Today collects,
   * then celebrates only if today is still Goal Reached (the user may have raised the goal again).
   */
  val events: Flow<TodayEvent> =
    merge(
      _events.receiveAsFlow(),
      goalReachedSignal.events
        .filter { repo.observe(repo.currentDay()).first().let { it.progressMl >= it.goalMl } }
        .map { TodayEvent.GoalReached },
    )

  // viewModelScope so writes survive the screen leaving composition mid-call.
  fun add(amountMl: Int) {
    viewModelScope.launch {
      val result = recordIntake(amountMl, IntakeSource.APP)
      _events.send(TodayEvent.IntakeAdded(result.intakeId, amountMl))
      if (result.goalReached) _events.send(TodayEvent.GoalReached)
    }
  }

  fun remove(id: Long) {
    viewModelScope.launch {
      repo.delete(id)?.let { _events.send(TodayEvent.IntakeRemoved(it)) }
      scheduler.reschedule()
    }
  }

  fun undo(event: TodayEvent) {
    viewModelScope.launch {
      when (event) {
        is TodayEvent.IntakeAdded -> repo.delete(event.intakeId)
        is TodayEvent.IntakeRemoved -> repo.restore(event.intake)
        TodayEvent.GoalReached -> return@launch
      }
      scheduler.reschedule()
    }
  }
}
