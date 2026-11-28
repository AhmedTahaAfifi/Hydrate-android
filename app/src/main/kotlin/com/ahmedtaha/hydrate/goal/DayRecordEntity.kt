package com.ahmedtaha.hydrate.goal

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Day Record (CONTEXT.md): the Daily Goal snapshot in force for one Hydration Day. */
@Entity(tableName = "day_record")
data class DayRecordEntity(
  /** Epoch day of the Hydration Day's start date. */
  @PrimaryKey val hydrationDay: Long,
  val goalMl: Int,
)
