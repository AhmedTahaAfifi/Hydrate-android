package com.ahmedtaha.hydrate.core.designsystem

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.ahmedtaha.hydrate.R
import com.ahmedtaha.hydrate.settings.VolumeUnit

/** Active display unit across Compose screens; stored values always stay ml. */
val LocalVolumeUnit = staticCompositionLocalOf { VolumeUnit.ML }

@StringRes
fun VolumeUnit.symbolRes(): Int =
  when (this) {
    VolumeUnit.ML -> R.string.unit_ml_symbol
    VolumeUnit.FL_OZ -> R.string.unit_fl_oz_symbol
  }

/** Formats stored [ml] as a whole number in [unit] with locale digits (e.g. "2,500", "85"). */
fun formatUnitNumber(ml: Int, unit: VolumeUnit): String = formatNumber(mlToUnit(ml, unit))

/** Formats stored [ml] in [unit] with locale digits and symbol (or full unit name when [spoken]). */
fun formatVolume(resources: Resources, ml: Int, unit: VolumeUnit, spoken: Boolean = false): String {
  val count = mlToUnit(ml, unit)
  val digits = formatNumber(count)
  if (spoken) {
    val pluralRes =
      when (unit) {
        VolumeUnit.ML -> R.plurals.volume_ml_spoken
        VolumeUnit.FL_OZ -> R.plurals.volume_fl_oz_spoken
      }
    return resources.getQuantityString(pluralRes, count, digits)
  }
  return when (unit) {
    VolumeUnit.ML -> resources.getString(R.string.volume_ml, digits)
    VolumeUnit.FL_OZ -> resources.getQuantityString(R.plurals.volume_fl_oz, count, digits)
  }
}

/** Composable convenience formatting [ml] in the current [LocalVolumeUnit]. */
@Composable
@ReadOnlyComposable
fun formatVolume(ml: Int, unit: VolumeUnit = LocalVolumeUnit.current, spoken: Boolean = false): String =
  formatVolume(LocalResources.current, ml, unit, spoken)

@Composable
@ReadOnlyComposable
fun volumeSymbol(unit: VolumeUnit = LocalVolumeUnit.current): String = stringResource(unit.symbolRes())
