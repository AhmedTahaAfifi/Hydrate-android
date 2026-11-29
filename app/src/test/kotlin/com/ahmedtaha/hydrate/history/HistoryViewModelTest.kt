package com.ahmedtaha.hydrate.history

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.ahmedtaha.hydrate.core.db.HydrateDatabase
import com.ahmedtaha.hydrate.goal.DayRecordEntity
import com.ahmedtaha.hydrate.intake.IntakeEntity
import com.ahmedtaha.hydrate.intake.IntakeRepository
import com.ahmedtaha.hydrate.intake.IntakeSource
import com.ahmedtaha.hydrate.settings.SettingsRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HistoryViewModelTest {
  @get:Rule val tmp = TemporaryFolder()

  private lateinit var db: HydrateDatabase
  private lateinit var dataStoreScope: CoroutineScope
  private lateinit var dataStore: DataStore<Preferences>
  private lateinit var settings: SettingsRepository
  private lateinit var repo: IntakeRepository

  private val today = LocalDate.of(2026, 11, 29)
  private var now = Instant.parse("2026-11-29T12:00:00Z")
  private val clock =
    object : Clock() {
      override fun getZone() = ZoneOffset.UTC

      override fun withZone(zone: java.time.ZoneId) = fixed(now, zone)

      override fun instant() = now
    }

  @Before
  fun setUp() {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    db =
      Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HydrateDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    dataStore = PreferenceDataStoreFactory.create(scope = dataStoreScope) { tmp.newFile("settings.preferences_pb") }
    settings = SettingsRepository(dataStore)
    repo = IntakeRepository(db.intakeDao(), db.dayRecordDao(), settings, clock)
  }

  @After
  fun tearDown() {
    db.close()
    dataStoreScope.cancel()
    Dispatchers.resetMain()
  }

  @Test
  fun selectHydrationDay_loadsIntakesEvenWithoutDayRecord_andSecondTapClearsSelection() = runTest {
    val withRecord = today.minusDays(2)
    val withoutRecord = today.minusDays(1)
    db.dayRecordDao().insertIfAbsent(DayRecordEntity(withRecord.toEpochDay(), 2500))
    db.intakeDao().insert(
      IntakeEntity(amountMl = 400, recordedAt = 1_795_700_000_000L, hydrationDay = withRecord.toEpochDay(), source = IntakeSource.APP)
    )
    db.intakeDao().insert(
      IntakeEntity(amountMl = 300, recordedAt = 1_795_780_000_000L, hydrationDay = withoutRecord.toEpochDay(), source = IntakeSource.APP)
    )

    val vm = HistoryViewModel(repo)
    val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

    val initial = vm.uiState.filterNotNull().first()
    assertNull(initial.selectedHydrationDay)
    assertEquals(emptyList<IntakeEntity>(), initial.selectedIntakes)

    vm.selectHydrationDay(withRecord)
    val firstSelected = vm.uiState.filterNotNull().first { it.selectedHydrationDay == withRecord && it.selectedIntakes.isNotEmpty() }
    assertEquals(listOf(400), firstSelected.selectedIntakes.map { it.amountMl })

    vm.selectHydrationDay(withoutRecord)
    val secondSelected = vm.uiState.filterNotNull().first { it.selectedHydrationDay == withoutRecord && it.selectedIntakes.isNotEmpty() }
    assertEquals(listOf(300), secondSelected.selectedIntakes.map { it.amountMl })

    vm.selectHydrationDay(withoutRecord)
    val cleared = vm.uiState.filterNotNull().first { it.selectedHydrationDay == null }
    assertEquals(emptyList<IntakeEntity>(), cleared.selectedIntakes)

    job.cancel()
  }

  @Test
  fun monthRollover_clearsSelectionOutsideCurrentMonth() = runTest {
    // At 08:00 on Dec 1 with wake time 09:00, the active Hydration Day is still Nov 30.
    now = Instant.parse("2026-12-01T08:00:00Z")
    settings.setWakeTime(LocalTime.of(9, 0))
    val novemberDay = LocalDate.of(2026, 11, 29)
    db.intakeDao().insert(
      IntakeEntity(amountMl = 250, recordedAt = 1_795_900_000_000L, hydrationDay = novemberDay.toEpochDay(), source = IntakeSource.APP)
    )

    val vm = HistoryViewModel(repo)
    val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

    vm.uiState.filterNotNull().first { it.currentHydrationDay == LocalDate.of(2026, 11, 30) }
    vm.selectHydrationDay(novemberDay)
    val selected = vm.uiState.filterNotNull().first { it.selectedHydrationDay == novemberDay && it.selectedIntakes.isNotEmpty() }
    assertEquals(listOf(250), selected.selectedIntakes.map { it.amountMl })

    // Moving wake time to 07:00 rolls the active Hydration Day into Dec 1 -> clears the November selection.
    settings.setWakeTime(LocalTime.of(7, 0))
    val rolledOver = vm.uiState.filterNotNull().first { it.currentHydrationDay == LocalDate.of(2026, 12, 1) && it.selectedHydrationDay == null }
    assertEquals(emptyList<IntakeEntity>(), rolledOver.selectedIntakes)

    // Moving wake time back to 09:00 must not revive the cleared selection.
    settings.setWakeTime(LocalTime.of(9, 0))
    val backToNov = vm.uiState.filterNotNull().first { it.currentHydrationDay == LocalDate.of(2026, 11, 30) }
    assertNull(backToNov.selectedHydrationDay)

    job.cancel()
  }
}
