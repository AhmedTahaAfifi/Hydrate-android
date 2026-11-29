package com.ahmedtaha.hydrate.core.designsystem

import java.text.NumberFormat

/** Display form, grouped in the default locale's digits (DESIGN.md §4.9), e.g. "2,500" or "٢٬٥٠٠". */
fun formatNumber(n: Int): String = NumberFormat.getIntegerInstance().format(n)

/** Editable form: the default locale's digits without grouping, so [parseDigits] reads it back. */
fun formatDigits(n: Int): String = NumberFormat.getIntegerInstance().apply { isGroupingUsed = false }.format(n)

/** Parses digits from any script (ASCII, Arabic-Indic, …); null if empty, non-digit, or over 9 digits. */
fun parseDigits(text: String): Int? =
  text.takeIf { it.isNotEmpty() && it.length <= 9 && it.all(Char::isDigit) }?.fold(0) { acc, c -> acc * 10 + c.digitToInt() }
