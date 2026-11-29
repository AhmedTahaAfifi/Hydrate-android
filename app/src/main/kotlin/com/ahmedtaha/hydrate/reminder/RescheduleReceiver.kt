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

/** Thin shell: reschedules the pending Reminder on boot, time, and time-zone changes. */
class RescheduleReceiver : BroadcastReceiver() {
  @EntryPoint
  @InstallIn(SingletonComponent::class)
  interface Deps {
    fun scheduler(): ReminderScheduler
  }

  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action !in ACTIONS) return
    val pending = goAsync()
    val scheduler = EntryPointAccessors.fromApplication(context, Deps::class.java).scheduler()
    CoroutineScope(Dispatchers.Default).launch {
      try {
        scheduler.reschedule()
      } finally {
        pending.finish()
      }
    }
  }

  private companion object {
    val ACTIONS =
      setOf(
        Intent.ACTION_BOOT_COMPLETED,
        Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED,
      )
  }
}
