package com.ahmedtaha.hydrate.goal

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/** Cross-screen Goal Reached signal when Daily Goal is lowered below today's Progress. */
@Singleton
class GoalReachedSignal @Inject constructor() {
  private val channel = Channel<Unit>(Channel.CONFLATED)

  val events: Flow<Unit> = channel.receiveAsFlow()

  fun fire() {
    channel.trySend(Unit)
  }
}
