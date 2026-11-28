package com.ahmedtaha.hydrate.intake

import androidx.room.withTransaction
import com.ahmedtaha.hydrate.core.db.HydrateDatabase
import com.ahmedtaha.hydrate.goal.DayRecordDao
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
  private val clock: Clock,
) {
  /** Records an Intake (DESIGN.md §2.1 steps 1–4); rescheduling (step 5) arrives with Reminders. */
  suspend operator fun invoke(amountMl: Int, source: IntakeSource): RecordResult {
    require(amountMl in VALID_AMOUNT_ML) { "amount out of range: $amountMl" }
    val day = repo.currentDay()
    val dayEpoch = day.toEpochDay()
    val recordedAt = clock.millis()
    val result =
      db.withTransaction {
        repo.ensureDayRecord(day)
        val goalMl = checkNotNull(dayRecordDao.get(dayEpoch)) { "missing DayRecord for $day" }.goalMl
        val before = intakeDao.progress(dayEpoch)
        val id =
          intakeDao.insert(
            IntakeEntity(
              amountMl = amountMl,
              recordedAt = recordedAt,
              hydrationDay = dayEpoch,
              source = source,
            )
          )
        RecordResult(id, before < goalMl && before + amountMl >= goalMl)
      }
    // Slice 4 (Reminders): reschedule or cancel on Goal Reached here.
    return result
  }

  companion object {
    val VALID_AMOUNT_ML = 1..5000
  }
}
