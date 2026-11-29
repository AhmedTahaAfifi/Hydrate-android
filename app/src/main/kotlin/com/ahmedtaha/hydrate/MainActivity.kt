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
import com.ahmedtaha.hydrate.core.designsystem.defaultVolumeUnit
import com.ahmedtaha.hydrate.navigation.AppGate
import com.ahmedtaha.hydrate.navigation.HydrateNavigation
import com.ahmedtaha.hydrate.onboarding.OnboardingScreen
import com.ahmedtaha.hydrate.reminder.ReminderScheduler
import com.ahmedtaha.hydrate.settings.SettingsRepository
import com.ahmedtaha.hydrate.settings.VolumeUnit
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject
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
    val onboardingUnit = defaultVolumeUnit(Locale.getDefault())
    setContent {
      // Null until DataStore loads; AppGate composes nothing until then, so no screen flashes.
      val current by remember { settings.settings }.collectAsStateWithLifecycle(initialValue = null)
      val loadedSettings = current
      val unit =
        when {
          loadedSettings == null -> VolumeUnit.ML
          loadedSettings.onboarded -> loadedSettings.unit
          else -> onboardingUnit
        }
      HydrateTheme(dynamicColor = loadedSettings?.dynamicColor == true, unit = unit) {
        AppGate(onboarded = loadedSettings?.onboarded, onboarding = { OnboardingScreen() }, app = { HydrateNavigation() })
      }
    }
  }
}
