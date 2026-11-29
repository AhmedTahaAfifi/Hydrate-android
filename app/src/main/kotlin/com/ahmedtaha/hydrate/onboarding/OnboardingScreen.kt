package com.ahmedtaha.hydrate.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahmedtaha.hydrate.R
import com.ahmedtaha.hydrate.core.designsystem.ActionButtonRow
import com.ahmedtaha.hydrate.core.designsystem.ChipGroup
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.core.designsystem.LocalVolumeUnit
import com.ahmedtaha.hydrate.core.designsystem.NumberField
import com.ahmedtaha.hydrate.core.designsystem.TimeRow
import com.ahmedtaha.hydrate.core.designsystem.VolumeField
import com.ahmedtaha.hydrate.core.designsystem.formatDigits
import com.ahmedtaha.hydrate.core.designsystem.formatNumber
import com.ahmedtaha.hydrate.core.designsystem.mlToUnit
import com.ahmedtaha.hydrate.core.designsystem.toIntIn
import com.ahmedtaha.hydrate.core.designsystem.toMlKeeping
import com.ahmedtaha.hydrate.core.designsystem.volumeSymbol
import com.ahmedtaha.hydrate.goal.EditDailyGoal
import com.ahmedtaha.hydrate.settings.ActivityLevel
import com.ahmedtaha.hydrate.settings.Settings
import com.ahmedtaha.hydrate.settings.labelRes
import java.time.LocalTime

/**
 * Returns a request for POST_NOTIFICATIONS on API 33+ (older versions grant it at install). The
 * result goes to the latest [onResult], and the launcher is registered under a saved key, so a
 * result that arrives after the activity is recreated still lands.
 */
