package com.ahmedtaha.hydrate.goal

import androidx.room.withTransaction
import com.ahmedtaha.hydrate.core.db.HydrateDatabase
import com.ahmedtaha.hydrate.intake.IntakeDao
import com.ahmedtaha.hydrate.intake.IntakeRepository
import com.ahmedtaha.hydrate.reminder.ReminderScheduler
import com.ahmedtaha.hydrate.settings.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class EditGoalResult(val goalReached: Boolean)

class EditDailyGoal
@Inject
constructor(
  private val db: HydrateDatabase,
  private val repo: IntakeRepository,
  private val intakeDao: IntakeDao,
  private val dayRecordDao: DayRecordDao,
  private val settings: SettingsRepository,
  private val scheduler: ReminderScheduler,
  private val goalReachedSignal: GoalReachedSignal,
) {
  /**
   * Updates today's Day Record and the Daily Goal setting (DESIGN.md §2.1).
   * Past Day Records are untouched; fires [GoalReachedSignal] if today crosses into Goal Reached.
   */
  suspend operator fun invoke(goalMl: Int): EditGoalResult {
    require(goalMl in VALID_GOAL_ML) { "goal out of range: $goalMl" }
    // One edit at a time: the Room write and the DataStore write can't share a transaction, so
    // overlapping edits could otherwise leave the Day Record and the setting on different values.
    return LOCK.withLock {
      val today = repo.currentDay()
      val dayEpoch = today.toEpochDay()
      val goalReached =
        db.withTransaction {
          repo.ensureDayRecord(today)
          val old = checkNotNull(dayRecordDao.get(dayEpoch)) { "missing DayRecord for $today" }.goalMl
          val progress = intakeDao.progress(dayEpoch)
          dayRecordDao.updateGoal(dayEpoch, goalMl)
          !isGoalReached(progress, old) && isGoalReached(progress, goalMl)
        }
      settings.setDailyGoalMl(goalMl)
      scheduler.reschedule()
      if (goalReached) {
        scheduler.onGoalReached()
        goalReachedSignal.fire(today)
      }
      EditGoalResult(goalReached)
    }
  }

  companion object {
    val VALID_GOAL_ML = 500..10000

    // ponytail: one process-wide lock serializes every goal edit; key it per Hydration Day if edits ever get frequent.
    private val LOCK = Mutex()
  }
}
