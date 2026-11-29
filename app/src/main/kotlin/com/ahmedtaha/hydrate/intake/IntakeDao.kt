package com.ahmedtaha.hydrate.intake

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface IntakeDao {
  @Insert suspend fun insert(intake: IntakeEntity): Long

  @Delete suspend fun delete(intake: IntakeEntity)

  @Query("SELECT * FROM intake WHERE id = :id") suspend fun get(id: Long): IntakeEntity?

  @Query("SELECT * FROM intake WHERE hydrationDay = :hydrationDay ORDER BY recordedAt DESC")
  fun observeHydrationDay(hydrationDay: Long): Flow<List<IntakeEntity>>

  @Query("SELECT COALESCE(SUM(amountMl), 0) FROM intake WHERE hydrationDay = :hydrationDay")
  suspend fun progress(hydrationDay: Long): Int
}
