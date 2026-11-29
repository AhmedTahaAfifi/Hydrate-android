package com.ahmedtaha.hydrate.widget

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceTheme
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.testing.unit.hasRunCallbackClickAction
import androidx.glance.appwidget.testing.unit.isLinearProgressIndicator
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.layout.EmittableBox
import androidx.glance.layout.EmittableSpacer
import androidx.glance.testing.GlanceNodeMatcher
import androidx.glance.testing.unit.MappedNode
import androidx.glance.testing.unit.hasAnyDescendant
import androidx.glance.testing.unit.hasContentDescription
import androidx.glance.testing.unit.hasStartActivityClickAction
import androidx.glance.testing.unit.hasText
import androidx.glance.text.EmittableText
import androidx.glance.unit.Dimension
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.ahmedtaha.hydrate.MainActivity
import com.ahmedtaha.hydrate.core.db.HydrateDatabase
import com.ahmedtaha.hydrate.goal.DayRecordEntity
import com.ahmedtaha.hydrate.intake.IntakeEntity
import com.ahmedtaha.hydrate.intake.IntakeRepository
import com.ahmedtaha.hydrate.intake.IntakeSource
import com.ahmedtaha.hydrate.intake.RecordIntake
import com.ahmedtaha.hydrate.reminder.ReminderScheduler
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class WaterWidgetTest {
  @get:Rule val tmp = TemporaryFolder()

  private val context: Context = ApplicationProvider.getApplicationContext()

  @Test
  fun smallWidget_showsProgressAndSingleQuickAmount() = runGlanceAppWidgetUnitTest {
    setContext(context)
    provideComposable {
      GlanceTheme {
        WaterWidgetContent(
          state = WaterWidgetState(progressMl = 1250, goalMl = 2500, quickAmountsMl = listOf(250, 500, 750), unit = VolumeUnit.ML),
          showAllQuickAmounts = false,
        )
      }
    }

    onNode(hasText("1,250 / 2,500 ml")).assertExists()
    onNode(isLinearProgressIndicator(0.5f)).assertExists()
    onNode(hasStartActivityClickAction<MainActivity>()).assertExists()
    onNode(hasText("+250")).assertExists()
    onNode(hasContentDescription("Add 250 millilitres")).assertExists()
    onNode(
        hasRunCallbackClickAction<RecordIntakeAction>(
          actionParametersOf(RecordIntakeAction.AMOUNT_KEY to 250)
        )
      )
      .assertExists()
    onNode(hasText("+500")).assertDoesNotExist()
    onNode(hasText("+750")).assertDoesNotExist()
  }

  @Test
  fun wideWidget_showsProgressAndThreeQuickAmounts() = runGlanceAppWidgetUnitTest {
    setContext(context)
    provideComposable {
      GlanceTheme {
        WaterWidgetContent(
          state = WaterWidgetState(progressMl = 1250, goalMl = 2500, quickAmountsMl = listOf(250, 500, 750), unit = VolumeUnit.ML),
          showAllQuickAmounts = true,
        )
      }
    }

    onNode(hasText("1,250 / 2,500 ml")).assertExists()
    onNode(isLinearProgressIndicator(0.5f)).assertExists()
    onNode(hasStartActivityClickAction<MainActivity>()).assertExists()
    onNode(hasText("+250")).assertExists()
    onNode(hasText("+500")).assertExists()
    onNode(hasText("+750")).assertExists()
    onNode(hasContentDescription("Add 250 millilitres")).assertExists()
    onNode(hasContentDescription("Add 500 millilitres")).assertExists()
    onNode(hasContentDescription("Add 750 millilitres")).assertExists()
  }

  @Test
  fun goalZero_showsZeroProgressWithoutTreatingDayAsGoalReached() = runGlanceAppWidgetUnitTest {
    setContext(context)
    provideComposable {
      GlanceTheme {
        WaterWidgetContent(
          state = WaterWidgetState(progressMl = 0, goalMl = 0, quickAmountsMl = listOf(250, 500, 750), unit = VolumeUnit.ML),
          showAllQuickAmounts = false,
        )
      }
    }

    onNode(hasText("0 / 0 ml")).assertExists()
    onNode(isLinearProgressIndicator(0f)).assertExists()
  }

  @Test
  fun wideWidget_inFlOz_formatsProgressAndButtonsInFlOz_whileActionCarriesMl() = runGlanceAppWidgetUnitTest {
    setContext(context)
    provideComposable {
      GlanceTheme {
        WaterWidgetContent(
          state = WaterWidgetState(progressMl = 1250, goalMl = 2500, quickAmountsMl = listOf(250, 500, 750), unit = VolumeUnit.FL_OZ),
          showAllQuickAmounts = true,
        )
      }
    }

    onNode(hasText("42 / 85 fl oz")).assertExists()
    onNode(hasContentDescription("42 of 85 fluid ounces, open Today")).assertExists()
    onNode(hasText("+8")).assertExists()
    onNode(hasText("+17")).assertExists()
    onNode(hasText("+25")).assertExists()
    onNode(hasContentDescription("Add 8 fluid ounces")).assertExists()
    onNode(
        hasRunCallbackClickAction<RecordIntakeAction>(
          actionParametersOf(RecordIntakeAction.AMOUNT_KEY to 250)
        )
      )
      .assertExists()
  }

  @Test
  fun widget_allowsTwoLineWrappingAndEnforces48dpButtonFloor() = runGlanceAppWidgetUnitTest {
    setContext(context)
    provideComposable {
      GlanceTheme {
        WaterWidgetContent(
          state = WaterWidgetState(progressMl = 1250, goalMl = 2500, quickAmountsMl = listOf(250, 500, 750), unit = VolumeUnit.ML),
          showAllQuickAmounts = true,
        )
      }
    }

    val twoLineText =
      GlanceNodeMatcher<MappedNode>("EmittableText with maxLines == 2") { node ->
        (node.value.emittable as? EmittableText)?.maxLines == 2
      }
    val minHeight48Spacer =
      GlanceNodeMatcher<MappedNode>("EmittableSpacer with height >= 48dp") { node ->
        val spacer = node.value.emittable as? EmittableSpacer ?: return@GlanceNodeMatcher false
        spacer.modifier.any { mod ->
          (mod as? androidx.glance.layout.HeightModifier)?.height.let { it is Dimension.Dp && it.dp.value >= 48f }
        }
      }
    val touchBox =
      GlanceNodeMatcher<MappedNode>("EmittableBox enclosing 48dp floor and 2-line label") { node ->
        node.value.emittable is EmittableBox
      }

    onNode(hasText("1,250 / 2,500 ml") and twoLineText).assertExists()
    onNode(hasText("+250") and twoLineText).assertExists()
    onNode(touchBox and hasContentDescription("Add 250 millilitres") and hasAnyDescendant(minHeight48Spacer)).assertExists()
  }

  @Test
  fun loadWaterWidgetState_ensuresDayRecordAndUsesDayRecordGoal() = runBlocking {
    val dubai = ZoneId.of("Asia/Dubai")
    val now: Instant = LocalDateTime.parse("2026-11-28T12:00").atZone(dubai).toInstant()
    val clock = Clock.fixed(now, dubai)
    val db = Room.inMemoryDatabaseBuilder(context, HydrateDatabase::class.java).allowMainThreadQueries().build()
    val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    try {
      val dataStore: DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = scope) { tmp.newFile("settings.preferences_pb") }
      val settings = SettingsRepository(dataStore)
      val day = LocalDate.of(2026, 11, 28)
      // Pre-existing Day Record has 2200 ml; settings has 3000 ml. Day Record goal must win.
      db.dayRecordDao().insertIfAbsent(DayRecordEntity(day.toEpochDay(), 2200))
      db.intakeDao().insert(
        IntakeEntity(amountMl = 500, recordedAt = now.toEpochMilli(), hydrationDay = day.toEpochDay(), source = IntakeSource.APP)
      )
      settings.setDailyGoalMl(3000)
      settings.setQuickAmountsMl(listOf(200, 400, 600))

      val repo = IntakeRepository(db.intakeDao(), db.dayRecordDao(), settings, clock)
      val state = loadWaterWidgetState(repo, settings)

      assertEquals(WaterWidgetState(progressMl = 500, goalMl = 2200, quickAmountsMl = listOf(200, 400, 600), unit = VolumeUnit.ML), state)
    } finally {
      db.close()
      scope.cancel()
    }
  }

  @Test
  fun widgetState_emitsUpdatedProgressAfterRecordIntakeInserts() = runBlocking {
    val dubai = ZoneId.of("Asia/Dubai")
    val now: Instant = LocalDateTime.parse("2026-11-28T12:00").atZone(dubai).toInstant()
    val clock = Clock.fixed(now, dubai)
    val db = Room.inMemoryDatabaseBuilder(context, HydrateDatabase::class.java).allowMainThreadQueries().build()
    val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    try {
      val dataStore: DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = scope) { tmp.newFile("settings.preferences_pb") }
      val settings = SettingsRepository(dataStore)
      settings.setOnboarded(true)
      val repo = IntakeRepository(db.intakeDao(), db.dayRecordDao(), settings, clock)
      val scheduler = ReminderScheduler(context, repo, db.intakeDao(), db.dayRecordDao(), settings, clock)
      val recordIntake = RecordIntake(db, repo, db.intakeDao(), db.dayRecordDao(), scheduler, clock)

      val latest = MutableStateFlow<WaterWidgetState?>(null)
      val collector = launch(Dispatchers.Default) { widgetState(repo, settings).collect { latest.value = it } }
      try {
        val initial = withTimeout(5_000) { latest.filterNotNull().first { it.progressMl == 0 } }
        assertEquals(2500, initial.goalMl)

        recordIntake(250, IntakeSource.WIDGET)
        val afterFirst = withTimeout(5_000) { latest.filterNotNull().first { it.progressMl == 250 } }
        assertEquals(2500, afterFirst.goalMl)

        recordIntake(500, IntakeSource.APP)
        val afterSecond = withTimeout(5_000) { latest.filterNotNull().first { it.progressMl == 750 } }
        assertEquals(2500, afterSecond.goalMl)
      } finally {
        collector.cancel()
      }
    } finally {
      db.close()
      scope.cancel()
    }
  }
}
