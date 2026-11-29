package com.ahmedtaha.hydrate

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.navigation.HydrateNavigation
import com.ahmedtaha.hydrate.reminder.ReminderScheduler
import com.ahmedtaha.hydrate.settings.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
  @Inject lateinit var scheduler: ReminderScheduler
  @Inject lateinit var settings: SettingsRepository

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // App start + settings-change reschedule triggers (DESIGN.md §2.1). Kept out of
    // Application.onCreate so Robolectric tests don't run it against the real graph.
    lifecycleScope.launch { scheduler.followSettings() }
    enableEdgeToEdge()
    setContent {
      // ponytail: first frame uses the static palette until DataStore loads; a flash only for dynamic-color users.
      val dynamicColor by remember { settings.settings.map { it.dynamicColor } }.collectAsStateWithLifecycle(false)
      HydrateTheme(dynamicColor = dynamicColor) { HydrateNavigation() }
    }
  }
}
