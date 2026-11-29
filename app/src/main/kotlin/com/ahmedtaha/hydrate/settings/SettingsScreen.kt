package com.ahmedtaha.hydrate.settings

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.ahmedtaha.hydrate.core.designsystem.symbolRes
import com.ahmedtaha.hydrate.core.designsystem.toIntIn
import com.ahmedtaha.hydrate.core.designsystem.toMlKeeping
import com.ahmedtaha.hydrate.core.designsystem.volumeSymbol
import com.ahmedtaha.hydrate.goal.EditDailyGoal
import com.ahmedtaha.hydrate.intake.RecordIntake
import java.time.LocalTime

// ponytail: fixed choices instead of free input (60 min is the default); a stored value outside them is shown as an extra chip.
private val INTERVAL_CHOICES_MIN = listOf(30, 45, 60, 90, 120)

@Composable
fun SettingsScreen(modifier: Modifier = Modifier, viewModel: SettingsViewModel = hiltViewModel()) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val current = state
  if (current == null) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
  } else {
    SettingsContent(
      state = current,
      onGoalChange = viewModel::onGoalChange,
      onWeightChange = viewModel::onWeightChange,
      onActivityLevelChange = viewModel::onActivityLevelChange,
      onWakeTimeChange = viewModel::onWakeTimeChange,
      onSleepTimeChange = viewModel::onSleepTimeChange,
      onQuickAmountsChange = viewModel::onQuickAmountsChange,
      onReminderModeChange = viewModel::onReminderModeChange,
      onIntervalChange = viewModel::onIntervalChange,
      onRemindersEnabledChange = viewModel::onRemindersEnabledChange,
      onUnitChange = viewModel::onUnitChange,
      onDynamicColorChange = viewModel::onDynamicColorChange,
      modifier = modifier,
    )
  }
}

@Composable
internal fun SettingsContent(
  state: SettingsUiState,
  onGoalChange: (Int) -> Unit,
  onWeightChange: (Int) -> Unit,
  onActivityLevelChange: (ActivityLevel) -> Unit,
  onWakeTimeChange: (LocalTime) -> Unit,
  onSleepTimeChange: (LocalTime) -> Unit,
  onQuickAmountsChange: (List<Int>) -> Unit,
  onReminderModeChange: (ReminderMode) -> Unit,
  onIntervalChange: (Int) -> Unit,
  onRemindersEnabledChange: (Boolean) -> Unit,
  onUnitChange: (VolumeUnit) -> Unit,
  onDynamicColorChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val settings = state.settings
  Column(
    modifier =
      modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    Text(
      stringResource(R.string.tab_settings),
      style = MaterialTheme.typography.headlineMedium,
      fontWeight = FontWeight.ExtraBold,
      modifier = Modifier.semantics { heading() },
    )
    DailyGoalSection(
      dailyGoalMl = state.dailyGoalMl,
      suggestedGoalMl = state.suggestedGoalMl,
      onGoalChange = onGoalChange,
    )
    BodyProfileSection(
      weightKg = settings.weightKg,
      activityLevel = settings.activityLevel,
      onWeightChange = onWeightChange,
      onActivityLevelChange = onActivityLevelChange,
    )
    SectionCard(title = stringResource(R.string.settings_awake_window_title)) {
      TimeRow(stringResource(R.string.settings_wake_time), settings.wakeTime, onWakeTimeChange)
      TimeRow(stringResource(R.string.settings_sleep_time), settings.sleepTime, onSleepTimeChange)
    }
    QuickAmountsSection(amountsMl = settings.quickAmountsMl, onQuickAmountsChange = onQuickAmountsChange)
    SectionCard(title = stringResource(R.string.settings_units_title)) {
      ChipGroup(
        label = null,
        options = VolumeUnit.entries,
        selected = settings.unit,
        onSelect = onUnitChange,
      ) {
        stringResource(it.symbolRes())
      }
    }
    RemindersSection(
      enabled = settings.remindersEnabled,
      mode = settings.reminderMode,
      intervalMinutes = settings.intervalMinutes,
      onEnabledChange = onRemindersEnabledChange,
      onModeChange = onReminderModeChange,
      onIntervalChange = onIntervalChange,
    )
    // Dynamic color needs Material You (API 31+); HydrateTheme ignores it below that.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      SectionCard(title = stringResource(R.string.settings_appearance_title)) {
        SwitchRow(stringResource(R.string.settings_dynamic_color), settings.dynamicColor, onDynamicColorChange)
      }
    }
  }
}

