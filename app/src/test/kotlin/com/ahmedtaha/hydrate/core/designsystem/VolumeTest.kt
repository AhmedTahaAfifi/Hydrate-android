package com.ahmedtaha.hydrate.core.designsystem

import com.ahmedtaha.hydrate.settings.VolumeUnit
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class VolumeTest {
  @Test
  fun mlToUnit_flOz_roundsHalfUp() {
    assertEquals(0, mlToUnit(0, VolumeUnit.FL_OZ))
    assertEquals(0, mlToUnit(14, VolumeUnit.FL_OZ))
    assertEquals(1, mlToUnit(15, VolumeUnit.FL_OZ))
    assertEquals(8, mlToUnit(250, VolumeUnit.FL_OZ))
    assertEquals(17, mlToUnit(500, VolumeUnit.FL_OZ))
    assertEquals(25, mlToUnit(750, VolumeUnit.FL_OZ))
    assertEquals(85, mlToUnit(2500, VolumeUnit.FL_OZ))
    assertEquals(169, mlToUnit(5000, VolumeUnit.FL_OZ))
  }

  @Test
  fun unitToMl_flOz_roundsHalfUp() {
    assertEquals(0, unitToMl(0, VolumeUnit.FL_OZ))
    assertEquals(30, unitToMl(1, VolumeUnit.FL_OZ))
    assertEquals(237, unitToMl(8, VolumeUnit.FL_OZ))
    assertEquals(503, unitToMl(17, VolumeUnit.FL_OZ))
    assertEquals(739, unitToMl(25, VolumeUnit.FL_OZ))
    assertEquals(2514, unitToMl(85, VolumeUnit.FL_OZ))
    assertEquals(4998, unitToMl(169, VolumeUnit.FL_OZ))
    assertEquals(5027, unitToMl(170, VolumeUnit.FL_OZ))
    assertEquals(9996, unitToMl(338, VolumeUnit.FL_OZ))
  }

  @Test
  fun flOz_roundTripsAllValidIntakeValues() {
    for (flOz in 1..169) {
      val ml = unitToMl(flOz, VolumeUnit.FL_OZ)
      assertEquals("flOz=$flOz ml=$ml", flOz, mlToUnit(ml, VolumeUnit.FL_OZ))
    }
  }

  @Test
  fun ml_isIdentity() {
    for (ml in listOf(0, 1, 250, 1250, 2500, 5000, 10000)) {
      assertEquals(ml, mlToUnit(ml, VolumeUnit.ML))
      assertEquals(ml, unitToMl(ml, VolumeUnit.ML))
    }
    assertEquals(1..5000, (1..5000).inUnit(VolumeUnit.ML))
  }

  @Test
  fun inUnit_flOz_mapsValidMlBoundsExactly() {
    assertEquals(1..169, (1..5000).inUnit(VolumeUnit.FL_OZ))
    assertEquals(17..338, (500..10000).inUnit(VolumeUnit.FL_OZ))
  }

  @Test
  fun defaultVolumeUnit_followsLocaleCountry() {
    assertEquals(VolumeUnit.FL_OZ, defaultVolumeUnit(Locale.forLanguageTag("en-US")))
    assertEquals(VolumeUnit.FL_OZ, defaultVolumeUnit(Locale.forLanguageTag("en-LR")))
    assertEquals(VolumeUnit.FL_OZ, defaultVolumeUnit(Locale.forLanguageTag("my-MM")))
    assertEquals(VolumeUnit.ML, defaultVolumeUnit(Locale.forLanguageTag("ar-EG")))
    assertEquals(VolumeUnit.ML, defaultVolumeUnit(Locale.forLanguageTag("en-GB")))
    assertEquals(VolumeUnit.ML, defaultVolumeUnit(Locale.ENGLISH))
  }
}
