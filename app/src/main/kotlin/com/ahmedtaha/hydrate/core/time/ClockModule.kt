package com.ahmedtaha.hydrate.core.time

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock

/** Inject [Clock] instead of calling now() so time-based logic is testable. */
@Module
@InstallIn(SingletonComponent::class)
object ClockModule {
  @Provides fun clock(): Clock = Clock.systemDefaultZone()
}
