package com.ahmedtaha.hydrate.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.ahmedtaha.hydrate.MainActivity
import com.ahmedtaha.hydrate.R
import com.ahmedtaha.hydrate.core.designsystem.formatUnitNumber
import com.ahmedtaha.hydrate.core.designsystem.formatVolume
import com.ahmedtaha.hydrate.goal.isGoalReached
import com.ahmedtaha.hydrate.intake.IntakeRepository
import com.ahmedtaha.hydrate.settings.SettingsRepository
import com.ahmedtaha.hydrate.settings.VolumeUnit
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

data class WaterWidgetState(
  val progressMl: Int,
  val goalMl: Int,
  val quickAmountsMl: List<Int>,
  val unit: VolumeUnit,
)

/**
 * Streams the current Hydration Day's Progress, Day Record goal (never the Daily Goal setting),
 * Quick Amounts, and display unit so live Glance sessions recompose immediately on changes and wake-time rollover.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun widgetState(
  repo: IntakeRepository,
  settings: SettingsRepository,
): Flow<WaterWidgetState> =
  repo.currentHydrationDayFlow()
    .flatMapLatest { hydrationDay ->
      flow {
        repo.ensureDayRecord(hydrationDay)
        emitAll(repo.observe(hydrationDay))
      }
    }
    .combine(settings.settings.map { it.quickAmountsMl to it.unit }.distinctUntilChanged()) { dayIntakes, (quickAmounts, unit) ->
      WaterWidgetState(
        progressMl = dayIntakes.progressMl,
        goalMl = dayIntakes.goalMl,
        quickAmountsMl = quickAmounts,
        unit = unit,
      )
    }

/**
 * Emits the app's language tags now and after every system language change. A live Glance session
 * only recomposes on state changes, so without this its strings stay in the old language.
 */
internal fun localeChanges(context: Context): Flow<String> {
  val app = context.applicationContext
  return callbackFlow {
    fun current() = app.resources.configuration.locales.toLanguageTags()
    val receiver =
      object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
          trySend(current())
        }
      }
    trySend(current())
    ContextCompat.registerReceiver(app, receiver, IntentFilter(Intent.ACTION_LOCALE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
    awaitClose { app.unregisterReceiver(receiver) }
  }.distinctUntilChanged()
}

/** Loads the current Hydration Day's Progress and Day Record goal (never the Daily Goal setting). */
internal suspend fun loadWaterWidgetState(
  repo: IntakeRepository,
  settings: SettingsRepository,
): WaterWidgetState {
  val hydrationDay = repo.currentHydrationDay()
  repo.ensureDayRecord(hydrationDay)
  val dayIntakes = repo.observe(hydrationDay).first()
  val current = settings.current()
  return WaterWidgetState(
    progressMl = dayIntakes.progressMl,
    goalMl = dayIntakes.goalMl,
    quickAmountsMl = current.quickAmountsMl,
    unit = current.unit,
  )
}

abstract class BaseWaterWidget(private val showAllQuickAmounts: Boolean) : GlanceAppWidget() {
  @EntryPoint
  @InstallIn(SingletonComponent::class)
  internal interface Deps {
    fun intakeRepository(): IntakeRepository

    fun settingsRepository(): SettingsRepository
  }

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val deps = EntryPointAccessors.fromApplication(context.applicationContext, Deps::class.java)
    val repo = deps.intakeRepository()
    val settings = deps.settingsRepository()
    val initial = loadWaterWidgetState(repo, settings)
    provideContent {
      val state by remember(repo, settings) { widgetState(repo, settings) }.collectAsState(initial = initial)
      val languages by remember { localeChanges(context) }.collectAsState(initial = null)
      // Rebuilt per language so every string is looked up again after a system language change.
      key(languages) {
        GlanceTheme {
          WaterWidgetContent(state = state, showAllQuickAmounts = showAllQuickAmounts)
        }
      }
    }
  }
}

/** 2×2 home-screen widget showing Progress and the first Quick Amount. */
class SmallWaterWidget : BaseWaterWidget(showAllQuickAmounts = false)

