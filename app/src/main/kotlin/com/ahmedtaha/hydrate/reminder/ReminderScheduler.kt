package com.ahmedtaha.hydrate.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.ahmedtaha.hydrate.goal.DayRecordDao
import com.ahmedtaha.hydrate.goal.isGoalReached
import com.ahmedtaha.hydrate.intake.IntakeDao
import com.ahmedtaha.hydrate.intake.IntakeRepository
import com.ahmedtaha.hydrate.settings.Settings
import com.ahmedtaha.hydrate.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Owns the single pending Reminder alarm (ADR-0004): inexact, idle-allowed, fixed request code, so
 * every [reschedule] replaces the previous one.
 */
@Singleton
class ReminderScheduler
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val repo: IntakeRepository,
  private val intakeDao: IntakeDao,
  private val dayRecordDao: DayRecordDao,
  private val settings: SettingsRepository,
  private val clock: Clock,
) {
  private val alarmManager = context.getSystemService(AlarmManager::class.java)

  // The armed instant survives process death so app start can keep it (not settings: writing there re-triggers followSettings).
  private val prefs = context.getSharedPreferences("reminder_scheduler", Context.MODE_PRIVATE)

  // ponytail: in memory only; app start reschedules, which repopulates it after process death.
  private val next = MutableStateFlow<Instant?>(null)

  /** The instant handed to AlarmManager, or null when no Reminder is pending. */
  val nextReminderAt: StateFlow<Instant?> = next.asStateFlow()

  /**
   * Recomputes the next Reminder from the current Hydration Day's Day Record and Progress. Nothing left
   * in the Hydration Day (Goal Reached, or past the last slot) arms the next Hydration Day's first Reminder;
   * only Reminders off cancels.
   */
  suspend fun reschedule() {
    val s = settings.current()
    // Nothing is armed until onboarding finishes, so no Reminder interrupts it and no Day Record
    // snapshots the default goal; every caller (settings, Intakes, goal edits, alarms) comes here.
    val at =
      if (s.onboarded && s.remindersEnabled) plan(s) ?: ReminderPlanner.firstReminderOfNextHydrationDay(clock.instant(), clock.zone, s) else null
    arm(at)
  }

  /** Arms the snoozed Reminder (now + 15 min, bounded by sleep time), or reschedules when off or Goal Reached. */
  suspend fun snooze() {
    val s = settings.current()
    if (s.onboarded && s.remindersEnabled) {
      val current = currentProgress()
      if (!isGoalReached(current.progressMl, current.goalMl)) {
        arm(ReminderPlanner.snoozeUntil(clock.instant(), clock.zone, s))
        return
      }
    }
    reschedule()
  }

  /** AlarmReceiver body: re-checks the Awake Window and Goal Reached before posting, then plans the next. */
  suspend fun onAlarm() {
    val s = settings.current()
    val now = clock.instant()
    if (s.remindersEnabled && ReminderPlanner.isInsideAwakeWindow(now, clock.zone, s)) {
      val current = currentProgress()
      if (!isGoalReached(current.progressMl, current.goalMl)) {
        postReminder(context, current.goalMl - current.progressMl, s.quickAmountsMl.first(), s.unit, now)
      }
    }
    reschedule()
  }

  /** Posts the quiet Goal reached confirmation without touching the Reminder notification. */
  fun onGoalReached() {
    postGoalReached(context)
  }

  private fun arm(at: Instant?) {
    if (at == null) {
      alarmManager.cancel(alarmIntent())
    } else {
      alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), alarmIntent())
    }
    prefs.edit().apply { if (at == null) remove(KEY_NEXT_AT) else putLong(KEY_NEXT_AT, at.toEpochMilli()) }.apply()
    next.value = at
  }

  /**
   * App start and every settings change; suspends while collecting, so run it in a lifecycle scope.
   * The first emission is app start: it keeps a still-future Reminder (re-arming it, in case a force-stop
   * dropped the alarm) instead of restarting the Paced gap from now on every open.
   */
  suspend fun followSettings() {
    var appStart = true
    settings.settings.distinctUntilChanged().collect {
      val pending = prefs.getLong(KEY_NEXT_AT, 0L).takeIf { it > 0 }?.let(Instant::ofEpochMilli)
      if (appStart && it.onboarded && it.remindersEnabled && pending != null && pending > clock.instant()) arm(pending)
      else reschedule()
      appStart = false
    }
  }

  private suspend fun plan(s: Settings): Instant? {
    val current = currentProgress()
    if (!isGoalReached(current.progressMl, current.goalMl)) cancelGoalReachedNotification(context)
    return ReminderPlanner.nextReminderAt(clock.instant(), clock.zone, current.progressMl, current.goalMl, s)
  }

  private data class HydrationProgress(val goalMl: Int, val progressMl: Int)

  /** Goal source rule (DESIGN.md §2.1): current Hydration Day's Day Record, created if this is the Hydration Day's first need. */
  private suspend fun currentProgress(): HydrationProgress {
    val hydrationDay = repo.currentHydrationDay()
    repo.ensureDayRecord(hydrationDay)
    val goalMl = checkNotNull(dayRecordDao.get(hydrationDay.toEpochDay())) { "missing DayRecord for $hydrationDay" }.goalMl
    return HydrationProgress(goalMl = goalMl, progressMl = intakeDao.progress(hydrationDay.toEpochDay()))
  }

  private fun alarmIntent(): PendingIntent =
    PendingIntent.getBroadcast(
      context,
      REQUEST_CODE,
      Intent(context, AlarmReceiver::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

  private companion object {
    const val REQUEST_CODE = 1
    const val KEY_NEXT_AT = "next_at_epoch_ms"
  }
}
