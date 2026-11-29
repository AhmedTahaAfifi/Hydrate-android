package com.ahmedtaha.hydrate.onboarding

import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.datastore.core.DataStore
import androidx.lifecycle.SavedStateHandle
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.ahmedtaha.hydrate.core.db.HydrateDatabase
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.goal.EditDailyGoal
import com.ahmedtaha.hydrate.goal.GoalReachedSignal
import com.ahmedtaha.hydrate.intake.IntakeRepository
import com.ahmedtaha.hydrate.navigation.AppGate
import com.ahmedtaha.hydrate.reminder.ReminderScheduler
import com.ahmedtaha.hydrate.settings.ActivityLevel
import com.ahmedtaha.hydrate.settings.Settings
import com.ahmedtaha.hydrate.settings.SettingsRepository
import java.time.Clock
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Onboarding behind the real app gate; "Today" is a stub so the test needs no Hilt graph. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp")
class OnboardingFlowTest {
  @get:Rule val tmp = TemporaryFolder()
  @get:Rule val rule = createComposeRule()

  private lateinit var db: HydrateDatabase
  private lateinit var dataStoreScope: CoroutineScope
  private lateinit var settings: SettingsRepository
  private lateinit var viewModel: OnboardingViewModel
  private var permissionRequests = 0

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
    val clock = Clock.systemDefaultZone()
    val repo = IntakeRepository(db.intakeDao(), db.dayRecordDao(), settings, clock)
    val scheduler =
      ReminderScheduler(ApplicationProvider.getApplicationContext(), repo, db.intakeDao(), db.dayRecordDao(), settings, clock)
    val editDailyGoal = EditDailyGoal(db, repo, db.intakeDao(), db.dayRecordDao(), settings, scheduler, GoalReachedSignal())
    viewModel = OnboardingViewModel(SavedStateHandle(), CompleteOnboarding(settings, editDailyGoal))

    rule.setContent {
      val current by settings.settings.collectAsState(initial = null)
      HydrateTheme {
        AppGate(
          onboarded = current?.onboarded,
          onboarding = {
            OnboardingScreen(
              viewModel = viewModel,
              // Denied: the app must still finish onboarding and stay usable.
              requestNotificationPermission = { onResult ->
                {
                  permissionRequests++
                  onResult(false)
                }
              },
            )
          },
          app = { Text("TODAY STUB") },
        )
      }
    }
    // The gate waits for DataStore, which emits off the main thread; Compose idling doesn't cover it.
    rule.waitUntil(5_000) { rule.onAllNodes(hasText("Weight (kg)")).fetchSemanticsNodes().isNotEmpty() }
  }

  @After
  fun tearDown() {
    db.close()
    dataStoreScope.cancel()
  }

  @Test
  fun fullFlow_withNotificationsDenied_reachesTodayWithAnswers() {
    rule.onNodeWithText("Weight (kg)").performTextReplacement("80")
    rule.onNodeWithText("High").performClick()
    rule.onNodeWithText("Next").performClick()

    rule.onNodeWithText("Your day").assertIsDisplayed()
    rule.onNodeWithText("Next").performClick()

    rule.onNodeWithText("Turn on reminders").performClick()
    assertEquals(1, permissionRequests)

    // 80 kg × 33 + 700 = 3340 → 3350 suggested; the user lowers it.
    rule.onNodeWithText("3350").assertIsDisplayed()
    rule.onNodeWithText("Goal (ml)").performTextReplacement("3200")
    rule.onNodeWithText("Start").performClick()

    awaitToday()
    val s = runBlocking { settings.current() }
    assertEquals(true, s.onboarded)
    assertEquals(80, s.weightKg)
    assertEquals(ActivityLevel.HIGH, s.activityLevel)
    assertEquals(LocalTime.of(7, 0), s.wakeTime)
    assertEquals(LocalTime.of(23, 0), s.sleepTime)
    assertEquals(3200, s.dailyGoalMl)
    assertEquals(true, s.remindersEnabled) // denial leaves the setting alone; Today shows the banner
  }

  @Test
  fun skipFromStep1_skipsEveryStep_reachesTodayWithDefaults() {
    rule.onNodeWithText("Weight (kg)").performTextReplacement("95") // discarded by Skip
    repeat(4) { rule.onNodeWithText("Skip").performClick() }

    awaitToday()
    assertEquals(0, permissionRequests) // Skip never asks for the permission
    val s = runBlocking { settings.current() }
    assertEquals(true, s.onboarded)
    assertEquals(Settings().weightKg, s.weightKg)
    assertEquals(ActivityLevel.MODERATE, s.activityLevel)
    assertEquals(LocalTime.of(7, 0), s.wakeTime)
    assertEquals(LocalTime.of(23, 0), s.sleepTime)
    assertEquals(2650, s.dailyGoalMl) // suggested for 70 kg Moderate, not the 2500 setting default
  }

  private fun awaitToday() {
    rule.waitUntil(5_000) { rule.onAllNodes(hasText("TODAY STUB")).fetchSemanticsNodes().isNotEmpty() }
  }
}
