package com.ahmedtaha.hydrate.intake

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** One Intake (CONTEXT.md). Amount always stored in ml; [hydrationDay] fixed at write time (ADR-0003). */
@Entity(tableName = "intake", indices = [Index("hydrationDay")])
data class IntakeEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val amountMl: Int,
  /** Epoch millis. */
  val recordedAt: Long,
  /** Epoch day of the Hydration Day's start date. */
  val hydrationDay: Long,
  val source: IntakeSource,
)

enum class IntakeSource { APP, WIDGET, NOTIFICATION }
