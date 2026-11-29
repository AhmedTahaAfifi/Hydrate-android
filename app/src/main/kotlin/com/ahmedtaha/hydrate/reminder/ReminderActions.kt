package com.ahmedtaha.hydrate.reminder

import android.content.Context
import com.ahmedtaha.hydrate.intake.IntakeSource
import com.ahmedtaha.hydrate.intake.RecordIntake
import com.ahmedtaha.hydrate.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Handles Reminder notification actions without opening the app. */
class ReminderActions
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val recordIntake: RecordIntake,
  private val scheduler: ReminderScheduler,
  private val settings: SettingsRepository,
) {
  /** Records an Intake from the notification and replaces the Reminder with a brief confirmation. */
  suspend fun record(amountMl: Int) {
    if (amountMl !in RecordIntake.VALID_AMOUNT_ML) return
    recordIntake(amountMl, IntakeSource.NOTIFICATION)
    postAddedConfirmation(context, amountMl, settings.current().unit)
  }

  /** Cancels the Reminder notification and snoozes the next Reminder by 15 minutes. */
  suspend fun snooze() {
    cancelReminderNotification(context)
    scheduler.snooze()
  }
}
