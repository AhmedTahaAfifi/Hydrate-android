package com.ahmedtaha.hydrate.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahmedtaha.hydrate.R
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.core.designsystem.formatDigits
import com.ahmedtaha.hydrate.core.designsystem.formatNumber
import com.ahmedtaha.hydrate.goal.EditDailyGoal
import com.ahmedtaha.hydrate.settings.ActivityLevel
import com.ahmedtaha.hydrate.settings.ChipGroup
import com.ahmedtaha.hydrate.settings.NumberField
import com.ahmedtaha.hydrate.settings.SettingsViewModel
import com.ahmedtaha.hydrate.settings.TimeRow
import com.ahmedtaha.hydrate.settings.labelRes
import com.ahmedtaha.hydrate.settings.toIntIn
import java.time.LocalTime

/** Asks for POST_NOTIFICATIONS; a seam so tests can grant or deny without a system dialog. */
fun interface NotificationPermissionRequester {
  fun request(onResult: (granted: Boolean) -> Unit)
}

/** Requests the permission on API 33+; older versions grant notifications at install. */
@Composable
fun rememberNotificationPermissionRequester(): NotificationPermissionRequester {
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return remember { NotificationPermissionRequester { it(true) } }
  var pending by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
  val launcher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      pending?.invoke(granted)
      pending = null
    }
  return remember(launcher) {
    NotificationPermissionRequester { onResult ->
      pending = onResult
      launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }
}

@Composable
fun OnboardingScreen(
  modifier: Modifier = Modifier,
  viewModel: OnboardingViewModel = hiltViewModel(),
  permissionRequester: NotificationPermissionRequester = rememberNotificationPermissionRequester(),
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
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
    // Granted or denied, onboarding carries on; denial only shows Today's banner (issue #10).
    onEnableReminders = { permissionRequester.request { viewModel.next() } },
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
      val valid = weightText.toIntIn(SettingsViewModel.VALID_WEIGHT_KG) != null
      StepLayout(state, primaryEnabled = valid, onPrimary = onNext, onSkip = onSkip, modifier = modifier) {
        NumberField(
          value = weightText,
          onValueChange = { text ->
            weightText = text
            text.toIntIn(SettingsViewModel.VALID_WEIGHT_KG)?.let(onWeightChange)
          },
          label = stringResource(R.string.settings_weight_label),
          range = SettingsViewModel.VALID_WEIGHT_KG,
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
      var goalText by rememberSaveable { mutableStateOf(formatDigits(answers.resolvedGoalMl)) }
      val goal = goalText.toIntIn(EditDailyGoal.VALID_GOAL_ML)
      val start = {
        if (goal != null) {
          onGoalChange(goal)
          onNext()
        }
      }
      StepLayout(state, primaryEnabled = goal != null && !state.finishing, onPrimary = start, onSkip = onSkip, modifier = modifier) {
        NumberField(
          value = goalText,
          onValueChange = { goalText = it },
          label = stringResource(R.string.settings_daily_goal_label),
          range = EditDailyGoal.VALID_GOAL_ML,
          errorRes = R.string.settings_ml_range_error,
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
        Text(stringResource(state.step.titleRes()), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        Text(stringResource(state.step.bodyRes()), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        fields()
      }
      Row(
        Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(onClick = onSkip, enabled = !state.finishing, modifier = Modifier.heightIn(min = 48.dp)) {
          Text(stringResource(R.string.onboarding_skip))
        }
        Button(onClick = onPrimary, enabled = primaryEnabled, modifier = Modifier.heightIn(min = 48.dp)) {
          Text(stringResource(state.step.primaryRes()))
        }
      }
    }
  }
}

private fun OnboardingStep.titleRes(): Int =
  when (this) {
    OnboardingStep.YOU -> R.string.onboarding_you_title
    OnboardingStep.YOUR_DAY -> R.string.onboarding_day_title
    OnboardingStep.REMINDERS -> R.string.onboarding_reminders_title
    OnboardingStep.YOUR_GOAL -> R.string.onboarding_goal_title
  }

private fun OnboardingStep.bodyRes(): Int =
  when (this) {
    OnboardingStep.YOU -> R.string.onboarding_you_body
    OnboardingStep.YOUR_DAY -> R.string.onboarding_day_body
    OnboardingStep.REMINDERS -> R.string.onboarding_reminders_body
    OnboardingStep.YOUR_GOAL -> R.string.onboarding_goal_body
  }

private fun OnboardingStep.primaryRes(): Int =
  when (this) {
    OnboardingStep.YOU,
    OnboardingStep.YOUR_DAY -> R.string.onboarding_next
    OnboardingStep.REMINDERS -> R.string.onboarding_reminders_enable
    OnboardingStep.YOUR_GOAL -> R.string.onboarding_start
  }

@Preview(showBackground = true, heightDp = 844, widthDp = 390)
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
