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

/** Thin shell: all logic lives in [ReminderScheduler.onAlarm], which is unit-tested. */
class AlarmReceiver : BroadcastReceiver() {
  @EntryPoint
  @InstallIn(SingletonComponent::class)
  interface Deps {
    fun scheduler(): ReminderScheduler
  }

  override fun onReceive(context: Context, intent: Intent) {
    val pending = goAsync()
    val scheduler = EntryPointAccessors.fromApplication(context, Deps::class.java).scheduler()
    CoroutineScope(Dispatchers.Default).launch {
      try {
        scheduler.onAlarm()
      } finally {
        pending.finish()
      }
    }
  }
}