@Composable
fun rememberNotificationPermissionRequest(onResult: (granted: Boolean) -> Unit): () -> Unit {
  val currentOnResult by rememberUpdatedState(onResult)
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return { currentOnResult(true) }
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { currentOnResult(it) }
  return { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
}

@Composable
fun OnboardingScreen(
  modifier: Modifier = Modifier,
  viewModel: OnboardingViewModel = hiltViewModel(),
  // A seam so tests can grant or deny without the system dialog.
  requestNotificationPermission: @Composable (onResult: (Boolean) -> Unit) -> () -> Unit = { rememberNotificationPermissionRequest(it) },
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  // Granted or denied, onboarding carries on; denial only shows Today's banner (issue #10).
  val requestPermission = requestNotificationPermission { viewModel.next() }
  BackHandler(enabled = state.step != OnboardingStep.entries.first()) { viewModel.back() }
  OnboardingContent(
    state = state,
    onWeightChange = viewModel::onWeightChange,
    onActivityLevelChange = viewModel::onActivityLevelChange,
    onWakeTimeChange = viewModel::onWakeTimeChange,
    onSleepTimeChange = viewModel::onSleepTimeChange,
    onGoalChange = viewModel::onGoalChange,
    onNext = viewModel::next,
    onSkip = viewModel::skip,
    onEnableReminders = requestPermission,
    modifier = modifier,
  )
}

@Composable
internal fun OnboardingContent(
  state: OnboardingUiState,
  onWeightChange: (Int) -> Unit,
  onActivityLevelChange: (ActivityLevel) -> Unit,
  onWakeTimeChange: (LocalTime) -> Unit,
  onSleepTimeChange: (LocalTime) -> Unit,
  onGoalChange: (Int) -> Unit,
  onNext: () -> Unit,
  onSkip: () -> Unit,
  onEnableReminders: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val answers = state.answers
  when (state.step) {
    OnboardingStep.YOU -> {
      var weightText by rememberSaveable { mutableStateOf(formatDigits(answers.weightKg)) }
      val valid = weightText.toIntIn(Settings.VALID_WEIGHT_KG) != null
      StepLayout(state, primaryEnabled = valid, onPrimary = onNext, onSkip = onSkip, modifier = modifier) {
        NumberField(
          value = weightText,
          onValueChange = { text ->
            weightText = text
            text.toIntIn(Settings.VALID_WEIGHT_KG)?.let(onWeightChange)
          },
          label = stringResource(R.string.settings_weight_label),
          range = Settings.VALID_WEIGHT_KG,
          errorRes = R.string.settings_weight_range_error,
          onDone = { if (valid) onNext() },
        )
        ChipGroup(
          label = stringResource(R.string.settings_activity_level_label),
          options = ActivityLevel.entries,
          selected = answers.activityLevel,
          onSelect = onActivityLevelChange,
        ) {
          stringResource(it.labelRes())
        }
      }
    }
    OnboardingStep.YOUR_DAY ->
      StepLayout(state, primaryEnabled = true, onPrimary = onNext, onSkip = onSkip, modifier = modifier) {
        TimeRow(stringResource(R.string.settings_wake_time), answers.wakeTime, onWakeTimeChange)
        TimeRow(stringResource(R.string.settings_sleep_time), answers.sleepTime, onSleepTimeChange)
      }
    // The permission is asked only from this explainer's button, never from Skip (issue #10).
    OnboardingStep.REMINDERS ->
      StepLayout(state, primaryEnabled = true, onPrimary = onEnableReminders, onSkip = onSkip, modifier = modifier) {}
    OnboardingStep.YOUR_GOAL -> {
      val unit = LocalVolumeUnit.current
      var goalText by rememberSaveable(answers.resolvedGoalMl, unit) { mutableStateOf(formatDigits(mlToUnit(answers.resolvedGoalMl, unit))) }
      val goal = goalText.toMlKeeping(answers.resolvedGoalMl, EditDailyGoal.VALID_GOAL_ML, unit)
      val start = {
        if (goal != null) {
          if (goal != answers.resolvedGoalMl) onGoalChange(goal)
          onNext()
        }
      }
      StepLayout(state, primaryEnabled = goal != null && !state.finishing, onPrimary = start, onSkip = onSkip, modifier = modifier) {
        VolumeField(
          value = goalText,
          onValueChange = { goalText = it },
          label = stringResource(R.string.settings_daily_goal_label, volumeSymbol(unit)),
          mlRange = EditDailyGoal.VALID_GOAL_ML,
          unit = unit,
          onDone = start,
        )
      }
    }
  }
}

/** Step counter, title, explainer and [fields] above a Skip / primary action row. */
@Composable
private fun StepLayout(
  state: OnboardingUiState,
  primaryEnabled: Boolean,
  onPrimary: () -> Unit,
  onSkip: () -> Unit,
  modifier: Modifier = Modifier,
  fields: @Composable ColumnScope.() -> Unit,
) {
  Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    // Outside the bottom-bar Scaffold, so the screen applies system-bar and IME insets itself.
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp)) {
      Text(
        stringResource(R.string.onboarding_step, formatNumber(state.step.ordinal + 1), formatNumber(OnboardingStep.entries.size)),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Text(
          stringResource(state.step.title),
          style = MaterialTheme.typography.headlineMedium,
          fontWeight = FontWeight.ExtraBold,
          modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(state.step.body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        fields()
      }
      ActionButtonRow(
        modifier = Modifier.padding(top = 16.dp),
        secondary = {
          TextButton(onClick = onSkip, enabled = !state.finishing, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.onboarding_skip))
          }
        },
        primary = {
          Button(onClick = onPrimary, enabled = primaryEnabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(state.step.primary))
          }
        },
      )
    }
  }
}

@Preview(showBackground = true, heightDp = 844, widthDp = 390, name = "You")
@Preview(showBackground = true, heightDp = 844, widthDp = 390, name = "Your goal")
@Composable
private fun OnboardingContentPreview() {
  HydrateTheme {
    OnboardingContent(
      state = OnboardingUiState(step = OnboardingStep.YOUR_GOAL),
      onWeightChange = {},
      onActivityLevelChange = {},
      onWakeTimeChange = {},
      onSleepTimeChange = {},
      onGoalChange = {},
      onNext = {},
      onSkip = {},
      onEnableReminders = {},
    )
  }
}
