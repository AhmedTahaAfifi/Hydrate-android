package com.ahmedtaha.hydrate.core.designsystem

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NumbersTest {
  @Test
  fun parseDigits_readsAsciiAndArabicIndicDigits() {
    assertEquals(2500, parseDigits("2500"))
    assertEquals(2500, parseDigits("٢٥٠٠"))
  }

  @Test
  fun parseDigits_rejectsEmptyNonDigitsAndOverflow() {
    assertNull(parseDigits(""))
    assertNull(parseDigits("2,500"))
    assertNull(parseDigits("1234567890"))
  }

  @Test
  fun formatDigits_roundTripsThroughParseDigits_inArabicLocale() {
    val saved = Locale.getDefault()
    try {
      Locale.setDefault(Locale.forLanguageTag("ar-EG"))
      assertEquals(12500, parseDigits(formatDigits(12500)))
    } finally {
      Locale.setDefault(saved)
    }
  }
}
