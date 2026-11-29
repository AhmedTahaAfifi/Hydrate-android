package com.ahmedtaha.hydrate.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsRepositoryTest {
  @get:Rule val tmp = TemporaryFolder()

  private lateinit var dataStoreScope: CoroutineScope
  private lateinit var dataStore: DataStore<Preferences>
  private lateinit var repo: SettingsRepository

  @Before
  fun setUp() {
    dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    dataStore = PreferenceDataStoreFactory.create(scope = dataStoreScope) { tmp.newFile("settings.preferences_pb") }
    repo = SettingsRepository(dataStore)
  }

  @After
  fun tearDown() {
    dataStoreScope.cancel()
  }

  @Test
  fun emptyStore_returnsDefaultSettings() = runTest {
    val expected =
      Settings(
        onboarded = false,
        weightKg = 70,
        activityLevel = ActivityLevel.MODERATE,
        dailyGoalMl = 2500,
        wakeTime = LocalTime.of(7, 0),
        sleepTime = LocalTime.of(23, 0),
        reminderMode = ReminderMode.PACED,
        intervalMinutes = 60,
        remindersEnabled = true,
        quickAmountsMl = listOf(250, 500, 750),
        unit = VolumeUnit.ML,
        dynamicColor = false,
      )

    val actual = repo.current()
    assertEquals(Settings(), actual)
    assertEquals(expected, actual)
  }

  @Test
  fun setOnboarded_readsBackFromCurrent() = runTest {
    repo.setOnboarded(true)
    assertEquals(true, repo.current().onboarded)
  }

  @Test
  fun setWeightKg_readsBackFromCurrent() = runTest {
    repo.setWeightKg(84)
    assertEquals(84, repo.current().weightKg)
  }

  @Test
  fun setActivityLevel_readsBackFromCurrent() = runTest {
    repo.setActivityLevel(ActivityLevel.HIGH)
    assertEquals(ActivityLevel.HIGH, repo.current().activityLevel)
  }

  @Test
  fun setDailyGoalMl_readsBackFromCurrent() = runTest {
    repo.setDailyGoalMl(3100)
    assertEquals(3100, repo.current().dailyGoalMl)
  }

  @Test
  fun setWakeTime_readsBackFromCurrent() = runTest {
    repo.setWakeTime(LocalTime.of(6, 30))
    assertEquals(LocalTime.of(6, 30), repo.current().wakeTime)
  }

  @Test
  fun setSleepTime_readsBackFromCurrent() = runTest {
    repo.setSleepTime(LocalTime.of(22, 15))
    assertEquals(LocalTime.of(22, 15), repo.current().sleepTime)
  }

  @Test
  fun setReminderMode_readsBackFromCurrent() = runTest {
    repo.setReminderMode(ReminderMode.INTERVAL)
    assertEquals(ReminderMode.INTERVAL, repo.current().reminderMode)
  }

  @Test
  fun setIntervalMinutes_readsBackFromCurrent() = runTest {
    repo.setIntervalMinutes(45)
    assertEquals(45, repo.current().intervalMinutes)
  }

  @Test
  fun setRemindersEnabled_readsBackFromCurrent() = runTest {
    repo.setRemindersEnabled(false)
    assertEquals(false, repo.current().remindersEnabled)
  }

  @Test
  fun setQuickAmountsMl_readsBackFromCurrent() = runTest {
    repo.setQuickAmountsMl(listOf(200, 400, 600))
    assertEquals(listOf(200, 400, 600), repo.current().quickAmountsMl)
  }

  @Test
  fun setUnit_readsBackFromCurrent() = runTest {
    repo.setUnit(VolumeUnit.FL_OZ)
    assertEquals(VolumeUnit.FL_OZ, repo.current().unit)
  }

  @Test
  fun setRemindersBannerDismissed_readsBackFromCurrent() = runTest {
    repo.setRemindersBannerDismissed(true)
    assertEquals(true, repo.current().remindersBannerDismissed)
  }

  @Test
  fun setDynamicColor_readsBackFromCurrent() = runTest {
    repo.setDynamicColor(true)
    assertEquals(true, repo.current().dynamicColor)
  }

  @Test
  fun legacyKeys_writtenDirectly_areReadCorrectly() = runTest {
    dataStore.edit { p ->
      p[intPreferencesKey("daily_goal_ml")] = 2800
      p[intPreferencesKey("wake_minute_of_day")] = 390
      p[intPreferencesKey("sleep_minute_of_day")] = 1350
      p[stringPreferencesKey("quick_amounts_ml")] = "150,300,600"
    }

    val actual = repo.current()
    assertEquals(2800, actual.dailyGoalMl)
    assertEquals(LocalTime.of(6, 30), actual.wakeTime)
    assertEquals(LocalTime.of(22, 30), actual.sleepTime)
    assertEquals(listOf(150, 300, 600), actual.quickAmountsMl)
  }

  @Test
  fun newKeys_writtenDirectly_areReadCorrectly() = runTest {
    dataStore.edit { p ->
      p[booleanPreferencesKey("onboarded")] = true
      p[intPreferencesKey("weight_kg")] = 62
      p[stringPreferencesKey("activity_level")] = "LOW"
      p[stringPreferencesKey("reminder_mode")] = "INTERVAL"
      p[intPreferencesKey("interval_minutes")] = 90
      p[booleanPreferencesKey("reminders_enabled")] = false
      p[stringPreferencesKey("unit")] = "FL_OZ"
      p[booleanPreferencesKey("dynamic_color")] = true
    }

    val actual = repo.current()
    assertEquals(true, actual.onboarded)
    assertEquals(62, actual.weightKg)
    assertEquals(ActivityLevel.LOW, actual.activityLevel)
    assertEquals(ReminderMode.INTERVAL, actual.reminderMode)
    assertEquals(90, actual.intervalMinutes)
    assertEquals(false, actual.remindersEnabled)
    assertEquals(VolumeUnit.FL_OZ, actual.unit)
    assertEquals(true, actual.dynamicColor)
  }

  @Test
  fun unknownEnumStrings_fallBackToDefaults() = runTest {
    dataStore.edit { p ->
      p[stringPreferencesKey("activity_level")] = "EXTREME"
      p[stringPreferencesKey("reminder_mode")] = "TELEPATHY"
      p[stringPreferencesKey("unit")] = "LITERS"
    }

    val actual = repo.current()
    assertEquals(ActivityLevel.MODERATE, actual.activityLevel)
    assertEquals(ReminderMode.PACED, actual.reminderMode)
    assertEquals(VolumeUnit.ML, actual.unit)
  }
}
