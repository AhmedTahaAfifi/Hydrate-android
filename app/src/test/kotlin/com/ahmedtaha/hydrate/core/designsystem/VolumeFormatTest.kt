package com.ahmedtaha.hydrate.core.designsystem

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.ahmedtaha.hydrate.settings.VolumeUnit
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VolumeFormatTest {
  private val context: Context = ApplicationProvider.getApplicationContext()

  @Test
  fun formatVolume_formatsMlAndFlOzInEnglish() {
    assertEquals("2,500 ml", formatVolume(context.resources, 2500, VolumeUnit.ML))
    assertEquals("85 fl oz", formatVolume(context.resources, 2500, VolumeUnit.FL_OZ))
    assertEquals("8 fl oz", formatVolume(context.resources, 250, VolumeUnit.FL_OZ))
    assertEquals("1 fluid ounce", formatVolume(context.resources, 30, VolumeUnit.FL_OZ, spoken = true))
    assertEquals("8 fluid ounces", formatVolume(context.resources, 250, VolumeUnit.FL_OZ, spoken = true))
    assertEquals("250 millilitres", formatVolume(context.resources, 250, VolumeUnit.ML, spoken = true))
  }

  @Test
  fun formatVolume_formatsMlAndFlOzInArabicWithPlurals() {
    val arConfig = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag("ar")) }
    val arResources = context.createConfigurationContext(arConfig).resources
    val saved = Locale.getDefault()
    try {
      Locale.setDefault(Locale.forLanguageTag("ar"))
      assertEquals("٢٬٥٠٠ مل", formatVolume(arResources, 2500, VolumeUnit.ML))
      assertEquals("١ أونصة", formatVolume(arResources, 30, VolumeUnit.FL_OZ))
      assertEquals("٨ أونصات", formatVolume(arResources, 250, VolumeUnit.FL_OZ))
      assertEquals("٨٥ أونصة", formatVolume(arResources, 2500, VolumeUnit.FL_OZ))
      assertEquals("٨ أونصات سائلة", formatVolume(arResources, 250, VolumeUnit.FL_OZ, spoken = true))
      assertEquals("٨٥ أونصة سائلة", formatVolume(arResources, 2500, VolumeUnit.FL_OZ, spoken = true))
      assertEquals("٢٥٠ مليلتر", formatVolume(arResources, 250, VolumeUnit.ML, spoken = true))
      assertEquals("٨ مليلترات", formatVolume(arResources, 8, VolumeUnit.ML, spoken = true))
    } finally {
      Locale.setDefault(saved)
    }
  }
}
