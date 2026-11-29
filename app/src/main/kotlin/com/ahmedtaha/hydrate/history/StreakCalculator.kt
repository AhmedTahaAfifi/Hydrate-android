package com.ahmedtaha.hydrate.history

import com.ahmedtaha.hydrate.goal.DayRecordProgress
import com.ahmedtaha.hydrate.goal.isGoalReached
import java.time.LocalDate
import kotlin.math.roundToInt

/** Hydration Day with the highest goal-completion ratio among Hydration Days with `progressMl > 0` and `goalMl > 0`. */
data class BestDay(val hydrationDay: LocalDate, val progressMl: Int, val goalMl: Int) {
  val percent: Int
    get() = percentOfGoal(progressMl, goalMl)
}

/** History statistics displayed at the top of History (DESIGN.md §4.4). */
data class HistoryStats(
  val streak: Int,
  val sevenDayAverageMl: Int?,
  val bestDay: BestDay?,
)

/** Pure history statistics derived from per-Hydration Day [DayRecordProgress] rows (no Android imports). */
object StreakCalculator {
  private const val AVERAGE_WINDOW_DAYS = 7L

  /**
   * Consecutive Hydration Days reaching their own goal snapshot; an in-progress [currentHydrationDay] adds 1 if
   * reached and never breaks the Streak otherwise.
   */
  fun streak(currentHydrationDay: LocalDate, days: List<DayRecordProgress>): Int =
    streak(currentHydrationDay.toEpochDay(), days.associateBy { it.hydrationDay })

  private fun streak(currentHydrationDayEpoch: Long, byHydrationDay: Map<Long, DayRecordProgress>): Int {
    val currentReached = byHydrationDay[currentHydrationDayEpoch]?.let { isGoalReached(it.progressMl, it.goalMl) } == true
    var count = if (currentReached) 1 else 0
    var cursor = currentHydrationDayEpoch - 1
    while (true) {
      val record = byHydrationDay[cursor] ?: break
      if (!isGoalReached(record.progressMl, record.goalMl)) break
      count++
      cursor--
    }
    return count
  }

  /**
   * Computes Streak, 7-day completed average, and best day from [days] relative to [currentHydrationDay].
   *
   * Best day compares each Hydration Day's `progressMl / goalMl` ratio against its own Day Record
   * goal (ignoring Hydration Days with `progressMl <= 0` or `goalMl <= 0`), breaking ties in favor of the
   * most recent Hydration Day.
   */
  fun stats(currentHydrationDay: LocalDate, days: List<DayRecordProgress>): HistoryStats {
    val currentHydrationDayEpoch = currentHydrationDay.toEpochDay()
    val previousHydrationDayEpoch = currentHydrationDayEpoch - 1
    val byHydrationDay = days.associateBy { it.hydrationDay }

    val earliestCompleted = days.asSequence().map { it.hydrationDay }.filter { it <= previousHydrationDayEpoch }.minOrNull()
    val sevenDayAverageMl =
      earliestCompleted?.let { earliest ->
        val start = maxOf(earliest, currentHydrationDayEpoch - AVERAGE_WINDOW_DAYS)
        val count = (previousHydrationDayEpoch - start + 1).toInt()
        var sum = 0L
        for (hydrationDay in start..previousHydrationDayEpoch) {
          sum += byHydrationDay[hydrationDay]?.progressMl ?: 0
        }
        (sum.toDouble() / count).roundToInt()
      }

    val bestDay =
      days
        .asSequence()
        .filter { it.hydrationDay <= currentHydrationDayEpoch && it.progressMl > 0 && it.goalMl > 0 }
        .maxWithOrNull { a, b ->
          val ratioCmp = (a.progressMl.toLong() * b.goalMl).compareTo(b.progressMl.toLong() * a.goalMl)
          if (ratioCmp != 0) ratioCmp else a.hydrationDay.compareTo(b.hydrationDay)
        }
        ?.let { BestDay(LocalDate.ofEpochDay(it.hydrationDay), it.progressMl, it.goalMl) }

    return HistoryStats(
      streak = streak(currentHydrationDayEpoch, byHydrationDay),
      sevenDayAverageMl = sevenDayAverageMl,
      bestDay = bestDay,
    )
  }
}
