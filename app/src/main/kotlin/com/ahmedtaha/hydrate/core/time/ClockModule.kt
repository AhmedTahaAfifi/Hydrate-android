package com.ahmedtaha.hydrate.core.time

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** Inject [Clock] instead of calling now() so time-based logic is testable. */
@Module
@InstallIn(SingletonComponent::class)
object ClockModule {
  // ponytail: system zone read per call so a time-zone change applies without restart.
  @Provides
  fun clock(): Clock =
    object : Clock() {
      override fun getZone(): ZoneId = ZoneId.systemDefault()

      override fun withZone(zone: ZoneId): Clock = system(zone)

      override fun instant(): Instant = Instant.now()
    }
}