@Composable
private fun DailyGoalSection(
  dailyGoalMl: Int,
  suggestedGoalMl: Int,
  onGoalChange: (Int) -> Unit,
) {
  val unit = LocalVolumeUnit.current
  val focusManager = LocalFocusManager.current
  var goalText by rememberSaveable(dailyGoalMl, unit) { mutableStateOf(formatDigits(mlToUnit(dailyGoalMl, unit))) }
  var recalculated by rememberSaveable(dailyGoalMl, suggestedGoalMl, unit) { mutableStateOf(false) }
  val targetGoal =
    if (recalculated) {
      suggestedGoalMl
    } else {
      goalText.toMlKeeping(dailyGoalMl, EditDailyGoal.VALID_GOAL_ML, unit)
    }
  val canSave = targetGoal != null && targetGoal != dailyGoalMl

  fun saveGoal() {
    if (canSave) {
      onGoalChange(targetGoal)
      focusManager.clearFocus()
    }
  }

  SectionCard(title = stringResource(R.string.settings_daily_goal_title)) {
    VolumeField(
      value = goalText,
      onValueChange = {
        goalText = it
        recalculated = false
      },
      label = stringResource(R.string.settings_daily_goal_label, volumeSymbol(unit)),
      mlRange = EditDailyGoal.VALID_GOAL_ML,
      unit = unit,
      onDone = ::saveGoal,
    )
    ActionButtonRow(
      secondary = {
        TextButton(
          onClick = {
            goalText = formatDigits(mlToUnit(suggestedGoalMl, unit))
            recalculated = true
          },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(stringResource(R.string.settings_recalculate_from_profile))
        }
      },
      primary = {
        Button(
          onClick = ::saveGoal,
          enabled = canSave,
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(stringResource(R.string.settings_save))
        }
      },
    )
  }
}

@Composable
private fun BodyProfileSection(
  weightKg: Int,
  activityLevel: ActivityLevel,
  onWeightChange: (Int) -> Unit,
  onActivityLevelChange: (ActivityLevel) -> Unit,
) {
  val focusManager = LocalFocusManager.current
  var weightText by rememberSaveable(weightKg) { mutableStateOf(formatDigits(weightKg)) }
  var submittedWeight by remember(weightKg) { mutableStateOf<Int?>(null) }

  fun commitWeight() {
    val valid = weightText.toIntIn(Settings.VALID_WEIGHT_KG) ?: return
    if (valid != weightKg && valid != submittedWeight) {
      submittedWeight = valid
      onWeightChange(valid)
    }
  }

  SectionCard(title = stringResource(R.string.settings_body_profile_title)) {
    NumberField(
      value = weightText,
      onValueChange = {
        weightText = it
        submittedWeight = null
      },
      label = stringResource(R.string.settings_weight_label),
      range = Settings.VALID_WEIGHT_KG,
      errorRes = R.string.settings_weight_range_error,
      onDone = {
        commitWeight()
        focusManager.clearFocus()
      },
      modifier = Modifier.onFocusChanged { focus -> if (!focus.isFocused) commitWeight() },
    )
    ChipGroup(
      label = stringResource(R.string.settings_activity_level_label),
      options = ActivityLevel.entries,
      selected = activityLevel,
      onSelect = onActivityLevelChange,
    ) {
      stringResource(it.labelRes())
    }
  }
}

