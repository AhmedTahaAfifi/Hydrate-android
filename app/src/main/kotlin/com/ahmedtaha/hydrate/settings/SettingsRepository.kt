package com.ahmedtaha.hydrate.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ActivityLevel {
  LOW,
  MODERATE,
  HIGH,
}

enum class ReminderMode {
  PACED,
  INTERVAL,
}

enum class VolumeUnit {
  ML,
  FL_OZ,
}

/** Defaults from DESIGN.md §2.5 & §7. */
data class Settings(
  val onboarded: Boolean = false,
  val weightKg: Int = 70,
  val activityLevel: ActivityLevel = ActivityLevel.MODERATE,
  val dailyGoalMl: Int = 2500,
  val wakeTime: LocalTime = LocalTime.of(7, 0),
  val sleepTime: LocalTime = LocalTime.of(23, 0),
  val reminderMode: ReminderMode = ReminderMode.PACED,
  val intervalMinutes: Int = 60,
  val remindersEnabled: Boolean = true,
  val quickAmountsMl: List<Int> = listOf(250, 500, 750),
  val unit: VolumeUnit = VolumeUnit.ML,
  val dynamicColor: Boolean = false,
  /** The user dismissed Today's "Reminders off" banner; it stays dismissed (issue #10). */
  val remindersBannerDismissed: Boolean = false,
) {
  companion object {
    val VALID_WEIGHT_KG = 20..300
  }
}

@Singleton
class SettingsRepository @Inject constructor(private val store: DataStore<Preferences>) {
  val settings: Flow<Settings> =
    store.data.map { p ->
      val d = Settings()
      Settings(
        onboarded = p[ONBOARDED] ?: d.onboarded,
        weightKg = p[WEIGHT_KG] ?: d.weightKg,
        activityLevel = enumOrDefault(p[ACTIVITY_LEVEL], d.activityLevel),
        dailyGoalMl = p[DAILY_GOAL] ?: d.dailyGoalMl,
        wakeTime = p[WAKE_MIN]?.let { LocalTime.ofSecondOfDay(it * 60L) } ?: d.wakeTime,
        sleepTime = p[SLEEP_MIN]?.let { LocalTime.ofSecondOfDay(it * 60L) } ?: d.sleepTime,
        reminderMode = enumOrDefault(p[REMINDER_MODE], d.reminderMode),
        intervalMinutes = p[INTERVAL_MINUTES] ?: d.intervalMinutes,
        remindersEnabled = p[REMINDERS_ENABLED] ?: d.remindersEnabled,
        quickAmountsMl =
          p[QUICK_AMOUNTS]?.split(',')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.isNotEmpty() }
            ?: d.quickAmountsMl,
        unit = enumOrDefault(p[UNIT], d.unit),
        dynamicColor = p[DYNAMIC_COLOR] ?: d.dynamicColor,
        remindersBannerDismissed = p[REMINDERS_BANNER_DISMISSED] ?: d.remindersBannerDismissed,
      )
    }

  suspend fun current(): Settings = settings.first()

  suspend fun setOnboarded(value: Boolean) = set(ONBOARDED, value)

  suspend fun setWeightKg(value: Int) = set(WEIGHT_KG, value)

  suspend fun setActivityLevel(value: ActivityLevel) = set(ACTIVITY_LEVEL, value.name)

  suspend fun setDailyGoalMl(value: Int) = set(DAILY_GOAL, value)

  suspend fun setWakeTime(value: LocalTime) = set(WAKE_MIN, value.toMinuteOfDay())

  suspend fun setSleepTime(value: LocalTime) = set(SLEEP_MIN, value.toMinuteOfDay())

  suspend fun setReminderMode(value: ReminderMode) = set(REMINDER_MODE, value.name)

  suspend fun setIntervalMinutes(value: Int) = set(INTERVAL_MINUTES, value)

  suspend fun setRemindersEnabled(value: Boolean) = set(REMINDERS_ENABLED, value)

  suspend fun setQuickAmountsMl(value: List<Int>) = set(QUICK_AMOUNTS, value.joinToString(","))

  suspend fun setUnit(value: VolumeUnit) = set(UNIT, value.name)

  suspend fun setDynamicColor(value: Boolean) = set(DYNAMIC_COLOR, value)

  suspend fun setRemindersBannerDismissed(value: Boolean) = set(REMINDERS_BANNER_DISMISSED, value)

  private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
    store.edit { it[key] = value }
  }

  private fun LocalTime.toMinuteOfDay(): Int = hour * 60 + minute

  private inline fun <reified E : Enum<E>> enumOrDefault(raw: String?, default: E): E =
    raw?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default

  private companion object {
    val ONBOARDED = booleanPreferencesKey("onboarded")
    val WEIGHT_KG = intPreferencesKey("weight_kg")
    val ACTIVITY_LEVEL = stringPreferencesKey("activity_level")
    val DAILY_GOAL = intPreferencesKey("daily_goal_ml")
    val WAKE_MIN = intPreferencesKey("wake_minute_of_day")
    val SLEEP_MIN = intPreferencesKey("sleep_minute_of_day")
    val REMINDER_MODE = stringPreferencesKey("reminder_mode")
    val INTERVAL_MINUTES = intPreferencesKey("interval_minutes")
    val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
    val QUICK_AMOUNTS = stringPreferencesKey("quick_amounts_ml")
    val UNIT = stringPreferencesKey("unit")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val REMINDERS_BANNER_DISMISSED = booleanPreferencesKey("reminders_banner_dismissed")
  }
}
