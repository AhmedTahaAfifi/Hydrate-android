package com.ahmedtaha.hydrate.intake

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class HydrationDayResolverTest {
  private val zone = ZoneId.of("Asia/Dubai")
  private val wake = LocalTime.of(7, 0)

  private fun dayAt(dateTime: String) =
    HydrationDayResolver.resolve(LocalDateTime.parse(dateTime).atZone(zone).toInstant(), zone, wake)

  @Test fun afterWake_isSameDate() = assertEquals(LocalDate.of(2026, 11, 28), dayAt("2026-11-28T12:55"))

  @Test fun exactlyAtWake_startsNewDay() = assertEquals(LocalDate.of(2026, 11, 28), dayAt("2026-11-28T07:00"))

  @Test fun afterMidnightBeforeWake_belongsToPreviousDay() =
    assertEquals(LocalDate.of(2026, 11, 28), dayAt("2026-11-29T00:30"))

  @Test fun justBeforeWake_belongsToPreviousDay() =
    assertEquals(LocalDate.of(2026, 11, 28), dayAt("2026-11-29T06:59"))
}
