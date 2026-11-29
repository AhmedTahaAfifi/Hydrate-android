package com.ahmedtaha.hydrate.today

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahmedtaha.hydrate.R
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.core.designsystem.LocalVolumeUnit
import com.ahmedtaha.hydrate.core.designsystem.VolumeField
import com.ahmedtaha.hydrate.core.designsystem.WaterGlass
import com.ahmedtaha.hydrate.core.designsystem.formatUnitNumber
import com.ahmedtaha.hydrate.core.designsystem.formatVolume
import com.ahmedtaha.hydrate.core.designsystem.rememberReducedMotion
import com.ahmedtaha.hydrate.core.designsystem.toMlIn
import com.ahmedtaha.hydrate.core.designsystem.volumeSymbol
import com.ahmedtaha.hydrate.intake.DayIntakes
import com.ahmedtaha.hydrate.intake.IntakeEntity
import com.ahmedtaha.hydrate.intake.IntakeSource
import com.ahmedtaha.hydrate.intake.RecordIntake
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun TodayScreen(modifier: Modifier = Modifier, viewModel: TodayViewModel = hiltViewModel()) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  val resources = LocalResources.current
  val unit by rememberUpdatedState(LocalVolumeUnit.current)
  var celebration by remember { mutableIntStateOf(0) }

  ReportNotificationsAllowed(viewModel::onNotificationsAllowedChange)

  LaunchedEffect(viewModel) {
    var snackbarJob: Job? = null
    viewModel.events.collect { event ->
      when (event) {
        is TodayEvent.IntakeAdded,
        is TodayEvent.IntakeRemoved -> {
          val message =
            when (event) {
              is TodayEvent.IntakeAdded -> resources.getString(R.string.intake_added, formatVolume(resources, event.amountMl, unit))
              is TodayEvent.IntakeRemoved -> resources.getString(R.string.intake_removed, formatVolume(resources, event.intake.amountMl, unit))
            }
          // One snackbar at a time: a new Intake replaces the previous undo (DESIGN.md §4.3).
          snackbarJob?.cancel()
          snackbarJob = launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(message, resources.getString(R.string.undo), duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) viewModel.undo(event)
          }
        }
        TodayEvent.GoalReached -> celebration++
      }
    }
  }

  Scaffold(
    modifier = modifier,
    snackbarHost = { SnackbarHost(snackbar) },
    contentWindowInsets = WindowInsets(0), // the outer bottom-bar Scaffold already applies insets
  ) { padding ->
    val current = state
    if (current == null) {
      Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    } else {
      TodayContent(
        state = current,
        celebration = celebration,
        contentPadding = padding,
        onAdd = viewModel::add,
        onDelete = viewModel::remove,
        onDismissRemindersBanner = viewModel::dismissRemindersBanner,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TodayContent(
  state: TodayUiState,
  celebration: Int,
  onAdd: (Int) -> Unit,
  onDelete: (Long) -> Unit,
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(),
  onDismissRemindersBanner: () -> Unit = {},
) {
  val dayIntakes = state.dayIntakes
  val haptic = LocalHapticFeedback.current
  val reduceMotion = rememberReducedMotion()

  // Coral pulse ×3 + strong haptic on Goal Reached (DESIGN.md §4.3).
  val pulse = remember { Animatable(0f) }
  LaunchedEffect(celebration) {
    if (celebration > 0) {
      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
      if (!reduceMotion) {
        repeat(3) {
          pulse.snapTo(0f)
          pulse.animateTo(1f, tween(1600))
        }
        pulse.snapTo(0f)
      }
    }
  }

  var showCustom by rememberSaveable { mutableStateOf(false) }
  val add: (Int) -> Unit = { ml ->
    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
    onAdd(ml)
  }

  val top = contentPadding.calculateTopPadding()
  val bottom = contentPadding.calculateBottomPadding()
  BoxWithConstraints(modifier.fillMaxSize()) {
    // Wide and short (a phone in landscape): the glass alone would fill the first screen and push
    // the Quick Amounts out of view, so it sits beside the list, scaled to the height.
    if (maxWidth > maxHeight && maxHeight < 480.dp) {
      Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(
          Modifier.weight(1f).fillMaxHeight().padding(top = top + 16.dp, bottom = bottom + 16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          GlassSummary(state, pulse.value, glassModifier = Modifier.weight(1f, fill = false).aspectRatio(GLASS_ASPECT))
        }
        LazyColumn(
          Modifier.weight(1f).fillMaxHeight(),
          contentPadding = PaddingValues(top = top + 16.dp, bottom = bottom + 16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          item { TodayHeader(dayIntakes) }
          if (state.showRemindersOffBanner) item { RemindersOffBanner(onDismissRemindersBanner) }
          item { QuickAddRow(state.quickAmountsMl, onAdd = add, onCustom = { showCustom = true }) }
          intakeItems(dayIntakes.intakes, onDelete)
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = top + 28.dp, bottom = bottom + 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        item { TodayHeader(dayIntakes) }
        if (state.showRemindersOffBanner) item { RemindersOffBanner(onDismissRemindersBanner) }
        item {
          Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            GlassSummary(state, pulse.value)
          }
        }
        item { QuickAddRow(state.quickAmountsMl, onAdd = add, onCustom = { showCustom = true }) }
        intakeItems(dayIntakes.intakes, onDelete)
      }
    }
  }

  if (showCustom) {
    CustomAmountSheet(onDismiss = { showCustom = false }, onAdd = { ml -> showCustom = false; add(ml) })
  }
}

/** Re-read on every resume: the user may have allowed or blocked notifications in system settings meanwhile. */
@Composable
private fun ReportNotificationsAllowed(onChange: (Boolean) -> Unit) {
  val context = LocalContext.current
  LifecycleResumeEffect(context) {
    onChange(NotificationManagerCompat.from(context).areNotificationsEnabled())
    onPauseOrDispose {}
  }
}

@Composable
private fun RemindersOffBanner(onDismiss: () -> Unit) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
  ) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(stringResource(R.string.reminders_off_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.reminders_off_body), style = MaterialTheme.typography.bodyMedium)
      }
      TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.reminders_off_dismiss)) }
    }
  }
}

