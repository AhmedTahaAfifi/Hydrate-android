package com.ahmedtaha.hydrate.goal

import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/** Cross-screen Goal Reached signal for the Hydration Day whose Daily Goal was lowered to its Progress. */
@Singleton
class GoalReachedSignal @Inject constructor() {
  private val channel = Channel<LocalDate>(Channel.CONFLATED)

  val events: Flow<LocalDate> = channel.receiveAsFlow()

  fun fire(hydrationDay: LocalDate) {
    channel.trySend(hydrationDay)
  }
}
