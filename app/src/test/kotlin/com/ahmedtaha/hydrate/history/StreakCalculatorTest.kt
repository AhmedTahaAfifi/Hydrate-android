package com.ahmedtaha.hydrate.history

import com.ahmedtaha.hydrate.goal.DayRecordProgress
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreakCalculatorTest {
  private val today = LocalDate.of(2026, 11, 29)

  @Test
  fun streak_emptyList_returnsZero() {
    assertEquals(0, StreakCalculator.streak(today, emptyList()))
  }

  @Test
  fun streak_todayUnreached_doesNotBreak() {
    val days =
      listOf(
        record(today.minusDays(2), goalMl = 2500, progressMl = 2500),
        record(today.minusDays(1), goalMl = 2500, progressMl = 2600),
        record(today, goalMl = 2500, progressMl = 500),
      )

    assertEquals(2, StreakCalculator.streak(today, days))
  }

  @Test
  fun streak_todayMissing_doesNotBreak() {
    val days =
      listOf(
        record(today.minusDays(2), goalMl = 2500, progressMl = 2500),
        record(today.minusDays(1), goalMl = 2500, progressMl = 2500),
      )

    assertEquals(2, StreakCalculator.streak(today, days))
  }

  @Test
  fun streak_todayReached_addsOne() {
    val days =
      listOf(
        record(today.minusDays(2), goalMl = 2500, progressMl = 2500),
        record(today.minusDays(1), goalMl = 2500, progressMl = 2500),
        record(today, goalMl = 2500, progressMl = 2500),
      )

    assertEquals(3, StreakCalculator.streak(today, days))
  }

  @Test
  fun streak_missingDayBeforeYesterday_breaks() {
    val days =
      listOf(
        record(today.minusDays(3), goalMl = 2500, progressMl = 2500),
        // today.minusDays(2) has no Day Record
        record(today.minusDays(1), goalMl = 2500, progressMl = 2500),
        record(today, goalMl = 2500, progressMl = 2500),
      )

    assertEquals(2, StreakCalculator.streak(today, days))
  }

  @Test
  fun streak_honoursEachDaysGoalSnapshot() {
    val days =
      listOf(
        record(today.minusDays(3), goalMl = 2500, progressMl = 2000), // unreached under 2500
        record(today.minusDays(2), goalMl = 1500, progressMl = 1500), // reached under its 1500 snapshot
        record(today.minusDays(1), goalMl = 2500, progressMl = 2500), // reached under its 2500 snapshot
      )

    assertEquals(2, StreakCalculator.streak(today, days))
  }

  @Test
  fun stats_onlyTodayPresent_hasNullAverage() {
    val days = listOf(record(today, goalMl = 2500, progressMl = 1200))

    val stats = StreakCalculator.stats(today, days)

    assertEquals(0, stats.streak)
    assertNull(stats.sevenDayAverageMl)
    assertEquals(BestDay(today, progressMl = 1200, goalMl = 2500), stats.bestDay)
  }

  @Test
  fun stats_averageExcludesTodayAndPreStartDays_dividesByActiveDaysOnly() {
    // Earliest Day Record is 3 days ago: days before today-3 must not drag the average down
    // (divides by 3, not 7), and today (5000 ml) is excluded.
    val days =
      listOf(
        record(today.minusDays(3), goalMl = 2500, progressMl = 2100),
        record(today.minusDays(2), goalMl = 2500, progressMl = 1800),
        record(today.minusDays(1), goalMl = 2500, progressMl = 2100),
        record(today, goalMl = 2500, progressMl = 5000),
      )

    val stats = StreakCalculator.stats(today, days)

    assertEquals(2000, stats.sevenDayAverageMl) // (2100 + 1800 + 2100) / 3 = 2000 (not 6000 / 7 = 857)
  }

  @Test
  fun stats_averageCountsMissingDayInsideSpanAsZero() {
    val days =
      listOf(
        record(today.minusDays(3), goalMl = 2500, progressMl = 2000),
        // today.minusDays(2) is missing -> counts as 0 ml
        record(today.minusDays(1), goalMl = 2500, progressMl = 1000),
      )

    val stats = StreakCalculator.stats(today, days)

    assertEquals(1000, stats.sevenDayAverageMl) // (2000 + 0 + 1000) / 3 = 1000
  }

  @Test
  fun stats_averageCapsAtSevenDaysAndRoundsToNearestMl() {
    // 10 days ago is outside the 7-day window ending yesterday [today-7 .. today-1].
    val days =
      listOf(
        record(today.minusDays(10), goalMl = 2500, progressMl = 4000),
        record(today.minusDays(7), goalMl = 2500, progressMl = 1000),
        record(today.minusDays(6), goalMl = 2500, progressMl = 1000),
        record(today.minusDays(5), goalMl = 2500, progressMl = 1000),
        record(today.minusDays(4), goalMl = 2500, progressMl = 1000),
        record(today.minusDays(3), goalMl = 2500, progressMl = 1000),
        record(today.minusDays(2), goalMl = 2500, progressMl = 1000),
        record(today.minusDays(1), goalMl = 2500, progressMl = 1004),
      )

    val stats = StreakCalculator.stats(today, days)

    // (6 * 1000 + 1004) / 7 = 7004 / 7 = 1000.57 -> 1001
    assertEquals(1001, stats.sevenDayAverageMl)
  }

  @Test
  fun stats_bestDayAllZeroOrNone_isNull() {
    val empty = StreakCalculator.stats(today, emptyList())
    assertNull(empty.bestDay)
    assertNull(empty.sevenDayAverageMl)

    val zeroDay = StreakCalculator.stats(today, listOf(record(today.minusDays(1), goalMl = 2500, progressMl = 0)))
    assertEquals(0, zeroDay.sevenDayAverageMl)
    assertNull(zeroDay.bestDay)
  }

  @Test
  fun stats_bestDayRanksByGoalRatio_lowerMlWinsWhenGoalIsLower() {
    val lowerGoalDay = today.minusDays(2)
    val higherMlDay = today.minusDays(1)
    val days =
      listOf(
        record(lowerGoalDay, goalMl = 1500, progressMl = 2000), // 133%
        record(higherMlDay, goalMl = 2500, progressMl = 2400), // 96%
      )

    val stats = StreakCalculator.stats(today, days)

    assertEquals(BestDay(lowerGoalDay, progressMl = 2000, goalMl = 1500), stats.bestDay)
    assertEquals(133, stats.bestDay?.percent)
  }

  @Test
  fun stats_bestDaySkipsNonPositiveGoal() {
    val validDay = today.minusDays(1)
    val days =
      listOf(
        record(today.minusDays(2), goalMl = 0, progressMl = 3000),
        record(validDay, goalMl = 2000, progressMl = 1500),
      )

    val stats = StreakCalculator.stats(today, days)

    assertEquals(BestDay(validDay, progressMl = 1500, goalMl = 2000), stats.bestDay)
  }

  @Test
  fun stats_bestDayRatioTie_picksMostRecent() {
    val earlier = today.minusDays(5)
    val recent = today.minusDays(2)
    val days =
      listOf(
        record(earlier, goalMl = 2000, progressMl = 2400), // 120%
        record(today.minusDays(3), goalMl = 2500, progressMl = 2000), // 80%
        record(recent, goalMl = 2500, progressMl = 3000), // 120%
      )

    val stats = StreakCalculator.stats(today, days)

    assertEquals(BestDay(recent, progressMl = 3000, goalMl = 2500), stats.bestDay)
  }

  private fun record(day: LocalDate, goalMl: Int, progressMl: Int) =
    DayRecordProgress(day.toEpochDay(), goalMl, progressMl)
}
