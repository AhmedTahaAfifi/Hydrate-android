package com.ahmedtaha.hydrate.history

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ahmedtaha.hydrate.R
import com.ahmedtaha.hydrate.core.designsystem.LocalVolumeUnit
import com.ahmedtaha.hydrate.core.designsystem.formatNumber
import com.ahmedtaha.hydrate.core.designsystem.formatUnitNumber
import com.ahmedtaha.hydrate.core.designsystem.formatVolume
import com.ahmedtaha.hydrate.core.designsystem.higherContrast
import com.ahmedtaha.hydrate.goal.DayRecordProgress
import com.ahmedtaha.hydrate.goal.isGoalReached
import com.ahmedtaha.hydrate.intake.IntakeEntity
import com.ahmedtaha.hydrate.today.IntakeCard
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields

internal const val UNREACHED_BAR_ALPHA = 0.65f

internal fun heatMapFillColor(surfaceContainerHigh: Color, primary: Color, intensity: Float): Color =
  lerp(surfaceContainerHigh, primary, intensity)

/** 7-day bar chart ending at [currentHydrationDay], drawing each Hydration Day's Progress bar and own goal tick. */
@Composable
internal fun WeekBarChart(
  currentHydrationDay: LocalDate,
  byHydrationDay: Map<LocalDate, DayRecordProgress>,
  modifier: Modifier = Modifier,
) {
  val locale = LocalConfiguration.current.locales[0]
  val unit = LocalVolumeUnit.current
  val weekHydrationDays = remember(currentHydrationDay) { (6L downTo 0L).map { currentHydrationDay.minusDays(it) } }
  val records = remember(weekHydrationDays, byHydrationDay) { weekHydrationDays.map { it to byHydrationDay[it] } }
  val maxMl =
    remember(records) {
      records.maxOfOrNull { (_, rec) -> if (rec == null) 0 else maxOf(rec.goalMl, rec.progressMl) }?.coerceAtLeast(1) ?: 1
    }
  val dateFormatter =
    remember(locale) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMEd"), locale) }
  val daySummaries =
    records.map { (hydrationDay, rec) ->
      val label = hydrationDay.format(dateFormatter)
      if (rec != null) {
        stringResource(
          R.string.history_week_chart_day_record,
          label,
          formatUnitNumber(rec.progressMl, unit),
          formatVolume(rec.goalMl, unit, spoken = true),
        )
      } else {
        stringResource(R.string.history_week_chart_day_none, label)
      }
    }
  val chartDescription = daySummaries.joinToString(". ")

  val primary = MaterialTheme.colorScheme.primary
  val unreachedBar = primary.copy(alpha = UNREACHED_BAR_ALPHA)
  val onPrimary = MaterialTheme.colorScheme.onPrimary
  val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
  val outlineVariant = MaterialTheme.colorScheme.outlineVariant

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, outlineVariant),
    tonalElevation = 0.dp,
  ) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text(
        text = stringResource(R.string.history_week_chart_title),
        style = MaterialTheme.typography.labelLarge,
        color = onSurfaceVariant,
        modifier = Modifier.semantics { heading() },
      )
      Column(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = chartDescription },
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
          val padY = 4.dp.toPx()
          val baseline = size.height - padY
          val chartHeight = (baseline - padY).coerceAtLeast(1f)
          val slotWidth = size.width / 7f

          drawLine(
            color = outlineVariant,
            start = Offset(0f, baseline),
            end = Offset(size.width, baseline),
            strokeWidth = 1.dp.toPx(),
          )

          records.forEachIndexed { index, (_, rec) ->
            if (rec == null) return@forEachIndexed
            val slot = if (layoutDirection == LayoutDirection.Rtl) 6 - index else index
            val centerX = (slot + 0.5f) * slotWidth
            val barWidth = minOf(slotWidth * 0.54f, 28.dp.toPx())
            val barLeft = centerX - barWidth / 2f
            val reached = isGoalReached(rec.progressMl, rec.goalMl)

            if (rec.progressMl > 0) {
              val barHeight = (chartHeight * (rec.progressMl.toFloat() / maxMl)).coerceIn(2.dp.toPx(), chartHeight)
              drawRoundRect(
                color = if (reached) primary else unreachedBar,
                topLeft = Offset(barLeft, baseline - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
              )
            }

            if (rec.goalMl > 0) {
              val goalY = (baseline - chartHeight * (rec.goalMl.toFloat() / maxMl)).coerceIn(padY, baseline)
              val tickHalf = minOf(barWidth / 2f + 4.dp.toPx(), slotWidth * 0.44f)
              drawLine(
                color = onSurfaceVariant,
                start = Offset(centerX - tickHalf, goalY),
                end = Offset(centerX + tickHalf, goalY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
              )
              if (reached && rec.progressMl > 0) {
                drawLine(
                  color = onPrimary,
                  start = Offset(barLeft + 1.dp.toPx(), goalY),
                  end = Offset(barLeft + barWidth - 1.dp.toPx(), goalY),
                  strokeWidth = 2.dp.toPx(),
                )
              }
            }
          }
        }
        Row(Modifier.fillMaxWidth()) {
          weekHydrationDays.forEach { hydrationDay ->
            val isCurrentHydrationDay = hydrationDay == currentHydrationDay
            Text(
              text = hydrationDay.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
              modifier = Modifier.weight(1f),
              textAlign = TextAlign.Center,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = if (isCurrentHydrationDay) FontWeight.Bold else FontWeight.Medium,
              color = if (isCurrentHydrationDay) primary else onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

/** Calendar heat-map for [currentHydrationDay]'s month; tapping any Hydration Day up to [currentHydrationDay] invokes [onSelectHydrationDay]. */
// ponytail: shows the current Hydration Day's month only; add month paging when users ask to browse older months.
@Composable
internal fun MonthHeatMap(
  currentHydrationDay: LocalDate,
  byHydrationDay: Map<LocalDate, DayRecordProgress>,
  selectedHydrationDay: LocalDate?,
  onSelectHydrationDay: (LocalDate) -> Unit,
  modifier: Modifier = Modifier,
) {
  val locale = LocalConfiguration.current.locales[0]
  val month = remember(currentHydrationDay) { YearMonth.from(currentHydrationDay) }
  val firstDayOfWeek = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
  val rows = remember(month, firstDayOfWeek) { monthCells(month, firstDayOfWeek).chunked(7) }
  val weekdays = remember(firstDayOfWeek) { (0 until 7).map { firstDayOfWeek.plus(it.toLong()) } }
  val monthFormatter =
    remember(locale) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "yMMMM"), locale) }
  val fullDateFormatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale) }

  val outlineVariant = MaterialTheme.colorScheme.outlineVariant

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, outlineVariant),
    tonalElevation = 0.dp,
  ) {
    // ponytail: 2 dp inner horizontal card padding + 1 dp cell inset give >=48 dp tap targets down to ~388 dp screen width while keeping main's 2 dp column and 6 dp row visual gaps.
    Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = month.atDay(1).format(monthFormatter),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 1.dp).semantics { heading() },
      )
      Row(Modifier.fillMaxWidth().padding(bottom = 1.dp).clearAndSetSemantics {}) {
        weekdays.forEach { dayOfWeek ->
          Text(
            text = dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      rows.forEach { week ->
        Row(Modifier.fillMaxWidth()) {
          for (col in 0 until 7) {
            val date = week.getOrNull(col)
            if (date == null) {
              Spacer(Modifier.weight(1f).aspectRatio(1f))
            } else {
              val isFuture = date.isAfter(currentHydrationDay)
              val record = if (isFuture) null else byHydrationDay[date]
              HeatMapCell(
                date = date,
                record = record,
                isCurrentHydrationDay = date == currentHydrationDay,
                isFuture = isFuture,
                isSelected = date == selectedHydrationDay,
                fullDateFormatter = fullDateFormatter,
                onSelect = { onSelectHydrationDay(date) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HeatMapCell(
  date: LocalDate,
  record: DayRecordProgress?,
  isCurrentHydrationDay: Boolean,
  isFuture: Boolean,
  isSelected: Boolean,
  fullDateFormatter: DateTimeFormatter,
  onSelect: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val intensity = record?.let { heatIntensity(it.progressMl, it.goalMl) } ?: 0f
  val primary = MaterialTheme.colorScheme.primary
  val onPrimary = MaterialTheme.colorScheme.onPrimary
  val surface = MaterialTheme.colorScheme.surface
  val surfaceContainerHigh = MaterialTheme.colorScheme.surfaceContainerHigh
  val onSurface = MaterialTheme.colorScheme.onSurface
  val outlineVariant = MaterialTheme.colorScheme.outlineVariant
  val fillColor = record?.let { heatMapFillColor(surfaceContainerHigh, primary, intensity) }

  val unit = LocalVolumeUnit.current
  val fullDate = date.format(fullDateFormatter)
  val description =
    when {
      isFuture -> fullDate
      record != null -> {
        val percent = percentOfGoal(record.progressMl, record.goalMl)
        stringResource(
          R.string.history_heatmap_cell_record,
          fullDate,
          formatUnitNumber(record.progressMl, unit),
          formatVolume(record.goalMl, unit, spoken = true),
          formatNumber(percent),
        )
      }
      else -> stringResource(R.string.history_heatmap_cell_none, fullDate)
    }

  Box(
    modifier =
      modifier
        .aspectRatio(1f)
        .drawBehind {
          val gap = 1.dp.toPx()
          val cellTopLeft = Offset(gap, gap)
          val cellSize = Size(size.width - gap * 2, size.height - gap * 2)
          val cornerRadius = CornerRadius(8.dp.toPx())
          if (isSelected) {
            val inset = gap + 3.dp.toPx()
            val innerRadius = CornerRadius(5.dp.toPx())
            drawRoundRect(color = primary, topLeft = cellTopLeft, size = cellSize, style = Stroke(2.dp.toPx()), cornerRadius = cornerRadius)
            val fillTopLeft = Offset(inset, inset)
            val fillSize = Size(size.width - inset * 2, size.height - inset * 2)
            if (fillColor != null) {
              drawRoundRect(
                color = fillColor,
                topLeft = fillTopLeft,
                size = fillSize,
                cornerRadius = innerRadius,
              )
            } else {
              drawRoundRect(color = surface, topLeft = fillTopLeft, size = fillSize, cornerRadius = innerRadius)
              drawRoundRect(
                color = outlineVariant,
                topLeft = fillTopLeft,
                size = fillSize,
                style = Stroke(1.dp.toPx()),
                cornerRadius = innerRadius,
              )
            }
          } else if (fillColor != null) {
            drawRoundRect(color = fillColor, topLeft = cellTopLeft, size = cellSize, cornerRadius = cornerRadius)
          } else {
            drawRoundRect(color = surface, topLeft = cellTopLeft, size = cellSize, cornerRadius = cornerRadius)
            drawRoundRect(color = outlineVariant, topLeft = cellTopLeft, size = cellSize, style = Stroke(1.dp.toPx()), cornerRadius = cornerRadius)
          }
        }
        .then(
          if (!isFuture) {
            Modifier.selectable(selected = isSelected, role = Role.Button, onClick = onSelect)
          } else {
            Modifier
          }
        )
        .semantics { contentDescription = description },
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = formatNumber(date.dayOfMonth),
      modifier = Modifier.clearAndSetSemantics {},
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (isCurrentHydrationDay || isSelected) FontWeight.Bold else FontWeight.Medium,
      color =
        when {
          isFuture -> onSurface.copy(alpha = 0.38f)
          fillColor != null -> higherContrast(fillColor, onSurface, onPrimary)
          else -> onSurface
        },
    )
  }
}

/** Read-only list of Intakes for the selected Hydration Day. */
@Composable
internal fun DayDetailSection(
  hydrationDay: LocalDate,
  intakes: List<IntakeEntity>,
  modifier: Modifier = Modifier,
) {
  val locale = LocalConfiguration.current.locales[0]
  val dateFormatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale) }
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = hydrationDay.format(dateFormatter),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.semantics { heading() },
    )
    if (intakes.isEmpty()) {
      Text(
        text = stringResource(R.string.history_day_detail_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    } else {
      intakes.forEach { intake -> IntakeCard(intake) }
    }
  }
}
