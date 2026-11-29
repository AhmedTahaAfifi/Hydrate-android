package com.ahmedtaha.hydrate.onboarding

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.ahmedtaha.hydrate.core.db.HydrateDatabase
import com.ahmedtaha.hydrate.goal.EditDailyGoal
import com.ahmedtaha.hydrate.goal.GoalReachedSignal
import com.ahmedtaha.hydrate.intake.IntakeRepository
import com.ahmedtaha.hydrate.reminder.ReminderScheduler
import com.ahmedtaha.hydrate.settings.ActivityLevel
import com.ahmedtaha.hydrate.settings.SettingsRepository
import com.ahmedtaha.hydrate.settings.VolumeUnit
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CompleteOnboardingTest {
  @get:Rule val tmp = TemporaryFolder()

  private val dubai = ZoneId.of("Asia/Dubai")
  private val now = LocalDateTime.parse("2026-11-28T08:00").atZone(dubai).toInstant()
  private val clock =
    object : Clock() {
      override fun getZone(): ZoneId = dubai

      override fun withZone(z: ZoneId): Clock = fixed(now, z)

      override fun instant(): Instant = now
    }

  private lateinit var db: HydrateDatabase
  private lateinit var dataStoreScope: CoroutineScope
  private lateinit var settings: SettingsRepository
  private lateinit var repo: IntakeRepository
  private lateinit var completeOnboarding: CompleteOnboarding

  @Before
  fun setUp() {
    db =
      Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HydrateDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    val dataStore: DataStore<Preferences> =
      PreferenceDataStoreFactory.create(scope = dataStoreScope) { tmp.newFile("settings.preferences_pb") }
    settings = SettingsRepository(dataStore)
    repo = IntakeRepository(db.intakeDao(), db.dayRecordDao(), settings, clock)
    val scheduler =
      ReminderScheduler(ApplicationProvider.getApplicationContext(), repo, db.intakeDao(), db.dayRecordDao(), settings, clock)
    val editDailyGoal =
      EditDailyGoal(db, repo, db.intakeDao(), db.dayRecordDao(), settings, scheduler, GoalReachedSignal())
    completeOnboarding = CompleteOnboarding(settings, editDailyGoal)
  }

  @After
  fun tearDown() {
    db.close()
    dataStoreScope.cancel()
  }

  @Test
  fun defaults_writeSuggestedGoal_overAnEarlierDayRecordSnapshot() = runTest {
    // Something (e.g. a reschedule) already snapshotted the 2500 ml setting default for today.
    repo.ensureDayRecord(LocalDate.of(2026, 11, 28))

    completeOnboarding(OnboardingAnswers())

    val s = settings.current()
    assertTrue(s.onboarded)
    assertEquals(70, s.weightKg)
    assertEquals(ActivityLevel.MODERATE, s.activityLevel)
    assertEquals(LocalTime.of(7, 0), s.wakeTime)
    assertEquals(LocalTime.of(23, 0), s.sleepTime)
    assertEquals(2650, s.dailyGoalMl) // 70 × 33 + 350 = 2660 → 2650
    assertEquals(2650, db.dayRecordDao().get(LocalDate.of(2026, 11, 28).toEpochDay())?.goalMl)
  }

  @Test
  fun answers_areWritten_andGoalLandsOnTheDayResolvedWithTheNewWakeTime() = runTest {
    val saved = Locale.getDefault()
    try {
      Locale.setDefault(Locale.US)
      completeOnboarding(
        OnboardingAnswers(
          weightKg = 80,
          activityLevel = ActivityLevel.HIGH,
          wakeTime = LocalTime.of(9, 0), // 08:00 now belongs to 27 Nov
          sleepTime = LocalTime.of(1, 0),
          goalMl = 3000,
        )
      )

      val s = settings.current()
      assertTrue(s.onboarded)
      assertEquals(80, s.weightKg)
      assertEquals(ActivityLevel.HIGH, s.activityLevel)
      assertEquals(LocalTime.of(9, 0), s.wakeTime)
      assertEquals(LocalTime.of(1, 0), s.sleepTime)
      assertEquals(3000, s.dailyGoalMl)
      assertEquals(VolumeUnit.FL_OZ, s.unit)
      assertEquals(3000, db.dayRecordDao().get(LocalDate.of(2026, 11, 27).toEpochDay())?.goalMl)
    } finally {
      Locale.setDefault(saved)
    }
  }

  @Test
  fun nonUsLocale_storesMlUnit() = runTest {
    val saved = Locale.getDefault()
    try {
      Locale.setDefault(Locale.UK)
      completeOnboarding(OnboardingAnswers())

      assertEquals(VolumeUnit.ML, settings.current().unit)
    } finally {
      Locale.setDefault(saved)
    }
  }

  @Test
  fun answers_goalFollowsSuggestionUntilSet() {
    assertEquals(3000, OnboardingAnswers(weightKg = 70, activityLevel = ActivityLevel.HIGH).resolvedGoalMl)
    assertEquals(2200, OnboardingAnswers(goalMl = 2200).resolvedGoalMl)
  }
}
