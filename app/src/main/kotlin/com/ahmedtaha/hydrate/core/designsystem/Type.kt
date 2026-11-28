package com.ahmedtaha.hydrate.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import com.ahmedtaha.hydrate.R

// Downloadable Google Fonts via Play services; falls back to the system font
// until the download completes or if Play services is unavailable.
private val provider =
  GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs,
  )

private fun googleFamily(name: String) =
  GoogleFont(name).let { font ->
    FontFamily(
      listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map {
        Font(googleFont = font, fontProvider = provider, weight = it)
      }
    )
  }

private val Nunito = googleFamily("Nunito")
private val IbmPlexSansArabic = googleFamily("IBM Plex Sans Arabic")

// Compose picks one family per style, not per script, so the theme switches
// families by locale instead of relying on glyph fallback.
private fun Typography.withFamily(family: FontFamily) =
  Typography(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family),
  )

val LatinTypography = Typography().withFamily(Nunito)
val ArabicTypography = Typography().withFamily(IbmPlexSansArabic)
