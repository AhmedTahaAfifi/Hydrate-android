package com.ahmedtaha.hydrate.intake

import com.ahmedtaha.hydrate.goal.DayRecordDao
import com.ahmedtaha.hydrate.goal.DayRecordEntity
import com.ahmedtaha.hydrate.goal.DayRecordProgress
import com.ahmedtaha.hydrate.goal.isGoalReached
import com.ahmedtaha.hydrate.settings.SettingsRepository
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

/** One Hydration Day as the UI sees it; Progress is derived, never stored (DESIGN.md §2.5). */
data class DayIntakes(val day: LocalDate, val goalMl: Int, val intakes: List<IntakeEntity>) {
  val progressMl: Int = intakes.sumOf { it.amountMl }
  val goalReached: Boolean = isGoalReached(progressMl, goalMl)
}

@Singleton
class IntakeRepository
@Inject
constructor(
  private val intakeDao: IntakeDao,
  private val dayRecordDao: DayRecordDao,
  private val settings: SettingsRepository,
  private val clock: Clock,
) {
  suspend fun currentDay(): LocalDate =
    HydrationDayResolver.resolve(clock.instant(), clock.zone, settings.current().wakeTime)

  /**
   * The current Hydration Day, re-resolved when wake time changes and once a minute so screens
   * roll over at wake time.
   */
  // ponytail: one-minute poll, so screens roll over up to 60 s after wake time; tick at the next wake instant if that matters.
  fun currentDayFlow(): Flow<LocalDate> =
    merge<Any>(
        flow {
          while (true) {
            emit(Unit)
            delay(60_000)
          }
        },
        settings.settings.map { it.wakeTime }.distinctUntilChanged(),
      )
      .map { currentDay() }
      .distinctUntilChanged()

  /** Goal source rule (DESIGN.md §2.1): first caller snapshots today's goal; later calls no-op. */
  suspend fun ensureDayRecord(day: LocalDate) {
    dayRecordDao.insertIfAbsent(DayRecordEntity(day.toEpochDay(), settings.current().dailyGoalMl))
  }

  /** Returns the removed Intake so the caller can offer undo via [restore]. */
  suspend fun delete(id: Long): IntakeEntity? = intakeDao.get(id)?.also { intakeDao.delete(it) }

  /**
   * Re-inserts with the original time and Hydration Day under a new id. A reused id would give the
   * Today list the same item key, whose swipe state is still "dismissed", deleting it again.
   */
  suspend fun restore(intake: IntakeEntity) {
    intakeDao.insert(intake.copy(id = 0))
  }

  fun observe(day: LocalDate): Flow<DayIntakes> =
    combine(dayRecordDao.observe(day.toEpochDay()).filterNotNull(), intakeDao.observeDay(day.toEpochDay())) {
      record,
      intakes ->
      DayIntakes(day, record.goalMl, intakes)
    }

  /** Streams every Intake recorded for [day], ordered newest first (even without a Day Record). */
  fun observeIntakes(day: LocalDate): Flow<List<IntakeEntity>> = intakeDao.observeDay(day.toEpochDay())

  /** Streams every Day Record with derived Progress up through [to], ordered by Hydration Day. */
  fun observeDayProgress(to: LocalDate): Flow<List<DayRecordProgress>> =
    dayRecordDao.observeDayProgress(Long.MIN_VALUE, to.toEpochDay())
}
