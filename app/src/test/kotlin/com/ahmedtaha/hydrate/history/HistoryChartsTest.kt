package com.ahmedtaha.hydrate.history

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryChartsTest {
  @Test
  fun heatIntensity_isShareOfOwnGoal() {
    assertEquals(0.5f, heatIntensity(progressMl = 1250, goalMl = 2500), 0.0001f)
  }

  @Test
  fun heatIntensity_cappedAtOne() {
    assertEquals(1f, heatIntensity(progressMl = 3000, goalMl = 2500), 0f)
  }

  @Test
  fun heatIntensity_noGoal_isZero() {
    assertEquals(0f, heatIntensity(progressMl = 500, goalMl = 0), 0f)
  }

  @Test
  fun monthCells_padsBeforeFirstDayOfWeek() {
    // November 2026 starts on a Sunday: Monday-first weeks need 6 leading blanks.
    val cells = monthCells(YearMonth.of(2026, 11), DayOfWeek.MONDAY)

    assertEquals(List(6) { null }, cells.take(6))
    assertEquals(LocalDate.of(2026, 11, 1), cells[6])
    assertEquals(LocalDate.of(2026, 11, 30), cells.last())
    assertEquals(36, cells.size)
  }

  @Test
  fun monthCells_noPaddingWhenMonthStartsOnFirstDayOfWeek() {
    val cells = monthCells(YearMonth.of(2026, 11), DayOfWeek.SUNDAY)

    assertEquals(LocalDate.of(2026, 11, 1), cells.first())
    assertEquals(30, cells.size)
  }
}
