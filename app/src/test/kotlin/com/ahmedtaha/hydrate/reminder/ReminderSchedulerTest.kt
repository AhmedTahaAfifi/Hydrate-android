package com.ahmedtaha.hydrate.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.ahmedtaha.hydrate.core.db.HydrateDatabase
import com.ahmedtaha.hydrate.intake.IntakeRepository
import com.ahmedtaha.hydrate.intake.IntakeSource
import com.ahmedtaha.hydrate.intake.RecordIntake
import com.ahmedtaha.hydrate.settings.ReminderMode
import com.ahmedtaha.hydrate.settings.SettingsRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReminderSchedulerTest {
  @get:Rule val tmp = TemporaryFolder()

  private val dubai = ZoneId.of("Asia/Dubai")
  private var now = at("2026-11-28T12:00")
  private val clock =
    object : Clock() {
      override fun getZone(): ZoneId = dubai

      override fun withZone(z: ZoneId): Clock = fixed(now, z)

      override fun instant(): Instant = now
    }

  private val context: Context = ApplicationProvider.getApplicationContext()
  private val alarms: ShadowAlarmManager by lazy { shadowOf(context.getSystemService(AlarmManager::class.java)) }
  private val notifications by lazy { shadowOf(context.getSystemService(NotificationManager::class.java)) }

  private lateinit var db: HydrateDatabase
  private lateinit var dataStoreScope: CoroutineScope
  private lateinit var settings: SettingsRepository
  private lateinit var repo: IntakeRepository
  private lateinit var scheduler: ReminderScheduler
  private lateinit var recordIntake: RecordIntake

  @Before
  fun setUp() {
    shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    db = Room.inMemoryDatabaseBuilder(context, HydrateDatabase::class.java).allowMainThreadQueries().build()
    dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    val dataStore: DataStore<Preferences> =
      PreferenceDataStoreFactory.create(scope = dataStoreScope) { tmp.newFile("settings.preferences_pb") }
    settings = SettingsRepository(dataStore)
    repo = IntakeRepository(db.intakeDao(), db.dayRecordDao(), settings, clock)
    scheduler = ReminderScheduler(context, repo, db.intakeDao(), db.dayRecordDao(), settings, clock)
    recordIntake = RecordIntake(db, repo, db.intakeDao(), db.dayRecordDao(), scheduler, clock)
    runBlocking { settings.setOnboarded(true) } // reminders are armed only after onboarding
  }

  @After
  fun tearDown() {
    db.close()
    dataStoreScope.cancel()
  }

  @Test
  fun reschedule_beforeOnboarding_armsNothing() = runTest {
    settings.setOnboarded(false)

    scheduler.reschedule()

    assertTrue(alarms.scheduledAlarms.isEmpty())
    assertEquals(null, scheduler.nextReminderAt.value)
    assertEquals(null, db.dayRecordDao().get(LocalDate.of(2026, 11, 28).toEpochDay()))
  }

  @Test
  fun followSettings_waitsForOnboarding() = runTest {
    settings.setOnboarded(false)
    val follower = backgroundScope.launch(Dispatchers.Default) { scheduler.followSettings() }
    try {
      // Before onboarding nothing is armed and no Day Record is snapshotted from defaults.
      withContext(Dispatchers.Default) { delay(500) }
      assertTrue(alarms.scheduledAlarms.isEmpty())
      assertEquals(null, db.dayRecordDao().get(LocalDate.of(2026, 11, 28).toEpochDay()))

      settings.setOnboarded(true)
      withContext(Dispatchers.Default) { withTimeout(5_000) { while (scheduler.nextReminderAt.value == null) delay(20) } }
      assertEquals(1, alarms.scheduledAlarms.size)
    } finally {
      follower.cancel()
    }
  }

  @Test
  fun reschedule_setsOneIdleAllowedAlarmAtPlannedTime() = runTest {
    scheduler.reschedule()

    // Default 2500 ml goal, 250 ml sips, 11 h to 23:00 → 66 min.
    val alarm = alarms.scheduledAlarms.single()
    assertEquals(at("2026-11-28T13:06").toEpochMilli(), alarm.triggerAtMs)
    assertTrue(alarm.isAllowWhileIdle)
    assertEquals(at("2026-11-28T13:06"), scheduler.nextReminderAt.value)
  }

  @Test
  fun intake_pushesNextAlarmLater() = runTest {
    scheduler.reschedule()
    val before = alarms.scheduledAlarms.single().triggerAtMs

    recordIntake(250, IntakeSource.APP)

    assertTrue(alarms.scheduledAlarms.single().triggerAtMs > before)
  }

  @Test
  fun goalReached_armsTomorrowsFirstReminder() = runTest {
    settings.setDailyGoalMl(1000)
    scheduler.reschedule()

    recordIntake(1000, IntakeSource.APP)

    assertEquals(at("2026-11-29T07:30").toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
    assertEquals(at("2026-11-29T07:30"), scheduler.nextReminderAt.value)
  }

  @Test
  fun lastSlotPassed_armsTomorrowsFirstReminder() = runTest {
    now = at("2026-11-28T22:45") // 30-min floor lands past 23:00 sleep

    scheduler.reschedule()

    assertEquals(at("2026-11-29T07:30").toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
  }

  @Test
  fun undoGoalCrossingIntake_rearmsAlarm() = runTest {
    settings.setDailyGoalMl(1000)
    val crossing = recordIntake(1000, IntakeSource.APP)

    repo.delete(crossing.intakeId)
    scheduler.reschedule()

    assertEquals(1, alarms.scheduledAlarms.size)
  }

  @Test
  fun manyTriggers_neverMoreThanOnePendingAlarm() = runTest {
    repeat(3) {
      scheduler.reschedule()
      recordIntake(250, IntakeSource.APP)
      now = now.plusSeconds(600)
    }
    scheduler.onAlarm()

    assertEquals(1, alarms.scheduledAlarms.size)
  }

  @Test
  fun intervalMode_intakeDoesNotMoveAlarm() = runTest {
    settings.setReminderMode(ReminderMode.INTERVAL)
    now = at("2026-11-28T12:10")
    scheduler.reschedule()

    recordIntake(250, IntakeSource.APP)

    assertEquals(at("2026-11-28T13:00").toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
  }

  @Test
  fun remindersOff_cancelsAlarm() = runTest {
    scheduler.reschedule()

    settings.setRemindersEnabled(false)
    scheduler.reschedule()

    assertTrue(alarms.scheduledAlarms.isEmpty())
    assertNull(scheduler.nextReminderAt.value)
  }

  @Test
  fun morningReminder_firesBeforeAnyIntake() = runTest {
    // Goal Reached in the evening; no app open afterwards. The chain alone reaches tomorrow.
    settings.setDailyGoalMl(1000)
    recordIntake(1000, IntakeSource.APP)
    assertEquals(at("2026-11-29T07:30").toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)

    now = at("2026-11-29T07:30")
    scheduler.onAlarm()

    assertEquals(1, notifications.allNotifications.size)
    // New Hydration Day, no Intake: 930 min / 4 Quick Amounts → clamped to 120 min.
    assertEquals(at("2026-11-29T09:30").toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
  }

  @Test
  fun onAlarm_outsideAwakeWindow_postsNothing() = runTest {
    now = at("2026-11-28T23:30")

    scheduler.onAlarm()

    assertTrue(notifications.allNotifications.isEmpty())
    assertEquals(at("2026-11-29T07:30").toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
  }

  @Test
  fun onAlarm_goalReached_postsNothing() = runTest {
    settings.setDailyGoalMl(1000)
    recordIntake(1000, IntakeSource.APP)
    context.getSystemService(NotificationManager::class.java).cancel(2) // dismiss setup's Goal reached notification (id 2) before testing onAlarm()

    scheduler.onAlarm()

    assertTrue(notifications.allNotifications.isEmpty())
    assertEquals(at("2026-11-29T07:30").toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
  }

  @Test
  fun goalReachedChannel_createdAtLowImportance() {
    val nm = context.getSystemService(NotificationManager::class.java)
    val channel = nm.getNotificationChannel("goal_reached")!!
    assertEquals(NotificationManager.IMPORTANCE_LOW, channel.importance)
    assertEquals("Goal reached", channel.name.toString())
  }

  @Test
  fun goalReached_doesNotClobberReminderNotification() = runTest {
    settings.setDailyGoalMl(1000)
    scheduler.onAlarm() // id 1

    recordIntake(1000, IntakeSource.APP) // id 2

    assertEquals(2, notifications.allNotifications.size)
    val reminder = notifications.getNotification(1)
    val goalReached = notifications.getNotification(2)
    assertEquals("reminders", reminder.channelId)
    assertEquals("goal_reached", goalReached.channelId)
    assertEquals("Goal reached", goalReached.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
  }

  @Test
  fun undoGoalCrossingIntake_cancelsGoalReachedNotification() = runTest {
    settings.setDailyGoalMl(1000)
    val crossing = recordIntake(1000, IntakeSource.APP)
    assertEquals(1, notifications.allNotifications.count { it.channelId == "goal_reached" })

    repo.delete(crossing.intakeId)
    scheduler.reschedule()

    assertTrue(notifications.allNotifications.none { it.channelId == "goal_reached" })
  }

  @Test
  fun appStart_keepsPendingReminderInsteadOfPushingItBack() = runTest {
    scheduler.reschedule()
    val armed = checkNotNull(scheduler.nextReminderAt.value)

    // App reopened 10 minutes later in a fresh process: same Reminder, not now + a new gap.
    now = now.plusSeconds(600)
    val restarted = ReminderScheduler(context, repo, db.intakeDao(), db.dayRecordDao(), settings, clock)
    followUntilArmed(restarted)

    assertEquals(armed, restarted.nextReminderAt.value)
    assertEquals(armed.toEpochMilli(), alarms.scheduledAlarms.single().triggerAtTime)
  }

  @Test
  fun appStart_pendingReminderAlreadyPast_replans() = runTest {
    scheduler.reschedule()
    val armed = checkNotNull(scheduler.nextReminderAt.value)

    now = armed.plusSeconds(60) // alarm lost (e.g. force-stop) and its time has passed
    val restarted = ReminderScheduler(context, repo, db.intakeDao(), db.dayRecordDao(), settings, clock)
    followUntilArmed(restarted)

    assertTrue(checkNotNull(restarted.nextReminderAt.value) > now)
  }

  private suspend fun followUntilArmed(s: ReminderScheduler) = coroutineScope {
    val follower = launch(Dispatchers.Default) { s.followSettings() }
    withContext(Dispatchers.Default) { withTimeout(5_000) { while (s.nextReminderAt.value == null) delay(20) } }
    follower.cancel()
  }

  private fun at(local: String): Instant = LocalDateTime.parse(local).atZone(dubai).toInstant()
}