private const val GLASS_ASPECT = 180f / 250f // WaterGlass's native size

@Composable
private fun TodayHeader(dayIntakes: DayIntakes) {
  val locale = LocalConfiguration.current.locales[0]
  val dateFormatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale) }
  Column(Modifier.fillMaxWidth()) {
    Text(
      stringResource(R.string.tab_today),
      style = MaterialTheme.typography.headlineMedium,
      fontWeight = FontWeight.ExtraBold,
      modifier = Modifier.semantics { heading() },
    )
    Text(
      dayIntakes.hydrationDay.format(dateFormatter),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

/** Glass, Progress and Goal Reached / next Reminder line; [glassModifier] lets landscape scale the glass. */
@Composable
private fun ColumnScope.GlassSummary(state: TodayUiState, pulse: Float, glassModifier: Modifier = Modifier) {
  val dayIntakes = state.dayIntakes
  val unit = LocalVolumeUnit.current
  val locale = LocalConfiguration.current.locales[0]
  val timeFormatter = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }
  val reached = dayIntakes.goalReached
  val progress = formatUnitNumber(dayIntakes.progressMl, unit)
  WaterGlass(
    modifier = glassModifier,
    progress = dayIntakes.progressMl.toFloat() / dayIntakes.goalMl,
    contentDescription = stringResource(R.string.glass_a11y, progress, formatVolume(dayIntakes.goalMl, spoken = true)),
    pulse = pulse,
  )
  Spacer(Modifier.height(14.dp))
  Text(
    stringResource(R.string.today_progress, progress, formatVolume(dayIntakes.goalMl)),
    style = MaterialTheme.typography.headlineMedium,
    fontWeight = FontWeight.ExtraBold,
    color = if (reached) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
    textAlign = TextAlign.Center,
  )
  if (reached) {
    Text(
      stringResource(R.string.goal_reached),
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.tertiary,
      textAlign = TextAlign.Center,
    )
  }
  val next = state.nextReminderAt
  if (!reached && next != null) {
    Text(
      stringResource(
        R.string.next_reminder,
        next.atZone(ZoneId.systemDefault()).format(timeFormatter),
      ),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun QuickAddRow(amountsMl: List<Int>, onAdd: (Int) -> Unit, onCustom: () -> Unit) {
  val unit = LocalVolumeUnit.current
  FlowRow(
    Modifier.fillMaxWidth().padding(vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    amountsMl.forEach { ml ->
      val addA11y = stringResource(R.string.widget_add_a11y, formatVolume(ml, spoken = true))
      FilledTonalButton(
        onClick = { onAdd(ml) },
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = addA11y },
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.filledTonalButtonColors(
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
      ) {
        Text(stringResource(R.string.quick_add, formatUnitNumber(ml, unit)), fontWeight = FontWeight.Bold)
      }
    }
    OutlinedButton(onClick = onCustom, modifier = Modifier.heightIn(min = 48.dp), shape = MaterialTheme.shapes.medium) {
      Text(stringResource(R.string.custom_amount), fontWeight = FontWeight.Bold)
    }
  }
}

private fun LazyListScope.intakeItems(intakes: List<IntakeEntity>, onDelete: (Long) -> Unit) {
  item {
    Text(
      stringResource(R.string.intakes_header),
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.semantics { heading() },
    )
  }
  if (intakes.isEmpty()) {
    item {
      Text(
        stringResource(R.string.intakes_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
  items(intakes, key = { it.id }) { intake -> IntakeRow(intake, onDelete = { onDelete(intake.id) }, modifier = Modifier.animateItem()) }
}

@Composable
private fun IntakeRow(intake: IntakeEntity, onDelete: () -> Unit, modifier: Modifier = Modifier) {
  val dismissState = rememberSwipeToDismissBoxState()
  val deleteLabel = stringResource(R.string.delete)
  SwipeToDismissBox(
    state = dismissState,
    modifier = modifier.semantics { customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete(); true }) },
    backgroundContent = {
      val iconAlignment =
        if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
      Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.small).padding(horizontal = 20.dp),
        contentAlignment = iconAlignment,
      ) {
        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
      }
    },
    onDismiss = { onDelete() },
  ) {
    IntakeCard(intake)
  }
}

/** Read-only card displaying an Intake's amount and recorded time; shared by Today and History. */
@Composable
internal fun IntakeCard(intake: IntakeEntity, modifier: Modifier = Modifier) {
  val locale = LocalConfiguration.current.locales[0]
  val timeFormatter = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    tonalElevation = 0.dp,
  ) {
    Row(
      Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.ic_drop),
          contentDescription = null,
          modifier = Modifier.size(18.dp),
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(formatVolume(intake.amountMl), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
      }
      Text(
        Instant.ofEpochMilli(intake.recordedAt).atZone(ZoneId.systemDefault()).format(timeFormatter),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomAmountSheet(onDismiss: () -> Unit, onAdd: (Int) -> Unit) {
  val unit = LocalVolumeUnit.current
  var text by rememberSaveable(unit) { mutableStateOf("") }
  val amount = text.toMlIn(RecordIntake.VALID_AMOUNT_ML, unit)
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      Text(
        stringResource(R.string.custom_title),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.semantics { heading() },
      )
      VolumeField(
        value = text,
        onValueChange = { text = it },
        label = stringResource(R.string.custom_label, volumeSymbol(unit)),
        mlRange = RecordIntake.VALID_AMOUNT_ML,
        unit = unit,
        onDone = { amount?.let(onAdd) },
      )
      Button(onClick = { amount?.let(onAdd) }, enabled = amount != null, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Text(stringResource(R.string.add))
      }
    }
  }
}


@Preview(showBackground = true)
@Composable
private fun RemindersOffBannerPreview() {
  HydrateTheme { RemindersOffBanner(onDismiss = {}) }
}

@Preview(showBackground = true, heightDp = 844, widthDp = 390)
@Composable
private fun TodayContentPreview() {
  val currentHydrationDay = LocalDate.of(2026, 11, 28)
  val intakes =
    listOf(500, 250, 500).mapIndexed { i, ml ->
      IntakeEntity(
        id = i + 1L,
        amountMl = ml,
        recordedAt = 1_795_800_000_000L + i * 7_200_000L,
        hydrationDay = currentHydrationDay.toEpochDay(),
        source = IntakeSource.APP,
      )
    }
  HydrateTheme {
    TodayContent(
      TodayUiState(DayIntakes(currentHydrationDay, 2500, intakes), listOf(250, 500, 750)),
      celebration = 0,
      onAdd = {},
      onDelete = {},
    )
  }
}
