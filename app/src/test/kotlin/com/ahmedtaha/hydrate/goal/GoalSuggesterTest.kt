package com.ahmedtaha.hydrate.goal

import com.ahmedtaha.hydrate.settings.ActivityLevel
import org.junit.Assert.assertEquals
import org.junit.Test

class GoalSuggesterTest {
  @Test
  fun suggest_roundsDownToNearest50() {
    // 64 * 33 + 0 = 2112 -> 2100
    assertEquals(2100, GoalSuggester.suggest(64, ActivityLevel.LOW))
    // 70 * 33 + 350 = 2660 -> 2650
    assertEquals(2650, GoalSuggester.suggest(70, ActivityLevel.MODERATE))
  }

  @Test
  fun suggest_roundsUpToNearest50() {
    // 65 * 33 + 0 = 2145 -> 2150
    assertEquals(2150, GoalSuggester.suggest(65, ActivityLevel.LOW))
    // 62 * 33 + 700 = 2746 -> 2750
    assertEquals(2750, GoalSuggester.suggest(62, ActivityLevel.HIGH))
  }

  @Test
  fun suggest_exactTieRoundsHalfUp() {
    // 75 * 33 + 0 = 2475 -> 2500 (halfway between 2450 and 2500)
    assertEquals(2500, GoalSuggester.suggest(75, ActivityLevel.LOW))
    // 25 * 33 + 700 = 1525 -> 1550 (halfway between 1500 and 1550)
    assertEquals(1550, GoalSuggester.suggest(25, ActivityLevel.HIGH))
  }

  @Test
  fun suggest_clampsToMinimum1500() {
    // 40 * 33 + 0 = 1320 -> 1300 -> clamped to 1500
    assertEquals(1500, GoalSuggester.suggest(40, ActivityLevel.LOW))
  }

  @Test
  fun suggest_clampsToMaximum4500() {
    // 120 * 33 + 700 = 4660 -> 4650 -> clamped to 4500
    assertEquals(4500, GoalSuggester.suggest(120, ActivityLevel.HIGH))
  }

  @Test
  fun suggest_appliesEachActivityLevelBonus() {
    // 70 * 33 = 2310
    assertEquals(2300, GoalSuggester.suggest(70, ActivityLevel.LOW)) // 2310 + 0 = 2310 -> 2300
    assertEquals(2650, GoalSuggester.suggest(70, ActivityLevel.MODERATE)) // 2310 + 350 = 2660 -> 2650
    assertEquals(3000, GoalSuggester.suggest(70, ActivityLevel.HIGH)) // 2310 + 700 = 3010 -> 3000
  }
}
