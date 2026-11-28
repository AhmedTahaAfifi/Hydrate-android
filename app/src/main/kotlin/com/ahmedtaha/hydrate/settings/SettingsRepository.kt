package com.ahmedtaha.hydrate.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Defaults from DESIGN.md §7. Writing settings arrives with the Settings/Onboarding slice. */
data class Settings(
  val dailyGoalMl: Int = 2500,
  val wakeTime: LocalTime = LocalTime.of(7, 0),
  val sleepTime: LocalTime = LocalTime.of(23, 0),
  val quickAmountsMl: List<Int> = listOf(250, 500, 750),
)

@Singleton
class SettingsRepository @Inject constructor(private val store: DataStore<Preferences>) {
  val settings: Flow<Settings> =
    store.data.map { p ->
      val d = Settings()
      Settings(
        dailyGoalMl = p[DAILY_GOAL] ?: d.dailyGoalMl,
        wakeTime = p[WAKE_MIN]?.let { LocalTime.ofSecondOfDay(it * 60L) } ?: d.wakeTime,
        sleepTime = p[SLEEP_MIN]?.let { LocalTime.ofSecondOfDay(it * 60L) } ?: d.sleepTime,
        quickAmountsMl =
          p[QUICK_AMOUNTS]?.split(',')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.isNotEmpty() }
            ?: d.quickAmountsMl,
      )
    }

  suspend fun current(): Settings = settings.first()

  private companion object {
    val DAILY_GOAL = intPreferencesKey("daily_goal_ml")
    val WAKE_MIN = intPreferencesKey("wake_minute_of_day")
    val SLEEP_MIN = intPreferencesKey("sleep_minute_of_day")
    val QUICK_AMOUNTS = stringPreferencesKey("quick_amounts_ml")
  }
}
