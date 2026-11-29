package com.ahmedtaha.hydrate.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.ahmedtaha.hydrate.intake.IntakeSource
import com.ahmedtaha.hydrate.intake.RecordIntake
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** Records an Intake directly from a home-screen widget button without launching the app. */
class RecordIntakeAction : ActionCallback {
  @EntryPoint
  @InstallIn(SingletonComponent::class)
  interface Deps {
    fun recordIntake(): RecordIntake
  }

  override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
    val amountMl = parameters[AMOUNT_KEY] ?: return
    if (amountMl !in RecordIntake.VALID_AMOUNT_ML) return
    val recordIntake = EntryPointAccessors.fromApplication(context.applicationContext, Deps::class.java).recordIntake()
    recordIntake(amountMl, IntakeSource.WIDGET)
    // Refresh directly before the action process can freeze (while WidgetRefresher covers all other entry points).
    updateAllWidgets(context)
  }

  companion object {
    val AMOUNT_KEY = ActionParameters.Key<Int>("amount_ml")
  }
}
