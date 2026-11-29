package com.ahmedtaha.hydrate.core.designsystem

import com.ahmedtaha.hydrate.settings.VolumeUnit
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

private val ML_PER_FL_OZ = BigDecimal("29.5735")
private val FL_OZ_COUNTRIES = setOf("US", "LR", "MM")

/** Converts stored millilitres to a whole display value in [unit] (US fl oz, half-up). */
fun mlToUnit(ml: Int, unit: VolumeUnit): Int =
  when (unit) {
    VolumeUnit.ML -> ml
    VolumeUnit.FL_OZ -> BigDecimal(ml).divide(ML_PER_FL_OZ, 0, RoundingMode.HALF_UP).toInt()
  }

/** Converts a whole [value] entered in [unit] back to stored millilitres (US fl oz, half-up). */
fun unitToMl(value: Int, unit: VolumeUnit): Int =
  when (unit) {
    VolumeUnit.ML -> value
    VolumeUnit.FL_OZ -> BigDecimal(value).multiply(ML_PER_FL_OZ).setScale(0, RoundingMode.HALF_UP).toInt()
  }

/** Maps an inclusive ml range to the inclusive range of whole [unit] entries whose ml values stay inside it. */
fun IntRange.inUnit(unit: VolumeUnit): IntRange {
  if (unit == VolumeUnit.ML) return this
  var low = mlToUnit(first, unit)
  while (unitToMl(low - 1, unit) >= first) low--
  while (unitToMl(low, unit) < first) low++
  var high = mlToUnit(last, unit)
  while (unitToMl(high + 1, unit) <= last) high++
  while (unitToMl(high, unit) > last) high--
  return low..high
}

/** Default display unit for [locale] (US, Liberia, Myanmar use US fl oz; everyone else uses ml). */
fun defaultVolumeUnit(locale: Locale): VolumeUnit =
  if (locale.country.uppercase(Locale.ROOT) in FL_OZ_COUNTRIES) VolumeUnit.FL_OZ else VolumeUnit.ML
