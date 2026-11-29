package com.ahmedtaha.hydrate.intake

import androidx.room.withTransaction
import com.ahmedtaha.hydrate.core.db.HydrateDatabase
import com.ahmedtaha.hydrate.goal.DayRecordDao
import com.ahmedtaha.hydrate.goal.isGoalReached
import com.ahmedtaha.hydrate.reminder.ReminderScheduler
import java.time.Clock
import javax.inject.Inject

data class RecordResult(val intakeId: Long, val goalReached: Boolean)

class RecordIntake
@Inject
constructor(
  private val db: HydrateDatabase,
  private val repo: IntakeRepository,
  private val intakeDao: IntakeDao,
  private val dayRecordDao: DayRecordDao,
  private val scheduler: ReminderScheduler,
  private val clock: Clock,
) {
  /** Records an Intake (DESIGN.md §2.1); on Goal Reached the reschedule arms the next Hydration Day's first Reminder and posts the Goal reached notification. */
  suspend operator fun invoke(amountMl: Int, source: IntakeSource): RecordResult {
    require(amountMl in VALID_AMOUNT_ML) { "amount out of range: $amountMl" }
    val hydrationDay = repo.currentHydrationDay()
    val hydrationDayEpoch = hydrationDay.toEpochDay()
    val recordedAt = clock.millis()
    val result =
      db.withTransaction {
        repo.ensureDayRecord(hydrationDay)
        val goalMl = checkNotNull(dayRecordDao.get(hydrationDayEpoch)) { "missing DayRecord for $hydrationDay" }.goalMl
        val before = intakeDao.progress(hydrationDayEpoch)
        val id =
          intakeDao.insert(
            IntakeEntity(
              amountMl = amountMl,
              recordedAt = recordedAt,
              hydrationDay = hydrationDayEpoch,
              source = source,
            )
          )
        RecordResult(id, !isGoalReached(before, goalMl) && isGoalReached(before + amountMl, goalMl))
      }
    scheduler.reschedule()
    if (result.goalReached) scheduler.onGoalReached()
    return result
  }

  companion object {
    val VALID_AMOUNT_ML = 1..5000
  }
}
