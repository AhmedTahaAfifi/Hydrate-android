package com.ahmedtaha.hydrate.goal

import androidx.room.withTransaction
import com.ahmedtaha.hydrate.core.db.HydrateDatabase
import com.ahmedtaha.hydrate.intake.IntakeDao
import com.ahmedtaha.hydrate.intake.IntakeRepository
import com.ahmedtaha.hydrate.reminder.ReminderScheduler
import com.ahmedtaha.hydrate.settings.SettingsRepository
import javax.inject.Inject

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
    val today = repo.currentDay()
    val dayEpoch = today.toEpochDay()
    val goalReached =
      db.withTransaction {
        repo.ensureDayRecord(today)
        val old = checkNotNull(dayRecordDao.get(dayEpoch)) { "missing DayRecord for $today" }.goalMl
        val progress = intakeDao.progress(dayEpoch)
        dayRecordDao.updateGoal(dayEpoch, goalMl)
        old > progress && goalMl <= progress
      }
    settings.setDailyGoalMl(goalMl)
    scheduler.reschedule()
    if (goalReached) goalReachedSignal.fire()
    return EditGoalResult(goalReached)
  }

  companion object {
    val VALID_GOAL_ML = 500..10000
  }
}
