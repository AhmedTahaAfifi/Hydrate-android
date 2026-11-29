package com.ahmedtaha.hydrate.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahmedtaha.hydrate.R
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.goal.EditDailyGoal
import java.text.NumberFormat

private val VALID_WEIGHT_KG = 20..300

private fun formatInt(n: Int): String = NumberFormat.getIntegerInstance().format(n)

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
  modifier: Modifier = Modifier,
) {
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
    )
    DailyGoalSection(
      dailyGoalMl = state.dailyGoalMl,
      suggestedGoalMl = state.suggestedGoalMl,
      onGoalChange = onGoalChange,
    )
    BodyProfileSection(
      weightKg = state.weightKg,
      activityLevel = state.activityLevel,
      onWeightChange = onWeightChange,
      onActivityLevelChange = onActivityLevelChange,
    )
  }
}

@Composable
private fun DailyGoalSection(
  dailyGoalMl: Int,
  suggestedGoalMl: Int,
  onGoalChange: (Int) -> Unit,
) {
  val focusManager = LocalFocusManager.current
  var goalText by rememberSaveable(dailyGoalMl) { mutableStateOf(dailyGoalMl.toString()) }
  val parsedGoal = goalText.toIntOrNull()?.takeIf { it in EditDailyGoal.VALID_GOAL_ML }
  val canSave = parsedGoal != null && parsedGoal != dailyGoalMl

  fun saveGoal() {
    if (canSave) {
      onGoalChange(parsedGoal)
      focusManager.clearFocus()
    }
  }

  SectionCard(title = stringResource(R.string.settings_daily_goal_title)) {
    OutlinedTextField(
      value = goalText,
      onValueChange = { new -> goalText = new.filter(Char::isDigit).take(5) },
      label = { Text(stringResource(R.string.settings_daily_goal_label)) },
      singleLine = true,
      isError = goalText.isNotEmpty() && parsedGoal == null,
      supportingText =
        if (goalText.isNotEmpty() && parsedGoal == null) {
          { Text(stringResource(R.string.settings_daily_goal_range_error, formatInt(EditDailyGoal.VALID_GOAL_ML.first), formatInt(EditDailyGoal.VALID_GOAL_ML.last))) }
        } else {
          null
        },
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
      keyboardActions = KeyboardActions(onDone = { saveGoal() }),
      modifier = Modifier.fillMaxWidth(),
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TextButton(
        onClick = { goalText = suggestedGoalMl.toString() },
        modifier = Modifier.weight(1f, fill = false).heightIn(min = 48.dp),
      ) {
        Text(stringResource(R.string.settings_recalculate_from_profile))
      }
      Button(
        onClick = ::saveGoal,
        enabled = canSave,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(stringResource(R.string.settings_save))
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BodyProfileSection(
  weightKg: Int,
  activityLevel: ActivityLevel,
  onWeightChange: (Int) -> Unit,
  onActivityLevelChange: (ActivityLevel) -> Unit,
) {
  val focusManager = LocalFocusManager.current
  var weightText by rememberSaveable(weightKg) { mutableStateOf(weightKg.toString()) }
  var submittedWeight by remember(weightKg) { mutableStateOf<Int?>(null) }
  val parsedWeight = weightText.toIntOrNull()?.takeIf { it in VALID_WEIGHT_KG }

  fun commitWeight() {
    val valid = parsedWeight ?: return
    if (valid != weightKg && valid != submittedWeight) {
      submittedWeight = valid
      onWeightChange(valid)
    }
  }

  SectionCard(title = stringResource(R.string.settings_body_profile_title)) {
    OutlinedTextField(
      value = weightText,
      onValueChange = { new ->
        weightText = new.filter(Char::isDigit).take(3)
        submittedWeight = null
      },
      label = { Text(stringResource(R.string.settings_weight_label)) },
      singleLine = true,
      isError = weightText.isNotEmpty() && parsedWeight == null,
      supportingText =
        if (weightText.isNotEmpty() && parsedWeight == null) {
          { Text(stringResource(R.string.settings_weight_range_error, formatInt(VALID_WEIGHT_KG.first), formatInt(VALID_WEIGHT_KG.last))) }
        } else {
          null
        },
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
      keyboardActions =
        KeyboardActions(
          onDone = {
            commitWeight()
            focusManager.clearFocus()
          }
        ),
      modifier =
        Modifier.fillMaxWidth().onFocusChanged { focus ->
          if (!focus.isFocused) commitWeight()
        },
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        stringResource(R.string.settings_activity_level_label),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ActivityLevel.entries.forEach { level ->
          FilterChip(
            selected = activityLevel == level,
            onClick = { onActivityLevelChange(level) },
            label = { Text(stringResource(level.labelRes())) },
            modifier = Modifier.heightIn(min = 48.dp),
          )
        }
      }
    }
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
      Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      content()
    }
  }
}

@StringRes
private fun ActivityLevel.labelRes(): Int =
  when (this) {
    ActivityLevel.LOW -> R.string.activity_level_low
    ActivityLevel.MODERATE -> R.string.activity_level_moderate
    ActivityLevel.HIGH -> R.string.activity_level_high
  }

@Preview(showBackground = true, heightDp = 844, widthDp = 390)
@Composable
private fun SettingsContentPreview() {
  HydrateTheme {
    SettingsContent(
      state = SettingsUiState(dailyGoalMl = 2500, weightKg = 70, activityLevel = ActivityLevel.MODERATE),
      onGoalChange = {},
      onWeightChange = {},
      onActivityLevelChange = {},
    )
  }
}
