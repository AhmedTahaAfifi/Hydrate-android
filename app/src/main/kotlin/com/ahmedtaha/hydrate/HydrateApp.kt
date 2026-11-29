package com.ahmedtaha.hydrate

import android.app.Application
import com.ahmedtaha.hydrate.reminder.createNotificationChannels
import com.ahmedtaha.hydrate.widget.WidgetRefresher
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@HiltAndroidApp
class HydrateApp : Application() {
  @Inject lateinit var widgetRefresher: WidgetRefresher

  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  override fun onCreate() {
    super.onCreate()
    createNotificationChannels(this)
    widgetRefresher.start(appScope)
  }
}
