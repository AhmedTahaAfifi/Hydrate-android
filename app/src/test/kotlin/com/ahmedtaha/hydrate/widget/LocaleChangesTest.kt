package com.ahmedtaha.hydrate.widget

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class LocaleChangesTest {
  private val context: Context = ApplicationProvider.getApplicationContext()

  @Test
  fun emitsCurrentLocales_thenTheNewOnesAfterASystemLanguageChange() = runBlocking {
    RuntimeEnvironment.setQualifiers("en")
    val emissions = mutableListOf<String>()
    val job = launch { localeChanges(context).take(2).toList(emissions) }
    while (emissions.isEmpty()) {
      shadowOf(Looper.getMainLooper()).idle()
      yield()
    }

    RuntimeEnvironment.setQualifiers("ar")
    context.sendBroadcast(Intent(Intent.ACTION_LOCALE_CHANGED))
    withTimeout(5_000) {
      while (emissions.size < 2) {
        shadowOf(Looper.getMainLooper()).idle()
        yield()
      }
    }
    job.join()

    assertEquals(listOf("en", "ar"), emissions)
  }
}
