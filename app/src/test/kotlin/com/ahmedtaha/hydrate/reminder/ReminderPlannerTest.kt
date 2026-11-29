package com.ahmedtaha.hydrate.reminder

import com.ahmedtaha.hydrate.settings.ReminderMode
import com.ahmedtaha.hydrate.settings.Settings
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderPlannerTest {
  private val zone = ZoneId.of("Asia/Dubai")
  private val paced = Settings() // 07:00–23:00, Paced, first Quick Amount 250 ml

  @Test
  fun paced_spreadsRemainingGoalOverRestOfDay() {
    // 11 h to sleep, 2500 ml left = 10 sips of 250 → 66 min gap.
    val next = plan("2026-11-28T12:00", progress = 0, goal = 2500)
    assertEquals(at("2026-11-28T13:06"), next)
  }

  @Test
  fun paced_gapClampedTo120Minutes() {
    // 15 h to sleep, one sip left → 900 min, clamped.
    assertEquals(at("2026-11-28T10:00"), plan("2026-11-28T08:00", progress = 2250, goal = 2500))
  }

  @Test
  fun paced_gapClampedTo30Minutes() {
    // 2 h to sleep, 10 sips left → 12 min, clamped.
    assertEquals(at("2026-11-28T21:30"), plan("2026-11-28T21:00", progress = 0, goal = 2500))
  }

  @Test
  fun goalReached_returnsNull() {
    assertNull(plan("2026-11-28T12:00", progress = 2500, goal = 2500))
  }

  @Test
  fun nextWouldBePastSleep_returnsNull() {
    // 30 min minimum gap lands at 23:15, after the 23:00 sleep time.
    assertNull(plan("2026-11-28T22:45", progress = 0, goal = 2500))
  }

  @Test
  fun afterSleep_firstReminderIsNextWakePlus30() {
    assertEquals(at("2026-11-29T07:30"), plan("2026-11-28T23:30", progress = 0, goal = 2500))
  }

  @Test
  fun beforeWake_firstReminderIsWakePlus30SameMorning() {
    assertEquals(at("2026-11-29T07:30"), plan("2026-11-29T05:00", progress = 0, goal = 2500))
  }

  @Test
  fun outsideWindow_goalReachedYesterday_stillPlansMorning() {
    assertEquals(at("2026-11-29T07:30"), plan("2026-11-28T23:30", progress = 2500, goal = 2500))
  }

  @Test
  fun sleepAfterMidnight_windowRunsPastMidnight() {
    // Sleep 01:00: at 23:30 there are 90 min left, 2 sips → 45 min.
    val lateSleeper = paced.copy(sleepTime = LocalTime.of(1, 0))
    assertEquals(at("2026-11-29T00:15"), plan("2026-11-28T23:30", progress = 2000, goal = 2500, settings = lateSleeper))
  }

  @Test
  fun sleepAfterMidnight_afterMidnightBeforeSleep_isInsideWindow() {
    val lateSleeper = paced.copy(sleepTime = LocalTime.of(1, 0))
    // 00:20 → 40 min left, 2 sips → 20 min, clamped up to 30 → 00:50.
    assertEquals(at("2026-11-29T00:50"), plan("2026-11-29T00:20", progress = 2000, goal = 2500, settings = lateSleeper))
  }

  @Test
  fun interval_nextMultipleOfNAfterWake() {
    assertEquals(at("2026-11-28T13:00"), plan("2026-11-28T12:10", progress = 0, goal = 2500, settings = interval(60)))
  }

  @Test
  fun interval_exactlyOnMultiple_isStrictlyAfterNow() {
    assertEquals(at("2026-11-28T13:00"), plan("2026-11-28T12:00", progress = 0, goal = 2500, settings = interval(60)))
  }

  @Test
  fun interval_anchoredAtWakeTime() {
    // 45-min grid from 07:00: 07:45, 08:30, …
    assertEquals(at("2026-11-28T08:30"), plan("2026-11-28T08:00", progress = 0, goal = 2500, settings = interval(45)))
  }

  @Test
  fun interval_ignoresProgress() {
    assertEquals(at("2026-11-28T13:00"), plan("2026-11-28T12:10", progress = 2250, goal = 2500, settings = interval(60)))
  }

  @Test
  fun interval_lastSlotAtSleep_returnsNull() {
    assertNull(plan("2026-11-28T22:30", progress = 0, goal = 2500, settings = interval(60)))
  }

  @Test
  fun interval_goalReached_returnsNull() {
    assertNull(plan("2026-11-28T12:10", progress = 2500, goal = 2500, settings = interval(60)))
  }

  private fun interval(minutes: Int) = paced.copy(reminderMode = ReminderMode.INTERVAL, intervalMinutes = minutes)

  @Test
  fun snooze_isFifteenMinutesLater() {
    assertEquals(at("2026-11-28T12:15"), ReminderPlanner.snoozeUntil(at("2026-11-28T12:00"), zone, paced))
  }

  @Test
  fun snooze_pastSleep_isNextMorningsFirstReminder() {
    // 22:50 + 15 min = 23:05, after the 23:00 sleep time.
    assertEquals(at("2026-11-29T07:30"), ReminderPlanner.snoozeUntil(at("2026-11-28T22:50"), zone, paced))
  }

  private fun plan(now: String, progress: Int, goal: Int, settings: Settings = paced): Instant? =
    ReminderPlanner.nextReminderAt(at(now), zone, progress, goal, settings)

  private fun at(local: String): Instant = LocalDateTime.parse(local).atZone(zone).toInstant()
}
