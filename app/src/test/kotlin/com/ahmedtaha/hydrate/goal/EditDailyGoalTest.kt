package com.ahmedtaha.hydrate.goal

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.ahmedtaha.hydrate.core.db.HydrateDatabase
import com.ahmedtaha.hydrate.intake.IntakeDao
import com.ahmedtaha.hydrate.intake.IntakeEntity
import com.ahmedtaha.hydrate.intake.IntakeRepository
import com.ahmedtaha.hydrate.intake.IntakeSource
import com.ahmedtaha.hydrate.intake.RecordIntake
import com.ahmedtaha.hydrate.reminder.ReminderScheduler
import com.ahmedtaha.hydrate.settings.SettingsRepository
import com.ahmedtaha.hydrate.today.TodayEvent
import com.ahmedtaha.hydrate.today.TodayViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EditDailyGoalTest {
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
  private lateinit var settings: SettingsRepository
  private lateinit var repo: IntakeRepository
  private lateinit var recordIntake: RecordIntake
  private lateinit var goalReachedSignal: GoalReachedSignal
  private lateinit var editDailyGoal: EditDailyGoal
  private lateinit var scheduler: ReminderScheduler

  @Before
  fun setUp() {
    db =
      Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HydrateDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    intakeDao = db.intakeDao()
    dayRecordDao = db.dayRecordDao()
    dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    val dataStore: DataStore<Preferences> =
      PreferenceDataStoreFactory.create(scope = dataStoreScope) { tmp.newFile("settings.preferences_pb") }
    settings = SettingsRepository(dataStore)
    repo = IntakeRepository(intakeDao, dayRecordDao, settings, clock)
    scheduler =
      ReminderScheduler(ApplicationProvider.getApplicationContext(), repo, intakeDao, dayRecordDao, settings, clock)
    recordIntake = RecordIntake(db, repo, intakeDao, dayRecordDao, scheduler, clock)
    goalReachedSignal = GoalReachedSignal()
    editDailyGoal = EditDailyGoal(db, repo, intakeDao, dayRecordDao, settings, scheduler, goalReachedSignal)
  }

  @After
  fun tearDown() {
    db.close()
    dataStoreScope.cancel()
  }

  @Test
  fun invoke_updatesTodayAndSetting_leavesYesterdayUntouched() = runTest {
    val yesterday = LocalDate.of(2026, 11, 27)
    val today = LocalDate.of(2026, 11, 28)
    dayRecordDao.insertIfAbsent(DayRecordEntity(yesterday.toEpochDay(), 2500))
    dayRecordDao.insertIfAbsent(DayRecordEntity(today.toEpochDay(), 2500))

    editDailyGoal(3000)

    assertEquals(2500, dayRecordDao.get(yesterday.toEpochDay())?.goalMl)
    assertEquals(3000, dayRecordDao.get(today.toEpochDay())?.goalMl)
    assertEquals(3000, settings.current().dailyGoalMl)
  }

  @Test
  fun invoke_goalReachedTrueAndSignalFires_whenLoweringFromAboveToAtOrBelowProgress() = runTest {
    settings.setDailyGoalMl(2500)
    recordIntake(2000, IntakeSource.APP)

    var signals = 0
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { goalReachedSignal.events.collect { signals++ } }

    val result = editDailyGoal(2000)

    assertTrue(result.goalReached)
    assertEquals(1, signals)
  }

  @Test
  fun invoke_goalReachedFalseAndSignalSilent_whenOldGoalAlreadyAtOrBelowProgress() = runTest {
    settings.setDailyGoalMl(2000)
    recordIntake(2000, IntakeSource.APP)

    var signals = 0
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { goalReachedSignal.events.collect { signals++ } }

    val result = editDailyGoal(1800)

    assertFalse(result.goalReached)
    assertEquals(0, signals)
  }

  @Test
  fun invoke_goalReachedFalseAndSignalSilent_whenNewGoalRemainsAboveProgress() = runTest {
    settings.setDailyGoalMl(2500)
    recordIntake(1500, IntakeSource.APP)

    var signals = 0
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { goalReachedSignal.events.collect { signals++ } }

    val result = editDailyGoal(2000)

    assertFalse(result.goalReached)
    assertEquals(0, signals)
  }

  @Test(expected = IllegalArgumentException::class)
  fun invoke_rejectsGoalBelowValidRange() = runTest {
    editDailyGoal(499)
  }

  @Test(expected = IllegalArgumentException::class)
  fun invoke_rejectsGoalAboveValidRange() = runTest {
    editDailyGoal(10001)
  }

  @Test
  fun invoke_createsTodayRecordWithOldSettingBeforeUpdatingSetting() = runTest {
    // Even without an existing DayRecord, old goal comes from prior setting before updating setting.
    val today = LocalDate.of(2026, 11, 28)
    settings.setDailyGoalMl(2500)
    intakeDao.insert(IntakeEntity(amountMl = 2000, recordedAt = now.toEpochMilli(), hydrationDay = today.toEpochDay(), source = IntakeSource.APP))

    val result = editDailyGoal(1800)

    assertTrue(result.goalReached)
    assertEquals(1800, dayRecordDao.get(today.toEpochDay())?.goalMl)
    assertEquals(1800, settings.current().dailyGoalMl)
  }

  @Test
  fun today_celebrates_whenGoalEditReachesGoal() = runTest {
    settings.setDailyGoalMl(2500)
    recordIntake(2000, IntakeSource.APP)
    editDailyGoal(2000)

    assertEquals(TodayEvent.GoalReached, firstTodayEvent())
  }

  @Test
  fun today_skipsCelebration_whenGoalRaisedAgainBeforeReturning() = runTest {
    settings.setDailyGoalMl(2500)
    recordIntake(2000, IntakeSource.APP)
    editDailyGoal(2000)
    editDailyGoal(2500)

    assertEquals(null, firstTodayEvent())
  }

  @Test
  fun today_skipsCelebration_whenWakeTimeChangeMovesTodayToAnotherDay() = runTest {
    now = instant("2026-11-28T08:00")
    settings.setDailyGoalMl(2500)
    recordIntake(2000, IntakeSource.APP)
    editDailyGoal(2000) // signal for 28 Nov

    // 27 Nov already reached its goal; a 09:00 wake time makes 08:00 belong to 27 Nov.
    val nov27 = LocalDate.of(2026, 11, 27).toEpochDay()
    dayRecordDao.insertIfAbsent(DayRecordEntity(nov27, 1000))
    intakeDao.insert(IntakeEntity(amountMl = 1000, recordedAt = 0L, hydrationDay = nov27, source = IntakeSource.APP))
    settings.setWakeTime(LocalTime.of(9, 0))

    assertEquals(null, firstTodayEvent())
  }

  @Test
  fun invoke_loweringGoalToAtOrBelowProgress_postsGoalReachedNotification() = runTest {
    val app = ApplicationProvider.getApplicationContext<Application>()
    shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    val notifications = shadowOf(app.getSystemService(NotificationManager::class.java))
    settings.setDailyGoalMl(2500)
    recordIntake(2000, IntakeSource.APP)
    assertTrue(notifications.allNotifications.isEmpty())

    editDailyGoal(2000)

    val posted = notifications.allNotifications.single()
    assertEquals("goal_reached", posted.channelId)
    assertEquals("Goal reached", posted.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
  }

  // Real-time timeout: the filter's Room query runs off the test scheduler.
  private suspend fun firstTodayEvent(): TodayEvent? {
    val vm = TodayViewModel(repo, recordIntake, scheduler, settings, goalReachedSignal)
    return withContext(Dispatchers.Default) { withTimeoutOrNull(2_000) { vm.events.first() } }
  }

  private fun instant(localDateTime: String): Instant =
    LocalDateTime.parse(localDateTime).atZone(dubaiZone).toInstant()
}
