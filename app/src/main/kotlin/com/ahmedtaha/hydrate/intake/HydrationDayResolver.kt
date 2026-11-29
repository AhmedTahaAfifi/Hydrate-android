package com.ahmedtaha.hydrate.intake

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Hydration Day (CONTEXT.md, ADR-0003): runs from one wake time to the next, so an Intake at
 * 00:30 with a 07:00 wake time still belongs to the previous Hydration Day.
 */
object HydrationDayResolver {
  fun resolve(at: Instant, zone: ZoneId, wakeTime: LocalTime): LocalDate {
    val local = at.atZone(zone)
    return if (local.toLocalTime() < wakeTime) local.toLocalDate().minusDays(1) else local.toLocalDate()
  }
}
