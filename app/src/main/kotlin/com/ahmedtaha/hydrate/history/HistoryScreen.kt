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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahmedtaha.hydrate.R
import com.ahmedtaha.hydrate.core.designsystem.HydrateTheme
import com.ahmedtaha.hydrate.core.designsystem.formatNumber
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
    HistoryContent(state = current, modifier = modifier)
  }
}

@Composable
internal fun HistoryContent(state: HistoryUiState, modifier: Modifier = Modifier) {
  val stats = state.stats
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
            stats.sevenDayAverageMl?.let { stringResource(R.string.amount_ml, formatNumber(it)) }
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
                stringResource(R.string.amount_ml, formatNumber(it.progressMl)),
                it.day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)),
              )
            },
        )
      }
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

@Preview(showBackground = true, heightDp = 844, widthDp = 390)
@Composable
private fun HistoryContentFilledPreview() {
  HydrateTheme {
    HistoryContent(
      HistoryUiState(
        HistoryStats(
          streak = 5,
          sevenDayAverageMl = 2350,
          bestDay = BestDay(LocalDate.of(2026, 11, 26), progressMl = 2900, goalMl = 2500),
        )
      )
    )
  }
}

@Preview(showBackground = true, heightDp = 844, widthDp = 390)
@Composable
private fun HistoryContentEmptyPreview() {
  HydrateTheme { HistoryContent(HistoryUiState(HistoryStats(streak = 0, sevenDayAverageMl = null, bestDay = null))) }
}
