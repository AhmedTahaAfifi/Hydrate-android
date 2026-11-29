package com.ahmedtaha.hydrate.reminder

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.ahmedtaha.hydrate.R
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReminderLinesTest {
  private val context: Context = ApplicationProvider.getApplicationContext()

  @Test
  fun reminderLines_enAndArHaveAtLeastEightPlaceholders() {
    for (lang in listOf("en", "ar")) {
      val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(lang)) }
      val lines = context.createConfigurationContext(config).resources.getStringArray(R.array.reminder_lines)
      assertTrue("expected >= 8 lines for $lang, got ${lines.size}", lines.size >= 8)
      assertTrue("all $lang lines must contain %1\$s", lines.all { "%1\$s" in it })
    }
  }
}