/** Three fields; saved together on Done or focus loss once every amount is a valid Intake amount. */
@Composable
private fun QuickAmountsSection(amountsMl: List<Int>, onQuickAmountsChange: (List<Int>) -> Unit) {
  val unit = LocalVolumeUnit.current
  val focusManager = LocalFocusManager.current
  // ponytail: plain remember, so an unsaved or invalid edit is lost on rotation; rememberSaveable with a list Saver if that bites.
  val texts = remember(amountsMl, unit) { amountsMl.map { mutableStateOf(formatDigits(mlToUnit(it, unit))) } }
  // Done clears focus, which commits again before DataStore echoes the new amounts back.
  var submitted by remember(amountsMl, unit) { mutableStateOf<List<Int>?>(null) }

  fun commit() {
    val parsed =
      texts.mapIndexed { i, t ->
        t.value.toMlKeeping(amountsMl[i], RecordIntake.VALID_AMOUNT_ML, unit) ?: return
      }
    if (parsed != amountsMl && parsed != submitted) {
      submitted = parsed
      onQuickAmountsChange(parsed)
    }
  }

  SectionCard(title = stringResource(R.string.settings_quick_amounts_title)) {
    texts.forEachIndexed { i, text ->
      VolumeField(
        value = text.value,
        onValueChange = { text.value = it },
        label = stringResource(R.string.settings_quick_amount_label, formatNumber(i + 1), volumeSymbol(unit)),
        mlRange = RecordIntake.VALID_AMOUNT_ML,
        unit = unit,
        onDone = {
          commit()
          focusManager.clearFocus()
        },
        modifier = Modifier.onFocusChanged { focus -> if (!focus.isFocused) commit() },
      )
    }
  }
}

@Composable
private fun RemindersSection(
  enabled: Boolean,
  mode: ReminderMode,
  intervalMinutes: Int,
  onEnabledChange: (Boolean) -> Unit,
  onModeChange: (ReminderMode) -> Unit,
  onIntervalChange: (Int) -> Unit,
) {
  SectionCard(title = stringResource(R.string.settings_reminders_title)) {
    SwitchRow(stringResource(R.string.settings_reminders_enabled), enabled, onEnabledChange)
    ChipGroup(
      label = stringResource(R.string.settings_reminder_mode_label),
      options = ReminderMode.entries,
      selected = mode,
      onSelect = onModeChange,
    ) {
      stringResource(it.labelRes())
    }
    if (mode == ReminderMode.INTERVAL) {
      ChipGroup(
        label = stringResource(R.string.settings_interval_label),
        options = (INTERVAL_CHOICES_MIN + intervalMinutes).distinct().sorted(),
        selected = intervalMinutes,
        onSelect = onIntervalChange,
      ) {
        stringResource(R.string.settings_interval_minutes, formatNumber(it))
      }
    }
  }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
  Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    Switch(checked = checked, onCheckedChange = null)
  }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    tonalElevation = 0.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.semantics { heading() },
      )
      content()
    }
  }
}

@StringRes
internal fun ActivityLevel.labelRes(): Int =
  when (this) {
    ActivityLevel.LOW -> R.string.activity_level_low
    ActivityLevel.MODERATE -> R.string.activity_level_moderate
    ActivityLevel.HIGH -> R.string.activity_level_high
  }

@StringRes
private fun ReminderMode.labelRes(): Int =
  when (this) {
    ReminderMode.PACED -> R.string.reminder_mode_paced
    ReminderMode.INTERVAL -> R.string.reminder_mode_interval
  }

@Preview(showBackground = true, heightDp = 1400, widthDp = 390)
@Composable
private fun SettingsContentPreview() {
  HydrateTheme {
    SettingsContent(
      state = SettingsUiState(dailyGoalMl = 2500, settings = Settings(reminderMode = ReminderMode.INTERVAL)),
      onGoalChange = {},
      onWeightChange = {},
      onActivityLevelChange = {},
      onWakeTimeChange = {},
      onSleepTimeChange = {},
      onQuickAmountsChange = {},
      onReminderModeChange = {},
      onIntervalChange = {},
      onRemindersEnabledChange = {},
      onUnitChange = {},
      onDynamicColorChange = {},
    )
  }
}
