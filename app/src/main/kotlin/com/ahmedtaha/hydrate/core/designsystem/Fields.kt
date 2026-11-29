package com.ahmedtaha.hydrate.core.designsystem

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ahmedtaha.hydrate.R
import com.ahmedtaha.hydrate.settings.VolumeUnit
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Parses locale digits and keeps the value only inside [range]. */
internal fun String.toIntIn(range: IntRange): Int? = parseDigits(this)?.takeIf { it in range }

/** Parses locale digits in [unit], converts to ml, and keeps the result only inside [mlRange]. */
internal fun String.toMlIn(mlRange: IntRange, unit: VolumeUnit): Int? =
  parseDigits(this)?.let { unitToMl(it, unit) }?.takeIf { it in mlRange }

/**
 * Parses locale digits in [unit] and keeps the result inside [mlRange], returning [originalMl]
 * unchanged when the entered digits still match [originalMl]'s displayed value.
 */
internal fun String.toMlKeeping(originalMl: Int, mlRange: IntRange, unit: VolumeUnit): Int? {
  val digits = parseDigits(this) ?: return null
  if (digits == mlToUnit(originalMl, unit)) return originalMl
  return unitToMl(digits, unit).takeIf { it in mlRange }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeRow(label: String, time: LocalTime, onTimeChange: (LocalTime) -> Unit) {
  var picking by rememberSaveable { mutableStateOf(false) }
  val context = LocalContext.current
  val locale = LocalConfiguration.current.locales[0]
  // Row and picker both follow the device 12/24-hour setting, not just the locale default.
  val is24Hour = DateFormat.is24HourFormat(context)
  val timeFormatter =
    remember(locale, is24Hour) {
      DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, if (is24Hour) "Hm" else "hm"), locale)
    }
  Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = label) { picking = true },
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    Text(
      time.format(timeFormatter),
      style = MaterialTheme.typography.bodyLarge,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.primary,
    )
  }
  if (picking) {
    val pickerState =
      rememberTimePickerState(time.hour, time.minute, is24Hour = is24Hour)
    AlertDialog(
      onDismissRequest = { picking = false },
      confirmButton = {
        TextButton(
          onClick = {
            picking = false
            onTimeChange(LocalTime.of(pickerState.hour, pickerState.minute))
          }
        ) {
          Text(stringResource(R.string.settings_ok))
        }
      },
      dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.settings_cancel)) } },
      title = { Text(label) },
      text = { TimePicker(pickerState) },
    )
  }
}

/** Digits-only field with an in-range check; the error names the range in locale digits. */
@Composable
internal fun NumberField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  range: IntRange,
  @StringRes errorRes: Int,
  onDone: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val invalid = value.isNotEmpty() && value.toIntIn(range) == null
  DigitsField(
    value = value,
    onValueChange = onValueChange,
    label = label,
    maxLength = range.last.toString().length,
    invalid = invalid,
    errorText = stringResource(errorRes, formatNumber(range.first), formatNumber(range.last)),
    onDone = onDone,
    modifier = modifier,
  )
}

/** Volume digits field converting whole [unit] values to ml and checking [mlRange]. */
@Composable
internal fun VolumeField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  mlRange: IntRange,
  unit: VolumeUnit,
  onDone: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val displayRange = mlRange.inUnit(unit)
  val invalid = value.isNotEmpty() && value.toMlIn(mlRange, unit) == null
  DigitsField(
    value = value,
    onValueChange = onValueChange,
    label = label,
    maxLength = displayRange.last.toString().length,
    invalid = invalid,
    errorText =
      stringResource(
        R.string.settings_volume_range_error,
        formatNumber(displayRange.first),
        formatNumber(displayRange.last),
        volumeSymbol(unit),
      ),
    onDone = onDone,
    modifier = modifier,
  )
}

@Composable
private fun DigitsField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  maxLength: Int,
  invalid: Boolean,
  errorText: String,
  onDone: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedTextField(
    value = value,
    onValueChange = { new -> onValueChange(new.filter(Char::isDigit).take(maxLength)) },
    label = { Text(label) },
    singleLine = true,
    isError = invalid,
    supportingText = if (invalid) ({ Text(errorText) }) else null,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
    keyboardActions = KeyboardActions(onDone = { onDone() }),
    modifier = modifier.fillMaxWidth(),
  )
}

@Composable
internal fun <T> ChipGroup(
  label: String?,
  options: List<T>,
  selected: T,
  onSelect: (T) -> Unit,
  optionLabel: @Composable (T) -> String,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (label != null) FieldLabel(label)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      options.forEach { option ->
        FilterChip(
          selected = option == selected,
          onClick = { onSelect(option) },
          label = { Text(optionLabel(option)) },
          modifier = Modifier.heightIn(min = 48.dp),
        )
      }
    }
  }
}

@Composable
internal fun FieldLabel(text: String) {
  Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * Places [secondary] at the start and [primary] at the end on one row when they fit; wraps
 * [primary] onto a second row aligned to the end when font scale or labels exceed the width.
 */
@Composable
internal fun ActionButtonRow(
  modifier: Modifier = Modifier,
  gap: Dp = 8.dp,
  secondary: @Composable () -> Unit,
  primary: @Composable () -> Unit,
) {
  Layout(
    modifier = modifier.fillMaxWidth(),
    content = {
      secondary()
      primary()
    },
  ) { measurables, constraints ->
    val gapPx = gap.roundToPx()
    val childConstraints = constraints.copy(minWidth = 0)
    val secondaryPlaceable = measurables[0].measure(childConstraints)
    val primaryPlaceable = measurables[1].measure(childConstraints)
    val width = constraints.maxWidth
    val fitsOneRow = secondaryPlaceable.width + gapPx + primaryPlaceable.width <= width

    if (fitsOneRow) {
      val height = maxOf(secondaryPlaceable.height, primaryPlaceable.height)
      layout(width, height) {
        secondaryPlaceable.placeRelative(0, (height - secondaryPlaceable.height) / 2)
        primaryPlaceable.placeRelative(width - primaryPlaceable.width, (height - primaryPlaceable.height) / 2)
      }
    } else {
      val height = secondaryPlaceable.height + gapPx + primaryPlaceable.height
      layout(width, height) {
        secondaryPlaceable.placeRelative(0, 0)
        primaryPlaceable.placeRelative(width - primaryPlaceable.width, secondaryPlaceable.height + gapPx)
      }
    }
  }
}
