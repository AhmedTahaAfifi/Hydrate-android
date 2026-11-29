package com.ahmedtaha.hydrate.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Thin shell: all logic lives in [ReminderActions], which is unit-tested. */
class NotificationActionReceiver : BroadcastReceiver() {
  @EntryPoint
  @InstallIn(SingletonComponent::class)
  interface Deps {
    fun actions(): ReminderActions
  }

  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action
    // Amount travels with the button so the Intake matches its label; ReminderActions validates it.
    val amountMl = intent.getIntExtra(EXTRA_AMOUNT_ML, 0)
    if (action != ACTION_RECORD && action != ACTION_SNOOZE) return
    val pending = goAsync()
    val actions = EntryPointAccessors.fromApplication(context, Deps::class.java).actions()
    CoroutineScope(Dispatchers.Default).launch {
      try {
        when (action) {
          ACTION_RECORD -> actions.record(amountMl)
          ACTION_SNOOZE -> actions.snooze()
        }
      } finally {
        pending.finish()
      }
    }
  }

  companion object {
    const val ACTION_RECORD = "com.ahmedtaha.hydrate.reminder.ACTION_RECORD"
    const val ACTION_SNOOZE = "com.ahmedtaha.hydrate.reminder.ACTION_SNOOZE"
    const val EXTRA_AMOUNT_ML = "amount_ml"
  }
}
