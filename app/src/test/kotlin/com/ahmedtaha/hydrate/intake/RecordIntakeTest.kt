package com.ahmedtaha.hydrate.intake

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.ahmedtaha.hydrate.core.db.HydrateDatabase
import com.ahmedtaha.hydrate.goal.DayRecordDao
import com.ahmedtaha.hydrate.reminder.ReminderScheduler
import com.ahmedtaha.hydrate.settings.SettingsRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RecordIntakeTest {
  @get:Rule val tmp = TemporaryFolder()

  private val dubaiZone = ZoneId.of("Asia/Dubai")
  private var now = instant("2026-11-28T12:00")
  private val clock =
    object : Clock() {
      override fun getZone(): ZoneId = dubaiZone

      override fun withZone(z: ZoneId): Clock = fixed(now, z)

      override fun instant(): Instant = now
    }

  private lateinit var db: HydrateDatabase
  private lateinit var intakeDao: IntakeDao
  private lateinit var dayRecordDao: DayRecordDao
  private lateinit var dataStoreScope: CoroutineScope
  private lateinit var dataStore: DataStore<Preferences>
  private lateinit var repo: IntakeRepository
  private lateinit var recordIntake: RecordIntake

  @Before
  fun setUp() {
    db =
      Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HydrateDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    intakeDao = db.intakeDao()
    dayRecordDao = db.dayRecordDao()
    dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    dataStore = PreferenceDataStoreFactory.create(scope = dataStoreScope) { tmp.newFile("settings.preferences_pb") }
    val settings = SettingsRepository(dataStore)
    repo = IntakeRepository(intakeDao, dayRecordDao, settings, clock)
    val scheduler = ReminderScheduler(ApplicationProvider.getApplicationContext(), repo, intakeDao, dayRecordDao, settings, clock)
    recordIntake = RecordIntake(db, repo, intakeDao, dayRecordDao, scheduler, clock)
  }

  @After
  fun tearDown() {
    db.close()
    dataStoreScope.cancel()
  }

  @Test
  fun ensureDayRecord_isIdempotent_keepsFirstGoalSnapshot() = runTest {
    val day = LocalDate.of(2026, 11, 28)
    dataStore.edit { it[intPreferencesKey("daily_goal_ml")] = 2500 }
    repo.ensureDayRecord(day)

    dataStore.edit { it[intPreferencesKey("daily_goal_ml")] = 3200 }
    repo.ensureDayRecord(day)

    assertEquals(2500, dayRecordDao.get(day.toEpochDay())?.goalMl)
  }

  @Test
  fun invoke_storesHydrationDayFromResolver() = runTest {
    now = instant("2026-11-29T06:30")
    recordIntake(250, IntakeSource.APP)

    val expectedDay = LocalDate.of(2026, 11, 28).toEpochDay()
    val stored = intakeDao.observeHydrationDay(expectedDay).first()
    assertEquals(1, stored.size)
    assertEquals(expectedDay, stored.single().hydrationDay)
    assertEquals(250, stored.single().amountMl)
  }

  @Test
  fun invoke_goalReachedOnlyOnCrossingIntake() = runTest {
    dataStore.edit { it[intPreferencesKey("daily_goal_ml")] = 1000 }

    val first = recordIntake(500, IntakeSource.APP)
    val crossing = recordIntake(500, IntakeSource.APP)
    val after = recordIntake(250, IntakeSource.APP)

    assertFalse(first.goalReached)
    assertTrue(crossing.goalReached)
    assertFalse(after.goalReached)
  }

  @Test
  fun changingWakeTime_neverRebucketsStoredIntakes() = runTest {
    now = instant("2026-11-28T08:00") // after the 07:00 wake time -> 28 Nov
    recordIntake(400, IntakeSource.APP)

    SettingsRepository(dataStore).setWakeTime(LocalTime.of(9, 0)) // 08:00 now resolves to 27 Nov

    val nov28 = LocalDate.of(2026, 11, 28).toEpochDay()
    assertEquals(nov28, intakeDao.observeHydrationDay(nov28).first().single().hydrationDay)
    assertEquals(400, intakeDao.progress(nov28))
    assertEquals(0, intakeDao.progress(LocalDate.of(2026, 11, 27).toEpochDay()))
  }

  @Test
  fun currentHydrationDayFlow_reResolvesWhenWakeTimeChanges() = runTest {
    now = instant("2026-11-28T08:00")
    val days = repo.currentHydrationDayFlow()

    // One collection, well inside the one-minute tick: only the wake-time change can emit the second day.
    val emitted =
      withContext(Dispatchers.Default) {
        withTimeout(5_000) {
          val seen = async { days.take(2).toList() }
          delay(500)
          SettingsRepository(dataStore).setWakeTime(LocalTime.of(9, 0))
          seen.await()
        }
      }

    assertEquals(listOf(LocalDate.of(2026, 11, 28), LocalDate.of(2026, 11, 27)), emitted)
  }

  @Test
  fun progress_sumsOnlyRequestedDay() = runTest {
    now = instant("2026-11-28T10:00")
    recordIntake(250, IntakeSource.APP)
    recordIntake(500, IntakeSource.APP)

    now = instant("2026-11-29T10:00")
    recordIntake(300, IntakeSource.APP)

    assertEquals(750, intakeDao.progress(LocalDate.of(2026, 11, 28).toEpochDay()))
    assertEquals(300, intakeDao.progress(LocalDate.of(2026, 11, 29).toEpochDay()))
  }

  @Test
  fun invoke_goalCrossingIntake_postsOneNotificationOnGoalReachedChannel() = runTest {
    val app = ApplicationProvider.getApplicationContext<Application>()
    shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    val notifications = shadowOf(app.getSystemService(NotificationManager::class.java))
    dataStore.edit { it[intPreferencesKey("daily_goal_ml")] = 1000 }

    recordIntake(500, IntakeSource.APP)
    assertTrue(notifications.allNotifications.isEmpty())

    recordIntake(500, IntakeSource.APP)
    val posted = notifications.allNotifications.single()
    assertEquals("goal_reached", posted.channelId)
    assertEquals("Goal reached", posted.extras.getCharSequence(Notification.EXTRA_TITLE).toString())

    // Subsequent intake after Goal Reached does not post another notification.
    recordIntake(250, IntakeSource.APP)
    assertEquals(1, notifications.allNotifications.size)
  }

  private fun instant(localDateTime: String): Instant =
    LocalDateTime.parse(localDateTime).atZone(dubaiZone).toInstant()
}
