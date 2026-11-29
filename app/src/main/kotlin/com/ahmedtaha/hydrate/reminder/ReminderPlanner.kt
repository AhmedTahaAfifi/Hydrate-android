package com.ahmedtaha.hydrate.reminder

import com.ahmedtaha.hydrate.goal.isGoalReached
import com.ahmedtaha.hydrate.intake.HydrationDayResolver
import com.ahmedtaha.hydrate.settings.ReminderMode
import com.ahmedtaha.hydrate.settings.Settings
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** DESIGN.md §2.2. Pure: the caller loads the current Hydration Day's Day Record goal and Progress and passes them in. */
object ReminderPlanner {
  private val MIN_GAP = Duration.ofMinutes(30)
  private val MAX_GAP = Duration.ofMinutes(120)
  private val FIRST_AFTER_WAKE = Duration.ofMinutes(30)
  private val SNOOZE = Duration.ofMinutes(15)

  /**
   * Next Reminder after [now], or null when none is due before sleep time (Goal Reached, or the
   * next one would land at/after sleep). Outside the Awake Window it plans the next Hydration Day's first
   * Reminder at wake + 30 min, whatever the current Hydration Day's Progress. A sleep time at or before wake time means
   * the window runs past midnight.
   */
  fun nextReminderAt(now: Instant, zone: ZoneId, progressMl: Int, goalMl: Int, settings: Settings): Instant? {
    val hydrationDay = HydrationDayResolver.resolve(now, zone, settings.wakeTime)
    val sleepAt = sleepAt(hydrationDay, zone, settings)
    if (now >= sleepAt) return firstReminderOfNextHydrationDay(now, zone, settings)
    if (isGoalReached(progressMl, goalMl)) return null

    if (settings.reminderMode == ReminderMode.INTERVAL) {
      // Grid anchored at the current Hydration Day's wake time: wake + k·N, first slot strictly after now.
      val wakeAt = hydrationDay.atTime(settings.wakeTime).atZone(zone).toInstant()
      val step = Duration.ofMinutes(settings.intervalMinutes.coerceAtLeast(1).toLong())
      val k = Duration.between(wakeAt, now).toMillis() / step.toMillis() + 1 // Duration÷Duration is API 31
      return (wakeAt + step.multipliedBy(k)).takeIf { it < sleepAt }
    }

    val sip = settings.quickAmountsMl.first().coerceAtLeast(1)
    val sips = (goalMl - progressMl + sip - 1) / sip
    val gap = Duration.between(now, sleepAt).dividedBy(sips.toLong()).coerceIn(MIN_GAP, MAX_GAP)
    return (now + gap).takeIf { it < sleepAt }
  }

  /** Snooze: now + 15 min, or the next Hydration Day's first Reminder when that would land at/after sleep time. */
  fun snoozeUntil(now: Instant, zone: ZoneId, settings: Settings): Instant =
    (now + SNOOZE).takeIf { isInsideAwakeWindow(it, zone, settings) } ?: firstReminderOfNextHydrationDay(now, zone, settings)

  /** Next Hydration Day's wake time + 30 min; the scheduler's fallback so the daily chain never breaks. */
  fun firstReminderOfNextHydrationDay(now: Instant, zone: ZoneId, settings: Settings): Instant =
    HydrationDayResolver.resolve(now, zone, settings.wakeTime).plusDays(1).atTime(settings.wakeTime).atZone(zone).toInstant() +
      FIRST_AFTER_WAKE

  /** True between the current Hydration Day's wake time (inclusive) and sleep time (exclusive). */
  fun isInsideAwakeWindow(now: Instant, zone: ZoneId, settings: Settings): Boolean =
    now < sleepAt(HydrationDayResolver.resolve(now, zone, settings.wakeTime), zone, settings)

  private fun sleepAt(hydrationDay: LocalDate, zone: ZoneId, settings: Settings): Instant {
    val sleepDate = if (settings.sleepTime > settings.wakeTime) hydrationDay else hydrationDay.plusDays(1)
    return sleepDate.atTime(settings.sleepTime).atZone(zone).toInstant()
  }
}
