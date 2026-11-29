package com.ahmedtaha.hydrate.goal

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Per-day goal snapshot paired with its derived intake sum (DESIGN.md §2.5). */
data class DayRecordProgress(val hydrationDay: Long, val goalMl: Int, val progressMl: Int)

@Dao
interface DayRecordDao {
  /** No-op if the day already has a record, so the first goal snapshot wins (DESIGN.md §2.1). */
  @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertIfAbsent(record: DayRecordEntity)

  @Query("SELECT * FROM day_record WHERE hydrationDay = :day") suspend fun get(day: Long): DayRecordEntity?

  @Query("SELECT * FROM day_record WHERE hydrationDay = :day")
  fun observe(day: Long): Flow<DayRecordEntity?>

  @Query("UPDATE day_record SET goalMl = :goalMl WHERE hydrationDay = :day")
  suspend fun updateGoal(day: Long, goalMl: Int)

  @Query(
    "SELECT d.hydrationDay, d.goalMl, COALESCE(SUM(i.amountMl), 0) AS progressMl " +
      "FROM day_record d LEFT JOIN intake i ON i.hydrationDay = d.hydrationDay " +
      "WHERE d.hydrationDay BETWEEN :from AND :to " +
      "GROUP BY d.hydrationDay ORDER BY d.hydrationDay"
  )
  fun observeDayProgress(from: Long, to: Long): Flow<List<DayRecordProgress>>
}
