package com.ahmedtaha.hydrate.widget

import android.app.Application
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
import com.ahmedtaha.hydrate.reminder.ReminderScheduler
import com.ahmedtaha.hydrate.settings.SettingsRepository
import com.ahmedtaha.hydrate.settings.VolumeUnit
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class WidgetRefresherTest {
  @get:Rule val tmp = TemporaryFolder()

  private val dubai = ZoneId.of("Asia/Dubai")
  private val now: Instant = LocalDateTime.parse("2026-11-28T12:00").atZone(dubai).toInstant()
  private val clock =
    object : Clock() {
      override fun getZone(): ZoneId = dubai

      override fun withZone(z: ZoneId): Clock = fixed(now, z)

      override fun instant(): Instant = now
    }

  private val context: Context = ApplicationProvider.getApplicationContext()

  private lateinit var db: HydrateDatabase
  private lateinit var dataStoreScope: CoroutineScope
  private lateinit var refresherScope: CoroutineScope
  private lateinit var settings: SettingsRepository
  private lateinit var repo: IntakeRepository
  private lateinit var recordIntake: RecordIntake
  private lateinit var updateCount: AtomicInteger

  @Volatile private var shouldThrow = false

  @Before
  fun setUp() {
    db = Room.inMemoryDatabaseBuilder(context, HydrateDatabase::class.java).allowMainThreadQueries().build()
    dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    refresherScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    val dataStore: DataStore<Preferences> =
      PreferenceDataStoreFactory.create(scope = dataStoreScope) { tmp.newFile("settings.preferences_pb") }
    settings = SettingsRepository(dataStore)
    repo = IntakeRepository(db.intakeDao(), db.dayRecordDao(), settings, clock)
    val scheduler = ReminderScheduler(context, repo, db.intakeDao(), db.dayRecordDao(), settings, clock)
    recordIntake = RecordIntake(db, repo, db.intakeDao(), db.dayRecordDao(), scheduler, clock)
    updateCount = AtomicInteger(0)
    runBlocking { settings.setOnboarded(true) }
  }

  @After
  fun tearDown() {
    refresherScope.cancel()
    db.close()
    dataStoreScope.cancel()
  }

  @Test
  fun insertDeleteRestoreQuickAmountsAndWakeTime_eachTriggerRefresh() = runBlocking<Unit> {
    val refresher = WidgetRefresher(db, settings) { updateCount.incrementAndGet() }
    refresher.start(refresherScope)

    awaitCountAtLeast(1)
    val beforeInsert = awaitQuiet()

    val recorded = recordIntake(250, IntakeSource.APP)
    awaitCountAbove(beforeInsert)
    val beforeDelete = awaitQuiet()

    val removed = checkNotNull(repo.delete(recorded.intakeId))
    awaitCountAbove(beforeDelete)
    val beforeRestore = awaitQuiet()

    repo.restore(removed)
    awaitCountAbove(beforeRestore)
    val beforeQuickAmounts = awaitQuiet()

    settings.setQuickAmountsMl(listOf(300, 500, 800))
    awaitCountAbove(beforeQuickAmounts)
    val beforeWakeTime = awaitQuiet()

    settings.setWakeTime(LocalTime.of(8, 0))
    awaitCountAbove(beforeWakeTime)
    val beforeUnit = awaitQuiet()

    settings.setUnit(VolumeUnit.FL_OZ)
    awaitCountAbove(beforeUnit)
  }

  @Test
  fun updateFailureOnIntake_doesNotStopSubsequentRefreshes() = runBlocking<Unit> {
    val refresher =
      WidgetRefresher(db, settings) {
        updateCount.incrementAndGet()
        if (shouldThrow) error("widget host unavailable")
      }
    refresher.start(refresherScope)

    awaitCountAtLeast(1)
    val beforeFirst = awaitQuiet()

    shouldThrow = true
    recordIntake(250, IntakeSource.WIDGET)
    awaitCountAbove(beforeFirst)

    val beforeSecond = awaitQuiet()
    shouldThrow = false
    recordIntake(500, IntakeSource.WIDGET)
    awaitCountAbove(beforeSecond)
  }

  private suspend fun awaitCountAtLeast(target: Int): Int {
    val reached =
      withTimeoutOrNull(5_000) {
        while (updateCount.get() < target) delay(10)
        updateCount.get()
      }
    assertTrue("Timed out waiting for updateCount >= $target (was ${updateCount.get()})", reached != null)
    return reached!!
  }

  private suspend fun awaitCountAbove(baseline: Int): Int = awaitCountAtLeast(baseline + 1)

  /** Waits until no update arrives for [quietMs] so each operation asserts its own emission. */
  private suspend fun awaitQuiet(quietMs: Long = 300, timeoutMs: Long = 5_000): Int {
    val settled =
      withTimeoutOrNull(timeoutMs) {
        var last = updateCount.get()
        var stableSince = System.currentTimeMillis()
        while (System.currentTimeMillis() - stableSince < quietMs) {
          delay(20)
          val current = updateCount.get()
          if (current != last) {
            last = current
            stableSince = System.currentTimeMillis()
          }
        }
        last
      }
    assertTrue("Timed out waiting for widget updates to settle (was ${updateCount.get()})", settled != null)
    return settled!!
  }
}
