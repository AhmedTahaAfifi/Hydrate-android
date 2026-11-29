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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [nextReminderAt] is the instant handed to AlarmManager, null when none is pending. */
data class TodayUiState(
  val dayIntakes: DayIntakes,
  val quickAmountsMl: List<Int>,
  val nextReminderAt: Instant? = null,
  /** Reminders can't reach the user (off in Settings, or notifications blocked) and the banner wasn't dismissed. */
  val showRemindersOffBanner: Boolean = false,
)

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
  private val settings: SettingsRepository,
  private val goalReachedSignal: GoalReachedSignal,
) : ViewModel() {

  private val currentHydrationDay = repo.currentHydrationDayFlow()

  private val notificationsAllowed = MutableStateFlow(true)

  /** Null while loading. */
  @OptIn(ExperimentalCoroutinesApi::class)
  val uiState: StateFlow<TodayUiState?> =
    currentHydrationDay
      .flatMapLatest { hydrationDay -> repo.observe(hydrationDay).onStart { repo.ensureDayRecord(hydrationDay) } }
      .combine(combine(settings.settings, notificationsAllowed, ::Pair)) { dayIntakes, (s, allowed) ->
        TodayUiState(
          dayIntakes,
          s.quickAmountsMl,
          showRemindersOffBanner = !s.remindersBannerDismissed && (!s.remindersEnabled || !allowed),
        )
      }
      .combine(scheduler.nextReminderAt) { state, next -> state.copy(nextReminderAt = next) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  private val _events = Channel<TodayEvent>(Channel.BUFFERED)

  /**
   * A goal edit in Settings that reaches the goal waits in [GoalReachedSignal] until Today collects,
   * then celebrates only if that Hydration Day is still current and still Goal Reached (the user may have raised
   * the goal again, or a wake-time change may have moved the current Hydration Day).
   */
  val events: Flow<TodayEvent> =
    merge(
      _events.receiveAsFlow(),
      goalReachedSignal.events
        .filter { hydrationDay -> hydrationDay == repo.currentHydrationDay() && repo.observe(hydrationDay).first().goalReached }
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

  /** The screen re-reads the platform's notification switch on every resume and reports it here. */
  fun onNotificationsAllowedChange(allowed: Boolean) {
    notificationsAllowed.value = allowed
  }

  /** The "Reminders off" banner stays dismissed for good (issue #10). */
  fun dismissRemindersBanner() {
    viewModelScope.launch { settings.setRemindersBannerDismissed(true) }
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
