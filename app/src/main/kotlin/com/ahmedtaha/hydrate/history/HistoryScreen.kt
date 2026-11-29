package com.ahmedtaha.hydrate.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahmedtaha.hydrate.R
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.core.designsystem.formatNumber
import com.ahmedtaha.hydrate.core.designsystem.formatVolume
import com.ahmedtaha.hydrate.goal.DayRecordProgress
import com.ahmedtaha.hydrate.intake.IntakeEntity
import com.ahmedtaha.hydrate.intake.IntakeSource
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun HistoryScreen(modifier: Modifier = Modifier, viewModel: HistoryViewModel = hiltViewModel()) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val current = state
  if (current == null) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
  } else {
    HistoryContent(state = current, modifier = modifier, onSelectHydrationDay = viewModel::selectHydrationDay)
  }
}

@Composable
internal fun HistoryContent(
  state: HistoryUiState,
  modifier: Modifier = Modifier,
  onSelectHydrationDay: (LocalDate) -> Unit = {},
) {
  val stats = state.stats
  val locale = LocalConfiguration.current.locales[0]
  val shortDateFormatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale) }
  Column(
    modifier =
      modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    Text(
      stringResource(R.string.tab_history),
      style = MaterialTheme.typography.headlineMedium,
      fontWeight = FontWeight.ExtraBold,
      modifier = Modifier.semantics { heading() },
    )
    if (state.isEmpty) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
      ) {
        Text(
          text = stringResource(R.string.history_empty),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(20.dp),
        )
      }
    } else {
      val best = stats.bestDay
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StatCard(
          label = stringResource(R.string.history_streak_label),
          value = pluralStringResource(R.plurals.history_streak_days, stats.streak, formatNumber(stats.streak)),
        )
        StatCard(
          label = stringResource(R.string.history_seven_day_avg_label),
          value =
            stats.sevenDayAverageMl?.let { formatVolume(it) }
              ?: stringResource(R.string.history_stat_none),
        )
        StatCard(
          label = stringResource(R.string.history_best_day_label),
          value =
            best?.let { stringResource(R.string.history_percent, formatNumber(it.percent)) }
              ?: stringResource(R.string.history_stat_none),
          supporting =
            best?.let {
              stringResource(
                R.string.history_best_day_detail,
                formatVolume(it.progressMl),
                it.hydrationDay.format(shortDateFormatter),
              )
            },
        )
      }
    }
    WeekBarChart(currentHydrationDay = state.currentHydrationDay, byHydrationDay = state.byHydrationDay)
    MonthHeatMap(
      currentHydrationDay = state.currentHydrationDay,
      byHydrationDay = state.byHydrationDay,
      selectedHydrationDay = state.selectedHydrationDay,
      onSelectHydrationDay = onSelectHydrationDay,
    )
    if (state.selectedHydrationDay != null) {
      DayDetailSection(hydrationDay = state.selectedHydrationDay, intakes = state.selectedIntakes)
    }
  }
}

@Composable
private fun StatCard(label: String, value: String, supporting: String? = null) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    tonalElevation = 0.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
      if (supporting != null) {
        Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}

@Preview(showBackground = true, heightDp = 1100, widthDp = 390)
@Composable
private fun HistoryContentFilledPreview() {
  val currentHydrationDay = LocalDate.of(2026, 11, 29)
  val selected = currentHydrationDay.minusDays(3)
  val days =
    listOf(
      DayRecordProgress(currentHydrationDay.minusDays(6).toEpochDay(), goalMl = 2500, progressMl = 2000),
      DayRecordProgress(currentHydrationDay.minusDays(5).toEpochDay(), goalMl = 2500, progressMl = 2500),
      DayRecordProgress(currentHydrationDay.minusDays(4).toEpochDay(), goalMl = 2500, progressMl = 1600),
      DayRecordProgress(selected.toEpochDay(), goalMl = 2500, progressMl = 2900),
      DayRecordProgress(currentHydrationDay.minusDays(2).toEpochDay(), goalMl = 2500, progressMl = 2600),
      DayRecordProgress(currentHydrationDay.minusDays(1).toEpochDay(), goalMl = 2500, progressMl = 2500),
      DayRecordProgress(currentHydrationDay.toEpochDay(), goalMl = 2500, progressMl = 1250),
    )
  val intakes =
    listOf(500, 350, 250).mapIndexed { i, ml ->
      IntakeEntity(
        id = i + 1L,
        amountMl = ml,
        recordedAt = 1_795_680_000_000L + i * 7_200_000L,
        hydrationDay = selected.toEpochDay(),
        source = IntakeSource.APP,
      )
    }
  HydrateTheme {
    HistoryContent(
      HistoryUiState(
        stats = StreakCalculator.stats(currentHydrationDay, days),
        currentHydrationDay = currentHydrationDay,
        days = days,
        selectedHydrationDay = selected,
        selectedIntakes = intakes,
      )
    )
  }
}

@Preview(showBackground = true, heightDp = 844, widthDp = 390)
@Composable
private fun HistoryContentEmptyPreview() {
  HydrateTheme {
    HistoryContent(
      HistoryUiState(
        stats = HistoryStats(streak = 0, sevenDayAverageMl = null, bestDay = null),
        currentHydrationDay = LocalDate.of(2026, 11, 29),
      )
    )
  }
}
