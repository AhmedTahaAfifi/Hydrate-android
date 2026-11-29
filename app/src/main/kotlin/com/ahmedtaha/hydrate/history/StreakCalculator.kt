package com.ahmedtaha.hydrate.history

import com.ahmedtaha.hydrate.goal.DayRecordProgress
import com.ahmedtaha.hydrate.goal.isGoalReached
import java.time.LocalDate
import kotlin.math.roundToInt

/** Hydration Day with the highest goal-completion ratio among days with `progressMl > 0` and `goalMl > 0`. */
data class BestDay(val day: LocalDate, val progressMl: Int, val goalMl: Int) {
  val percent: Int
    get() = if (goalMl > 0) (progressMl * 100.0 / goalMl).roundToInt() else 0
}

/** History statistics displayed at the top of History (DESIGN.md §4.4). */
data class HistoryStats(
  val streak: Int,
  val sevenDayAverageMl: Int?,
  val bestDay: BestDay?,
)

/** Pure history statistics derived from per-day [DayRecordProgress] rows (no Android imports). */
object StreakCalculator {
  private const val AVERAGE_WINDOW_DAYS = 7L

  /**
   * Consecutive Hydration Days reaching their own goal snapshot; an in-progress [today] adds 1 if
   * reached and never breaks the Streak otherwise.
   */
  fun streak(today: LocalDate, days: List<DayRecordProgress>): Int =
    streak(today.toEpochDay(), days.associateBy { it.hydrationDay })

  private fun streak(todayEpoch: Long, byDay: Map<Long, DayRecordProgress>): Int {
    val todayReached = byDay[todayEpoch]?.let { isGoalReached(it.progressMl, it.goalMl) } == true
    var count = if (todayReached) 1 else 0
    var cursor = todayEpoch - 1
    while (true) {
      val record = byDay[cursor] ?: break
      if (!isGoalReached(record.progressMl, record.goalMl)) break
      count++
      cursor--
    }
    return count
  }

  /**
   * Computes Streak, 7-day completed average, and best day from [days] relative to [today].
   *
   * Best day compares each Hydration Day's `progressMl / goalMl` ratio against its own Day Record
   * goal (ignoring days with `progressMl <= 0` or `goalMl <= 0`), breaking ties in favor of the
   * most recent day.
   */
  fun stats(today: LocalDate, days: List<DayRecordProgress>): HistoryStats {
    val todayEpoch = today.toEpochDay()
    val yesterdayEpoch = todayEpoch - 1
    val byDay = days.associateBy { it.hydrationDay }

    val earliestCompleted = days.asSequence().map { it.hydrationDay }.filter { it <= yesterdayEpoch }.minOrNull()
    val sevenDayAverageMl =
      earliestCompleted?.let { earliest ->
        val start = maxOf(earliest, todayEpoch - AVERAGE_WINDOW_DAYS)
        val count = (yesterdayEpoch - start + 1).toInt()
        var sum = 0L
        for (day in start..yesterdayEpoch) {
          sum += byDay[day]?.progressMl ?: 0
        }
        (sum.toDouble() / count).roundToInt()
      }

    val bestDay =
      days
        .asSequence()
        .filter { it.hydrationDay <= todayEpoch && it.progressMl > 0 && it.goalMl > 0 }
        .maxWithOrNull { a, b ->
          val ratioCmp = (a.progressMl.toLong() * b.goalMl).compareTo(b.progressMl.toLong() * a.goalMl)
          if (ratioCmp != 0) ratioCmp else a.hydrationDay.compareTo(b.hydrationDay)
        }
        ?.let { BestDay(LocalDate.ofEpochDay(it.hydrationDay), it.progressMl, it.goalMl) }

    return HistoryStats(
      streak = streak(todayEpoch, byDay),
      sevenDayAverageMl = sevenDayAverageMl,
      bestDay = bestDay,
    )
  }
}