/** 4×2 home-screen widget showing Progress and all three Quick Amounts. */
class WideWaterWidget : BaseWaterWidget(showAllQuickAmounts = true)

/** AppWidgetProvider for the 2×2 [SmallWaterWidget]. */
class SmallWaterWidgetReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget: GlanceAppWidget = SmallWaterWidget()
}

/** AppWidgetProvider for the 4×2 [WideWaterWidget]. */
class WideWaterWidgetReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget: GlanceAppWidget = WideWaterWidget()
}

@Composable
internal fun WaterWidgetContent(
  state: WaterWidgetState,
  showAllQuickAmounts: Boolean,
) {
  val context = LocalContext.current
  val resources = context.resources
  val unit = state.unit
  val progressFormatted = formatUnitNumber(state.progressMl, unit)
  val progressLabel = context.getString(R.string.today_progress, progressFormatted, formatVolume(resources, state.goalMl, unit))
  val progressA11y =
    context.getString(R.string.widget_progress_a11y, progressFormatted, formatVolume(resources, state.goalMl, unit, spoken = true))
  val goalReached = state.goalMl > 0 && isGoalReached(state.progressMl, state.goalMl)
  val progressFraction =
    if (state.goalMl > 0) (state.progressMl.toFloat() / state.goalMl).coerceIn(0f, 1f) else 0f
  val amounts = if (showAllQuickAmounts) state.quickAmountsMl.take(3) else state.quickAmountsMl.take(1)

  Column(
    modifier =
      GlanceModifier
        .fillMaxSize()
        .appWidgetBackground()
        .background(GlanceTheme.colors.widgetBackground)
        .cornerRadius(16.dp)
        .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.Vertical.CenterVertically,
  ) {
    Column(
      modifier =
        GlanceModifier
          .fillMaxWidth()
          .defaultWeight()
          .clickable(actionStartActivity<MainActivity>())
          .semantics { contentDescription = progressA11y },
      verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
      Text(
        text = progressLabel,
        style =
          TextStyle(
            color = if (goalReached) GlanceTheme.colors.tertiary else GlanceTheme.colors.onSurface,
            fontSize = if (showAllQuickAmounts) 18.sp else 16.sp,
            fontWeight = FontWeight.Bold,
          ),
        maxLines = 2,
      )
      Spacer(GlanceModifier.height(6.dp))
      LinearProgressIndicator(
        progress = progressFraction,
        modifier = GlanceModifier.fillMaxWidth().height(6.dp),
        color = if (goalReached) GlanceTheme.colors.tertiary else GlanceTheme.colors.primary,
        backgroundColor = GlanceTheme.colors.surfaceVariant,
      )
    }
    Spacer(GlanceModifier.height(6.dp))
    Row(
      modifier = GlanceModifier.fillMaxWidth(),
      verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
      amounts.forEachIndexed { index, amountMl ->
        if (index > 0) Spacer(GlanceModifier.width(6.dp))
        val buttonLabel = context.getString(R.string.quick_add, formatUnitNumber(amountMl, unit))
        val buttonA11y = context.getString(R.string.widget_add_a11y, formatVolume(resources, amountMl, unit, spoken = true))
        Box(
          modifier =
            GlanceModifier
              .defaultWeight()
              .cornerRadius(24.dp)
              .background(GlanceTheme.colors.primaryContainer)
              .clickable(
                actionRunCallback<RecordIntakeAction>(
                  actionParametersOf(RecordIntakeAction.AMOUNT_KEY to amountMl)
                )
              )
              .semantics { contentDescription = buttonA11y },
          contentAlignment = Alignment.Center,
        ) {
          // Glance has no heightIn; an empty 48 dp spacer enforces the touch target floor while letting 200% text grow.
          Spacer(GlanceModifier.height(48.dp))
          Text(
            text = buttonLabel,
            style =
              TextStyle(
                color = GlanceTheme.colors.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
              ),
            maxLines = 2,
            modifier = GlanceModifier.padding(horizontal = 6.dp, vertical = 6.dp),
          )
        }
      }
    }
  }
}
