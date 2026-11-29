package com.ahmedtaha.hydrate.widget

import android.content.Context
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.AppWidgetId
import androidx.test.core.app.ApplicationProvider
import com.ahmedtaha.hydrate.core.db.HydrateDatabase
import com.ahmedtaha.hydrate.intake.IntakeRepository
import com.ahmedtaha.hydrate.intake.IntakeSource
import com.ahmedtaha.hydrate.reminder.MutableClock
import com.ahmedtaha.hydrate.settings.SettingsRepository
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [35])
class RecordIntakeActionTest {
  @get:Rule val hiltRule = HiltAndroidRule(this)

  @Inject lateinit var clock: MutableClock
  @Inject lateinit var db: HydrateDatabase
  @Inject lateinit var settings: SettingsRepository
  @Inject lateinit var repo: IntakeRepository

  private val context: Context = ApplicationProvider.getApplicationContext()
  private val glanceId = AppWidgetId(1)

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
  fun validAmount_recordsWidgetIntakeOnCurrentHydrationDay() = runBlocking {
    val action = RecordIntakeAction()

    action.onAction(context, glanceId, actionParametersOf(RecordIntakeAction.AMOUNT_KEY to 250))

    val day = repo.currentHydrationDay()
    assertEquals(LocalDate.of(2026, 11, 28), day)
    val intakes = repo.observeIntakes(day).first()
    assertEquals(1, intakes.size)
    assertEquals(250, intakes.single().amountMl)
    assertEquals(IntakeSource.WIDGET, intakes.single().source)
    assertEquals(day.toEpochDay(), intakes.single().hydrationDay)
  }

  @Test
  fun missingAmount_recordsNothing() = runBlocking {
    val action = RecordIntakeAction()

    action.onAction(context, glanceId, actionParametersOf())

    assertTrue(repo.observeIntakes(repo.currentHydrationDay()).first().isEmpty())
  }

  @Test
  fun zeroAmount_recordsNothing() = runBlocking {
    val action = RecordIntakeAction()

    action.onAction(context, glanceId, actionParametersOf(RecordIntakeAction.AMOUNT_KEY to 0))

    assertTrue(repo.observeIntakes(repo.currentHydrationDay()).first().isEmpty())
  }
}
