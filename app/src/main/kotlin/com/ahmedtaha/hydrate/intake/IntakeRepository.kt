package com.ahmedtaha.hydrate.intake

import com.ahmedtaha.hydrate.goal.DayRecordDao
import com.ahmedtaha.hydrate.goal.DayRecordEntity
import com.ahmedtaha.hydrate.settings.SettingsRepository
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull

/** One Hydration Day as the UI sees it; Progress is derived, never stored (DESIGN.md §2.5). */
data class DayIntakes(val day: LocalDate, val goalMl: Int, val intakes: List<IntakeEntity>) {
  val progressMl: Int = intakes.sumOf { it.amountMl }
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
  // ponytail: system zone read per call so a time-zone change applies without restart.
  suspend fun currentDay(): LocalDate =
    HydrationDayResolver.resolve(clock.instant(), ZoneId.systemDefault(), settings.current().wakeTime)

  /** Goal source rule (DESIGN.md §2.1): first caller snapshots today's goal; later calls no-op. */
  suspend fun ensureDayRecord(day: LocalDate) {
    dayRecordDao.insertIfAbsent(DayRecordEntity(day.toEpochDay(), settings.current().dailyGoalMl))
  }

  /** Record Intake, DESIGN.md §2.1 steps 1–3. Rescheduling (step 5) arrives with Reminders. */
  suspend fun record(amountMl: Int, source: IntakeSource): Long {
    require(amountMl in VALID_AMOUNT_ML) { "amount out of range: $amountMl" }
    val day = currentDay()
    ensureDayRecord(day)
    return intakeDao.insert(
      IntakeEntity(amountMl = amountMl, recordedAt = clock.millis(), hydrationDay = day.toEpochDay(), source = source)
    )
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

  companion object {
    val VALID_AMOUNT_ML = 1..5000
  }
}
