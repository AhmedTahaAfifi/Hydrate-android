package com.ahmedtaha.hydrate.history

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

/** Heat-map intensity: Progress as a share of that Hydration Day's own Day Record goal, capped at 1. */
fun heatIntensity(progressMl: Int, goalMl: Int): Float =
  if (goalMl <= 0) 0f else (progressMl.toFloat() / goalMl).coerceIn(0f, 1f)

/** Rounded percentage of [goalMl] reached by [progressMl], or 0 when [goalMl] is non-positive. */
fun percentOfGoal(progressMl: Int, goalMl: Int): Int =
  if (goalMl > 0) (progressMl * 100.0 / goalMl).roundToInt() else 0

/** Calendar cells for [month], with null padding so the 1st lands under its weekday column. */
fun monthCells(month: YearMonth, firstDayOfWeek: DayOfWeek): List<LocalDate?> {
  val first = month.atDay(1)
  val padding = Math.floorMod(first.dayOfWeek.value - firstDayOfWeek.value, 7)
  return List(padding) { null } + (0 until month.lengthOfMonth()).map { first.plusDays(it.toLong()) }
}
