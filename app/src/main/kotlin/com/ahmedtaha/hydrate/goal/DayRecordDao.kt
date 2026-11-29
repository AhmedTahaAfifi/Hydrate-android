package com.ahmedtaha.hydrate.goal

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DayRecordDao {
  /** No-op if the day already has a record, so the first goal snapshot wins (DESIGN.md §2.1). */
  @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertIfAbsent(record: DayRecordEntity)

  @Query("SELECT * FROM day_record WHERE hydrationDay = :day") suspend fun get(day: Long): DayRecordEntity?

  @Query("SELECT * FROM day_record WHERE hydrationDay = :day")
  fun observe(day: Long): Flow<DayRecordEntity?>

  @Query("UPDATE day_record SET goalMl = :goalMl WHERE hydrationDay = :day")
  suspend fun updateGoal(day: Long, goalMl: Int)
}
