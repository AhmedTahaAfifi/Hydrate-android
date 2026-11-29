package com.ahmedtaha.hydrate.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.ahmedtaha.hydrate.core.db.HydrateDatabase
import com.ahmedtaha.hydrate.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/**
 * Refreshes all home-screen widgets whenever hydration data, Quick Amounts, wake time, or display unit change.
 *
 * Collecting Room's [androidx.room.InvalidationTracker] on `"intake"` and `"day_record"` covers
 * every entry point (Today, widget actions, notification actions, goal edits, and undo/restore) in
 * one place without requiring callers to notify widgets manually.
 */
@Singleton
class WidgetRefresher
internal constructor(
  private val db: HydrateDatabase,
  private val settings: SettingsRepository,
  private val update: suspend () -> Unit,
) {
  @Inject
  constructor(
    db: HydrateDatabase,
    settings: SettingsRepository,
    @ApplicationContext context: Context,
  ) : this(
    db = db,
    settings = settings,
    update = { updateAllWidgets(context) },
  )

  fun start(scope: CoroutineScope): Job =
    scope.launch {
      merge(
          db.invalidationTracker.createFlow("intake", "day_record"),
          settings.settings.map { it.quickAmountsMl }.distinctUntilChanged(),
          settings.settings.map { it.wakeTime }.distinctUntilChanged(),
          settings.settings.map { it.unit }.distinctUntilChanged(),
        )
        .collect { safeUpdate(update) }
    }
}

internal suspend fun updateAllWidgets(context: Context) {
  safeUpdate { SmallWaterWidget().updateAll(context) }
  safeUpdate { WideWaterWidget().updateAll(context) }
}

internal suspend inline fun safeUpdate(block: suspend () -> Unit) {
  try {
    block()
  } catch (e: CancellationException) {
    throw e
  } catch (_: Exception) {
    // Widget update failures must never crash the app-wide refresher collector or action callback.
  }
}
