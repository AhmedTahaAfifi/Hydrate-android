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
import com.ahmedtaha.hydrate.settings.SettingsRepository
import com.ahmedtaha.hydrate.settings.VolumeUnit
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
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
class ReminderActionsTest {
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
  private lateinit var scheduler: ReminderScheduler
  private lateinit var actions: ReminderActions

  @Before
  fun setUp() {
    shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    db = Room.inMemoryDatabaseBuilder(context, HydrateDatabase::class.java).allowMainThreadQueries().build()
    dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    val dataStore: DataStore<Preferences> =
      PreferenceDataStoreFactory.create(scope = dataStoreScope) { tmp.newFile("settings.preferences_pb") }
    settings = SettingsRepository(dataStore)
    val repo = IntakeRepository(db.intakeDao(), db.dayRecordDao(), settings, clock)
    scheduler = ReminderScheduler(context, repo, db.intakeDao(), db.dayRecordDao(), settings, clock)
    val recordIntake = RecordIntake(db, repo, db.intakeDao(), db.dayRecordDao(), scheduler, clock)
    actions = ReminderActions(context, recordIntake, scheduler, settings)
    runBlocking { settings.setOnboarded(true) }
  }

  @After
  fun tearDown() {
    db.close()
    dataStoreScope.cancel()
  }

  @Test
  fun record_insertsNotificationIntakeAndReschedules() = runTest {
    scheduler.onAlarm() // posts the Reminder, arms 13:06
    val before = alarms.scheduledAlarms.single().triggerAtMs

    actions.record(250)

    val intake = db.intakeDao().observeHydrationDay(LocalDate.of(2026, 11, 28).toEpochDay()).first().single()
    assertEquals(250, intake.amountMl)
    assertEquals(IntakeSource.NOTIFICATION, intake.source)
    assertTrue(alarms.scheduledAlarms.single().triggerAtMs > before)
    val shown = notifications.allNotifications.single()
    assertEquals("Added 250 ml ✓", shown.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
    assertTrue(shown.actions.isNullOrEmpty())
  }

  @Test
  fun record_goalReached_armsTomorrowsFirstReminder() = runTest {
    settings.setDailyGoalMl(1000)

    actions.record(1000)

    assertEquals(at("2026-11-29T07:30").toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
  }

  @Test
  fun record_invalidAmount_recordsNothing() = runTest {
    actions.record(0)

    assertTrue(db.intakeDao().observeHydrationDay(LocalDate.of(2026, 11, 28).toEpochDay()).first().isEmpty())
  }

  @Test
  fun snooze_setsAlarmFifteenMinutesOutAndClearsReminder() = runTest {
    scheduler.onAlarm()

    actions.snooze()

    assertEquals(at("2026-11-28T12:15").toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
    assertEquals(at("2026-11-28T12:15"), scheduler.nextReminderAt.value)
    assertTrue(notifications.allNotifications.isEmpty())
  }

  @Test
  fun snooze_pastSleep_armsTomorrowsFirstReminder() = runTest {
    now = at("2026-11-28T22:50")

    actions.snooze()

    assertEquals(at("2026-11-29T07:30").toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
  }

  @Test
  fun snooze_remindersOff_armsNothing() = runTest {
    settings.setRemindersEnabled(false)

    actions.snooze()

    assertTrue(alarms.scheduledAlarms.isEmpty())
  }

  @Test
  fun snooze_afterGoalReached_armsTomorrowsFirstReminder() = runTest {
    settings.setDailyGoalMl(1000)
    actions.record(1000)

    actions.snooze()

    assertEquals(at("2026-11-29T07:30").toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
  }

  @Test
  fun reminder_offersRecordAndSnoozeActions() = runTest {
    scheduler.onAlarm()

    val titles = notifications.allNotifications.single().actions.map { it.title.toString() }
    assertEquals(listOf("+250 ml", "Snooze 15 min"), titles)
  }

  @Test
  fun record_goalReached_keepsAddedConfirmationAndGoalReachedSeparate() = runTest {
    settings.setDailyGoalMl(1000)

    actions.record(1000)

    assertEquals(2, notifications.allNotifications.size)
    assertEquals("Added 1,000 ml ✓", notifications.getNotification(1).extras.getCharSequence(Notification.EXTRA_TITLE).toString())
    val goalReached = notifications.getNotification(2)
    assertEquals("goal_reached", goalReached.channelId)
    assertEquals("Goal reached", goalReached.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
  }

  @Test
  fun flOzUnit_formatsReminderAndConfirmationInFlOz() = runTest {
    settings.setUnit(VolumeUnit.FL_OZ)
    scheduler.onAlarm()

    val reminder = notifications.allNotifications.single()
    assertTrue(reminder.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("85 fl oz"))
    assertEquals(listOf("+8 fl oz", "Snooze 15 min"), reminder.actions.map { it.title.toString() })

    actions.record(250)

    val confirmation = notifications.allNotifications.single()
    assertEquals("Added 8 fl oz ✓", confirmation.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
  }

  private fun at(local: String): Instant = LocalDateTime.parse(local).atZone(dubai).toInstant()
}
