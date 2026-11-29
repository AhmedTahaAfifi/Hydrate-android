package com.ahmedtaha.hydrate.history

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.ahmedtaha.hydrate.core.db.HydrateDatabase
import com.ahmedtaha.hydrate.goal.DayRecordEntity
import com.ahmedtaha.hydrate.goal.DayRecordProgress
import com.ahmedtaha.hydrate.intake.IntakeEntity
import com.ahmedtaha.hydrate.intake.IntakeSource
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DayRecordProgressQueryTest {
  private lateinit var db: HydrateDatabase

  @Before
  fun setUp() {
    val context: Context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, HydrateDatabase::class.java).allowMainThreadQueries().build()
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun observeDayProgress_groupsIntakesPerDayRecordAndExcludesOrphansAndOutOfRangeDays() = runTest {
    val day1 = LocalDate.of(2026, 11, 25).toEpochDay()
    val day2 = LocalDate.of(2026, 11, 26).toEpochDay()
    val day3 = LocalDate.of(2026, 11, 27).toEpochDay()
    val orphanDay = LocalDate.of(2026, 11, 28).toEpochDay()
    val futureDay = LocalDate.of(2026, 11, 29).toEpochDay()

    val dayRecordDao = db.dayRecordDao()
    val intakeDao = db.intakeDao()

    dayRecordDao.insertIfAbsent(DayRecordEntity(day1, 2000))
    dayRecordDao.insertIfAbsent(DayRecordEntity(day2, 2500))
    dayRecordDao.insertIfAbsent(DayRecordEntity(day3, 3000))
    dayRecordDao.insertIfAbsent(DayRecordEntity(futureDay, 2500))

    intakeDao.insert(IntakeEntity(amountMl = 500, recordedAt = 1_000L, hydrationDay = day1, source = IntakeSource.APP))
    intakeDao.insert(IntakeEntity(amountMl = 750, recordedAt = 2_000L, hydrationDay = day1, source = IntakeSource.WIDGET))
    // day2 intentionally has no intakes -> progressMl must be 0
    intakeDao.insert(IntakeEntity(amountMl = 250, recordedAt = 3_000L, hydrationDay = day3, source = IntakeSource.NOTIFICATION))
    // orphanDay has an intake without a Day Record -> must not appear
    intakeDao.insert(IntakeEntity(amountMl = 900, recordedAt = 4_000L, hydrationDay = orphanDay, source = IntakeSource.APP))
    // futureDay is outside the requested [day1, orphanDay] range -> must not appear
    intakeDao.insert(IntakeEntity(amountMl = 600, recordedAt = 5_000L, hydrationDay = futureDay, source = IntakeSource.APP))

    val rows = dayRecordDao.observeDayProgress(fromHydrationDay = Long.MIN_VALUE, toHydrationDay = orphanDay).first()

    assertEquals(
      listOf(
        DayRecordProgress(day1, goalMl = 2000, progressMl = 1250),
        DayRecordProgress(day2, goalMl = 2500, progressMl = 0),
        DayRecordProgress(day3, goalMl = 3000, progressMl = 250),
      ),
      rows,
    )

    val bounded = dayRecordDao.observeDayProgress(fromHydrationDay = day2, toHydrationDay = day3).first()
    assertEquals(
      listOf(
        DayRecordProgress(day2, goalMl = 2500, progressMl = 0),
        DayRecordProgress(day3, goalMl = 3000, progressMl = 250),
      ),
      bounded,
    )
  }
}
