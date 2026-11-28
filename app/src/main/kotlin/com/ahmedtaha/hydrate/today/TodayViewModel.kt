package com.ahmedtaha.hydrate.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmedtaha.hydrate.intake.DayIntakes
import com.ahmedtaha.hydrate.intake.IntakeEntity
import com.ahmedtaha.hydrate.intake.IntakeRepository
import com.ahmedtaha.hydrate.intake.IntakeSource
import com.ahmedtaha.hydrate.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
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

data class TodayUiState(val today: DayIntakes, val quickAmountsMl: List<Int>)

@HiltViewModel
class TodayViewModel
@Inject
constructor(private val repo: IntakeRepository, settings: SettingsRepository) : ViewModel() {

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
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  // async in viewModelScope so the write survives the screen leaving composition mid-call.
  fun add(amountMl: Int): Deferred<Long> = viewModelScope.async { repo.record(amountMl, IntakeSource.APP) }

  fun remove(id: Long): Deferred<IntakeEntity?> = viewModelScope.async { repo.delete(id) }

  fun restore(intake: IntakeEntity) {
    viewModelScope.launch { repo.restore(intake) }
  }
}
