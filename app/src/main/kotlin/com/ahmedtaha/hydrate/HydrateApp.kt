package com.ahmedtaha.hydrate

import android.app.Application
import com.ahmedtaha.hydrate.reminder.createReminderChannel
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class HydrateApp : Application() {
  override fun onCreate() {
    super.onCreate()
    createReminderChannel(this)
  }
}
