package com.ahmedtaha.hydrate

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.navigation.HydrateNavigation
import com.ahmedtaha.hydrate.reminder.ReminderScheduler
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
  @Inject lateinit var scheduler: ReminderScheduler

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // App start + settings-change reschedule triggers (DESIGN.md §2.1). Kept out of
    // Application.onCreate so Robolectric tests don't run it against the real graph.
    lifecycleScope.launch { scheduler.followSettings() }
    enableEdgeToEdge()
    setContent { HydrateTheme { HydrateNavigation() } }
  }
}
