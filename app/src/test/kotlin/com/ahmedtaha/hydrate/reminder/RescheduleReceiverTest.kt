package com.ahmedtaha.hydrate.reminder

import android.app.AlarmManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.ahmedtaha.hydrate.core.datastore.DataStoreModule
import com.ahmedtaha.hydrate.core.db.DatabaseModule
import com.ahmedtaha.hydrate.core.db.HydrateDatabase
import com.ahmedtaha.hydrate.core.time.ClockModule
import com.ahmedtaha.hydrate.goal.DayRecordDao
import com.ahmedtaha.hydrate.intake.IntakeDao
import com.ahmedtaha.hydrate.settings.SettingsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [35])
class RescheduleReceiverTest {
  @get:Rule val hiltRule = HiltAndroidRule(this)

  @Inject lateinit var clock: MutableClock
  @Inject lateinit var db: HydrateDatabase
  @Inject lateinit var settings: SettingsRepository
  @Inject lateinit var scheduler: ReminderScheduler

  private val context: Context = ApplicationProvider.getApplicationContext()
  private val alarms: ShadowAlarmManager by lazy { shadowOf(context.getSystemService(AlarmManager::class.java)) }

  @Before
  fun setUp() {
    hiltRule.inject()
    runBlocking { settings.setOnboarded(true) }
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun bootCompleted_schedulesExpectedAlarm() {
    val expected = at("2026-11-28T13:06", DUBAI)

    deliver(Intent.ACTION_BOOT_COMPLETED, expected)

    assertEquals(1, alarms.scheduledAlarms.size)
    assertEquals(expected.toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
  }

  @Test
  fun timeSet_schedulesExpectedAlarm() {
    val expected = at("2026-11-28T13:06", DUBAI)

    deliver(Intent.ACTION_TIME_CHANGED, expected)

    assertEquals(1, alarms.scheduledAlarms.size)
    assertEquals(expected.toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
  }

  @Test
  fun timezoneChanged_schedulesExpectedAlarm() {
    val expected = at("2026-11-28T13:06", DUBAI)

    deliver(Intent.ACTION_TIMEZONE_CHANGED, expected)

    assertEquals(1, alarms.scheduledAlarms.size)
    assertEquals(expected.toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
  }

  @Test
  fun timeSet_afterClockMoves_movesAlarmToNewExpectedInstant() {
    deliver(Intent.ACTION_BOOT_COMPLETED, at("2026-11-28T13:06", DUBAI))

    // 18:00 to 23:00 is 300 min / 10 sips = 30 min -> 18:30 Dubai.
    clock.now = at("2026-11-28T18:00", DUBAI)
    val expected = at("2026-11-28T18:30", DUBAI)

    deliver(Intent.ACTION_TIME_CHANGED, expected)

    assertEquals(1, alarms.scheduledAlarms.size)
    assertEquals(expected.toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
  }

  @Test
  fun timezoneChanged_afterZoneMoves_movesAlarmToNewExpectedInstant() {
    deliver(Intent.ACTION_BOOT_COMPLETED, at("2026-11-28T13:06", DUBAI))

    // Same instant (08:00Z) in London is 08:00 GMT; 08:00 to 23:00 is 900 min / 10 sips = 90 min -> 09:30 GMT.
    val london = ZoneId.of("Europe/London")
    clock.zoneId = london
    val expected = at("2026-11-28T09:30", london)

    deliver(Intent.ACTION_TIMEZONE_CHANGED, expected)

    assertEquals(1, alarms.scheduledAlarms.size)
    assertEquals(expected.toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
  }

  @Test
  fun unrelatedAction_isIgnored() {
    deliver(Intent.ACTION_BATTERY_LOW)
    runBlocking {
      val appeared =
        withTimeoutOrNull(1_000) {
          while (alarms.scheduledAlarms.isEmpty() && scheduler.nextReminderAt.value == null) {
            delay(10)
          }
          true
        }
      assertNull(appeared)
    }

    assertTrue(alarms.scheduledAlarms.isEmpty())
    assertNull(scheduler.nextReminderAt.value)
  }

  private fun deliver(action: String, expected: Instant? = null) {
    context.sendBroadcast(Intent(action).setComponent(ComponentName(context, RescheduleReceiver::class.java)))
    shadowOf(Looper.getMainLooper()).idle()
    if (expected != null) {
      runBlocking {
        withTimeoutOrNull(5_000) {
          while (
            scheduler.nextReminderAt.value != expected ||
              alarms.scheduledAlarms.singleOrNull()?.triggerAtMs != expected.toEpochMilli()
          ) {
            delay(10)
          }
        }
      }
    }
  }

  private fun at(local: String, zone: ZoneId): Instant = LocalDateTime.parse(local).atZone(zone).toInstant()

  companion object {
    private val DUBAI: ZoneId = ZoneId.of("Asia/Dubai")
  }
}

class MutableClock(
  var zoneId: ZoneId = ZoneId.of("Asia/Dubai"),
  var now: Instant = LocalDateTime.parse("2026-11-28T12:00").atZone(zoneId).toInstant(),
) : Clock() {
  override fun getZone(): ZoneId = zoneId

  override fun withZone(zone: ZoneId): Clock = fixed(now, zone)

  override fun instant(): Instant = now
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [ClockModule::class])
object TestClockModule {
  @Provides @Singleton fun mutableClock(): MutableClock = MutableClock()

  @Provides fun clock(clock: MutableClock): Clock = clock
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DatabaseModule::class])
object TestDatabaseModule {
  @Provides
  @Singleton
  fun database(@ApplicationContext context: Context): HydrateDatabase =
    Room.inMemoryDatabaseBuilder(context, HydrateDatabase::class.java).allowMainThreadQueries().build()

  @Provides fun intakeDao(db: HydrateDatabase): IntakeDao = db.intakeDao()

  @Provides fun dayRecordDao(db: HydrateDatabase): DayRecordDao = db.dayRecordDao()
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DataStoreModule::class])
object TestDataStoreModule {
  @Provides
  @Singleton
  fun settingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
    PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("test-settings-${UUID.randomUUID()}") }
}
